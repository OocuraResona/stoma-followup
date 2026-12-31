package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】康复报告（对应 MySQL 表：t_report）
 * 作用：把数据库里的 t_report 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：按手术与统计截止日保存完成比例和维度趋势快照。组合唯一键为 surgery_id,cutoff,version，常用查询索引为 patient_id,cutoff。所有外键均建索引。
 */
@TableName("t_report")
public class RecoveryReport {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 患者档案编号（列：patient_id BIGINT [FK→t_patient]） */
    private Long patientId;
    /** 医护编号（列：staff_id BIGINT [FK→t_staff]） */
    private Long staffId;
    /** 统计截止日（列：cutoff DATE [IDX]） */
    private LocalDate cutoff;
    /** 应访次数（列：due_count SMALLINT） */
    private Integer dueCount;
    /** 完成次数（列：done_count SMALLINT） */
    private Integer doneCount;
    /** 同表同版本分项趋势（列：trends JSON） */
    private String trends;
    /** 手术记录编号（列：surgery_id BIGINT [FK→t_surgery]） */
    private Long surgeryId;
    /** 报告版本号（列：version INT） */
    private Integer version;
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
    public LocalDate getCutoff() { return cutoff; }
    public void setCutoff(LocalDate cutoff) { this.cutoff = cutoff; }
    public Integer getDueCount() { return dueCount; }
    public void setDueCount(Integer dueCount) { this.dueCount = dueCount; }
    public Integer getDoneCount() { return doneCount; }
    public void setDoneCount(Integer doneCount) { this.doneCount = doneCount; }
    public String getTrends() { return trends; }
    public void setTrends(String trends) { this.trends = trends; }
    public Long getSurgeryId() { return surgeryId; }
    public void setSurgeryId(Long surgeryId) { this.surgeryId = surgeryId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
