package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】消息提醒（对应 MySQL 表：t_notice）
 * 作用：把数据库里的 t_notice 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：记录提醒投递结果与失败原因。组合唯一键为 user_id,event_ref。所有外键均建索引。
 */
@TableName("t_notice")
public class NoticeRecord {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 账号编号（列：user_id BIGINT [FK→t_user]） */
    private Long userId;
    /** 事件及轮次（列：event_ref VARCHAR(100)） */
    private String eventRef;
    /** 提醒摘要（列：body VARCHAR(240)） */
    private String body;
    /** 0待送1成功2失败（列：state TINYINT [IDX]） */
    private Integer state;
    /** 重试次数（列：retries INT） */
    private Integer retries;
    /** 失败原因（列：error_text VARCHAR(200)） */
    private String errorText;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getEventRef() { return eventRef; }
    public void setEventRef(String eventRef) { this.eventRef = eventRef; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Integer getState() { return state; }
    public void setState(Integer state) { this.state = state; }
    public Integer getRetries() { return retries; }
    public void setRetries(Integer retries) { this.retries = retries; }
    public String getErrorText() { return errorText; }
    public void setErrorText(String errorText) { this.errorText = errorText; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
