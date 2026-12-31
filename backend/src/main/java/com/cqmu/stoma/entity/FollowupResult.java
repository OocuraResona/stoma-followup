package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】随访结果（对应 MySQL 表：t_result）
 * 作用：把数据库里的 t_result 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：只对成功联系提交正式结果。所有外键均建索引。
 */
@TableName("t_result")
public class FollowupResult {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 联系记录编号（列：attempt_id BIGINT [FK→t_attempt / UQ]） */
    private Long attemptId;
    /** 随访过程（列：process TEXT） */
    private String process;
    /** 随访结论（列：outcome TEXT） */
    private String outcome;
    /** 补录原因（列：late_reason VARCHAR(240)） */
    private String lateReason;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAttemptId() { return attemptId; }
    public void setAttemptId(Long attemptId) { this.attemptId = attemptId; }
    public String getProcess() { return process; }
    public void setProcess(String process) { this.process = process; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public String getLateReason() { return lateReason; }
    public void setLateReason(String lateReason) { this.lateReason = lateReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
