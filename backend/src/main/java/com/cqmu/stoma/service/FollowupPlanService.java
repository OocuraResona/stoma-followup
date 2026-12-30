package com.cqmu.stoma.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.entity.FollowupPlan;
import com.cqmu.stoma.entity.Patient;
import com.cqmu.stoma.entity.Surgery;
import com.cqmu.stoma.mapper.FollowupPlanMapper;
import com.cqmu.stoma.mapper.PatientMapper;
import com.cqmu.stoma.mapper.SurgeryMapper;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 随访计划核心领域服务：
 * - IF-32: 基于出院日期幂等生成 D0 / +7 / +30 / +90 / +180 五次随访计划
 * - IF-77: 更正出院日期并仅重排未完成计划（state != 2），已访记录锁定不变
 */
@Service
public class FollowupPlanService {
    public static final int[] STANDARD_OFFSETS = {0, 7, 30, 90, 180};

    private final SurgeryMapper surgeryMapper;
    private final PatientMapper patientMapper;
    private final FollowupPlanMapper planMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;

    public FollowupPlanService(
            SurgeryMapper surgeryMapper,
            PatientMapper patientMapper,
            FollowupPlanMapper planMapper,
            DataScopeService dataScopeService,
            AuditService auditService) {
        this.surgeryMapper = surgeryMapper;
        this.patientMapper = patientMapper;
        this.planMapper = planMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
    }

    @Transactional
    public List<FollowupPlan> generateStandardPlans(LoginUser operator, Long surgeryId) {
        Surgery surgery = surgeryMapper.selectById(surgeryId);
        if (surgery == null) {
            throw new BizException(40402, HttpStatus.NOT_FOUND, "手术记录不存在");
        }
        Patient patient = patientMapper.selectById(surgery.getPatientId());
        dataScopeService.assertCanAccessPatient(operator, patient);

        if (surgery.getDischargeDate() == null) {
            throw new BizException(40002, HttpStatus.BAD_REQUEST, "请先填写出院日期再生成 5 次标准随访计划");
        }

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        Long assignStaffId = operator.getStaffId() != null ? operator.getStaffId() : surgery.getStaffId();
        List<FollowupPlan> result = new ArrayList<>();

        for (int offset : STANDARD_OFFSETS) {
            FollowupPlan existing = planMapper.selectOne(new LambdaQueryWrapper<FollowupPlan>()
                    .eq(FollowupPlan::getSurgeryId, surgeryId)
                    .eq(FollowupPlan::getOffsetDays, offset)
                    .last("LIMIT 1"));
            if (existing != null) {
                result.add(existing);
                continue;
            }
            LocalDate planDate = surgery.getDischargeDate().plusDays(offset);
            FollowupPlan plan = new FollowupPlan();
            plan.setSurgeryId(surgeryId);
            plan.setStaffId(assignStaffId);
            plan.setOffsetDays(offset);
            plan.setPlanDate(planDate);
            plan.setState(computeInitialState(planDate, today));
            plan.setCreatedAt(now);
            plan.setUpdatedAt(now);
            planMapper.insert(plan);
            result.add(plan);
        }

        auditService.record(operator.getUserId(), "PLAN_GENERATE", "t_surgery:" + surgeryId,
                "dischargeDate=" + surgery.getDischargeDate() + ",count=" + result.size());
        return result;
    }

    @Transactional
    public List<FollowupPlan> correctDischargeDateAndReschedule(
            LoginUser operator, Long surgeryId, LocalDate newDischargeDate, String reason) {
        if (newDischargeDate == null) {
            throw new BizException(40003, HttpStatus.BAD_REQUEST, "新的出院日期不能为空");
        }
        Surgery surgery = surgeryMapper.selectById(surgeryId);
        if (surgery == null) {
            throw new BizException(40402, HttpStatus.NOT_FOUND, "手术记录不存在");
        }
        Patient patient = patientMapper.selectById(surgery.getPatientId());
        dataScopeService.assertCanAccessPatient(operator, patient);

        LocalDate oldDate = surgery.getDischargeDate();
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        surgery.setDischargeDate(newDischargeDate);
        surgery.setUpdatedAt(now);
        surgeryMapper.updateById(surgery);

        List<FollowupPlan> plans = planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                .eq(FollowupPlan::getSurgeryId, surgeryId)
                .orderByAsc(FollowupPlan::getOffsetDays));

        int rescheduled = 0;
        for (FollowupPlan plan : plans) {
            // state == 2 (已访) 严格保留历史，绝不回滚重排
            if (Integer.valueOf(2).equals(plan.getState())) {
                continue;
            }
            LocalDate newPlanDate = newDischargeDate.plusDays(plan.getOffsetDays());
            plan.setPlanDate(newPlanDate);
            if (!Integer.valueOf(4).equals(plan.getState())) {
                plan.setState(computeInitialState(newPlanDate, today));
            }
            plan.setAdjustReason(reason != null && !reason.isBlank() ? reason : "出院日期更正触发自动重排");
            plan.setUpdatedAt(now);
            planMapper.updateById(plan);
            rescheduled++;
        }

        auditService.record(operator.getUserId(), "DISCHARGE_DATE_CORRECT", "t_surgery:" + surgeryId,
                "old=" + oldDate + ",new=" + newDischargeDate + ",rescheduled=" + rescheduled);
        return plans;
    }

    public static int computeInitialState(LocalDate planDate, LocalDate today) {
        if (planDate.isAfter(today)) return 0; // 待访
        if (planDate.isEqual(today)) return 1; // 到期
        return 3; // 逾期
    }
}
