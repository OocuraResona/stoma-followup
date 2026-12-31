package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】量表记录（对应 MySQL 表：t_scale_record）
 * 作用：把数据库里的 t_scale_record 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：逐表保存选择依据及原始答案。组合唯一键为 attempt_id,scale_id。所有外键均建索引。
 */
@TableName("t_scale_record")
public class ScaleRecord {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 联系记录编号（列：attempt_id BIGINT [FK→t_attempt]） */
    private Long attemptId;
    /** 量表版本编号（列：scale_id BIGINT [FK→t_scale]） */
    private Long scaleId;
    /** 选表原因（列：reason VARCHAR(240)） */
    private String reason;
    /** 各题原始答案（列：answers JSON） */
    private String answers;
    /** 维度分，定性表为空（列：scores JSON） */
    private String scores;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAttemptId() { return attemptId; }
    public void setAttemptId(Long attemptId) { this.attemptId = attemptId; }
    public Long getScaleId() { return scaleId; }
    public void setScaleId(Long scaleId) { this.scaleId = scaleId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getAnswers() { return answers; }
    public void setAnswers(String answers) { this.answers = answers; }
    public String getScores() { return scores; }
    public void setScores(String scores) { this.scores = scores; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
