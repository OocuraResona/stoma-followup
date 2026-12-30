package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.entity.*;
import com.cqmu.stoma.mapper.*;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 临床核心随访与量表接口（覆盖访前评估、手术登记、出院宣教、计划执行、联系/结果、01~05 量表记录）：
 * - IF-24~29: 访前评估（版本修订留痕）、手术登记、出院宣教
 * - IF-30~39: 随访计划列表与暂停/恢复、联系记录、随访结果（含逾期补录原因校验）、01~05 量表版本与独立计分记录
 */
@RestController
@RequestMapping("/api/v1")
public class ClinicalController {
    private final PreVisitAssessmentMapper assessmentMapper;
    private final SurgeryMapper surgeryMapper;
    private final DischargeTeachingMapper teachingMapper;
    private final FollowupPlanMapper planMapper;
    private final FollowupAttemptMapper attemptMapper;
    private final FollowupResultMapper resultMapper;
    private final ScaleTemplateMapper scaleMapper;
    private final ScaleRecordMapper scaleRecordMapper;
    private final PatientMapper patientMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public ClinicalController(
            PreVisitAssessmentMapper assessmentMapper,
            SurgeryMapper surgeryMapper,
            DischargeTeachingMapper teachingMapper,
            FollowupPlanMapper planMapper,
            FollowupAttemptMapper attemptMapper,
            FollowupResultMapper resultMapper,
            ScaleTemplateMapper scaleMapper,
            ScaleRecordMapper scaleRecordMapper,
            PatientMapper patientMapper,
            DataScopeService dataScopeService,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.assessmentMapper = assessmentMapper;
        this.surgeryMapper = surgeryMapper;
        this.teachingMapper = teachingMapper;
        this.planMapper = planMapper;
        this.attemptMapper = attemptMapper;
        this.resultMapper = resultMapper;
        this.scaleMapper = scaleMapper;
        this.scaleRecordMapper = scaleRecordMapper;
        this.patientMapper = patientMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/assessments")
    public ApiResult<List<PreVisitAssessment>> listAssessments(@RequestParam Long patientId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        Patient patient = requireAccessiblePatient(user, patientId);
        return ApiResult.ok(assessmentMapper.selectList(new LambdaQueryWrapper<PreVisitAssessment>()
                .eq(PreVisitAssessment::getPatientId, patient.getId())
                .orderByDesc(PreVisitAssessment::getVersion)));
    }

    @PostMapping("/assessments")
    public ApiResult<PreVisitAssessment> saveAssessment(@Valid @RequestBody SaveAssessmentReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40308, HttpStatus.FORBIDDEN, "仅医护可录入访前评估");
        }
        Patient patient = requireAccessiblePatient(user, req.patientId());

        PreVisitAssessment latest = assessmentMapper.selectOne(new LambdaQueryWrapper<PreVisitAssessment>()
                .eq(PreVisitAssessment::getPatientId, patient.getId())
                .orderByDesc(PreVisitAssessment::getVersion)
                .last("LIMIT 1"));
        int nextVersion = latest == null ? 1 : latest.getVersion() + 1;
        if (nextVersion > 1 && (req.revisionReason() == null || req.revisionReason().isBlank())) {
            throw new BizException(40010, HttpStatus.BAD_REQUEST, "修订访前评估时必须填写修订原因");
        }

        LocalDateTime now = LocalDateTime.now();
        PreVisitAssessment entity = new PreVisitAssessment();
        entity.setPatientId(patient.getId());
        entity.setStaffId(user.getStaffId());
        entity.setItems(req.itemsJson());
        entity.setOpinion(req.opinion());
        entity.setAssessedAt(now);
        entity.setVersion(nextVersion);
        entity.setRevisionReason(req.revisionReason());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        assessmentMapper.insert(entity);

        auditService.record(user.getUserId(), "ASSESSMENT_SAVE", "t_assessment:" + entity.getId(),
                "patientId=" + patient.getId() + ",v=" + nextVersion);
        return ApiResult.ok(entity);
    }

    @GetMapping("/surgeries")
    public ApiResult<List<Surgery>> listSurgeries(@RequestParam(required = false) Long patientId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (patientId != null) {
            requireAccessiblePatient(user, patientId);
            return ApiResult.ok(surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                    .eq(Surgery::getPatientId, patientId).orderByDesc(Surgery::getId)));
        }
        List<Long> visibleIds = visiblePatientIds(user);
        if (visibleIds.isEmpty()) return ApiResult.ok(List.of());
        return ApiResult.ok(surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                .in(Surgery::getPatientId, visibleIds).orderByDesc(Surgery::getId)));
    }

    @PostMapping("/surgeries")
    public ApiResult<Surgery> createSurgery(@Valid @RequestBody CreateSurgeryReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40309, HttpStatus.FORBIDDEN, "仅医护可录入手术记录");
        }
        Patient patient = requireAccessiblePatient(user, req.patientId());
        if (req.dischargeDate().isBefore(req.opDate())) {
            throw new BizException(40011, HttpStatus.BAD_REQUEST, "出院日期不得早于手术日期");
        }

        LocalDateTime now = LocalDateTime.now();
        Surgery s = new Surgery();
        s.setPatientId(patient.getId());
        s.setStaffId(user.getStaffId());
        s.setStomaType(req.stomaType());
        s.setDiagnosis(req.diagnosis());
        s.setOpDate(req.opDate());
        s.setDischargeDate(req.dischargeDate());
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        surgeryMapper.insert(s);

        auditService.record(user.getUserId(), "SURGERY_CREATE", "t_surgery:" + s.getId(),
                "patientId=" + patient.getId() + ",dischargeDate=" + req.dischargeDate());
        return ApiResult.ok(s);
    }

    @GetMapping("/teachings")
    public ApiResult<List<DischargeTeaching>> listTeachings(@RequestParam Long patientId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        requireAccessiblePatient(user, patientId);
        return ApiResult.ok(teachingMapper.selectList(new LambdaQueryWrapper<DischargeTeaching>()
                .eq(DischargeTeaching::getPatientId, patientId).orderByDesc(DischargeTeaching::getId)));
    }

    @PostMapping("/teachings")
    public ApiResult<DischargeTeaching> createTeaching(@Valid @RequestBody CreateTeachingReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40310, HttpStatus.FORBIDDEN, "仅医护可登记出院宣教");
        }
        Patient patient = requireAccessiblePatient(user, req.patientId());
        LocalDateTime now = LocalDateTime.now();
        DischargeTeaching dt = new DischargeTeaching();
        dt.setPatientId(patient.getId());
        dt.setStaffId(user.getStaffId());
        dt.setTaughtOn(req.taughtOn() != null ? req.taughtOn() : LocalDate.now());
        dt.setTopic(req.topic());
        dt.setMastery(req.mastery());
        dt.setCreatedAt(now);
        dt.setUpdatedAt(now);
        teachingMapper.insert(dt);

        auditService.record(user.getUserId(), "TEACHING_CREATE", "t_teaching:" + dt.getId(), req.topic());
        return ApiResult.ok(dt);
    }

    @GetMapping("/plans")
    public ApiResult<List<FollowupPlan>> listPlans(@RequestParam(required = false) Long surgeryId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (surgeryId != null) {
            Surgery s = surgeryMapper.selectById(surgeryId);
            if (s == null) return ApiResult.ok(List.of());
            requireAccessiblePatient(user, s.getPatientId());
            return ApiResult.ok(planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                    .eq(FollowupPlan::getSurgeryId, surgeryId).orderByAsc(FollowupPlan::getOffsetDays)));
        }
        List<Long> visiblePids = visiblePatientIds(user);
        if (visiblePids.isEmpty()) return ApiResult.ok(List.of());
        List<Long> surgeryIds = surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                .in(Surgery::getPatientId, visiblePids)).stream().map(Surgery::getId).toList();
        if (surgeryIds.isEmpty()) return ApiResult.ok(List.of());
        return ApiResult.ok(planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                .in(FollowupPlan::getSurgeryId, surgeryIds).orderByAsc(FollowupPlan::getPlanDate)));
    }

    @PutMapping("/plans/{id}/state")
    public ApiResult<FollowupPlan> updatePlanState(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePlanStateReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40311, HttpStatus.FORBIDDEN, "仅医护可调整随访计划状态");
        }
        FollowupPlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw new BizException(40406, HttpStatus.NOT_FOUND, "随访计划不存在");
        }
        Surgery surgery = surgeryMapper.selectById(plan.getSurgeryId());
        requireAccessiblePatient(user, surgery.getPatientId());
        if (Integer.valueOf(2).equals(plan.getState())) {
            throw new BizException(40907, HttpStatus.CONFLICT, "已完成的随访计划不可更改状态");
        }

        plan.setState(req.state());
        plan.setAdjustReason(req.reason());
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        auditService.record(user.getUserId(), "PLAN_STATE_UPDATE", "t_followup_plan:" + id,
                "state=" + req.state() + ",reason=" + req.reason());
        return ApiResult.ok(plan);
    }

    @PostMapping("/plans/{id}/attempts")
    public ApiResult<FollowupAttempt> recordAttempt(
            @PathVariable("id") Long planId,
            @Valid @RequestBody RecordAttemptReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40312, HttpStatus.FORBIDDEN, "仅医护可登记联系记录");
        }
        FollowupPlan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new BizException(40406, HttpStatus.NOT_FOUND, "随访计划不存在");
        }
        Surgery surgery = surgeryMapper.selectById(plan.getSurgeryId());
        requireAccessiblePatient(user, surgery.getPatientId());

        LocalDateTime now = LocalDateTime.now();
        FollowupAttempt attempt = new FollowupAttempt();
        attempt.setFollowupPlanId(planId);
        attempt.setStaffId(user.getStaffId());
        attempt.setMethodId(req.methodId());
        attempt.setContactedAt(now);
        attempt.setReached(req.reached() ? 1 : 0);
        attempt.setRetryAt(req.reached() ? null : req.retryAt());
        attempt.setCreatedAt(now);
        attempt.setUpdatedAt(now);
        attemptMapper.insert(attempt);

        auditService.record(user.getUserId(), "FOLLOWUP_ATTEMPT", "t_attempt:" + attempt.getId(),
                "planId=" + planId + ",reached=" + req.reached());
        return ApiResult.ok(attempt);
    }

    @PostMapping("/attempts/{id}/result")
    @Transactional
    public ApiResult<FollowupResult> submitResult(
            @PathVariable("id") Long attemptId,
            @Valid @RequestBody SubmitResultReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40313, HttpStatus.FORBIDDEN, "仅医护可提交随访结果");
        }
        FollowupAttempt attempt = attemptMapper.selectById(attemptId);
        if (attempt == null) {
            throw new BizException(40407, HttpStatus.NOT_FOUND, "联系记录不存在");
        }
        if (!Integer.valueOf(1).equals(attempt.getReached())) {
            throw new BizException(40012, HttpStatus.BAD_REQUEST, "仅对已接通的联系记录允许提交正式随访结果");
        }
        FollowupPlan plan = planMapper.selectById(attempt.getFollowupPlanId());
        Surgery surgery = surgeryMapper.selectById(plan.getSurgeryId());
        requireAccessiblePatient(user, surgery.getPatientId());

        if (Integer.valueOf(3).equals(plan.getState())
                && (req.lateReason() == null || req.lateReason().isBlank())) {
            throw new BizException(40013, HttpStatus.BAD_REQUEST, "逾期补录随访结果必须填写补录原因");
        }

        LocalDateTime now = LocalDateTime.now();
        FollowupResult res = new FollowupResult();
        res.setAttemptId(attemptId);
        res.setProcess(req.process());
        res.setOutcome(req.outcome());
        res.setLateReason(req.lateReason());
        res.setCreatedAt(now);
        res.setUpdatedAt(now);
        resultMapper.insert(res);

        plan.setState(2); // 已完成
        plan.setUpdatedAt(now);
        planMapper.updateById(plan);

        auditService.record(user.getUserId(), "FOLLOWUP_RESULT_SUBMIT", "t_result:" + res.getId(),
                "planId=" + plan.getId() + ",attemptId=" + attemptId);
        return ApiResult.ok(res);
    }

    @GetMapping("/scales")
    public ApiResult<List<ScaleTemplate>> listScales() {
        LoginUser user = dataScopeService.requireCurrentUser();
        return ApiResult.ok(scaleMapper.selectList(new LambdaQueryWrapper<ScaleTemplate>()
                .eq(ScaleTemplate::getDepartmentId, user.getDepartmentId())
                .orderByAsc(ScaleTemplate::getCode)
                .orderByDesc(ScaleTemplate::getVersion)));
    }

    @PostMapping("/scales")
    public ApiResult<ScaleTemplate> createScale(@Valid @RequestBody CreateScaleReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        ScaleTemplate st = new ScaleTemplate();
        st.setDepartmentId(user.getDepartmentId());
        st.setCode(req.code());
        st.setVersion(req.version());
        st.setName(req.name());
        st.setItems(req.itemsJson());
        st.setRules(req.rulesJson());
        st.setStatus(1);
        st.setCreatedAt(now);
        st.setUpdatedAt(now);
        scaleMapper.insert(st);

        auditService.record(user.getUserId(), "SCALE_PUBLISH", "t_scale:" + st.getId(),
                req.code() + "@" + req.version());
        return ApiResult.ok(st);
    }

    @GetMapping("/scale-records")
    public ApiResult<List<ScaleRecord>> listScaleRecords(@RequestParam Long attemptId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        FollowupAttempt attempt = attemptMapper.selectById(attemptId);
        if (attempt == null) return ApiResult.ok(List.of());
        FollowupPlan plan = planMapper.selectById(attempt.getFollowupPlanId());
        Surgery surgery = surgeryMapper.selectById(plan.getSurgeryId());
        requireAccessiblePatient(user, surgery.getPatientId());

        return ApiResult.ok(scaleRecordMapper.selectList(new LambdaQueryWrapper<ScaleRecord>()
                .eq(ScaleRecord::getAttemptId, attemptId).orderByAsc(ScaleRecord::getId)));
    }

    @PostMapping("/scale-records")
    public ApiResult<ScaleRecord> saveScaleRecord(@Valid @RequestBody SaveScaleRecordReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40314, HttpStatus.FORBIDDEN, "仅医护可提交量表记录");
        }
        FollowupAttempt attempt = attemptMapper.selectById(req.attemptId());
        if (attempt == null) {
            throw new BizException(40407, HttpStatus.NOT_FOUND, "联系记录不存在");
        }
        FollowupPlan plan = planMapper.selectById(attempt.getFollowupPlanId());
        Surgery surgery = surgeryMapper.selectById(plan.getSurgeryId());
        requireAccessiblePatient(user, surgery.getPatientId());

        ScaleTemplate scale = scaleMapper.selectById(req.scaleId());
        if (scale == null) {
            throw new BizException(40408, HttpStatus.NOT_FOUND, "量表版本不存在");
        }

        String computedScoresJson = computeDimensionScores(scale, req.answersJson());
        LocalDateTime now = LocalDateTime.now();
        ScaleRecord rec = new ScaleRecord();
        rec.setAttemptId(req.attemptId());
        rec.setScaleId(req.scaleId());
        rec.setReason(req.reason());
        rec.setAnswers(req.answersJson());
        rec.setScores(computedScoresJson); // 定性表（01/05）为 null，定量表（02/03/04）仅保留同表分维度分
        rec.setCreatedAt(now);
        rec.setUpdatedAt(now);
        scaleRecordMapper.insert(rec);

        auditService.record(user.getUserId(), "SCALE_RECORD_SAVE", "t_scale_record:" + rec.getId(),
                "scale=" + scale.getCode() + ",scores=" + computedScoresJson);
        return ApiResult.ok(rec);
    }

    private String computeDimensionScores(ScaleTemplate scale, String answersJson) {
        try {
            JsonNode rules = objectMapper.readTree(scale.getRules());
            if (!rules.path("scorable").asBoolean(false)) {
                return null; // 01 出院前评估、05 原发病监测均为定性表，严格不算分
            }
            JsonNode items = objectMapper.readTree(scale.getItems());
            JsonNode answers = objectMapper.readTree(answersJson);
            Map<String, Integer> dimTotals = new LinkedHashMap<>();
            if (items.isArray()) {
                for (JsonNode item : items) {
                    String qid = item.path("qid").asText();
                    String dim = item.path("dim").asText("默认维度");
                    if (answers.has(qid) && answers.get(qid).isNumber()) {
                        dimTotals.merge(dim, answers.get(qid).asInt(), Integer::sum);
                    }
                }
            }
            return objectMapper.writeValueAsString(dimTotals);
        } catch (Exception e) {
            throw new BizException(40014, HttpStatus.BAD_REQUEST, "量表答案 JSON 格式无效");
        }
    }

    private Patient requireAccessiblePatient(LoginUser user, Long patientId) {
        Patient p = patientMapper.selectById(patientId);
        if (p == null) {
            throw new BizException(40403, HttpStatus.NOT_FOUND, "患者档案不存在");
        }
        dataScopeService.assertCanAccessPatient(user, p);
        return p;
    }

    private List<Long> visiblePatientIds(LoginUser user) {
        List<Patient> all = patientMapper.selectList(new LambdaQueryWrapper<Patient>()
                .eq(Patient::getDepartmentId, user.getDepartmentId()));
        return dataScopeService.filterAccessiblePatients(user, all).stream().map(Patient::getId).toList();
    }

    public record SaveAssessmentReq(
            @NotNull(message = "患者ID不能为空") Long patientId,
            @NotBlank(message = "分项评估JSON不能为空") String itemsJson,
            @NotBlank(message = "评估意见不能为空") String opinion,
            String revisionReason
    ) {}

    public record CreateSurgeryReq(
            @NotNull(message = "患者ID不能为空") Long patientId,
            @NotBlank(message = "造口类型不能为空") String stomaType,
            @NotBlank(message = "病种诊断不能为空") String diagnosis,
            @NotNull(message = "手术日期不能为空") LocalDate opDate,
            @NotNull(message = "出院日期不能为空") LocalDate dischargeDate
    ) {}

    public record CreateTeachingReq(
            @NotNull(message = "患者ID不能为空") Long patientId,
            LocalDate taughtOn,
            @NotBlank(message = "宣教主题不能为空") String topic,
            @NotBlank(message = "患者掌握情况不能为空") String mastery
    ) {}

    public record UpdatePlanStateReq(
            @NotNull(message = "目标状态不能为空") Integer state,
            String reason
    ) {}

    public record RecordAttemptReq(
            @NotNull(message = "随访方式ID不能为空") Long methodId,
            @NotNull(message = "是否接通不能为空") Boolean reached,
            LocalDateTime retryAt
    ) {}

    public record SubmitResultReq(
            @NotBlank(message = "随访过程不能为空") String process,
            @NotBlank(message = "随访结论不能为空") String outcome,
            String lateReason
    ) {}

    public record CreateScaleReq(
            @NotBlank(message = "量表编号不能为空") String code,
            @NotBlank(message = "版本号不能为空") String version,
            @NotBlank(message = "量表名称不能为空") String name,
            @NotBlank(message = "题目JSON不能为空") String itemsJson,
            @NotBlank(message = "计分规则JSON不能为空") String rulesJson
    ) {}

    public record SaveScaleRecordReq(
            @NotNull(message = "联系记录ID不能为空") Long attemptId,
            @NotNull(message = "量表版本ID不能为空") Long scaleId,
            @NotBlank(message = "选表原因不能为空") String reason,
            @NotBlank(message = "原始答案JSON不能为空") String answersJson
    ) {}
}
