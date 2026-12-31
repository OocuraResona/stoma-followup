package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】知识来源（对应 MySQL 表：t_source）
 * 作用：把数据库里的 t_source 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：固定某版知识引用的资料内容。组合唯一键为 knowledge_id,article_id。所有外键均建索引。
 */
@TableName("t_source")
public class KnowledgeSource {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 知识版本编号（列：knowledge_id BIGINT [FK→t_knowledge]） */
    private Long knowledgeId;
    /** 宣教资料编号（列：article_id BIGINT [FK→t_article]） */
    private Long articleId;
    /** 已审核内容快照（列：snapshot TEXT） */
    private String snapshot;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getKnowledgeId() { return knowledgeId; }
    public void setKnowledgeId(Long knowledgeId) { this.knowledgeId = knowledgeId; }
    public Long getArticleId() { return articleId; }
    public void setArticleId(Long articleId) { this.articleId = articleId; }
    public String getSnapshot() { return snapshot; }
    public void setSnapshot(String snapshot) { this.snapshot = snapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
