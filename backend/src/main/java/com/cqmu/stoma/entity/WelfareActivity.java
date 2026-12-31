package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】公益活动（对应 MySQL 表：t_activity）
 * 作用：把数据库里的 t_activity 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：控制活动地点、报名截止时间、名额上限及实际开展与小结。所有外键均建索引。
 */
@TableName("t_activity")
public class WelfareActivity {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 科室编号（列：department_id BIGINT [FK→t_department]） */
    private Long departmentId;
    /** 活动名称（列：title VARCHAR(120)） */
    private String title;
    /** 计划开始时间（列：starts_at DATETIME） */
    private LocalDateTime startsAt;
    /** 名额上限（列：capacity INT） */
    private Integer capacity;
    /** 实际开展时间（列：actual_at DATETIME） */
    private LocalDateTime actualAt;
    /** 0停用1启用（列：status TINYINT） */
    private Integer status;
    /** 活动地点（列：location VARCHAR(120)） */
    private String location;
    /** 报名截止时间（列：signup_deadline DATETIME [IDX]） */
    private LocalDateTime signupDeadline;
    /** 活动小结（列：summary VARCHAR(500)） */
    private String summary;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public void setStartsAt(LocalDateTime startsAt) { this.startsAt = startsAt; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public LocalDateTime getActualAt() { return actualAt; }
    public void setActualAt(LocalDateTime actualAt) { this.actualAt = actualAt; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public LocalDateTime getSignupDeadline() { return signupDeadline; }
    public void setSignupDeadline(LocalDateTime signupDeadline) { this.signupDeadline = signupDeadline; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
