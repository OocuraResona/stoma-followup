package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】人工咨询（对应 MySQL 表：t_ticket）
 * 作用：把数据库里的 t_ticket 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：追踪待受理、已受理、已答复与已结束状态及历次转派轨迹。所有外键均建索引。
 */
@TableName("t_ticket")
public class ConsultTicket {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 智能问答编号（列：question_id BIGINT [FK→t_question]） */
    private Long questionId;
    /** 申请内容（列：content TEXT） */
    private String content;
    /** 0待受理1已受理2已答复3已结束（列：state TINYINT [IDX]） */
    private Integer state;
    /** 受理时间（列：accepted_at DATETIME） */
    private LocalDateTime acceptedAt;
    /** 答复内容（列：reply TEXT） */
    private String reply;
    /** 答复时间（列：replied_at DATETIME） */
    private LocalDateTime repliedAt;
    /** 结束时间（列：closed_at DATETIME） */
    private LocalDateTime closedAt;
    /** 历次转派轨迹（列：transfer_log JSON） */
    private String transferLog;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public Long getQuestionId() { return questionId; }
    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Integer getState() { return state; }
    public void setState(Integer state) { this.state = state; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime acceptedAt) { this.acceptedAt = acceptedAt; }
    public String getReply() { return reply; }
    public void setReply(String reply) { this.reply = reply; }
    public LocalDateTime getRepliedAt() { return repliedAt; }
    public void setRepliedAt(LocalDateTime repliedAt) { this.repliedAt = repliedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getTransferLog() { return transferLog; }
    public void setTransferLog(String transferLog) { this.transferLog = transferLog; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
