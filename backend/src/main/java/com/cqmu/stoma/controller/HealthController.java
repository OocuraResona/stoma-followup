package com.cqmu.stoma.controller;

import com.cqmu.stoma.common.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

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
