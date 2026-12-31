package com.cqmu.stoma.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * JWT 请求认证过滤器（项目的“验票员”）
 * 前端每次发请求都会在请求头带上 Authorization: Bearer <JWT令牌>。
 * 这个过滤器会在进入 Controller 之前拦截每个请求，做 4 步检查：
 * 1. 解析并验证 JWT 签名是否合法、有没有被篡改；
 * 2. 计算令牌的 SHA-256 指纹去查 t_session 表，确认没有退出登录/没有被管理员踢下线/没有过期；
 * 3. 查 t_user、t_role 以及关联的 t_staff 或 t_patient，组装出当前登录人身份对象 LoginUser；
 * 4. 把 LoginUser 放进 Spring Security 上下文，后面的 Controller 就能直接知道“当前是谁在操作”。
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtTokenProvider jwtTokenProvider;
    private final UserSessionMapper sessionMapper;
    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final StaffMapper staffMapper;
    private final PatientMapper patientMapper;

    public JwtAuthFilter(
            JwtTokenProvider jwtTokenProvider,
            UserSessionMapper sessionMapper,
            UserMapper userMapper,
            RoleMapper roleMapper,
            StaffMapper staffMapper,
            PatientMapper patientMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.sessionMapper = sessionMapper;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.staffMapper = staffMapper;
        this.patientMapper = patientMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            try {
                Claims claims = jwtTokenProvider.parseClaims(token);
                String digest = CryptoUtil.sha256Hex(token);
                UserSession session = sessionMapper.selectOne(new LambdaQueryWrapper<UserSession>()
                        .eq(UserSession::getDigest, digest)
                        .isNull(UserSession::getRevokedAt)
                        .gt(UserSession::getExpiresAt, LocalDateTime.now())
                        .last("LIMIT 1"));
                if (session != null) {
                    Long userId = Long.valueOf(claims.getSubject());
                    User user = userMapper.selectById(userId);
                    if (user != null && Integer.valueOf(1).equals(user.getStatus())) {
                        Role role = roleMapper.selectById(user.getRoleId());
                        LoginUser loginUser = new LoginUser();
                        loginUser.setUserId(user.getId());
                        loginUser.setUsername(user.getUsername());
                        loginUser.setDepartmentId(user.getDepartmentId());
                        loginUser.setRoleId(user.getRoleId());
                        loginUser.setRoleName(role != null ? role.getName() : "");
                        loginUser.setScope(role != null ? role.getScope() : 0);
                        loginUser.setTokenDigest(digest);

                        Staff staff = staffMapper.selectOne(new LambdaQueryWrapper<Staff>()
                                .eq(Staff::getUserId, user.getId()).last("LIMIT 1"));
                        if (staff != null) {
                            loginUser.setStaffId(staff.getId());
                        }
                        Patient patient = patientMapper.selectOne(new LambdaQueryWrapper<Patient>()
                                .eq(Patient::getUserId, user.getId()).last("LIMIT 1"));
                        if (patient != null) {
                            loginUser.setPatientId(patient.getId());
                        }

                        String authority = "ROLE_SCOPE_" + loginUser.getScope();
                        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                loginUser, null, List.of(new SimpleGrantedAuthority(authority)));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
