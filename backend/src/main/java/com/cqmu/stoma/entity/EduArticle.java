package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】宣教资料（对应 MySQL 表：t_article）
 * 作用：把数据库里的 t_article 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：控制发布与撤回。所有外键均建索引。
 */
@TableName("t_article")
public class EduArticle {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 科室编号（列：department_id BIGINT [FK→t_department]） */
    private Long departmentId;
    /** 主题（列：topic VARCHAR(60)） */
    private String topic;
    /** 标题（列：title VARCHAR(120)） */
    private String title;
    /** 正文（列：body TEXT） */
    private String body;
    /** 0草稿1发布2撤回（列：state TINYINT [IDX]） */
    private Integer state;
    /** 0正常1删除（列：deleted TINYINT） */
    private Integer deleted;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Integer getState() { return state; }
    public void setState(Integer state) { this.state = state; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
