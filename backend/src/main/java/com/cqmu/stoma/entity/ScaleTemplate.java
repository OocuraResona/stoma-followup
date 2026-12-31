package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】量表版本（对应 MySQL 表：t_scale）
 * 作用：把数据库里的 t_scale 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：冻结各版题目与维度计分规则。组合唯一键为 department_id,code,version。所有外键均建索引。
 */
@TableName("t_scale")
public class ScaleTemplate {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 科室编号（列：department_id BIGINT [FK→t_department]） */
    private Long departmentId;
    /** 量表编号（列：code VARCHAR(24)） */
    private String code;
    /** 版本号（列：version VARCHAR(24)） */
    private String version;
    /** 量表名称（列：name VARCHAR(100)） */
    private String name;
    /** 题号、选项及题型（列：items JSON） */
    private String items;
    /** 各维度计分与反向题（列：rules JSON） */
    private String rules;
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
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getItems() { return items; }
    public void setItems(String items) { this.items = items; }
    public String getRules() { return rules; }
    public void setRules(String rules) { this.rules = rules; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
