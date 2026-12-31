package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.entity.*;
import com.cqmu.stoma.mapper.*;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.JwtTokenProvider;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 患者绑定码、首次扫码激活与主管关系改绑/解绑审批接口：
 * - IF-04: 医护签发一次性 24h 绑定码（库内仅存 SHA-256 摘要）
 * - IF-05: 扫码核验绑定码有效性
 * - IF-06: 患者核验身份并激活账号、建立主管关系
 * - IF-07 / IF-54~56: 主管关系变更申请与科室负责人审批
 */
@RestController
@RequestMapping("/api/v1")
public class BindingController {
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RNG = new SecureRandom();

    private final BindCodeMapper bindCodeMapper;
    private final BindingMapper bindingMapper;
    private final BindingChangeMapper changeMapper;
    private final PatientMapper patientMapper;
    private final StaffMapper staffMapper;
    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserSessionMapper sessionMapper;
    private final FollowupPlanMapper planMapper;
    private final SurgeryMapper surgeryMapper;
    private final DataScopeService dataScopeService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditService auditService;
    private final String aesKey;

    public BindingController(
            BindCodeMapper bindCodeMapper,
            BindingMapper bindingMapper,
            BindingChangeMapper changeMapper,
            PatientMapper patientMapper,
            StaffMapper staffMapper,
            UserMapper userMapper,
            RoleMapper roleMapper,
            UserSessionMapper sessionMapper,
            FollowupPlanMapper planMapper,
            SurgeryMapper surgeryMapper,
            DataScopeService dataScopeService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditService auditService,
            @Value("${stoma.crypto.aes-key}") String aesKey) {
        this.bindCodeMapper = bindCodeMapper;
        this.bindingMapper = bindingMapper;
        this.changeMapper = changeMapper;
        this.patientMapper = patientMapper;
        this.staffMapper = staffMapper;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.sessionMapper = sessionMapper;
        this.planMapper = planMapper;
        this.surgeryMapper = surgeryMapper;
        this.dataScopeService = dataScopeService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditService = auditService;
        this.aesKey = aesKey;
    }

    @PostMapping("/bind-codes")
    @Transactional
    public ApiResult<Map<String, Object>> issueBindCode(@Valid @RequestBody IssueBindCodeReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        if (current.getStaffId() == null) {
            throw new BizException(40305, HttpStatus.FORBIDDEN, "仅医护或科室管理员可签发患者绑定码");
        }
        Patient patient = patientMapper.selectById(req.patientId());
        if (patient == null) {
            throw new BizException(40403, HttpStatus.NOT_FOUND, "患者档案不存在");
        }
        dataScopeService.assertCanAccessPatient(current, patient);

        LocalDateTime now = LocalDateTime.now();
        // 作废同患者旧的有效绑定码
        bindCodeMapper.update(null, new LambdaUpdateWrapper<BindCode>()
                .eq(BindCode::getPatientId, patient.getId())
                .eq(BindCode::getState, 0)
                .set(BindCode::getState, 2)
                .set(BindCode::getUpdatedAt, now));

        String rawCode = generateCode();
        BindCode entity = new BindCode();
        entity.setPatientId(patient.getId());
        entity.setStaffId(current.getStaffId());
        entity.setDigest(CryptoUtil.sha256Hex(rawCode));
        entity.setExpiresAt(now.plusHours(24));
        entity.setState(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        bindCodeMapper.insert(entity);

        auditService.record(current.getUserId(), "BIND_CODE_ISSUE", "t_bind_code:" + entity.getId(),
                "patientId=" + patient.getId());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id", entity.getId());
        resp.put("code", rawCode);
        resp.put("patientId", patient.getId());
        resp.put("patientName", patient.getName());
        resp.put("expiresAt", entity.getExpiresAt());
        return ApiResult.ok(resp);
    }

    @GetMapping("/bind-codes/verify")
    public ApiResult<Map<String, Object>> verifyBindCode(@RequestParam String code) {
        BindCode bc = findValidBindCode(code);
        Patient p = patientMapper.selectById(bc.getPatientId());
        Staff s = staffMapper.selectById(bc.getStaffId());
        String plainPhone = p != null ? CryptoUtil.decryptAesGcm(p.getPhone(), aesKey) : "";
        String maskedName = (p != null && p.getName() != null && !p.getName().isEmpty())
                ? p.getName().charAt(0) + "*" : "";

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("valid", true);
        data.put("code", code.trim().toUpperCase());
        data.put("fileNo", p != null ? p.getFileNo() : "");
        data.put("maskedName", maskedName);
        data.put("maskedPhone", CryptoUtil.maskPhone(plainPhone));
        data.put("staffName", s != null ? s.getName() : "");
        data.put("expiresAt", bc.getExpiresAt());
        return ApiResult.ok(data);
    }

    @PostMapping("/bind-codes/activate")
    @Transactional
    public ApiResult<Map<String, Object>> activatePatient(@Valid @RequestBody ActivateReq req) {
        BindCode bc = findValidBindCode(req.code());
        Patient patient = patientMapper.selectById(bc.getPatientId());
        if (patient == null) {
            throw new BizException(40403, HttpStatus.NOT_FOUND, "绑定码对应档案不存在");
        }
        if (patient.getUserId() != null) {
            throw new BizException(40903, HttpStatus.CONFLICT, "该患者已完成激活绑定，请直接登录");
        }
        if (!Objects.equals(patient.getName(), req.patientName().trim())) {
            throw new BizException(40005, HttpStatus.BAD_REQUEST, "姓名核验不通过，请核对住院登记姓名");
        }
        String plainPhone = CryptoUtil.decryptAesGcm(patient.getPhone(), aesKey);
        if (plainPhone.length() < 4 || !plainPhone.endsWith(req.phoneLast4().trim())) {
            throw new BizException(40006, HttpStatus.BAD_REQUEST, "手机号后 4 位核验不通过");
        }

        Long dupUser = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, req.username().trim()));
        if (dupUser != null && dupUser > 0) {
            throw new BizException(40904, HttpStatus.CONFLICT, "登录账号已被占用，请更换用户名");
        }

        Role patientRole = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getScope, 0).last("LIMIT 1"));
        if (patientRole == null) {
            throw new BizException(50001, HttpStatus.INTERNAL_SERVER_ERROR, "未配置患者角色");
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setDepartmentId(patient.getDepartmentId());
        user.setRoleId(patientRole.getId());
        user.setUsername(req.username().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFailures(0);
        user.setStatus(1);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);

        patient.setUserId(user.getId());
        if (req.familyContact() != null && !req.familyContact().isBlank()) {
            patient.setFamilyContact(req.familyContact().trim());
        }
        if (req.familyPhone() != null && !req.familyPhone().isBlank()) {
            patient.setFamilyPhone(CryptoUtil.encryptAesGcm(req.familyPhone().trim(), aesKey));
        }
        patient.setUpdatedAt(now);
        patientMapper.updateById(patient);

        // 关闭可能存在的旧激活槽并建立新主管关系
        bindingMapper.update(null, new LambdaUpdateWrapper<Binding>()
                .eq(Binding::getPatientId, patient.getId())
                .eq(Binding::getActiveSlot, 1)
                .set(Binding::getActiveSlot, null)
                .set(Binding::getEndedAt, now)
                .set(Binding::getUpdatedAt, now));

        Binding binding = new Binding();
        binding.setPatientId(patient.getId());
        binding.setStaffId(bc.getStaffId());
        binding.setStartedAt(now);
        binding.setActiveSlot(1);
        binding.setCreatedAt(now);
        binding.setUpdatedAt(now);
        bindingMapper.insert(binding);

        bc.setState(1);
        bc.setUpdatedAt(now);
        bindCodeMapper.updateById(bc);

        String token = jwtTokenProvider.createToken(
                user.getId(), user.getUsername(), patientRole.getId(), 0, user.getDepartmentId());
        UserSession session = new UserSession();
        session.setUserId(user.getId());
        session.setDigest(CryptoUtil.sha256Hex(token));
        session.setExpiresAt(now.plusHours(jwtTokenProvider.getExpireHours()));
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        sessionMapper.insert(session);

        auditService.record(user.getId(), "PATIENT_ACTIVATE", "t_patient:" + patient.getId(),
                "staffId=" + bc.getStaffId() + ",bindingId=" + binding.getId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("userId", user.getId());
        data.put("patientId", patient.getId());
        data.put("bindingId", binding.getId());
        return ApiResult.ok(data);
    }

    @GetMapping("/changes")
    public ApiResult<List<Map<String, Object>>> listChanges() {
        LoginUser current = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(current.getScope())) {
            throw new BizException(40306, HttpStatus.FORBIDDEN, "患者端不可查询主管变更审批列表");
        }
        List<BindingChange> list = changeMapper.selectList(
                new LambdaQueryWrapper<BindingChange>().orderByDesc(BindingChange::getId));
        Map<Long, Binding> bindMap = new java.util.HashMap<>();
        bindingMapper.selectList(null).forEach(b -> bindMap.put(b.getId(), b));
        Map<Long, Patient> patMap = new java.util.HashMap<>();
        patientMapper.selectList(null).forEach(p -> patMap.put(p.getId(), p));
        Map<Long, Staff> staffMap = new java.util.HashMap<>();
        staffMapper.selectList(null).forEach(s -> staffMap.put(s.getId(), s));

        List<Map<String, Object>> rows = new java.util.ArrayList<>();
        for (BindingChange c : list) {
            Binding b = bindMap.get(c.getBindingId());
            Patient p = b != null ? patMap.get(b.getPatientId()) : null;
            Staff fromSt = b != null ? staffMap.get(b.getStaffId()) : null;
            Staff toSt = c.getTargetStaffId() != null ? staffMap.get(c.getTargetStaffId()) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("bindingId", c.getBindingId());
            m.put("patientId", p != null ? p.getId() : null);
            m.put("fileNo", p != null ? p.getFileNo() : "");
            m.put("patientName", p != null ? p.getName() : "");
            m.put("fromStaffId", b != null ? b.getStaffId() : null);
            m.put("fromStaffName", fromSt != null ? fromSt.getName() : "");
            m.put("targetStaffId", c.getTargetStaffId());
            m.put("targetStaffName", toSt != null ? toSt.getName() : "");
            m.put("kind", c.getKind());
            m.put("reason", c.getReason());
            m.put("state", c.getState());
            m.put("opinion", c.getOpinion());
            m.put("createdAt", c.getCreatedAt());
            rows.add(m);
        }
        return ApiResult.ok(rows);
    }

    @PostMapping("/changes")
    public ApiResult<BindingChange> createChange(@Valid @RequestBody CreateChangeReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        if (current.getStaffId() == null) {
            throw new BizException(40307, HttpStatus.FORBIDDEN, "仅医护可发起改绑/解绑申请");
        }
        Binding binding = bindingMapper.selectById(req.bindingId());
        if (binding == null || !Integer.valueOf(1).equals(binding.getActiveSlot())) {
            throw new BizException(40007, HttpStatus.BAD_REQUEST, "当前主管关系不存在或已关闭");
        }
        if (Integer.valueOf(0).equals(req.kind()) && req.targetStaffId() == null) {
            throw new BizException(40008, HttpStatus.BAD_REQUEST, "改绑申请必须指定接收医护");
        }

        LocalDateTime now = LocalDateTime.now();
        BindingChange change = new BindingChange();
        change.setBindingId(binding.getId());
        change.setTargetStaffId(req.targetStaffId());
        change.setKind(req.kind());
        change.setReason(req.reason());
        change.setState(0);
        change.setCreatedAt(now);
        change.setUpdatedAt(now);
        changeMapper.insert(change);

        auditService.record(current.getUserId(), "BINDING_CHANGE_APPLY", "t_change:" + change.getId(),
                "kind=" + req.kind() + ",bindingId=" + binding.getId());
        return ApiResult.ok(change);
    }

    @PutMapping("/changes/{id}/review")
    @Transactional
    public ApiResult<BindingChange> reviewChange(
            @PathVariable Long id,
            @Valid @RequestBody ReviewChangeReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        BindingChange change = changeMapper.selectById(id);
        if (change == null) {
            throw new BizException(40404, HttpStatus.NOT_FOUND, "变更申请不存在");
        }
        if (!Integer.valueOf(0).equals(change.getState())) {
            throw new BizException(40905, HttpStatus.CONFLICT, "该申请已审批，请勿重复操作");
        }

        LocalDateTime now = LocalDateTime.now();
        change.setReviewerId(current.getUserId());
        change.setState(req.approved() ? 1 : 2);
        change.setOpinion(req.opinion());
        change.setUpdatedAt(now);
        changeMapper.updateById(change);

        if (req.approved()) {
            Binding oldBinding = bindingMapper.selectById(change.getBindingId());
            if (oldBinding != null && Integer.valueOf(1).equals(oldBinding.getActiveSlot())) {
                oldBinding.setActiveSlot(null);
                oldBinding.setEndedAt(now);
                oldBinding.setUpdatedAt(now);
                bindingMapper.updateById(oldBinding);

                // kind=0 改绑：创建新主管关系并交接未完成随访计划
                if (Integer.valueOf(0).equals(change.getKind()) && change.getTargetStaffId() != null) {
                    Binding next = new Binding();
                    next.setPatientId(oldBinding.getPatientId());
                    next.setStaffId(change.getTargetStaffId());
                    next.setStartedAt(now);
                    next.setActiveSlot(1);
                    next.setCreatedAt(now);
                    next.setUpdatedAt(now);
                    bindingMapper.insert(next);

                    List<Long> surgeryIds = surgeryMapper.selectList(new LambdaQueryWrapper<Surgery>()
                                    .eq(Surgery::getPatientId, oldBinding.getPatientId()))
                            .stream().map(Surgery::getId).toList();
                    if (!surgeryIds.isEmpty()) {
                        planMapper.update(null, new LambdaUpdateWrapper<FollowupPlan>()
                                .in(FollowupPlan::getSurgeryId, surgeryIds)
                                .ne(FollowupPlan::getState, 2)
                                .set(FollowupPlan::getStaffId, change.getTargetStaffId())
                                .set(FollowupPlan::getUpdatedAt, now));
                    }
                }
            }
        }

        auditService.record(current.getUserId(), "BINDING_CHANGE_REVIEW", "t_change:" + id,
                "approved=" + req.approved() + ",opinion=" + req.opinion());
        return ApiResult.ok(change);
    }

    private BindCode findValidBindCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new BizException(40009, HttpStatus.BAD_REQUEST, "绑定码不能为空");
        }
        String digest = CryptoUtil.sha256Hex(rawCode.trim().toUpperCase());
        BindCode bc = bindCodeMapper.selectOne(new LambdaQueryWrapper<BindCode>()
                .eq(BindCode::getDigest, digest).last("LIMIT 1"));
        if (bc == null) {
            throw new BizException(40405, HttpStatus.NOT_FOUND, "绑定码无效，请联系主管护师重新签发");
        }
        if (Integer.valueOf(1).equals(bc.getState())) {
            throw new BizException(40906, HttpStatus.CONFLICT, "该绑定码已使用");
        }
        if (!Integer.valueOf(0).equals(bc.getState()) || bc.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BizException(41001, HttpStatus.GONE, "绑定码已过期或作废（有效期 24 小时）");
        }
        return bc;
    }

    private static String generateCode() {
        StringBuilder sb = new StringBuilder("ST");
        for (int i = 0; i < 6; i++) {
            sb.append(CODE_CHARS.charAt(RNG.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    public record IssueBindCodeReq(@NotNull(message = "患者ID不能为空") Long patientId) {}

    public record ActivateReq(
            @NotBlank(message = "绑定码不能为空") String code,
            @NotBlank(message = "患者姓名不能为空") String patientName,
            @NotBlank(message = "手机号后4位不能为空") String phoneLast4,
            @NotBlank(message = "登录用户名不能为空") String username,
            @NotBlank(message = "登录密码不能为空") String password,
            String familyContact,
            String familyPhone
    ) {}

    public record CreateChangeReq(
            @NotNull(message = "主管关系ID不能为空") Long bindingId,
            @NotNull(message = "变更类型不能为空(0改绑1解绑)") Integer kind,
            Long targetStaffId,
            @NotBlank(message = "申请原因不能为空") String reason
    ) {}

    public record ReviewChangeReq(
            @NotNull(message = "审批结论不能为空") Boolean approved,
            String opinion
    ) {}
}
