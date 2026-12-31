package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】智能问答（对应 MySQL 表：t_question）
 * 作用：把数据库里的 t_question 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：按会话保存回答及来源版本。所有外键均建索引。
 */
@TableName("t_question")
public class AiQuestion {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 知识版本编号（列：knowledge_id BIGINT [FK→t_knowledge]） */
    private Long knowledgeId;
    /** 提示词编号（列：prompt_id BIGINT [FK→t_prompt]） */
    private Long promptId;
    /** 会话号（列：thread_no VARCHAR(40) [IDX]） */
    private String threadNo;
    /** 脱敏问题（列：content TEXT） */
    private String content;
    /** 答复内容（列：answer TEXT） */
    private String answer;
    /** 答复时间（列：answered_at DATETIME） */
    private LocalDateTime answeredAt;
    /** 0模拟1模型2转人工3固定提示（列：mode TINYINT） */
    private Integer mode;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getKnowledgeId() { return knowledgeId; }
    public void setKnowledgeId(Long knowledgeId) { this.knowledgeId = knowledgeId; }
    public Long getPromptId() { return promptId; }
    public void setPromptId(Long promptId) { this.promptId = promptId; }
    public String getThreadNo() { return threadNo; }
    public void setThreadNo(String threadNo) { this.threadNo = threadNo; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
    public LocalDateTime getAnsweredAt() { return answeredAt; }
    public void setAnsweredAt(LocalDateTime answeredAt) { this.answeredAt = answeredAt; }
    public Integer getMode() { return mode; }
    public void setMode(Integer mode) { this.mode = mode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
