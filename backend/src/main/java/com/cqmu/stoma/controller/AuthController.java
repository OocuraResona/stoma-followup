package com.cqmu.stoma.controller;

import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 【认证控制器】负责处理“登录、退出、查当前登录人信息”这 3 个接口（对应 IF-01 / IF-02 / IF-03）
 *
 * 零基础看懂提示：
 * - @RestController：表示这个类专门接收前端的 HTTP 请求，并返回 JSON 数据。
 * - @RequestMapping("/api/v1/auth")：表示这个类里所有接口的地址都以 /api/v1/auth 开头。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    /** 真正执行“查账号、验密码、锁号、发令牌”的业务服务 */
    private final AuthService authService;
    /** 负责从当前请求里取出“是谁在操作”的安全守卫 */
    private final DataScopeService dataScopeService;

    /** 构造方法：Spring Boot 启动时会自动把上面的两个对象“注入”进来，不用我们自己 new */
    public AuthController(AuthService authService, DataScopeService dataScopeService) {
        this.authService = authService;
        this.dataScopeService = dataScopeService;
    }

    /**
     * 【接口 1：用户登录】
     * 请求方式：POST
     * 完整地址：/api/v1/auth/login
     * 是否需要登录：不需要（在 SecurityConfig 里已放行）
     * 前端传来：{ "username": "admin", "password": "123456" }
     * 返回给前端：{ "token": "JWT令牌", "expiresAt": "过期时间", "profile": { 姓名/角色/菜单 } }
     */
    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        // @Valid 会自动检查 req 里的 @NotBlank（用户名/密码不能为空），通过后再调用 authService.login()
        return ApiResult.ok(authService.login(req.username(), req.password()));
    }

    /**
     * 【接口 2：退出登录】
     * 请求方式：POST
     * 完整地址：/api/v1/auth/logout
     * 是否需要登录：需要（请求头必须带 Authorization: Bearer <token>）
     * 作用：把数据库 t_session 表里当前这条令牌标记为“已注销”，下次再用旧令牌请求直接报错 401
     */
    @PostMapping("/logout")
    public ApiResult<Void> logout() {
        // 第 1 步：拿到当前正在登录的人
        LoginUser current = dataScopeService.requireCurrentUser();
        // 第 2 步：去数据库注销他的登录会话
        authService.logout(current);
        // 第 3 步：返回成功 { "code": 0, "message": "ok" }
        return ApiResult.ok();
    }

    /**
     * 【接口 3：获取当前登录人的个人信息与权限菜单】
     * 请求方式：GET
     * 完整地址：/api/v1/auth/profile
     * 是否需要登录：需要
     * 作用：前端刷新页面时调用，用来知道当前用户叫什么、是什么角色、有哪些左侧菜单
     */
    @GetMapping("/profile")
    public ApiResult<Map<String, Object>> profile() {
        LoginUser current = dataScopeService.requireCurrentUser();
        return ApiResult.ok(authService.getProfile(current));
    }

    /**
     * 登录请求参数结构体（对应前端发过来的 JSON）
     * @NotBlank 表示这个字段不能是空字符串或 null，否则自动拦截并返回 400 中文提示
     */
    public record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password
    ) {}
}
