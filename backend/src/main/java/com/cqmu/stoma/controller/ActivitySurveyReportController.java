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
 * 公益活动、独立满意度问卷、多版本康复报告、失败提醒监控与审计日志接口：
 * - IF-16~17 / IF-68~70: 公益活动发布、防超额报名、取消释名额、签到核对
 * - IF-18~19 / IF-71~74: 问卷版本、按随访计划幂等发放、一次性交卷、统计汇总
 * - IF-20~21 / IF-75~76: 多版本康复报告快照生成与查询
 * - 提醒监控重试 & 操作审计查询
 */
@RestController
@RequestMapping("/api/v1")
public class ActivitySurveyReportController {
    private final WelfareActivityMapper activityMapper;
    private final ActivityRegistrationMapper registrationMapper;
    private final SurveyTemplateMapper surveyMapper;
    private final SurveyInvitationMapper invitationMapper;
    private final SurveyResponseMapper responseMapper;
    private final RecoveryReportMapper reportMapper;
    private final NoticeRecordMapper noticeMapper;
    private final AuditLogMapper auditLogMapper;
    private final PatientMapper patientMapper;
    private final SurgeryMapper surgeryMapper;
    private final FollowupPlanMapper planMapper;
    private final FollowupAttemptMapper attemptMapper;
    private final ScaleRecordMapper scaleRecordMapper;
    private final ScaleTemplateMapper scaleTemplateMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public ActivitySurveyReportController(
            WelfareActivityMapper activityMapper,
            ActivityRegistrationMapper registrationMapper,
            SurveyTemplateMapper surveyMapper,
            SurveyInvitationMapper invitationMapper,
            SurveyResponseMapper responseMapper,
            RecoveryReportMapper reportMapper,
            NoticeRecordMapper noticeMapper,
            AuditLogMapper auditLogMapper,
            PatientMapper patientMapper,
            SurgeryMapper surgeryMapper,
            FollowupPlanMapper planMapper,
            FollowupAttemptMapper attemptMapper,
            ScaleRecordMapper scaleRecordMapper,
            ScaleTemplateMapper scaleTemplateMapper,
            DataScopeService dataScopeService,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.activityMapper = activityMapper;
        this.registrationMapper = registrationMapper;
        this.surveyMapper = surveyMapper;
        this.invitationMapper = invitationMapper;
        this.responseMapper = responseMapper;
        this.reportMapper = reportMapper;
        this.noticeMapper = noticeMapper;
        this.auditLogMapper = auditLogMapper;
        this.patientMapper = patientMapper;
        this.surgeryMapper = surgeryMapper;
        this.planMapper = planMapper;
        this.attemptMapper = attemptMapper;
        this.scaleRecordMapper = scaleRecordMapper;
        this.scaleTemplateMapper = scaleTemplateMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    // ==================== 公益活动 ====================
    @GetMapping("/activities")
    public ApiResult<List<Map<String, Object>>> listActivities() {
        LoginUser user = dataScopeService.requireCurrentUser();
        List<WelfareActivity> list = activityMapper.selectList(new LambdaQueryWrapper<WelfareActivity>()
                .eq(WelfareActivity::getDepartmentId, user.getDepartmentId())
                .orderByDesc(WelfareActivity::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (WelfareActivity a : list) {
            Long activeCount = registrationMapper.selectCount(new LambdaQueryWrapper<ActivityRegistration>()
                    .eq(ActivityRegistration::getActivityId, a.getId())
                    .eq(ActivityRegistration::getStatus, 1));
            ActivityRegistration myReg = user.getPatientId() == null ? null
                    : registrationMapper.selectOne(new LambdaQueryWrapper<ActivityRegistration>()
                    .eq(ActivityRegistration::getActivityId, a.getId())
                    .eq(ActivityRegistration::getPatientId, user.getPatientId())
                    .eq(ActivityRegistration::getStatus, 1)
                    .last("LIMIT 1"));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("activity", a);
            row.put("signedCount", activeCount == null ? 0 : activeCount);
            row.put("remainingSlots", Math.max(0, a.getCapacity() - (activeCount == null ? 0 : activeCount.intValue())));
            row.put("mySigned", myReg != null);
            row.put("myAttended", myReg != null && Integer.valueOf(1).equals(myReg.getAttended()));
            result.add(row);
        }
        return ApiResult.ok(result);
    }

    @PostMapping("/activities")
    public ApiResult<WelfareActivity> createActivity(@Valid @RequestBody CreateActivityReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        WelfareActivity a = new WelfareActivity();
        a.setDepartmentId(user.getDepartmentId());
        a.setTitle(req.title());
        a.setLocation(req.location());
        a.setStartsAt(req.startsAt());
        a.setSignupDeadline(req.signupDeadline());
        a.setCapacity(req.capacity());
        a.setStatus(1);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        activityMapper.insert(a);

        auditService.record(user.getUserId(), "ACTIVITY_CREATE", "t_activity:" + a.getId(), req.title());
        return ApiResult.ok(a);
    }

    @PostMapping("/activities/{id}/signup")
    @Transactional
    public ApiResult<ActivityRegistration> signupActivity(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getPatientId() == null) {
            throw new BizException(40318, HttpStatus.FORBIDDEN, "仅患者账号可报名公益活动");
        }
        WelfareActivity activity = activityMapper.selectById(id);
        if (activity == null || !Integer.valueOf(1).equals(activity.getStatus())) {
            throw new BizException(40412, HttpStatus.NOT_FOUND, "公益活动不存在或已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (activity.getSignupDeadline().isBefore(now)) {
            throw new BizException(40017, HttpStatus.BAD_REQUEST, "已超过报名截止时间");
        }

        ActivityRegistration existing = registrationMapper.selectOne(new LambdaQueryWrapper<ActivityRegistration>()
                .eq(ActivityRegistration::getActivityId, id)
                .eq(ActivityRegistration::getPatientId, user.getPatientId())
                .last("LIMIT 1"));
        if (existing != null && Integer.valueOf(1).equals(existing.getStatus())) {
            throw new BizException(40909, HttpStatus.CONFLICT, "您已报名该活动，请勿重复报名");
        }

        Long activeCount = registrationMapper.selectCount(new LambdaQueryWrapper<ActivityRegistration>()
                .eq(ActivityRegistration::getActivityId, id)
                .eq(ActivityRegistration::getStatus, 1));
        if (activeCount != null && activeCount >= activity.getCapacity()) {
            throw new BizException(40910, HttpStatus.CONFLICT, "活动名额已满");
        }

        if (existing != null) {
            existing.setStatus(1);
            existing.setAttended(0);
            existing.setUpdatedAt(now);
            registrationMapper.updateById(existing);
            auditService.record(user.getUserId(), "ACTIVITY_RESIGNUP", "t_registration:" + existing.getId(), "activityId=" + id);
            return ApiResult.ok(existing);
        }

        ActivityRegistration reg = new ActivityRegistration();
        reg.setActivityId(id);
        reg.setPatientId(user.getPatientId());
        reg.setAttended(0);
        reg.setStatus(1);
        reg.setCreatedAt(now);
        reg.setUpdatedAt(now);
        registrationMapper.insert(reg);

        auditService.record(user.getUserId(), "ACTIVITY_SIGNUP", "t_registration:" + reg.getId(), "activityId=" + id);
        return ApiResult.ok(reg);
    }

    @PostMapping("/activities/{id}/cancel")
    public ApiResult<ActivityRegistration> cancelActivity(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getPatientId() == null) {
            throw new BizException(40319, HttpStatus.FORBIDDEN, "仅患者账号可取消本人报名");
        }
        ActivityRegistration reg = registrationMapper.selectOne(new LambdaQueryWrapper<ActivityRegistration>()
                .eq(ActivityRegistration::getActivityId, id)
                .eq(ActivityRegistration::getPatientId, user.getPatientId())
                .eq(ActivityRegistration::getStatus, 1)
                .last("LIMIT 1"));
        if (reg == null) {
            throw new BizException(40413, HttpStatus.NOT_FOUND, "未找到有效报名记录");
        }
        reg.setStatus(0); // 释放名额
        reg.setUpdatedAt(LocalDateTime.now());
        registrationMapper.updateById(reg);

        auditService.record(user.getUserId(), "ACTIVITY_CANCEL", "t_registration:" + reg.getId(), "activityId=" + id);
        return ApiResult.ok(reg);
    }

    @GetMapping("/activities/{id}/registrations")
    public ApiResult<List<Map<String, Object>>> listActivityRegistrations(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        List<ActivityRegistration> regs = registrationMapper.selectList(new LambdaQueryWrapper<ActivityRegistration>()
                .eq(ActivityRegistration::getActivityId, id).orderByDesc(ActivityRegistration::getId));
        Map<Long, Patient> pMap = new HashMap<>();
        patientMapper.selectList(null).forEach(p -> pMap.put(p.getId(), p));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (ActivityRegistration r : regs) {
            Patient p = pMap.get(r.getPatientId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("activityId", r.getActivityId());
            m.put("patientId", r.getPatientId());
            m.put("patientName", p != null ? p.getName() : "");
            m.put("fileNo", p != null ? p.getFileNo() : "");
            m.put("status", r.getStatus());
            m.put("attended", r.getAttended());
            m.put("createdAt", r.getCreatedAt());
            rows.add(m);
        }
        return ApiResult.ok(rows);
    }

    @PutMapping("/activities/{id}/summary")
    public ApiResult<WelfareActivity> saveActivitySummary(
            @PathVariable Long id,
            @Valid @RequestBody ActivitySummaryReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        WelfareActivity a = activityMapper.selectById(id);
        if (a == null) throw new BizException(40412, HttpStatus.NOT_FOUND, "公益活动不存在");
        a.setActualAt(req.actualAt() != null ? req.actualAt() : LocalDateTime.now());
        a.setSummary(req.summary());
        a.setUpdatedAt(LocalDateTime.now());
        activityMapper.updateById(a);
        auditService.record(user.getUserId(), "ACTIVITY_SUMMARY", "t_activity:" + id, req.summary());
        return ApiResult.ok(a);
    }

    @PutMapping("/registrations/{id}/attend")
    public ApiResult<ActivityRegistration> markAttendance(
            @PathVariable Long id,
            @Valid @RequestBody AttendReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        ActivityRegistration reg = registrationMapper.selectById(id);
        if (reg == null) throw new BizException(40413, HttpStatus.NOT_FOUND, "报名记录不存在");
        reg.setAttended(req.attended());
        reg.setUpdatedAt(LocalDateTime.now());
        registrationMapper.updateById(reg);
        return ApiResult.ok(reg);
    }

    // ==================== 满意度问卷 ====================
    @GetMapping("/surveys")
    public ApiResult<List<SurveyTemplate>> listSurveys() {
        LoginUser user = dataScopeService.requireCurrentUser();
        return ApiResult.ok(surveyMapper.selectList(new LambdaQueryWrapper<SurveyTemplate>()
                .eq(SurveyTemplate::getDepartmentId, user.getDepartmentId())
                .orderByDesc(SurveyTemplate::getId)));
    }

    @PostMapping("/surveys")
    public ApiResult<SurveyTemplate> createSurvey(@Valid @RequestBody CreateSurveyReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        SurveyTemplate st = new SurveyTemplate();
        st.setDepartmentId(user.getDepartmentId());
        st.setTitle(req.title());
        st.setVersion(req.version());
        st.setItems(req.itemsJson());
        st.setStatus(1);
        st.setCreatedAt(now);
        st.setUpdatedAt(now);
        surveyMapper.insert(st);

        auditService.record(user.getUserId(), "SURVEY_PUBLISH", "t_survey:" + st.getId(), req.title());
        return ApiResult.ok(st);
    }

    @PutMapping("/surveys/{id}")
    public ApiResult<SurveyTemplate> updateSurvey(@PathVariable Long id, @Valid @RequestBody UpdateSurveyReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        SurveyTemplate st = surveyMapper.selectById(id);
        if (st == null) throw new BizException(40425, HttpStatus.NOT_FOUND, "满意度问卷不存在");
        if (req.title() != null && !req.title().isBlank()) st.setTitle(req.title().trim());
        if (req.itemsJson() != null && !req.itemsJson().isBlank()) st.setItems(req.itemsJson());
        if (req.status() != null) st.setStatus(req.status());
        st.setUpdatedAt(LocalDateTime.now());
        surveyMapper.updateById(st);
        auditService.record(user.getUserId(), "SURVEY_UPDATE", "t_survey:" + id, "updated items/status");
        return ApiResult.ok(st);
    }

    @GetMapping("/invitations")
    public ApiResult<List<SurveyInvitation>> listInvitations() {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(user.getScope())) {
            if (user.getPatientId() == null) return ApiResult.ok(List.of());
            List<Long> sids = surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                    .eq(Surgery::getPatientId, user.getPatientId())).stream().map(Surgery::getId).toList();
            if (sids.isEmpty()) return ApiResult.ok(List.of());
            List<Long> pids = planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                    .in(FollowupPlan::getSurgeryId, sids)).stream().map(FollowupPlan::getId).toList();
            if (pids.isEmpty()) return ApiResult.ok(List.of());
            return ApiResult.ok(invitationMapper.selectList(new LambdaQueryWrapper<SurveyInvitation>()
                    .in(SurveyInvitation::getFollowupPlanId, pids).orderByDesc(SurveyInvitation::getId)));
        }
        return ApiResult.ok(invitationMapper.selectList(new LambdaQueryWrapper<SurveyInvitation>()
                .orderByDesc(SurveyInvitation::getId)));
    }

    /**
     * 问卷发放明细视图（含患者信息、问卷标题/版本与是否已作答回执），供医护端 P-22 与患者端 P-09 使用
     */
    @GetMapping("/invitations/enriched")
    public ApiResult<List<Map<String, Object>>> listEnrichedInvitations() {
        LoginUser user = dataScopeService.requireCurrentUser();
        List<SurveyInvitation> invs;
        if (Integer.valueOf(0).equals(user.getScope())) {
            if (user.getPatientId() == null) return ApiResult.ok(List.of());
            List<Long> sids = surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                    .eq(Surgery::getPatientId, user.getPatientId())).stream().map(Surgery::getId).toList();
            if (sids.isEmpty()) return ApiResult.ok(List.of());
            List<Long> pids = planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                    .in(FollowupPlan::getSurgeryId, sids)).stream().map(FollowupPlan::getId).toList();
            if (pids.isEmpty()) return ApiResult.ok(List.of());
            invs = invitationMapper.selectList(new LambdaQueryWrapper<SurveyInvitation>()
                    .in(SurveyInvitation::getFollowupPlanId, pids).orderByDesc(SurveyInvitation::getId));
        } else {
            invs = invitationMapper.selectList(new LambdaQueryWrapper<SurveyInvitation>()
                    .orderByDesc(SurveyInvitation::getId));
        }
        if (invs.isEmpty()) return ApiResult.ok(List.of());

        Map<Long, SurveyTemplate> surveyMap = new HashMap<>();
        surveyMapper.selectList(null).forEach(s -> surveyMap.put(s.getId(), s));
        Map<Long, FollowupPlan> planMap = new HashMap<>();
        planMapper.selectList(null).forEach(p -> planMap.put(p.getId(), p));
        Map<Long, Surgery> surgeryMap = new HashMap<>();
        surgeryMapper.selectList(null).forEach(s -> surgeryMap.put(s.getId(), s));
        Map<Long, Patient> patientMap = new HashMap<>();
        patientMapper.selectList(null).forEach(p -> patientMap.put(p.getId(), p));
        Map<Long, SurveyResponse> respByInv = new HashMap<>();
        responseMapper.selectList(null).forEach(r -> respByInv.put(r.getInvitationId(), r));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (SurveyInvitation inv : invs) {
            SurveyTemplate sv = surveyMap.get(inv.getSurveyId());
            FollowupPlan pl = planMap.get(inv.getFollowupPlanId());
            Surgery sg = pl != null ? surgeryMap.get(pl.getSurgeryId()) : null;
            Patient pt = sg != null ? patientMap.get(sg.getPatientId()) : null;
            SurveyResponse resp = respByInv.get(inv.getId());
            if (Integer.valueOf(1).equals(user.getScope()) && pt != null) {
                try {
                    dataScopeService.assertCanAccessPatient(user, pt);
                } catch (BizException ignored) {
                    continue;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", inv.getId());
            m.put("surveyId", inv.getSurveyId());
            m.put("surveyTitle", sv != null ? sv.getTitle() : "");
            m.put("surveyVersion", sv != null ? sv.getVersion() : "");
            m.put("surveyItems", sv != null ? sv.getItems() : "[]");
            m.put("followupPlanId", inv.getFollowupPlanId());
            m.put("planOffsetDays", pl != null ? pl.getOffsetDays() : null);
            m.put("planDate", pl != null ? pl.getPlanDate() : null);
            m.put("patientId", pt != null ? pt.getId() : null);
            m.put("patientName", pt != null ? pt.getName() : "");
            m.put("fileNo", pt != null ? pt.getFileNo() : "");
            m.put("staffId", inv.getStaffId());
            m.put("sentAt", inv.getSentAt());
            m.put("responded", resp != null);
            m.put("submittedAt", resp != null ? resp.getSubmittedAt() : null);
            m.put("answers", resp != null ? resp.getAnswers() : null);
            rows.add(m);
        }
        return ApiResult.ok(rows);
    }

    @PostMapping("/invitations")
    public ApiResult<SurveyInvitation> dispatchSurvey(@Valid @RequestBody DispatchSurveyReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40320, HttpStatus.FORBIDDEN, "仅医护可发放满意度问卷");
        }
        FollowupPlan plan = planMapper.selectById(req.followupPlanId());
        if (plan == null) throw new BizException(40406, HttpStatus.NOT_FOUND, "随访计划不存在");
        Surgery surgery = surgeryMapper.selectById(plan.getSurgeryId());
        Patient patient = patientMapper.selectById(surgery.getPatientId());
        dataScopeService.assertCanAccessPatient(user, patient);

        SurveyInvitation dup = invitationMapper.selectOne(new LambdaQueryWrapper<SurveyInvitation>()
                .eq(SurveyInvitation::getSurveyId, req.surveyId())
                .eq(SurveyInvitation::getFollowupPlanId, req.followupPlanId())
                .last("LIMIT 1"));
        if (dup != null) return ApiResult.ok(dup); // 按 (survey_id, followup_plan_id) 幂等

        LocalDateTime now = LocalDateTime.now();
        SurveyInvitation inv = new SurveyInvitation();
        inv.setSurveyId(req.surveyId());
        inv.setFollowupPlanId(req.followupPlanId());
        inv.setStaffId(user.getStaffId());
        inv.setSentAt(now);
        inv.setCreatedAt(now);
        inv.setUpdatedAt(now);
        invitationMapper.insert(inv);

        auditService.record(user.getUserId(), "SURVEY_DISPATCH", "t_invitation:" + inv.getId(),
                "planId=" + req.followupPlanId());
        return ApiResult.ok(inv);
    }

    @PostMapping("/invitations/{id}/respond")
    public ApiResult<SurveyResponse> submitSurveyResponse(
            @PathVariable("id") Long invitationId,
            @Valid @RequestBody SubmitSurveyReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        SurveyInvitation inv = invitationMapper.selectById(invitationId);
        if (inv == null) throw new BizException(40414, HttpStatus.NOT_FOUND, "问卷发放记录不存在");

        Long exists = responseMapper.selectCount(new LambdaQueryWrapper<SurveyResponse>()
                .eq(SurveyResponse::getInvitationId, invitationId));
        if (exists != null && exists > 0) {
            throw new BizException(40911, HttpStatus.CONFLICT, "该满意度问卷已提交，请勿重复提交");
        }

        LocalDateTime now = LocalDateTime.now();
        SurveyResponse resp = new SurveyResponse();
        resp.setInvitationId(invitationId);
        resp.setAnswers(req.answersJson());
        resp.setSubmittedAt(now);
        resp.setCreatedAt(now);
        resp.setUpdatedAt(now);
        responseMapper.insert(resp);

        auditService.record(user.getUserId(), "SURVEY_SUBMIT", "t_response:" + resp.getId(),
                "invitationId=" + invitationId);
        return ApiResult.ok(resp);
    }

    @GetMapping("/surveys/{id}/stats")
    public ApiResult<Map<String, Object>> surveyStats(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(user.getScope())) {
            throw new BizException(40321, HttpStatus.FORBIDDEN, "患者端不可查看问卷统计");
        }
        List<SurveyInvitation> invs = invitationMapper.selectList(new LambdaQueryWrapper<SurveyInvitation>()
                .eq(SurveyInvitation::getSurveyId, id));
        List<Long> invIds = invs.stream().map(SurveyInvitation::getId).toList();
        List<SurveyResponse> resps = invIds.isEmpty() ? List.of()
                : responseMapper.selectList(new LambdaQueryWrapper<SurveyResponse>()
                .in(SurveyResponse::getInvitationId, invIds));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("surveyId", id);
        stats.put("dispatchedCount", invs.size());
        stats.put("respondedCount", resps.size());
        stats.put("responseRate", invs.isEmpty() ? 0.0 : Math.round(resps.size() * 1000.0 / invs.size()) / 10.0);
        return ApiResult.ok(stats);
    }

    // ==================== 多版本康复报告 ====================
    @GetMapping("/reports")
    public ApiResult<List<RecoveryReport>> listReports(@RequestParam(required = false) Long patientId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(user.getScope())) {
            if (user.getPatientId() == null) return ApiResult.ok(List.of());
            return ApiResult.ok(reportMapper.selectList(new LambdaQueryWrapper<RecoveryReport>()
                    .eq(RecoveryReport::getPatientId, user.getPatientId()).orderByDesc(RecoveryReport::getId)));
        }
        LambdaQueryWrapper<RecoveryReport> qw = new LambdaQueryWrapper<RecoveryReport>()
                .orderByDesc(RecoveryReport::getId);
        if (patientId != null) {
            Patient p = patientMapper.selectById(patientId);
            dataScopeService.assertCanAccessPatient(user, p);
            qw.eq(RecoveryReport::getPatientId, patientId);
        }
        return ApiResult.ok(reportMapper.selectList(qw));
    }

    @PostMapping("/reports")
    public ApiResult<RecoveryReport> generateReport(@Valid @RequestBody GenerateReportReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40322, HttpStatus.FORBIDDEN, "仅医护可生成阶段康复报告");
        }
        Surgery surgery = surgeryMapper.selectById(req.surgeryId());
        if (surgery == null) throw new BizException(40402, HttpStatus.NOT_FOUND, "手术记录不存在");
        Patient patient = patientMapper.selectById(surgery.getPatientId());
        dataScopeService.assertCanAccessPatient(user, patient);

        LocalDate cutoff = req.cutoff() != null ? req.cutoff() : LocalDate.now();
        List<FollowupPlan> plans = planMapper.selectList(new LambdaQueryWrapper<FollowupPlan>()
                .eq(FollowupPlan::getSurgeryId, surgery.getId())
                .le(FollowupPlan::getPlanDate, cutoff)
                .orderByAsc(FollowupPlan::getPlanDate));
        int dueCount = plans.size();
        int doneCount = (int) plans.stream().filter(p -> Integer.valueOf(2).equals(p.getState())).count();

        // 汇总同表同版本分项趋势（严格不跨量表累加）
        List<Map<String, Object>> trends = new ArrayList<>();
        List<Long> planIds = plans.stream().map(FollowupPlan::getId).toList();
        if (!planIds.isEmpty()) {
            List<FollowupAttempt> attempts = attemptMapper.selectList(new LambdaQueryWrapper<FollowupAttempt>()
                    .in(FollowupAttempt::getFollowupPlanId, planIds).orderByAsc(FollowupAttempt::getContactedAt));
            List<Long> attemptIds = attempts.stream().map(FollowupAttempt::getId).toList();
            if (!attemptIds.isEmpty()) {
                List<ScaleRecord> recs = scaleRecordMapper.selectList(new LambdaQueryWrapper<ScaleRecord>()
                        .in(ScaleRecord::getAttemptId, attemptIds).isNotNull(ScaleRecord::getScores));
                for (ScaleRecord r : recs) {
                    ScaleTemplate st = scaleTemplateMapper.selectById(r.getScaleId());
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("scaleCode", st != null ? st.getCode() : "");
                    item.put("scaleVersion", st != null ? st.getVersion() : "");
                    item.put("scaleName", st != null ? st.getName() : "");
                    try {
                        JsonNode node = objectMapper.readTree(r.getScores());
                        item.put("dimScores", node);
                    } catch (Exception ignored) {
                        item.put("dimScores", r.getScores());
                    }
                    item.put("recordedAt", r.getCreatedAt().toString());
                    trends.add(item);
                }
            }
        }

        RecoveryReport prev = reportMapper.selectOne(new LambdaQueryWrapper<RecoveryReport>()
                .eq(RecoveryReport::getSurgeryId, surgery.getId())
                .eq(RecoveryReport::getCutoff, cutoff)
                .orderByDesc(RecoveryReport::getVersion)
                .last("LIMIT 1"));
        int nextVersion = prev == null ? 1 : prev.getVersion() + 1;

        LocalDateTime now = LocalDateTime.now();
        RecoveryReport report = new RecoveryReport();
        report.setPatientId(patient.getId());
        report.setSurgeryId(surgery.getId());
        report.setStaffId(user.getStaffId());
        report.setCutoff(cutoff);
        report.setDueCount(dueCount);
        report.setDoneCount(doneCount);
        report.setVersion(nextVersion);
        try {
            report.setTrends(objectMapper.writeValueAsString(trends));
        } catch (Exception e) {
            report.setTrends("[]");
        }
        report.setCreatedAt(now);
        report.setUpdatedAt(now);
        reportMapper.insert(report);

        auditService.record(user.getUserId(), "REPORT_GENERATE", "t_report:" + report.getId(),
                "surgeryId=" + surgery.getId() + ",cutoff=" + cutoff + ",v=" + nextVersion);
        return ApiResult.ok(report);
    }

    // ==================== 失败提醒重试 & 审计日志 ====================
    @GetMapping("/notices")
    public ApiResult<List<NoticeRecord>> listNotices() {
        LoginUser user = dataScopeService.requireCurrentUser();
        LambdaQueryWrapper<NoticeRecord> qw = new LambdaQueryWrapper<NoticeRecord>()
                .orderByDesc(NoticeRecord::getId);
        if (!Integer.valueOf(2).equals(user.getScope())) {
            qw.eq(NoticeRecord::getUserId, user.getUserId());
        }
        return ApiResult.ok(noticeMapper.selectList(qw));
    }

    @PostMapping("/notices/{id}/retry")
    public ApiResult<NoticeRecord> retryNotice(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        NoticeRecord n = noticeMapper.selectById(id);
        if (n == null) throw new BizException(40415, HttpStatus.NOT_FOUND, "提醒记录不存在");
        n.setRetries((n.getRetries() == null ? 0 : n.getRetries()) + 1);
        n.setState(1); // 模拟站内补发成功
        n.setErrorText(null);
        n.setUpdatedAt(LocalDateTime.now());
        noticeMapper.updateById(n);

        auditService.record(user.getUserId(), "NOTICE_RETRY", "t_notice:" + id, "retries=" + n.getRetries());
        return ApiResult.ok(n);
    }

    @GetMapping("/audits")
    public ApiResult<List<AuditLog>> listAudits() {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);
        return ApiResult.ok(auditLogMapper.selectList(new LambdaQueryWrapper<AuditLog>()
                .orderByDesc(AuditLog::getId).last("LIMIT 100")));
    }

    public record CreateActivityReq(
            @NotBlank(message = "活动名称不能为空") String title,
            @NotBlank(message = "活动地点不能为空") String location,
            @NotNull(message = "开始时间不能为空") LocalDateTime startsAt,
            @NotNull(message = "报名截止时间不能为空") LocalDateTime signupDeadline,
            @NotNull(message = "名额上限不能为空") Integer capacity
    ) {}

    public record AttendReq(@NotNull(message = "到场状态不能为空") Integer attended) {}

    public record ActivitySummaryReq(
            LocalDateTime actualAt,
            @NotBlank(message = "活动小结不能为空") String summary
    ) {}

    public record CreateSurveyReq(
            @NotBlank(message = "问卷名称不能为空") String title,
            @NotBlank(message = "版本号不能为空") String version,
            @NotBlank(message = "题目JSON不能为空") String itemsJson
    ) {}

    public record UpdateSurveyReq(String title, String itemsJson, Integer status) {}

    public record DispatchSurveyReq(
            @NotNull(message = "问卷ID不能为空") Long surveyId,
            @NotNull(message = "随访计划ID不能为空") Long followupPlanId
    ) {}

    public record SubmitSurveyReq(@NotBlank(message = "答卷JSON不能为空") String answersJson) {}

    public record GenerateReportReq(
            @NotNull(message = "手术ID不能为空") Long surgeryId,
            LocalDate cutoff
    ) {}
}
