package com.cqmu.stoma.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 居家 AI 问答适配层（对应系统设计说明书 IF-11 与 10 秒超时安全降级策略）
 * 1. 高危急症关键词硬拦截（不调用外部模型，立即提示急诊就医）
 * 2. 已配置 DEEPSEEK_API_KEY 时调用 DeepSeek Chat Completions（硬设 10s 超时）
 * 3. 无 Key 或外部超时/异常时自动降级至已审核知识库 Mock 回答，确保患者端不白屏不报错
 */
@Service
public class AiAdapterService {
    private static final List<String> EMERGENCY_KEYWORDS = List.of(
            "大出血", "出血不止", "晕厥", "休克", "剧烈腹痛", "造口发黑", "造口坏死", "高热不退", "意识不清"
    );

    private static final String DISCLAIMER = "【温馨提示】以上内容基于重医附一院肠外科造口随访知识库生成，仅作居家护理参考，不能替代面诊和医生诊断；如症状加重请及时联系主管护师或前往医院就诊。";

    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final int timeoutSeconds;
    private final ObjectMapper objectMapper;

    public AiAdapterService(
            @Value("${stoma.ai.base-url:https://api.deepseek.com/chat/completions}") String baseUrl,
            @Value("${stoma.ai.model:deepseek-chat}") String model,
            @Value("${stoma.ai.api-key:}") String apiKey,
            @Value("${stoma.ai.timeout-seconds:10}") int timeoutSeconds,
            ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.model = model;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
        this.objectMapper = objectMapper;
    }

    public AiReply ask(String question) {
        String q = question == null ? "" : question.trim();
        for (String kw : EMERGENCY_KEYWORDS) {
            if (q.contains(kw)) {
                return new AiReply(
                        true,
                        false,
                        "EMERGENCY_BLOCK",
                        kw,
                        "【急症红线预警】您描述中出现高危关键词「" + kw + "」。请立即停止居家观察，第一时间拨打 120 或由家属陪同前往重医附一院急诊科/肠外科就诊！切勿自行使用偏方或拖延处理。",
                        DISCLAIMER
                );
            }
        }

        if (!apiKey.isEmpty()) {
            try {
                String remoteAnswer = callDeepSeek(q);
                if (remoteAnswer != null && !remoteAnswer.isBlank()) {
                    return new AiReply(false, false, "DEEPSEEK_LIVE", null, remoteAnswer, DISCLAIMER);
                }
            } catch (Exception ignored) {
                // 超时或外部异常自动降级到已审核知识库回答
            }
            return new AiReply(false, true, "FALLBACK_KB", null, buildKnowledgeFallback(q), DISCLAIMER);
        }

        return new AiReply(false, true, "DEMO_KB", null, buildKnowledgeFallback(q), DISCLAIMER);
    }

    private String callDeepSeek(String question) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.min(5, timeoutSeconds)))
                .build();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("temperature", 0.3);
        payload.put("messages", List.of(
                Map.of("role", "system", "content", "你是重医附一院肠外科造口术后随访护理助手，回答需简洁、温和、适合老年人阅读，不做处方和诊断，涉及红肿破溃渗漏需提示及时转人工咨询。"),
                Map.of("role", "user", "content", question)
        ));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("DeepSeek HTTP " + resp.statusCode());
        }
        JsonNode root = objectMapper.readTree(resp.body());
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        return content.isMissingNode() ? null : content.asText();
    }

    private String buildKnowledgeFallback(String q) {
        if (q.contains("发红") || q.contains("渗漏") || q.contains("皮炎") || q.contains("底盘")) {
            return "1）造口周围皮肤发红或底盘渗漏时，请先用温开水轻柔清洗并完全擦干皮肤；\n"
                 + "2）重新测量造口直径，底盘裁剪孔径比造口大 1–2mm 为宜，必要时配合防漏膏和造口护肤粉；\n"
                 + "3）若 24 小时内红肿未消退或出现破溃渗液，建议点击下方「转人工咨询」并上传造口局部照片，由主管护师评估。";
        }
        if (q.contains("饮食") || q.contains("吃") || q.contains("腹泻") || q.contains("胀气")) {
            return "1）造口术后饮食以清淡、易消化、少食多餐为原则，充分咀嚼；\n"
                 + "2）回肠造口患者每日注意补充温开水与电解质，避免一次进食过多高纤维（如芹菜、韭菜、竹笋）以防梗阻；\n"
                 + "3）若出现持续水样便超过 24 小时或排泄量明显增多，请及时转人工联系主管护师。";
        }
        return "已为您匹配肠外科造口术后通用护理建议：平时建议每 3–5 天或底盘发白卷边时更换造口袋，清洗皮肤仅用温清水即可（避免酒精和含油脂肥皂）。如需针对您个人情况进一步指导，可点击「转人工咨询」留言给您的主管护师。";
    }

    public record AiReply(
            boolean emergency,
            boolean fallback,
            String mode,
            String matchedKeyword,
            String answer,
            String disclaimer
    ) {}
}
