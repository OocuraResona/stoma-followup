package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】专项授权（对应 MySQL 表：t_patient_grant）
 * 作用：把数据库里的 t_patient_grant 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：科室负责人因工作需要向同科非负责医护授予限时访问权，到期自动失效或可提前撤回，呼应 NFR-SEC-01。所有外键均建索引。
 */
@TableName("t_patient_grant")
public class PatientGrant {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 获授权医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 授权负责人账号编号（列：grantor_id BIGINT [FK→t_user]） */
    private Long grantorId;
    /** 授权失效时间（列：expires_at DATETIME [IDX]） */
    private LocalDateTime expiresAt;
    /** 专项授权原因（列：reason VARCHAR(240)） */
    private String reason;
    /** 0撤回1有效（列：status TINYINT [IDX]） */
    private Integer status;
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
    public Long getGrantorId() { return grantorId; }
    public void setGrantorId(Long grantorId) { this.grantorId = grantorId; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
