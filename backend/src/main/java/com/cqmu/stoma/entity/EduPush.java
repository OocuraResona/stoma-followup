package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】资料推送（对应 MySQL 表：t_push）
 * 作用：把数据库里的 t_push 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：记录指定患者阅读情况。所有外键均建索引。
 */
@TableName("t_push")
public class EduPush {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 宣教资料编号（列：article_id BIGINT [FK→t_article]） */
    private Long articleId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 首次阅读时间（列：read_at DATETIME） */
    private LocalDateTime readAt;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getArticleId() { return articleId; }
    public void setArticleId(Long articleId) { this.articleId = articleId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
