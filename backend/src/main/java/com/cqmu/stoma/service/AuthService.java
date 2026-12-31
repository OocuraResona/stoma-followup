package com.cqmu.stoma.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.entity.Department;
import com.cqmu.stoma.entity.Patient;
import com.cqmu.stoma.entity.Role;
import com.cqmu.stoma.entity.Staff;
import com.cqmu.stoma.entity.User;
import com.cqmu.stoma.entity.UserSession;
import com.cqmu.stoma.mapper.DepartmentMapper;
import com.cqmu.stoma.mapper.PatientMapper;
import com.cqmu.stoma.mapper.RoleMapper;
import com.cqmu.stoma.mapper.StaffMapper;
import com.cqmu.stoma.mapper.UserMapper;
import com.cqmu.stoma.mapper.UserSessionMapper;
import com.cqmu.stoma.security.JwtTokenProvider;
import com.cqmu.stoma.security.LoginUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【认证与会话核心业务类】
 * Controller 只负责接请求，真正干活的代码在这里！
 * 包含三大核心安全机制：
 * 1. BCrypt 加密校验密码（数据库里不存明文密码）；
 * 2. 连续输错 5 次密码，自动锁定账号 15 分钟（防止黑客暴力破解）；
 * 3. 登录时把 JWT 令牌的 SHA-256 指纹存进 t_session 表，退出或被停用时立刻作废。
 */
@Service
public class AuthService {
    /** 允许连续输错密码的最大次数 */
    private static final int MAX_FAILURES = 5;
    /** 触发防爆破锁定后的锁定时长（分钟） */
    private static final int LOCK_MINUTES = 15;

    // 下面这些 Mapper 就是操作对应 MySQL 表的“工具人”
    private final UserMapper userMapper;           // 操作 t_user（账号表）
    private final RoleMapper roleMapper;           // 操作 t_role（角色表）
    private final UserSessionMapper sessionMapper; // 操作 t_session（登录会话表）
    private final DepartmentMapper departmentMapper; // 操作 t_department（科室表）
    private final StaffMapper staffMapper;         // 操作 t_staff（医护/管理员档案表）
    private final PatientMapper patientMapper;     // 操作 t_patient（患者档案表）
    private final PasswordEncoder passwordEncoder; // BCrypt 密码校验器
    private final JwtTokenProvider jwtTokenProvider; // JWT 令牌签发器
    private final AuditService auditService;       // 操作日志记录器（写 t_audit 表）

    public AuthService(
            UserMapper userMapper,
            RoleMapper roleMapper,
            UserSessionMapper sessionMapper,
            DepartmentMapper departmentMapper,
            StaffMapper staffMapper,
            PatientMapper patientMapper,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditService auditService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.sessionMapper = sessionMapper;
        this.departmentMapper = departmentMapper;
        this.staffMapper = staffMapper;
        this.patientMapper = patientMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditService = auditService;
    }

    /**
     * 执行登录（完整 7 步流程）
     */
    public Map<String, Object> login(String username, String rawPassword) {
        // 第 1 步：去 t_user 表按用户名查找账号
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username).last("LIMIT 1"));
        if (user == null) {
            // 故意提示“账号或密码错误”而不是“账号不存在”，防止坏人猜出哪些账号存在
            throw new BizException(40101, HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }

        // 第 2 步：检查账号是否被管理员停用（status=1 才是启用）
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BizException(40303, HttpStatus.FORBIDDEN, "账号已停用，请联系科室管理员");
        }

        // 第 3 步：检查账号是否还在“15 分钟锁定冷却期”内
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new BizException(42901, HttpStatus.TOO_MANY_REQUESTS,
                    "密码连续错误次数过多，账号已锁定至 " + user.getLockedUntil());
        }

        // 第 4 步：用 BCrypt 校验前端传来的明文密码和数据库里的散列密文是否匹配
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            // 密码错了：失败次数 +1
            int nextFail = (user.getFailures() == null ? 0 : user.getFailures()) + 1;
            user.setFailures(nextFail);
            // 如果达到 5 次，就写上 locked_until = 当前时间 + 15 分钟
            if (nextFail >= MAX_FAILURES) {
                user.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
            }
            user.setUpdatedAt(now);
            userMapper.updateById(user);
            // 记一条失败审计日志到 t_audit 表
            auditService.record(user.getId(), "LOGIN_FAILED", "t_user:" + user.getId(),
                    "failures=" + nextFail);
            if (nextFail >= MAX_FAILURES) {
                throw new BizException(42901, HttpStatus.TOO_MANY_REQUESTS,
                        "连续 5 次密码错误，账号已锁定 15 分钟");
            }
            throw new BizException(40101, HttpStatus.UNAUTHORIZED,
                    "账号或密码错误，还剩 " + (MAX_FAILURES - nextFail) + " 次机会");
        }

        // 第 5 步：密码正确！把失败次数清零、解除锁定
        user.setFailures(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(now);
        userMapper.updateById(user);

        // 第 6 步：查出该账号的角色（获取数据范围 scope：0患者 / 1医护 / 2管理员），签发 JWT 令牌
        Role role = roleMapper.selectById(user.getRoleId());
        Integer scope = role != null ? role.getScope() : 0;
        String token = jwtTokenProvider.createToken(
                user.getId(), user.getUsername(), user.getRoleId(), scope, user.getDepartmentId());

        // 第 7 步：把令牌的 SHA-256 指纹写入 t_session 会话表（不存明文令牌，更安全）
        UserSession session = new UserSession();
        session.setUserId(user.getId());
        session.setDigest(CryptoUtil.sha256Hex(token));
        session.setExpiresAt(now.plusHours(jwtTokenProvider.getExpireHours()));
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        sessionMapper.insert(session);

        // 记一条登录成功日志到 t_audit 表
        auditService.record(user.getId(), "LOGIN_SUCCESS", "t_user:" + user.getId(), "role=" + (role != null ? role.getName() : ""));

        // 组装返回值发给前端
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("expiresAt", session.getExpiresAt());
        result.put("profile", buildProfile(user, role));
        return result;
    }

    /**
     * 执行退出登录：把 t_session 表里当前令牌的 revoked_at（注销时间）填上，令牌立刻失效
     */
    public void logout(LoginUser current) {
        if (current.getTokenDigest() == null) return;
        UserSession session = sessionMapper.selectOne(new LambdaQueryWrapper<UserSession>()
                .eq(UserSession::getDigest, current.getTokenDigest()).last("LIMIT 1"));
        if (session != null && session.getRevokedAt() == null) {
            session.setRevokedAt(LocalDateTime.now());
            session.setUpdatedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
        auditService.record(current.getUserId(), "LOGOUT", "t_user:" + current.getUserId(), "manual logout");
    }

    /**
     * 获取当前登录人的详细资料（前端刷新页面时用）
     */
    public Map<String, Object> getProfile(LoginUser current) {
        User user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(40401, HttpStatus.NOT_FOUND, "账号不存在");
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return buildProfile(user, role);
    }

    /**
     * 组装返回给前端的用户资料（包含角色名、权限范围 scope、可见菜单编码数组 menus、真实姓名）
     */
    private Map<String, Object> buildProfile(User user, Role role) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getId());
        m.put("username", user.getUsername());
        m.put("departmentId", user.getDepartmentId());
        m.put("roleId", user.getRoleId());
        m.put("roleName", role != null ? role.getName() : "");
        m.put("scope", role != null ? role.getScope() : 0);
        m.put("menus", role != null ? role.getMenus() : "[]");

        Department dept = user.getDepartmentId() != null ? departmentMapper.selectById(user.getDepartmentId()) : null;
        m.put("departmentName", dept != null ? dept.getName() : "重医附一院肠外科");
        m.put("departmentPhone", dept != null && dept.getPhone() != null ? dept.getPhone() : "023-89012288");

        // 先看这个账号是不是医护/管理员（去 t_staff 表查）
        Staff staff = staffMapper.selectOne(new LambdaQueryWrapper<Staff>()
                .eq(Staff::getUserId, user.getId()).last("LIMIT 1"));
        if (staff != null) {
            m.put("staffId", staff.getId());
            m.put("staffNo", staff.getStaffNo());
            m.put("displayName", staff.getName());
            m.put("title", staff.getTitle());
            m.put("phone", staff.getPhone());
        } else {
            // 不是医护的话，再去 t_patient 表查是不是患者
            Patient patient = patientMapper.selectOne(new LambdaQueryWrapper<Patient>()
                    .eq(Patient::getUserId, user.getId()).last("LIMIT 1"));
            if (patient != null) {
                m.put("patientId", patient.getId());
                m.put("displayName", patient.getName());
                m.put("fileNo", patient.getFileNo());
            } else {
                m.put("displayName", user.getUsername());
            }
        }
        return m;
    }
}
