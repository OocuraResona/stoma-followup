package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】随访方式（对应 MySQL 表：t_method）
 * 作用：把数据库里的 t_method 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：提供电话、网络和面谈选项。
 */
@TableName("t_method")
public class FollowupMethod {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 方式名称（列：name VARCHAR(40) [UQ]） */
    private String name;
    /** 0停用1启用（列：status TINYINT） */
    private Integer status;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
