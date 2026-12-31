package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】随访计划（对应 MySQL 表：t_followup_plan）
 * 作用：把数据库里的 t_followup_plan 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：按手术生成五个独立任务。组合唯一键为 surgery_id,offset_days；常用查询组合索引为 staff_id,state,plan_date。所有外键均建索引。
 */
@TableName("t_followup_plan")
public class FollowupPlan {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 手术记录编号（列：surgery_id BIGINT [FK→t_surgery]） */
    private Long surgeryId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 0、7、30、90、180（列：offset_days SMALLINT） */
    private Integer offsetDays;
    /** 原计划日（列：plan_date DATE [IDX]） */
    private LocalDate planDate;
    /** 0待访 1到期 2已访 3逾期 4暂停 */
    private Integer state;
    /** 排期调整原因（列：adjust_reason VARCHAR(240)） */
    private String adjustReason;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSurgeryId() { return surgeryId; }
    public void setSurgeryId(Long surgeryId) { this.surgeryId = surgeryId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public Integer getOffsetDays() { return offsetDays; }
    public void setOffsetDays(Integer offsetDays) { this.offsetDays = offsetDays; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public Integer getState() { return state; }
    public void setState(Integer state) { this.state = state; }
    public String getAdjustReason() { return adjustReason; }
    public void setAdjustReason(String adjustReason) { this.adjustReason = adjustReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
