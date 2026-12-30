package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("t_attempt")
public class FollowupAttempt {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long followupPlanId;
    private Long staffId;
    private Long methodId;
    private LocalDateTime contactedAt;
    private Integer reached;
    private LocalDateTime retryAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFollowupPlanId() { return followupPlanId; }
    public void setFollowupPlanId(Long followupPlanId) { this.followupPlanId = followupPlanId; }
    public Long getStaffId() { return staffId; }
    public void setStaffId(Long staffId) { this.staffId = staffId; }
    public Long getMethodId() { return methodId; }
    public void setMethodId(Long methodId) { this.methodId = methodId; }
    public LocalDateTime getContactedAt() { return contactedAt; }
    public void setContactedAt(LocalDateTime contactedAt) { this.contactedAt = contactedAt; }
    public Integer getReached() { return reached; }
    public void setReached(Integer reached) { this.reached = reached; }
    public LocalDateTime getRetryAt() { return retryAt; }
    public void setRetryAt(LocalDateTime retryAt) { this.retryAt = retryAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
