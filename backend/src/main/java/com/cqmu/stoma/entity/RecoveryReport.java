package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("t_report")
public class RecoveryReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long patientId;
    private Long staffId;
    private LocalDate cutoff;
    private Integer dueCount;
    private Integer doneCount;
    private String trends;
    private Long surgeryId;
    private Integer version;
    private LocalDateTime createdAt;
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
