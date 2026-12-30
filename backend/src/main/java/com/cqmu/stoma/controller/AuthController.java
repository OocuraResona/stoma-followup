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
 * 认证接口：IF-01 登录、IF-02 退出、IF-03 获取当前用户权限与菜单
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;
    private final DataScopeService dataScopeService;

    public AuthController(AuthService authService, DataScopeService dataScopeService) {
        this.authService = authService;
        this.dataScopeService = dataScopeService;
    }

    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return ApiResult.ok(authService.login(req.username(), req.password()));
    }

    @PostMapping("/logout")
    public ApiResult<Void> logout() {
        LoginUser current = dataScopeService.requireCurrentUser();
        authService.logout(current);
        return ApiResult.ok();
    }

    @GetMapping("/profile")
    public ApiResult<Map<String, Object>> profile() {
        LoginUser current = dataScopeService.requireCurrentUser();
        return ApiResult.ok(authService.getProfile(current));
    }

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password
    ) {}
}
