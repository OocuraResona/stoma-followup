package com.cqmu.stoma.common;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 安全加密与脱敏工具类（项目的“保险箱”）
 * 负责三件事：
 * 1. sha256Hex()：把 JWT 令牌、一次性绑定码变成不可逆的“指纹”存进数据库（库泄露也不怕）；
 * 2. encryptAesGcm() / decryptAesGcm()：把患者手机号、家属电话加密后再存库（AES-256-GCM 随机向量，同一个手机号每次加密密文都不同）；
 * 3. maskPhone()：把解密出来的手机号中间 4 位遮成 ****（例如 139****2233）再发给前端展示。
 */
public final class CryptoUtil {
    private static final SecureRandom RNG = new SecureRandom();
    private CryptoUtil() {}

    /** 计算字符串的 SHA-256 摘要（64位十六进制），用于令牌和绑定码的“不可逆存储” */
    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** 手机号脱敏：保留前3位和后4位，中间替换成 **** */
    public static String maskPhone(String plainPhone) {
        if (plainPhone == null || plainPhone.length() < 7) return plainPhone == null ? "" : plainPhone;
        return plainPhone.substring(0, 3) + "****" + plainPhone.substring(plainPhone.length() - 4);
    }

    /** 使用 AES/GCM/NoPadding 加密敏感字段（每次随机生成 12 字节 IV，防止相同明文产生相同密文） */
    public static String encryptAesGcm(String plain, String rawKey32) {
        try {
            byte[] keyBytes = deriveKey32(rawKey32);
            byte[] iv = new byte[12];
            RNG.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            return "GCM:" + Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new IllegalStateException("AES encrypt failed", e);
        }
    }

    /** 解密密文；同时兼容初始化演示数据里的 "ENC:明文" 前缀 */
    public static String decryptAesGcm(String cipherText, String rawKey32) {
        if (cipherText == null) return "";
        if (cipherText.startsWith("ENC:")) return cipherText.substring(4);
        if (!cipherText.startsWith("GCM:")) return cipherText;
        try {
            byte[] combined = Base64.getDecoder().decode(cipherText.substring(4));
            byte[] iv = new byte[12];
            byte[] ct = new byte[combined.length - 12];
            System.arraycopy(combined, 0, iv, 0, 12);
            System.arraycopy(combined, 12, ct, 0, ct.length);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(deriveKey32(rawKey32), "AES"), new GCMParameterSpec(128, iv));
            return new String(c.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("AES decrypt failed", e);
        }
    }

    private static byte[] deriveKey32(String raw) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
    }
}
