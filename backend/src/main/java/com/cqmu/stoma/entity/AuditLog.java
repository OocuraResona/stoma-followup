package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】操作日志（对应 MySQL 表：t_audit）
 * 作用：把数据库里的 t_audit 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：追溯操作人、事件及请求。所有外键均建索引。
 */
@TableName("t_audit")
public class AuditLog {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 账号编号（列：user_id BIGINT [FK→t_user]） */
    private Long userId;
    /** 操作类型（列：event VARCHAR(60)） */
    private String event;
    /** 对象类型及编号（列：object_ref VARCHAR(100)） */
    private String objectRef;
    /** 请求号（列：request_no VARCHAR(64) [IDX]） */
    private String requestNo;
    /** 变更摘要及原因（列：detail JSON） */
    private String detail;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getEvent() { return event; }
    public void setEvent(String event) { this.event = event; }
    public String getObjectRef() { return objectRef; }
    public void setObjectRef(String objectRef) { this.objectRef = objectRef; }
    public String getRequestNo() { return requestNo; }
    public void setRequestNo(String requestNo) { this.requestNo = requestNo; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
