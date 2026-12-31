package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】联系记录（对应 MySQL 表：t_attempt）
 * 作用：把数据库里的 t_attempt 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：保留每次接通及未接通记录。所有外键均建索引。
 */
@TableName("t_attempt")
public class FollowupAttempt {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 随访计划编号（列：followup_plan_id BIGINT [FK→t_followup_plan]） */
    private Long followupPlanId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 随访方式编号（列：method_id BIGINT [FK→t_method]） */
    private Long methodId;
    /** 实际联系时间（列：contacted_at DATETIME [IDX]） */
    private LocalDateTime contactedAt;
    /** 0未接通1已接通（列：reached TINYINT） */
    private Integer reached;
    /** 下次联系时间（列：retry_at DATETIME） */
    private LocalDateTime retryAt;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFollowupPlanId() { return followupPlanId; }
    public void setFollowupPlanId(Long followupPlanId) { this.followupPlanId = followupPlanId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public Long getMethodId() { return methodId; }
    public void setMethodId(Long methodId) { this.methodId = methodId; }
    public LocalDateTime getContactedAt() { return contactedAt; }
    public void setContactedAt(LocalDateTime contactedAt) { this.contactedAt = contactedAt; }
    public Integer getReached() { return reached; }
    public void setReached(Integer reached) { this.reached = reached; }
    public LocalDateTime getRetryAt() { return retryAt; }
    public void setRetryAt(LocalDateTime retryAt) { this.retryAt = retryAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
