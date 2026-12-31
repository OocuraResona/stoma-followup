package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.entity.*;
import com.cqmu.stoma.mapper.*;
import com.cqmu.stoma.security.DataScopeService;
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

import java.time.LocalDateTime;
import java.util.*;

/**
 * 组织、医护（自动联建账号）、用户管理、角色、随访方式字典与限时专项授权接口：
 * - 课次9-10：科室管理、用户管理（IF-48/49/50）、医护管理（IF-46/47）
 * - IF-78：限时专项患者访问授权签发、查询与提前撤回（t_patient_grant）
 */
@RestController
@RequestMapping("/api/v1")
public class OrgController {
    private final DepartmentMapper departmentMapper;
    private final StaffMapper staffMapper;
    private final UserMapper userMapper;
    private final UserSessionMapper sessionMapper;
    private final PatientMapper patientMapper;
    private final RoleMapper roleMapper;
    private final FollowupMethodMapper methodMapper;
    private final PatientGrantMapper patientGrantMapper;
    private final PasswordEncoder passwordEncoder;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;
    private final String aesKey;

    public OrgController(
            DepartmentMapper departmentMapper,
            StaffMapper staffMapper,
            UserMapper userMapper,
            UserSessionMapper sessionMapper,
            PatientMapper patientMapper,
            RoleMapper roleMapper,
            FollowupMethodMapper methodMapper,
            PatientGrantMapper patientGrantMapper,
            PasswordEncoder passwordEncoder,
            DataScopeService dataScopeService,
            AuditService auditService,
            @Value("${stoma.crypto.aes-key}") String aesKey) {
        this.departmentMapper = departmentMapper;
        this.staffMapper = staffMapper;
        this.userMapper = userMapper;
        this.sessionMapper = sessionMapper;
        this.patientMapper = patientMapper;
        this.roleMapper = roleMapper;
        this.methodMapper = methodMapper;
        this.patientGrantMapper = patientGrantMapper;
        this.passwordEncoder = passwordEncoder;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
        this.aesKey = aesKey;
    }

    // ==================== 科室管理（单院部署起点） ====================
    /**
     * 【接口：查科室列表】GET /api/v1/departments
     * 作用：查询所有科室（单院部署下默认只有“肠外科（重医附一院）”）
     */
    @GetMapping("/departments")
    public ApiResult<List<Department>> listDepartments() {
        dataScopeService.requireCurrentUser();
        return ApiResult.ok(departmentMapper.selectList(
                new LambdaQueryWrapper<Department>().orderByAsc(Department::getId)));
    }

    /**
     * 【接口：新增科室】POST /api/v1/departments（仅管理员可调用）
     * 作用：检查科室名全局唯一后插入 t_department 表，并写审计日志
     */
    @PostMapping("/departments")
    public ApiResult<Department> createDepartment(@Valid @RequestBody CreateDepartmentReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        Long exists = departmentMapper.selectCount(new LambdaQueryWrapper<Department>()
                .eq(Department::getName, req.name().trim()));
        if (exists != null && exists > 0) {
            throw new BizException(40901, HttpStatus.CONFLICT, "科室名称已存在：" + req.name());
        }

        LocalDateTime now = LocalDateTime.now();
        Department dept = new Department();
        dept.setName(req.name().trim());
        dept.setPhone(req.phone() == null ? "" : req.phone().trim());
        dept.setStatus(1);
        dept.setCreatedAt(now);
        dept.setUpdatedAt(now);
        departmentMapper.insert(dept);

        auditService.record(user.getUserId(), "DEPT_CREATE", "t_department:" + dept.getId(), dept.getName());
        return ApiResult.ok(dept);
    }

    /**
     * 【接口：启用/停用科室】PUT /api/v1/departments/{id}/status（仅管理员可调用）
     */
    @PutMapping("/departments/{id}/status")
    public ApiResult<Department> updateDepartmentStatus(@PathVariable Long id, @Valid @RequestBody StatusReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);
        Department dept = departmentMapper.selectById(id);
        if (dept == null) throw new BizException(40420, HttpStatus.NOT_FOUND, "科室不存在");
        dept.setStatus(req.status());
        dept.setUpdatedAt(LocalDateTime.now());
        departmentMapper.updateById(dept);
        auditService.record(user.getUserId(), "DEPT_STATUS", "t_department:" + id, "status=" + req.status());
        return ApiResult.ok(dept);
    }

    // ==================== 角色与随访方式字典 ====================
    @GetMapping("/roles")
    public ApiResult<List<Role>> listRoles() {
        dataScopeService.requireCurrentUser();
        return ApiResult.ok(roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId)));
    }

    @GetMapping("/methods")
    public ApiResult<List<FollowupMethod>> listMethods() {
        dataScopeService.requireCurrentUser();
        return ApiResult.ok(methodMapper.selectList(new LambdaQueryWrapper<FollowupMethod>().orderByAsc(FollowupMethod::getId)));
    }

    @PostMapping("/methods")
    public ApiResult<FollowupMethod> createMethod(@Valid @RequestBody CreateMethodReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);
        LocalDateTime now = LocalDateTime.now();
        FollowupMethod m = new FollowupMethod();
        m.setName(req.name().trim());
        m.setStatus(1);
        m.setCreatedAt(now);
        m.setUpdatedAt(now);
        methodMapper.insert(m);
        auditService.record(user.getUserId(), "METHOD_CREATE", "t_method:" + m.getId(), m.getName());
        return ApiResult.ok(m);
    }

    @PutMapping("/methods/{id}/status")
    public ApiResult<FollowupMethod> updateMethodStatus(@PathVariable Long id, @Valid @RequestBody StatusReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);
        FollowupMethod m = methodMapper.selectById(id);
        if (m == null) throw new BizException(40421, HttpStatus.NOT_FOUND, "随访方式不存在");
        m.setStatus(req.status());
        m.setUpdatedAt(LocalDateTime.now());
        methodMapper.updateById(m);
        return ApiResult.ok(m);
    }

    // ==================== 用户管理（IF-48 / IF-49 / IF-50） ====================
    /**
     * 【接口：查用户账号列表】GET /api/v1/users（仅管理员可调用）
     * 作用：把 t_user（账号）与 t_role（角色）、t_staff（医护姓名）、t_patient（患者姓名）聚合在一起返回给 P-26 页面
     */
    @GetMapping("/users")
    public ApiResult<List<Map<String, Object>>> listUsers() {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getDepartmentId, current.getDepartmentId())
                .orderByAsc(User::getId));
        Map<Long, Role> roleMap = new HashMap<>();
        roleMapper.selectList(null).forEach(r -> roleMap.put(r.getId(), r));
        Map<Long, Staff> staffByUser = new HashMap<>();
        staffMapper.selectList(null).forEach(s -> { if (s.getUserId() != null) staffByUser.put(s.getUserId(), s); });
        Map<Long, Patient> patientByUser = new HashMap<>();
        patientMapper.selectList(null).forEach(p -> { if (p.getUserId() != null) patientByUser.put(p.getUserId(), p); });

        List<Map<String, Object>> rows = new ArrayList<>();
        for (User u : users) {
            Role role = roleMap.get(u.getRoleId());
            Staff st = staffByUser.get(u.getId());
            Patient pt = patientByUser.get(u.getId());
            String displayName = st != null ? st.getName() + "（" + st.getTitle() + "）"
                    : (pt != null ? pt.getName() : u.getUsername());
            String roleCode = role == null ? "patient"
                    : (Integer.valueOf(2).equals(role.getScope()) ? "admin"
                    : (Integer.valueOf(1).equals(role.getScope()) ? "nurse" : "patient"));

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("displayName", displayName);
            m.put("roleId", u.getRoleId());
            m.put("roleName", role != null ? role.getName() : "");
            m.put("roleCode", roleCode);
            m.put("scope", role != null ? role.getScope() : 0);
            m.put("status", u.getStatus());
            m.put("failures", u.getFailures());
            m.put("lockedUntil", u.getLockedUntil());
            rows.add(m);
        }
        return ApiResult.ok(rows);
    }

    /**
     * 【接口：启用/停用用户账号】PUT /api/v1/users/{id}/status（仅管理员可调用）
     * 安全机制：如果是停用操作，会在同一事务里把该账号在 t_session 表里的所有登录会话立即注销踢下线！
     */
    @PutMapping("/users/{id}/status")
    @Transactional
    public ApiResult<Map<String, Object>> updateUserStatus(@PathVariable Long id, @Valid @RequestBody StatusReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);
        User u = userMapper.selectById(id);
        if (u == null) throw new BizException(40401, HttpStatus.NOT_FOUND, "账号不存在");
        if (Objects.equals(u.getId(), current.getUserId()) && Integer.valueOf(0).equals(req.status())) {
            throw new BizException(40018, HttpStatus.BAD_REQUEST, "不可停用当前正在登录的管理员账号");
        }

        LocalDateTime now = LocalDateTime.now();
        u.setStatus(req.status());
        u.setUpdatedAt(now);
        userMapper.updateById(u);

        if (Integer.valueOf(0).equals(req.status())) {
            sessionMapper.update(null, new LambdaUpdateWrapper<UserSession>()
                    .eq(UserSession::getUserId, id)
                    .isNull(UserSession::getRevokedAt)
                    .set(UserSession::getRevokedAt, now)
                    .set(UserSession::getUpdatedAt, now));
        }

        auditService.record(current.getUserId(), "USER_STATUS", "t_user:" + id, "status=" + req.status());
        return ApiResult.ok(Map.of("id", id, "status", req.status()));
    }

    /**
     * 【接口：管理员重置用户密码】POST /api/v1/users/{id}/reset-password（仅管理员可调用）
     * 作用：把密码重置为 123456（BCrypt 散列）、清零失败锁号计数，并强制注销该用户所有旧登录会话
     */
    @PostMapping("/users/{id}/reset-password")
    @Transactional
    public ApiResult<Map<String, Object>> resetUserPassword(@PathVariable Long id) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);
        User u = userMapper.selectById(id);
        if (u == null) throw new BizException(40401, HttpStatus.NOT_FOUND, "账号不存在");

        LocalDateTime now = LocalDateTime.now();
        u.setPasswordHash(passwordEncoder.encode("123456"));
        u.setFailures(0);
        u.setLockedUntil(null);
        u.setUpdatedAt(now);
        userMapper.updateById(u);

        // 重置密码后立即注销原会话
        sessionMapper.update(null, new LambdaUpdateWrapper<UserSession>()
                .eq(UserSession::getUserId, id)
                .isNull(UserSession::getRevokedAt)
                .set(UserSession::getRevokedAt, now)
                .set(UserSession::getUpdatedAt, now));

        auditService.record(current.getUserId(), "USER_RESET_PWD", "t_user:" + id, "reset to default");
        return ApiResult.ok(Map.of("id", id, "username", u.getUsername(), "reset", true));
    }

    // ==================== 医护人员管理（含联建账号与脱敏展示） ====================
    /**
     * 【接口：查医护人员列表】GET /api/v1/staff
     * 作用：查询本科室所有医护档案，电话解密后脱敏成 138****1001 再返回给前端 P-25 页面
     */
    @GetMapping("/staff")
    public ApiResult<List<Map<String, Object>>> listStaff() {
        LoginUser user = dataScopeService.requireCurrentUser();
        List<Staff> list = staffMapper.selectList(new LambdaQueryWrapper<Staff>()
                .eq(Staff::getDepartmentId, user.getDepartmentId())
                .orderByAsc(Staff::getId));
        Map<Long, User> userMap = new HashMap<>();
        userMapper.selectList(null).forEach(u -> userMap.put(u.getId(), u));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Staff s : list) {
            String plainPhone = CryptoUtil.decryptAesGcm(s.getPhone(), aesKey);
            User u = userMap.get(s.getUserId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("userId", s.getUserId());
            m.put("username", u != null ? u.getUsername() : "");
            m.put("departmentId", s.getDepartmentId());
            m.put("staffNo", s.getStaffNo());
            m.put("name", s.getName());
            m.put("title", s.getTitle());
            m.put("phoneMasked", CryptoUtil.maskPhone(plainPhone));
            m.put("status", s.getStatus());
            rows.add(m);
        }
        return ApiResult.ok(rows);
    }

    @PostMapping("/staff")
    @Transactional
    public ApiResult<Map<String, Object>> createStaff(@Valid @RequestBody CreateStaffReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        String staffNo = req.staffNo().trim();
        Long dup = staffMapper.selectCount(new LambdaQueryWrapper<Staff>().eq(Staff::getStaffNo, staffNo));
        if (dup != null && dup > 0) {
            throw new BizException(40902, HttpStatus.CONFLICT, "医护工号已存在：" + staffNo);
        }

        String username = (req.username() != null && !req.username().isBlank())
                ? req.username().trim()
                : "nurse_" + staffNo.toLowerCase();
        Long dupUser = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (dupUser != null && dupUser > 0) {
            throw new BizException(40904, HttpStatus.CONFLICT, "关联登录名已存在：" + username);
        }

        Role nurseRole = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getScope, 1).last("LIMIT 1"));
        if (nurseRole == null) {
            throw new BizException(50002, HttpStatus.INTERNAL_SERVER_ERROR, "未配置随访医护角色");
        }

        LocalDateTime now = LocalDateTime.now();
        // 1. 事务内同步创建 t_user 医护账号（满足 t_staff.user_id NOT NULL 外键约束）
        User newUser = new User();
        newUser.setDepartmentId(current.getDepartmentId());
        newUser.setRoleId(nurseRole.getId());
        newUser.setUsername(username);
        newUser.setPasswordHash(passwordEncoder.encode("123456"));
        newUser.setFailures(0);
        newUser.setStatus(1);
        newUser.setCreatedAt(now);
        newUser.setUpdatedAt(now);
        userMapper.insert(newUser);

        // 2. 创建 t_staff 医护档案（电话 AES-GCM 密文落库）
        String rawPhone = req.phone() == null || req.phone().isBlank() ? "13800000000" : req.phone().trim();
        Staff staff = new Staff();
        staff.setUserId(newUser.getId());
        staff.setDepartmentId(current.getDepartmentId());
        staff.setStaffNo(staffNo);
        staff.setName(req.name().trim());
        staff.setTitle(req.title() == null || req.title().isBlank() ? "护师" : req.title().trim());
        staff.setPhone(CryptoUtil.encryptAesGcm(rawPhone, aesKey));
        staff.setStatus(1);
        staff.setCreatedAt(now);
        staff.setUpdatedAt(now);
        staffMapper.insert(staff);

        auditService.record(current.getUserId(), "STAFF_CREATE", "t_staff:" + staff.getId(),
                "staffNo=" + staffNo + ",username=" + username);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id", staff.getId());
        resp.put("userId", newUser.getId());
        resp.put("username", username);
        resp.put("staffNo", staff.getStaffNo());
        resp.put("name", staff.getName());
        resp.put("title", staff.getTitle());
        resp.put("phoneMasked", CryptoUtil.maskPhone(rawPhone));
        resp.put("status", staff.getStatus());
        return ApiResult.ok(resp);
    }

    @PutMapping("/staff/{id}/status")
    public ApiResult<Staff> updateStaffStatus(@PathVariable Long id, @Valid @RequestBody StatusReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);
        Staff s = staffMapper.selectById(id);
        if (s == null) throw new BizException(40422, HttpStatus.NOT_FOUND, "医护档案不存在");
        s.setStatus(req.status());
        s.setUpdatedAt(LocalDateTime.now());
        staffMapper.updateById(s);
        auditService.record(current.getUserId(), "STAFF_STATUS", "t_staff:" + id, "status=" + req.status());
        return ApiResult.ok(s);
    }

    // ==================== 限时专项患者访问授权（IF-78） ====================
    @GetMapping("/authorizations")
    public ApiResult<List<PatientGrant>> listGrants() {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);
        return ApiResult.ok(patientGrantMapper.selectList(new LambdaQueryWrapper<PatientGrant>()
                .orderByDesc(PatientGrant::getId)));
    }

    @PostMapping("/authorizations")
    public ApiResult<PatientGrant> grantPatientAccess(@Valid @RequestBody GrantRequest req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        if (req.expiresAt().isBefore(LocalDateTime.now())) {
            throw new BizException(40004, HttpStatus.BAD_REQUEST, "授权截止时间必须晚于当前时间");
        }

        LocalDateTime now = LocalDateTime.now();
        PatientGrant grant = new PatientGrant();
        grant.setPatientId(req.patientId());
        grant.setStaffId(req.staffId());
        grant.setGrantorId(user.getUserId());
        grant.setExpiresAt(req.expiresAt());
        grant.setReason(req.reason());
        grant.setStatus(1);
        grant.setCreatedAt(now);
        grant.setUpdatedAt(now);
        patientGrantMapper.insert(grant);

        auditService.record(user.getUserId(), "PATIENT_GRANT_CREATE",
                "t_patient_grant:" + grant.getId(),
                "patientId=" + req.patientId() + ",staffId=" + req.staffId() + ",expiresAt=" + req.expiresAt());
        return ApiResult.ok(grant);
    }

    @PutMapping("/authorizations/{id}/revoke")
    public ApiResult<PatientGrant> revokeGrant(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        PatientGrant grant = patientGrantMapper.selectById(id);
        if (grant == null) {
            throw new BizException(40416, HttpStatus.NOT_FOUND, "专项授权记录不存在");
        }
        grant.setStatus(0);
        grant.setUpdatedAt(LocalDateTime.now());
        patientGrantMapper.updateById(grant);

        auditService.record(user.getUserId(), "PATIENT_GRANT_REVOKE", "t_patient_grant:" + id, "revoked");
        return ApiResult.ok(grant);
    }

    public record CreateDepartmentReq(@NotBlank(message = "科室名称不能为空") String name, String phone) {}
    public record StatusReq(@NotNull(message = "状态不能为空") Integer status) {}
    public record CreateMethodReq(@NotBlank(message = "方式名称不能为空") String name) {}

    public record CreateStaffReq(
            @NotBlank(message = "医护工号不能为空") String staffNo,
            @NotBlank(message = "姓名不能为空") String name,
            String title,
            String phone,
            String username
    ) {}

    public record GrantRequest(
            @NotNull(message = "患者ID不能为空") Long patientId,
            @NotNull(message = "被授权医护ID不能为空") Long staffId,
            @NotNull(message = "授权截止时间不能为空") LocalDateTime expiresAt,
            @NotBlank(message = "授权事由不能为空") String reason
    ) {}
}
