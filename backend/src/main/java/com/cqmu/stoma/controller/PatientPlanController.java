package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.entity.*;
import com.cqmu.stoma.mapper.*;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import com.cqmu.stoma.service.FollowupPlanService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 患者档案（含基本信息、家属信息、手术信息聚合档案）与随访计划核心接口：
 * - IF-22: 患者列表（严格执行 DataScopeService 数据隔离 + 手机号/家属电话脱敏）
 * - IF-23: 患者建档与编辑（手机号与家属电话 AES-GCM 密文存储）
 * - GET /patients/{id}/archive: 完整患者档案（基本 + 家属 + 主管医护 + 手术 + 访前评估 + 随访计划）
 * - IF-32: 幂等生成 5 次随访计划（D0/+7/+30/+90/+180）
 * - IF-77: 更正出院日期并仅重排未完成计划
 */
@RestController
@RequestMapping("/api/v1")
public class PatientPlanController {
    private final PatientMapper patientMapper;
    private final BindingMapper bindingMapper;
    private final StaffMapper staffMapper;
    private final SurgeryMapper surgeryMapper;
    private final PreVisitAssessmentMapper assessmentMapper;
    private final FollowupPlanMapper planMapper;
    private final FollowupAttemptMapper attemptMapper;
    private final FollowupResultMapper resultMapper;
    private final FollowupMethodMapper methodMapper;
    private final DischargeTeachingMapper teachingMapper;
    private final DataScopeService dataScopeService;
    private final FollowupPlanService planService;
    private final AuditService auditService;
    private final String aesKey;

    public PatientPlanController(
            PatientMapper patientMapper,
            BindingMapper bindingMapper,
            StaffMapper staffMapper,
            SurgeryMapper surgeryMapper,
            PreVisitAssessmentMapper assessmentMapper,
            FollowupPlanMapper planMapper,
            FollowupAttemptMapper attemptMapper,
            FollowupResultMapper resultMapper,
            FollowupMethodMapper methodMapper,
            DischargeTeachingMapper teachingMapper,
            DataScopeService dataScopeService,
            FollowupPlanService planService,
            AuditService auditService,
            @Value("${stoma.crypto.aes-key}") String aesKey) {
        this.patientMapper = patientMapper;
        this.bindingMapper = bindingMapper;
        this.staffMapper = staffMapper;
        this.surgeryMapper = surgeryMapper;
        this.assessmentMapper = assessmentMapper;
        this.planMapper = planMapper;
        this.attemptMapper = attemptMapper;
        this.resultMapper = resultMapper;
        this.methodMapper = methodMapper;
        this.teachingMapper = teachingMapper;
        this.dataScopeService = dataScopeService;
        this.planService = planService;
        this.auditService = auditService;
        this.aesKey = aesKey;
    }

    @GetMapping("/patients")
    public ApiResult<List<Map<String, Object>>> listPatients(
            @RequestParam(required = false) String keyword) {
        LoginUser current = dataScopeService.requireCurrentUser();
        LambdaQueryWrapper<Patient> qw = new LambdaQueryWrapper<Patient>()
                .eq(Patient::getDepartmentId, current.getDepartmentId())
                .orderByDesc(Patient::getId);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(Patient::getName, keyword)
                    .or().like(Patient::getFileNo, keyword)
                    .or().like(Patient::getHospitalNo, keyword));
        }

        List<Patient> visible = dataScopeService.filterAccessiblePatients(current, patientMapper.selectList(qw));
        List<Map<String, Object>> rows = visible.stream().map(this::toMaskedView).toList();
        return ApiResult.ok(rows);
    }

    @GetMapping("/patients/{id}/archive")
    public ApiResult<Map<String, Object>> getPatientArchive(@PathVariable Long id) {
        LoginUser current = dataScopeService.requireCurrentUser();
        Patient p = patientMapper.selectById(id);
        if (p == null) throw new BizException(40403, HttpStatus.NOT_FOUND, "患者档案不存在");
        dataScopeService.assertCanAccessPatient(current, p);

        Binding activeBind = bindingMapper.selectOne(new LambdaQueryWrapper<Binding>()
                .eq(Binding::getPatientId, id).eq(Binding::getActiveSlot, 1).last("LIMIT 1"));
        Staff nurse = activeBind != null ? staffMapper.selectById(activeBind.getStaffId()) : null;
        List<Surgery> surgeries = surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                .eq(Surgery::getPatientId, id).orderByDesc(Surgery::getOpDate));
        List<PreVisitAssessment> assessments = assessmentMapper.selectList(new LambdaQueryWrapper<PreVisitAssessment>()
                .eq(PreVisitAssessment::getPatientId, id).orderByDesc(PreVisitAssessment::getVersion));
        List<DischargeTeaching> teachings = teachingMapper.selectList(new LambdaQueryWrapper<DischargeTeaching>()
                .eq(DischargeTeaching::getPatientId, id).orderByDesc(DischargeTeaching::getTaughtOn));
        List<Long> surgeryIds = surgeries.stream().map(Surgery::getId).toList();
        List<FollowupPlan> plans = surgeryIds.isEmpty() ? List.of()
                : planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                .in(FollowupPlan::getSurgeryId, surgeryIds).orderByAsc(FollowupPlan::getPlanDate));

        // 聚合该患者历次真实随访执行记录（联系记录 + 随访结果），供医护档案与患者个人中心展示
        List<Map<String, Object>> followupRecords = new java.util.ArrayList<>();
        List<Long> planIds = plans.stream().map(FollowupPlan::getId).toList();
        if (!planIds.isEmpty()) {
            Map<Long, FollowupPlan> planMap = new java.util.HashMap<>();
            plans.forEach(pl -> planMap.put(pl.getId(), pl));
            Map<Long, FollowupMethod> methodMap = new java.util.HashMap<>();
            methodMapper.selectList(null).forEach(md -> methodMap.put(md.getId(), md));
            Map<Long, Staff> staffMap = new java.util.HashMap<>();
            staffMapper.selectList(null).forEach(st -> staffMap.put(st.getId(), st));

            List<FollowupAttempt> attempts = attemptMapper.selectList(new LambdaQueryWrapper<FollowupAttempt>()
                    .in(FollowupAttempt::getFollowupPlanId, planIds)
                    .orderByDesc(FollowupAttempt::getContactedAt));
            Map<Long, FollowupResult> resultByAttempt = new java.util.HashMap<>();
            if (!attempts.isEmpty()) {
                List<Long> attIds = attempts.stream().map(FollowupAttempt::getId).toList();
                resultMapper.selectList(new LambdaQueryWrapper<FollowupResult>()
                        .in(FollowupResult::getAttemptId, attIds))
                        .forEach(r -> resultByAttempt.put(r.getAttemptId(), r));
            }
            for (FollowupAttempt att : attempts) {
                FollowupPlan pl = planMap.get(att.getFollowupPlanId());
                FollowupResult res = resultByAttempt.get(att.getId());
                FollowupMethod md = methodMap.get(att.getMethodId());
                Staff st = staffMap.get(att.getStaffId());
                Map<String, Object> rec = new LinkedHashMap<>();
                rec.put("attemptId", att.getId());
                rec.put("planId", att.getFollowupPlanId());
                rec.put("offsetDays", pl != null ? pl.getOffsetDays() : 0);
                rec.put("planDate", pl != null ? pl.getPlanDate() : null);
                rec.put("methodName", md != null ? md.getName() : "电话随访");
                rec.put("staffName", st != null ? st.getName() : "");
                rec.put("reached", Integer.valueOf(1).equals(att.getReached()));
                rec.put("contactedAt", att.getContactedAt());
                rec.put("retryAt", att.getRetryAt());
                rec.put("process", res != null ? res.getProcess() : "");
                rec.put("outcome", res != null ? res.getOutcome() : "");
                rec.put("lateReason", res != null ? res.getLateReason() : "");
                followupRecords.add(rec);
            }
        }

        Map<String, Object> archive = new LinkedHashMap<>();
        archive.put("patient", toMaskedView(p));
        archive.put("activeBinding", activeBind);
        archive.put("primaryNurseName", nurse != null ? nurse.getName() : "未绑定");
        archive.put("surgeries", surgeries);
        archive.put("assessments", assessments);
        archive.put("teachings", teachings);
        archive.put("plans", plans);
        archive.put("followupRecords", followupRecords);
        return ApiResult.ok(archive);
    }

    @PostMapping("/patients")
    public ApiResult<Map<String, Object>> createPatient(@Valid @RequestBody CreatePatientReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(current.getScope())) {
            throw new BizException(40304, HttpStatus.FORBIDDEN, "患者账号无权新建他人档案");
        }

        LocalDateTime now = LocalDateTime.now();
        String fileNo = req.fileNo() != null && !req.fileNo().isBlank()
                ? req.fileNo()
                : "P" + now.getYear() + String.format("%04d", System.currentTimeMillis() % 10000);

        Patient p = new Patient();
        p.setDepartmentId(current.getDepartmentId());
        p.setFileNo(fileNo);
        p.setCreatorStaffId(current.getStaffId() != null ? current.getStaffId() : 1L);
        p.setHospitalNo(req.hospitalNo() == null ? "" : req.hospitalNo().trim());
        p.setName(req.name().trim());
        p.setPhone(CryptoUtil.encryptAesGcm(req.phone().trim(), aesKey));
        p.setFamilyContact(req.familyContact() == null ? "" : req.familyContact().trim());
        if (req.familyPhone() != null && !req.familyPhone().isBlank()) {
            p.setFamilyPhone(CryptoUtil.encryptAesGcm(req.familyPhone().trim(), aesKey));
        }
        p.setBirth(req.birth());
        p.setGender(req.gender() == null ? 0 : req.gender());
        p.setStatus(1);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        patientMapper.insert(p);

        auditService.record(current.getUserId(), "PATIENT_CREATE", "t_patient:" + p.getId(), "fileNo=" + fileNo);
        return ApiResult.ok(toMaskedView(p));
    }

    @PutMapping("/patients/{id}")
    public ApiResult<Map<String, Object>> updatePatient(@PathVariable Long id, @Valid @RequestBody UpdatePatientReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        Patient p = patientMapper.selectById(id);
        if (p == null) throw new BizException(40403, HttpStatus.NOT_FOUND, "患者档案不存在");
        dataScopeService.assertCanAccessPatient(current, p);

        if (req.name() != null && !req.name().isBlank()) p.setName(req.name().trim());
        if (req.hospitalNo() != null) p.setHospitalNo(req.hospitalNo().trim());
        if (req.birth() != null) p.setBirth(req.birth());
        if (req.gender() != null) p.setGender(req.gender());
        if (req.phone() != null && !req.phone().isBlank()) {
            p.setPhone(CryptoUtil.encryptAesGcm(req.phone().trim(), aesKey));
        }
        if (req.familyContact() != null) p.setFamilyContact(req.familyContact().trim());
        if (req.familyPhone() != null && !req.familyPhone().isBlank()) {
            p.setFamilyPhone(CryptoUtil.encryptAesGcm(req.familyPhone().trim(), aesKey));
        }
        p.setUpdatedAt(LocalDateTime.now());
        patientMapper.updateById(p);

        auditService.record(current.getUserId(), "PATIENT_UPDATE", "t_patient:" + id, "updated archive & family info");
        return ApiResult.ok(toMaskedView(p));
    }

    @PostMapping("/plans/generate")
    public ApiResult<List<FollowupPlan>> generatePlans(@Valid @RequestBody GeneratePlansReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        return ApiResult.ok(planService.generateStandardPlans(current, req.surgeryId()));
    }

    @PutMapping("/surgeries/{id}/discharge")
    public ApiResult<List<FollowupPlan>> correctDischargeDate(
            @PathVariable("id") Long surgeryId,
            @Valid @RequestBody CorrectDischargeReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        return ApiResult.ok(planService.correctDischargeDateAndReschedule(
                current, surgeryId, req.dischargeDate(), req.reason()));
    }

    private Map<String, Object> toMaskedView(Patient p) {
        String plainPhone = CryptoUtil.decryptAesGcm(p.getPhone(), aesKey);
        String plainFamilyPhone = p.getFamilyPhone() == null ? "" : CryptoUtil.decryptAesGcm(p.getFamilyPhone(), aesKey);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("departmentId", p.getDepartmentId());
        m.put("userId", p.getUserId());
        m.put("fileNo", p.getFileNo());
        m.put("hospitalNo", p.getHospitalNo());
        m.put("name", p.getName());
        m.put("phoneMasked", CryptoUtil.maskPhone(plainPhone));
        m.put("familyContact", p.getFamilyContact() == null ? "" : p.getFamilyContact());
        m.put("familyPhoneMasked", plainFamilyPhone.isEmpty() ? "" : CryptoUtil.maskPhone(plainFamilyPhone));
        m.put("birth", p.getBirth());
        m.put("gender", p.getGender());
        m.put("status", p.getStatus());
        m.put("createdAt", p.getCreatedAt());
        return m;
    }

    public record CreatePatientReq(
            String fileNo,
            String hospitalNo,
            @NotBlank(message = "患者姓名不能为空") String name,
            @NotBlank(message = "联系电话不能为空") String phone,
            String familyContact,
            String familyPhone,
            LocalDate birth,
            Integer gender
    ) {}

    public record UpdatePatientReq(
            String hospitalNo,
            String name,
            String phone,
            String familyContact,
            String familyPhone,
            LocalDate birth,
            Integer gender
    ) {}

    public record GeneratePlansReq(@NotNull(message = "手术记录ID不能为空") Long surgeryId) {}

    public record CorrectDischargeReq(
            @NotNull(message = "更正后的出院日期不能为空") LocalDate dischargeDate,
            String reason
    ) {}
}
