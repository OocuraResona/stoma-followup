package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.entity.FollowupPlan;
import com.cqmu.stoma.entity.Patient;
import com.cqmu.stoma.mapper.PatientMapper;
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
 * 患者档案与随访计划核心接口：
 * - IF-22: 患者列表（严格执行 DataScopeService 数据隔离 + 手机号脱敏）
 * - IF-23: 患者建档（手机号 AES-GCM 密文存储）
 * - IF-32: 幂等生成 5 次随访计划（D0/+7/+30/+90/+180）
 * - IF-77: 更正出院日期并仅重排未完成计划
 */
@RestController
@RequestMapping("/api/v1")
public class PatientPlanController {
    private final PatientMapper patientMapper;
    private final DataScopeService dataScopeService;
    private final FollowupPlanService planService;
    private final AuditService auditService;
    private final String aesKey;

    public PatientPlanController(
            PatientMapper patientMapper,
            DataScopeService dataScopeService,
            FollowupPlanService planService,
            AuditService auditService,
            @Value("${stoma.crypto.aes-key}") String aesKey) {
        this.patientMapper = patientMapper;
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

    @PostMapping("/patients")
    public ApiResult<Map<String, Object>> createPatient(@Valid @RequestBody CreatePatientReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(current.getScope())) {
            throw new BizException(40304, HttpStatus.FORBIDDEN, "患者账号无权新建他人档案");
        }

        LocalDateTime now = LocalDateTime.now();
        String fileNo = req.fileNo() != null && !req.fileNo().isBlank()
                ? req.fileNo()
                : "ST" + now.getYear() + String.format("%06d", System.currentTimeMillis() % 1000000);

        Patient p = new Patient();
        p.setDepartmentId(current.getDepartmentId());
        p.setFileNo(fileNo);
        p.setCreatorStaffId(current.getStaffId());
        p.setHospitalNo(req.hospitalNo());
        p.setName(req.name());
        p.setPhone(CryptoUtil.encryptAesGcm(req.phone(), aesKey));
        p.setBirth(req.birth());
        p.setGender(req.gender() == null ? 0 : req.gender());
        p.setStatus(1);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        patientMapper.insert(p);

        auditService.record(current.getUserId(), "PATIENT_CREATE", "t_patient:" + p.getId(), "fileNo=" + fileNo);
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
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("departmentId", p.getDepartmentId());
        m.put("fileNo", p.getFileNo());
        m.put("hospitalNo", p.getHospitalNo());
        m.put("name", p.getName());
        m.put("phoneMasked", CryptoUtil.maskPhone(plainPhone));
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
            LocalDate birth,
            Integer gender
    ) {}

    public record GeneratePlansReq(
            @NotNull(message = "手术记录ID不能为空") Long surgeryId
    ) {}

    public record CorrectDischargeReq(
            @NotNull(message = "更正后的出院日期不能为空") LocalDate dischargeDate,
            String reason
    ) {}
}
