package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】登录会话（对应 MySQL 表：t_session）
 * 作用：把数据库里的 t_session 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：注销或过期时使令牌失效。所有外键均建索引。
 */
@TableName("t_session")
public class UserSession {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 账号编号（列：user_id BIGINT [FK→t_user]） */
    private Long userId;
    /** 令牌摘要（列：digest VARCHAR(64) [UQ]） */
    private String digest;
    /** 过期时间（列：expires_at DATETIME [IDX]） */
    private LocalDateTime expiresAt;
    /** 注销时间（列：revoked_at DATETIME） */
    private LocalDateTime revokedAt;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getDigest() { return digest; }
    public void setDigest(String digest) { this.digest = digest; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
