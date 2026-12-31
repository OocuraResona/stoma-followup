package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】手术记录（对应 MySQL 表：t_surgery）
 * 作用：把数据库里的 t_surgery 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：确定术后天数与出院排期基准。所有外键均建索引。
 */
@TableName("t_surgery")
public class Surgery {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 造口类型（列：stoma_type VARCHAR(40)） */
    private String stomaType;
    /** 病种（列：diagnosis VARCHAR(100)） */
    private String diagnosis;
    /** 手术日期（列：op_date DATE） */
    private LocalDate opDate;
    /** 出院日期（列：discharge_date DATE） */
    private LocalDate dischargeDate;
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
    public String getStomaType() { return stomaType; }
    public void setStomaType(String stomaType) { this.stomaType = stomaType; }
    public String getDiagnosis() { return diagnosis; }
    public void setDiagnosis(String diagnosis) { this.diagnosis = diagnosis; }
    public LocalDate getOpDate() { return opDate; }
    public void setOpDate(LocalDate opDate) { this.opDate = opDate; }
    public LocalDate getDischargeDate() { return dischargeDate; }
    public void setDischargeDate(LocalDate dischargeDate) { this.dischargeDate = dischargeDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
