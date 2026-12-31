package com.cqmu.stoma.controller;

import com.cqmu.stoma.common.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 【健康检查控制器】
 * 前端登录页（LoginView.vue）启动时会调用 GET /api/v1/health：
 * 只要这里正常返回 status="UP"，登录页右上角就会亮起绿色「Spring Boot 后端在线」标签。
 */
@RestController
@RequestMapping("/api/v1")
public class HealthController {

    /**
     * 健康检查接口（公开接口，不需要登录）
     * 完整地址：GET /api/v1/health
     */
    @GetMapping("/health")
    public ApiResult<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("service", "stoma-followup-backend");
        data.put("hospital", "重医附一院肠外科");
        data.put("timestamp", LocalDateTime.now().toString());
        return ApiResult.ok(data);
    }
}
