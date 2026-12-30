package com.cqmu.stoma.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.entity.Patient;
import com.cqmu.stoma.entity.Role;
import com.cqmu.stoma.entity.Staff;
import com.cqmu.stoma.entity.User;
import com.cqmu.stoma.entity.UserSession;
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
 * 认证与会话服务：IF-01 登录（含连续5次失败锁15分钟）、IF-02 注销、IF-03 权限与菜单信息
 */
@Service
public class AuthService {
    private static final int MAX_FAILURES = 5;
    private static final int LOCK_MINUTES = 15;

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserSessionMapper sessionMapper;
    private final StaffMapper staffMapper;
    private final PatientMapper patientMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditService auditService;

    public AuthService(
            UserMapper userMapper,
            RoleMapper roleMapper,
            UserSessionMapper sessionMapper,
            StaffMapper staffMapper,
            PatientMapper patientMapper,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuditService auditService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.sessionMapper = sessionMapper;
        this.staffMapper = staffMapper;
        this.patientMapper = patientMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.auditService = auditService;
    }

    public Map<String, Object> login(String username, String rawPassword) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username).last("LIMIT 1"));
        if (user == null) {
            throw new BizException(40101, HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BizException(40303, HttpStatus.FORBIDDEN, "账号已停用，请联系科室管理员");
        }
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new BizException(42901, HttpStatus.TOO_MANY_REQUESTS,
                    "密码连续错误次数过多，账号已锁定至 " + user.getLockedUntil());
        }

        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            int nextFail = (user.getFailures() == null ? 0 : user.getFailures()) + 1;
            user.setFailures(nextFail);
            if (nextFail >= MAX_FAILURES) {
                user.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
            }
            user.setUpdatedAt(now);
            userMapper.updateById(user);
            auditService.record(user.getId(), "LOGIN_FAILED", "t_user:" + user.getId(),
                    "failures=" + nextFail);
            if (nextFail >= MAX_FAILURES) {
                throw new BizException(42901, HttpStatus.TOO_MANY_REQUESTS,
                        "连续 5 次密码错误，账号已锁定 15 分钟");
            }
            throw new BizException(40101, HttpStatus.UNAUTHORIZED,
                    "账号或密码错误，还剩 " + (MAX_FAILURES - nextFail) + " 次机会");
        }

        // 登录成功清零失败计数并写入会话表
        user.setFailures(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(now);
        userMapper.updateById(user);

        Role role = roleMapper.selectById(user.getRoleId());
        Integer scope = role != null ? role.getScope() : 0;
        String token = jwtTokenProvider.createToken(
                user.getId(), user.getUsername(), user.getRoleId(), scope, user.getDepartmentId());

        UserSession session = new UserSession();
        session.setUserId(user.getId());
        session.setDigest(CryptoUtil.sha256Hex(token));
        session.setExpiresAt(now.plusHours(jwtTokenProvider.getExpireHours()));
        session.setCreatedAt(now);
        session.setUpdatedAt(now);
        sessionMapper.insert(session);

        auditService.record(user.getId(), "LOGIN_SUCCESS", "t_user:" + user.getId(), "role=" + (role != null ? role.getName() : ""));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("expiresAt", session.getExpiresAt());
        result.put("profile", buildProfile(user, role));
        return result;
    }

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

    public Map<String, Object> getProfile(LoginUser current) {
        User user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(40401, HttpStatus.NOT_FOUND, "账号不存在");
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return buildProfile(user, role);
    }

    private Map<String, Object> buildProfile(User user, Role role) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getId());
        m.put("username", user.getUsername());
        m.put("departmentId", user.getDepartmentId());
        m.put("roleId", user.getRoleId());
        m.put("roleName", role != null ? role.getName() : "");
        m.put("scope", role != null ? role.getScope() : 0);
        m.put("menus", role != null ? role.getMenus() : "[]");

        Staff staff = staffMapper.selectOne(new LambdaQueryWrapper<Staff>()
                .eq(Staff::getUserId, user.getId()).last("LIMIT 1"));
        if (staff != null) {
            m.put("staffId", staff.getId());
            m.put("displayName", staff.getName());
            m.put("title", staff.getTitle());
        } else {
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
