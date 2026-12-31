package com.cqmu.stoma.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * 【JWT 令牌签发与校验工具】
 * 可以把它理解成“电子门票的印钞机和验钞机”：
 * 1. createToken()：用户登录成功后，把 userId、用户名、角色、数据范围 scope、科室 ID 签成一张带过期时间（默认24h）的 HS256 电子门票；
 * 2. parseClaims()：每次请求进来时，验证门票签名是否合法、有没有被篡改或过期，合法则返回里面的信息。
 */
@Component
public class JwtTokenProvider {
    /** 由配置文件里的 stoma.jwt.secret 派生出来的 256 位签名密钥 */
    private final SecretKey secretKey;
    /** 令牌有效期（小时），默认 24 小时 */
    private final long expireHours;

    public JwtTokenProvider(
            @Value("${stoma.jwt.secret}") String secret,
            @Value("${stoma.jwt.expire-hours:24}") long expireHours) {
        this.secretKey = Keys.hmacShaKeyFor(deriveKeyBytes(secret));
        this.expireHours = expireHours;
    }

    /** 签发一张新的 JWT 令牌 */
    public String createToken(Long userId, String username, Long roleId, Integer scope, Long departmentId) {
        Instant now = Instant.now();
        Instant exp = now.plus(expireHours, ChronoUnit.HOURS);
        return Jwts.builder()
                .subject(String.valueOf(userId))   // 门票主体：用户 ID
                .claim("username", username)       // 用户名
                .claim("roleId", roleId)           // 角色 ID
                .claim("scope", scope)             // 数据权限范围（0患者/1医护/2管理员）
                .claim("deptId", departmentId)     // 所属科室 ID
                .issuedAt(Date.from(now))          // 签发时间
                .expiration(Date.from(exp))        // 过期时间
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    /** 解析并验证 JWT 令牌；签名错误或过期会自动抛异常 */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getExpireHours() {
        return expireHours;
    }

    /** 把配置文件里的任意字符串密钥通过 SHA-256 转成固定 32 字节密钥 */
    private static byte[] deriveKeyBytes(String raw) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
