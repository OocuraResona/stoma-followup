package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】资料附件（对应 MySQL 表：t_file）
 * 作用：把数据库里的 t_file 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：关联私有文件与上传者。所有外键均建索引。
 */
@TableName("t_file")
public class EduFile {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 宣教资料编号（列：article_id BIGINT [FK→t_article]） */
    private Long articleId;
    /** 账号编号（列：user_id BIGINT [FK→t_user]） */
    private Long userId;
    /** 私有存储路径（列：path VARCHAR(255) [UQ]） */
    private String path;
    /** 媒体类型（列：mime VARCHAR(80)） */
    private String mime;
    /** 文件字节数（列：size_bytes BIGINT） */
    private Long sizeBytes;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getArticleId() { return articleId; }
    public void setArticleId(Long articleId) { this.articleId = articleId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getMime() { return mime; }
    public void setMime(String mime) { this.mime = mime; }
    public Long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(Long sizeBytes) { this.sizeBytes = sizeBytes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
