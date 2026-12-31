package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】问卷答卷（对应 MySQL 表：t_response）
 * 作用：把数据库里的 t_response 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：每次发放只回收一份答卷。所有外键均建索引。
 */
@TableName("t_response")
public class SurveyResponse {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 问卷发放编号（列：invitation_id BIGINT [FK→t_invitation / UQ]） */
    private Long invitationId;
    /** 题号与答卷内容（含单选、多选、简答）（列：answers JSON） */
    private String answers;
    /** 交卷时间（列：submitted_at DATETIME） */
    private LocalDateTime submittedAt;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getInvitationId() { return invitationId; }
    public void setInvitationId(Long invitationId) { this.invitationId = invitationId; }
    public String getAnswers() { return answers; }
    public void setAnswers(String answers) { this.answers = answers; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
