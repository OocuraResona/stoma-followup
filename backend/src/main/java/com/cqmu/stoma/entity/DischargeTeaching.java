package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】出院宣教（对应 MySQL 表：t_teaching）
 * 作用：把数据库里的 t_teaching 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：记录主题与掌握情况。所有外键均建索引。
 */
@TableName("t_teaching")
public class DischargeTeaching {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 宣教日期（列：taught_on DATE） */
    private LocalDate taughtOn;
    /** 宣教主题（列：topic VARCHAR(100)） */
    private String topic;
    /** 患者掌握情况（列：mastery VARCHAR(240)） */
    private String mastery;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public LocalDate getTaughtOn() { return taughtOn; }
    public void setTaughtOn(LocalDate taughtOn) { this.taughtOn = taughtOn; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getMastery() { return mastery; }
    public void setMastery(String mastery) { this.mastery = mastery; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
