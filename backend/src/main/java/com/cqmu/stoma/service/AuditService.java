package com.cqmu.stoma.service;

import com.cqmu.stoma.entity.AuditLog;
import com.cqmu.stoma.mapper.AuditLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 【操作审计日志服务】
 * 作用：把系统里的关键操作（登录、锁号、停用账号、新建患者、修改随访计划、改大模型配置、工单转派等）
 *      统一写入 MySQL 的 t_audit 表，方便管理员在 P-28 审计日志页追溯“谁、在什么时候、对什么对象、做了什么”。
 */
@Service
public class AuditService {
    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogMapper auditLogMapper, ObjectMapper objectMapper) {
        this.auditLogMapper = auditLogMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 记录一条审计日志
     * @param userId    操作人账号 ID
     * @param event     动作类型（如 LOGIN_SUCCESS、PATIENT_CREATE）
     * @param objectRef 操作对象（如 t_patient:1）
     * @param detail    详情说明（会自动包装成合法 JSON 存入 MySQL）
     */
    public void record(Long userId, String event, String objectRef, String detail) {
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setEvent(event);
        log.setObjectRef(objectRef);
        // 生成唯一的请求追踪号，便于排查问题
        log.setRequestNo("R" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        log.setDetail(toValidJson(detail));
        log.setCreatedAt(LocalDateTime.now());
        log.setUpdatedAt(LocalDateTime.now());
        auditLogMapper.insert(log);
    }

    /** 辅助方法：确保 detail 一定是合法 JSON 字符串（否则 MySQL 8.0 的 JSON 列会报错） */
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
