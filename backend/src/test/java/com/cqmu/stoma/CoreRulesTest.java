package com.cqmu.stoma;

import com.cqmu.stoma.adapter.AiAdapterService;
import com.cqmu.stoma.common.CryptoUtil;
import com.cqmu.stoma.security.JwtTokenProvider;
import com.cqmu.stoma.service.FollowupPlanService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 核心安全与临床规则单元测试（无外部数据库依赖，独立验证核心算法与安全防线）
 */
class CoreRulesTest {

    @Test
    void bcryptEncodesAndMatchesDemoPassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);
        String hash = encoder.encode("123456");
        assertTrue(hash.startsWith("$2a$10$"));
        assertTrue(encoder.matches("123456", hash));
        assertFalse(encoder.matches("654321", hash));
        String verifiedInitSqlHash = "$2a$10$19NBWuFu29N1akSC/65yqempwBSQQJjSZenTpFitDPvOZrzJcT/..";
        assertTrue(encoder.matches("123456", verifiedInitSqlHash), "db/init.sql 预置演示账号密码散列必须与 123456 匹配");
        assertFalse(encoder.matches("654321", verifiedInitSqlHash));
    }

    @Test
    void aesGcmRoundTripAndPhoneMasking() {
        String key = "StomaPhoneAes256KeyForDemo2026!!";
        String plain = "13800138001";
        String c1 = CryptoUtil.encryptAesGcm(plain, key);
        String c2 = CryptoUtil.encryptAesGcm(plain, key);

        assertTrue(c1.startsWith("GCM:"));
        assertNotEquals(c1, c2, "每次 AES-GCM 加密必须使用随机 IV");
        assertEquals(plain, CryptoUtil.decryptAesGcm(c1, key));
        assertEquals(plain, CryptoUtil.decryptAesGcm(c2, key));
        assertEquals("138****8001", CryptoUtil.maskPhone(plain));
    }

    @Test
    void jwtTokenSignAndVerify() {
        JwtTokenProvider provider = new JwtTokenProvider(
                "StomaFollowupDevJwtSecretKeyMustBeAtLeast32BytesLong2026!", 24);
        String token = provider.createToken(1002L, "nurse_li", 2L, 1, 1L);
        Claims claims = provider.parseClaims(token);

        assertEquals("1002", claims.getSubject());
        assertEquals("nurse_li", claims.get("username", String.class));
        assertEquals(2, claims.get("roleId", Integer.class));
        assertEquals(1, claims.get("scope", Integer.class));
        assertEquals(1, claims.get("deptId", Integer.class));

        // 篡改签名必须被拦截
        assertThrows(Exception.class, () -> provider.parseClaims(token + "tampered"));
    }

    @Test
    void aiAdapterBlocksEmergencyKeywordsImmediately() {
        AiAdapterService ai = new AiAdapterService(
                "https://api.deepseek.com/chat/completions", "deepseek-chat", "", 10, new ObjectMapper());
        AiAdapterService.AiReply reply = ai.ask("昨晚开始造口发黑而且有点疼，需要怎么办？");

        assertTrue(reply.emergency());
        assertFalse(reply.fallback());
        assertEquals("EMERGENCY_BLOCK", reply.mode());
        assertEquals("造口发黑", reply.matchedKeyword());
        assertTrue(reply.answer().contains("120"));
    }

    @Test
    void aiAdapterFallsBackToKnowledgeBaseWhenNoApiKey() {
        AiAdapterService ai = new AiAdapterService(
                "https://api.deepseek.com/chat/completions", "deepseek-chat", "", 10, new ObjectMapper());
        AiAdapterService.AiReply reply = ai.ask("造口周围皮肤发红还有一点底盘渗漏怎么处理？");

        assertFalse(reply.emergency());
        assertTrue(reply.fallback());
        assertEquals("DEMO_KB", reply.mode());
        assertTrue(reply.answer().contains("防漏膏"));
        assertTrue(reply.disclaimer().contains("仅作居家护理参考"));
    }

    @Test
    void followupPlanInitialStateMatchesCalendarDate() {
        LocalDate today = LocalDate.of(2026, 12, 30);
        assertEquals(3, FollowupPlanService.computeInitialState(LocalDate.of(2026, 12, 23), today));
        assertEquals(1, FollowupPlanService.computeInitialState(LocalDate.of(2026, 12, 30), today));
        assertEquals(0, FollowupPlanService.computeInitialState(LocalDate.of(2027, 1, 6), today));
    }
}
