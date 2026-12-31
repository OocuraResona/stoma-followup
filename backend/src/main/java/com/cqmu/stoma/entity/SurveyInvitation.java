package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】问卷发放（对应 MySQL 表：t_invitation）
 * 作用：把数据库里的 t_invitation 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：关联发放任务、医护和版本。组合唯一键为 survey_id,followup_plan_id。所有外键均建索引。
 */
@TableName("t_invitation")
public class SurveyInvitation {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 问卷版本编号（列：survey_id BIGINT [FK→t_survey]） */
    private Long surveyId;
    /** 随访计划编号（列：followup_plan_id BIGINT [FK→t_followup_plan]） */
    private Long followupPlanId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 实际发放时间（列：sent_at DATETIME） */
    private LocalDateTime sentAt;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSurveyId() { return surveyId; }
    public void setSurveyId(Long surveyId) { this.surveyId = surveyId; }
    public Long getFollowupPlanId() { return followupPlanId; }
    public void setFollowupPlanId(Long followupPlanId) { this.followupPlanId = followupPlanId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
