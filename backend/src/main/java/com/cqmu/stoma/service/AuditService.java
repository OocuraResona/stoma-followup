package com.cqmu.stoma.service;

import com.cqmu.stoma.entity.AuditLog;
import com.cqmu.stoma.mapper.AuditLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {
    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogMapper auditLogMapper, ObjectMapper objectMapper) {
        this.auditLogMapper = auditLogMapper;
        this.objectMapper = objectMapper;
    }

    public void record(Long userId, String event, String objectRef, String detail) {
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setEvent(event);
        log.setObjectRef(objectRef);
        log.setRequestNo("R" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        log.setDetail(toValidJson(detail));
        log.setCreatedAt(LocalDateTime.now());
        log.setUpdatedAt(LocalDateTime.now());
        auditLogMapper.insert(log);
    }

    private String toValidJson(String detail) {
        String text = detail == null ? "" : detail.trim();
        if ((text.startsWith("{") && text.endsWith("}")) || (text.startsWith("[") && text.endsWith("]"))) {
            try {
                objectMapper.readTree(text);
                return text;
            } catch (Exception ignored) {}
        }
        try {
            return objectMapper.writeValueAsString(Map.of("summary", text));
        } catch (Exception e) {
            return "{\"summary\":\"ok\"}";
        }
    }
}
