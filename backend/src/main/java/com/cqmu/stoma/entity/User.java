package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】账号（对应 MySQL 表：t_user）
 * 作用：把数据库里的 t_user 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：校验身份并控制失败锁定。所有外键均建索引。
 */
@TableName("t_user")
public class User {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 科室编号（列：department_id BIGINT [FK→t_department]） */
    private Long departmentId;
    /** 角色编号（列：role_id BIGINT [FK→t_role]） */
    private Long roleId;
    /** 登录名（列：username VARCHAR(64) [UQ]） */
    private String username;
    /** BCrypt散列（列：password_hash VARCHAR(100)） */
    private String passwordHash;
    /** 连续失败次数（列：failures INT） */
    private Integer failures;
    /** 锁定截止时间（列：locked_until DATETIME） */
    private LocalDateTime lockedUntil;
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
    public Long getRoleId() { return roleId; }
    public void setRoleId(Long roleId) { this.roleId = roleId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Integer getFailures() { return failures; }
    public void setFailures(Integer failures) { this.failures = failures; }
    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
