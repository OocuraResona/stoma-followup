package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】角色（对应 MySQL 表：t_role）
 * 作用：把数据库里的 t_role 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：保存菜单及授权范围版本。
 */
@TableName("t_role")
public class Role {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 角色名（列：name VARCHAR(40) [UQ]） */
    private String name;
    /** 0本人 1主管患者 2本科室 */
    private Integer scope;
    /** 菜单编码数组（列：menus JSON） */
    private String menus;
    /** 权限版本（列：version INT） */
    private Integer version;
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
    public Integer getScope() { return scope; }
    public void setScope(Integer scope) { this.scope = scope; }
    public String getMenus() { return menus; }
    public void setMenus(String menus) { this.menus = menus; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
