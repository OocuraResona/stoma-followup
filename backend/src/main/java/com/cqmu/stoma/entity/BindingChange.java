package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】变更申请（对应 MySQL 表：t_change）
 * 作用：把数据库里的 t_change 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：追踪改绑与解绑审批。所有外键均建索引。
 */
@TableName("t_change")
public class BindingChange {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 主管关系编号（列：binding_id BIGINT [FK→t_binding]） */
    private Long bindingId;
    /** 接收医护编号（列：target_staff_id BIGINT [FK→t_staff]） */
    private Long targetStaffId;
    /** 审核账号编号（列：reviewer_id BIGINT [FK→t_user]） */
    private Long reviewerId;
    /** 0改绑1解绑（列：kind TINYINT） */
    private Integer kind;
    /** 申请原因（列：reason VARCHAR(240)） */
    private String reason;
    /** 0待审1批准2驳回（列：state TINYINT [IDX]） */
    private Integer state;
    /** 审批意见（列：opinion VARCHAR(240)） */
    private String opinion;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBindingId() { return bindingId; }
    public void setBindingId(Long bindingId) { this.bindingId = bindingId; }
    public Long getTargetStaffId() { return targetStaffId; }
    public void setTargetStaffId(Long targetStaffId) { this.targetStaffId = targetStaffId; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public Integer getKind() { return kind; }
    public void setKind(Integer kind) { this.kind = kind; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Integer getState() { return state; }
    public void setState(Integer state) { this.state = state; }
    public String getOpinion() { return opinion; }
    public void setOpinion(String opinion) { this.opinion = opinion; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
