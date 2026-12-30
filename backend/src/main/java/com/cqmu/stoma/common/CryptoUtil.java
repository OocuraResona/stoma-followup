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
 * 手机号 AES-GCM 加密脱敏与绑定码/令牌 SHA-256 摘要工具
 */
public final class CryptoUtil {
    private static final SecureRandom RNG = new SecureRandom();
    private CryptoUtil() {}

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String maskPhone(String plainPhone) {
        if (plainPhone == null || plainPhone.length() < 7) return plainPhone == null ? "" : plainPhone;
        return plainPhone.substring(0, 3) + "****" + plainPhone.substring(plainPhone.length() - 4);
    }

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
