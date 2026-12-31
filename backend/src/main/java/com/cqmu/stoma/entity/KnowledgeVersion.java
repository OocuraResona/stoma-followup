package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】知识版本（对应 MySQL 表：t_knowledge）
 * 作用：把数据库里的 t_knowledge 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：保存审核意见与发布批次。组合唯一键为 department_id,version。所有外键均建索引。
 */
@TableName("t_knowledge")
public class KnowledgeVersion {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 科室编号（列：department_id BIGINT [FK→t_department]） */
    private Long departmentId;
    /** 审核账号编号（列：reviewer_id BIGINT [FK→t_user]） */
    private Long reviewerId;
    /** 知识版本（列：version VARCHAR(24)） */
    private String version;
    /** 复核意见（列：review VARCHAR(240)） */
    private String review;
    /** 0停用1启用（列：status TINYINT） */
    private Integer status;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getReview() { return review; }
    public void setReview(String review) { this.review = review; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
