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
import java.util.*;

/**
 * 居家 AI 问答与 RAG 治理引擎（课次 13-14 核心：大模型选择、知识库检索、提示词工程、API 集成与 10s 超时降级）
 * 1. 高危急症关键词硬拦截（不调外部模型，立即提示急诊就医）
 * 2. 真实知识切片相关性检索（从当前启用 t_knowledge 下的 t_source 中提取 Top-K 知识片段）
 * 3. 动态注入当前启用 t_prompt 提示词 + 检索命中的知识切片上下文调用 DeepSeek API（可调模型、温度、超时）
 * 4. 无 Key / LOCAL_KB_ONLY 模式 / 外部超时自动安全降级至检索命中的已审核知识切片应答
 */
@Service
public class AiAdapterService {
    private static final List<String> DEFAULT_EMERGENCY_KEYWORDS = List.of(
            "大出血", "出血不止", "晕厥", "休克", "剧烈腹痛", "造口发黑", "造口坏死", "高热不退", "意识不清"
    );

    private static final String DEFAULT_SYSTEM_PROMPT =
            "你是重医附一院肠外科造口术后随访护理助手，回答需简洁、温和、适合老年人阅读，严格依据参考知识作答，不做处方和诊断，涉及红肿破溃渗漏需提示及时转人工咨询。";

    private static final String DISCLAIMER =
            "【温馨提示】以上内容基于重医附一院肠外科造口随访知识库生成，仅作居家护理参考，不能替代面诊和医生诊断；如症状加重请及时联系主管护师或前往医院就诊。";

    private final String baseUrl;
    private final String apiKey;
    private final ObjectMapper objectMapper;

    private volatile RuntimeConfig runtimeConfig;

    public AiAdapterService(
            @Value("${stoma.ai.base-url:https://api.deepseek.com/chat/completions}") String baseUrl,
            @Value("${stoma.ai.model:deepseek-chat}") String model,
            @Value("${stoma.ai.api-key:}") String apiKey,
            @Value("${stoma.ai.timeout-seconds:10}") int timeoutSeconds,
            ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.objectMapper = objectMapper;
        this.runtimeConfig = new RuntimeConfig(
                "DeepSeek",
                model,
                0.3,
                Math.max(1, timeoutSeconds),
                "AUTO",
                new ArrayList<>(DEFAULT_EMERGENCY_KEYWORDS)
        );
    }

    public RuntimeConfig getConfig() {
        return runtimeConfig;
    }

    public boolean isApiKeyConfigured() {
        return !apiKey.isEmpty();
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public RuntimeConfig updateConfig(String provider, String model, Double temperature, Integer timeoutSeconds,
                                      String strategy, List<String> emergencyKeywords) {
        RuntimeConfig cur = this.runtimeConfig;
        this.runtimeConfig = new RuntimeConfig(
                (provider != null && !provider.isBlank()) ? provider.trim() : cur.provider(),
                (model != null && !model.isBlank()) ? model.trim() : cur.model(),
                temperature != null ? Math.max(0.0, Math.min(1.0, temperature)) : cur.temperature(),
                timeoutSeconds != null ? Math.max(1, Math.min(30, timeoutSeconds)) : cur.timeoutSeconds(),
                (strategy != null && !strategy.isBlank()) ? strategy.trim() : cur.strategy(),
                (emergencyKeywords != null && !emergencyKeywords.isEmpty())
                        ? new ArrayList<>(emergencyKeywords)
                        : cur.emergencyKeywords()
        );
        return this.runtimeConfig;
    }

    public AiReply ask(String question) {
        return askWithContext(question, DEFAULT_SYSTEM_PROMPT, List.of());
    }

    public AiReply askWithContext(String question, String systemPrompt, List<SourceDoc> knowledgeSources) {
        long startNs = System.nanoTime();
        RuntimeConfig cfg = this.runtimeConfig;
        String q = question == null ? "" : question.trim();

        // 1. 急症红线关键词硬拦截
        for (String kw : cfg.emergencyKeywords()) {
            if (kw != null && !kw.isBlank() && q.contains(kw)) {
                return new AiReply(
                        true,
                        false,
                        "EMERGENCY_BLOCK",
                        cfg.model(),
                        kw,
                        "【急症红线预警】您描述中出现高危关键词「" + kw + "」。请立即停止居家观察，第一时间拨打 120 或由家属陪同前往重医附一院急诊科/肠外科就诊！切勿自行使用偏方或拖延处理。",
                        DISCLAIMER,
                        List.of(),
                        elapsedMs(startNs)
                );
            }
        }

        // 2. 从已审核知识库切片中执行相关性检索（Top-3）
        List<MatchedSource> retrieved = retrieveTopSources(q, knowledgeSources, 3);
        String effectivePrompt = (systemPrompt != null && !systemPrompt.isBlank()) ? systemPrompt : DEFAULT_SYSTEM_PROMPT;

        // 3. 若配置了 API Key 且策略非 LOCAL_KB_ONLY，则拼接 RAG 上下文调用 DeepSeek API
        if (!apiKey.isEmpty() && !"LOCAL_KB_ONLY".equalsIgnoreCase(cfg.strategy())) {
            try {
                String remoteAnswer = callDeepSeek(q, effectivePrompt, retrieved, cfg);
                if (remoteAnswer != null && !remoteAnswer.isBlank()) {
                    return new AiReply(
                            false, false, "DEEPSEEK_LIVE", cfg.model(), null,
                            remoteAnswer, DISCLAIMER, retrieved, elapsedMs(startNs)
                    );
                }
            } catch (Exception ignored) {
                return new AiReply(
                        false, true, "FALLBACK_KB", cfg.model(), null,
                        buildKnowledgeFallback(q, retrieved), DISCLAIMER, retrieved, elapsedMs(startNs)
                );
            }
        }

        return new AiReply(
                false, true, "DEMO_KB", cfg.model(), null,
                buildKnowledgeFallback(q, retrieved), DISCLAIMER, retrieved, elapsedMs(startNs)
        );
    }

    public Map<String, Object> testConnection() {
        long startNs = System.nanoTime();
        RuntimeConfig cfg = this.runtimeConfig;
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("provider", cfg.provider());
        res.put("model", cfg.model());
        res.put("strategy", cfg.strategy());
        res.put("apiKeyConfigured", !apiKey.isEmpty());
        if (apiKey.isEmpty() || "LOCAL_KB_ONLY".equalsIgnoreCase(cfg.strategy())) {
            res.put("reachable", true);
            res.put("mode", "LOCAL_KB_READY");
            res.put("message", apiKey.isEmpty()
                    ? "未配置 DEEPSEEK_API_KEY，系统自动运行于已审核知识库安全降级模式（响应正常）"
                    : "当前策略为仅知识库模式（LOCAL_KB_ONLY），已跳过外部模型调用");
            res.put("latencyMs", elapsedMs(startNs));
            return res;
        }
        try {
            String answer = callDeepSeek("请回复“连通正常”四个字。", "你是连通性探针。", List.of(), cfg);
            res.put("reachable", answer != null && !answer.isBlank());
            res.put("mode", "DEEPSEEK_LIVE");
            res.put("message", "DeepSeek API 连通成功：" + answer);
        } catch (Exception e) {
            res.put("reachable", false);
            res.put("mode", "FALLBACK_KB");
            res.put("message", "外部 API 不可达（已自动启用知识库降级兜底）：" + e.getMessage());
        }
        res.put("latencyMs", elapsedMs(startNs));
        return res;
    }

    private List<MatchedSource> retrieveTopSources(String question, List<SourceDoc> docs, int topK) {
        if (docs == null || docs.isEmpty() || question.isBlank()) return List.of();
        Set<String> tokens = extractBigrams(question);
        List<MatchedSource> scored = new ArrayList<>();
        for (SourceDoc doc : docs) {
            String hay = (doc.title() + " " + doc.snapshot());
            int hits = 0;
            for (String tok : tokens) {
                if (hay.contains(tok)) hits++;
            }
            if (hits > 0) {
                double score = Math.min(0.99, Math.round((hits * 1.0 / Math.max(1, tokens.size())) * 100.0) / 100.0);
                scored.add(new MatchedSource(doc.articleId(), doc.title(), doc.snapshot(), Math.max(0.35, score)));
            }
        }
        scored.sort(Comparator.comparingDouble(MatchedSource::score).reversed());
        return scored.size() > topK ? scored.subList(0, topK) : scored;
    }

    private static Set<String> extractBigrams(String text) {
        String clean = text.replaceAll("[\\s，。？！、,.?!：:;；（）()\"'“”]", "");
        Set<String> set = new LinkedHashSet<>();
        for (int i = 0; i < clean.length() - 1; i++) {
            set.add(clean.substring(i, i + 2));
        }
        if (set.isEmpty() && !clean.isEmpty()) set.add(clean);
        return set;
    }

    private String callDeepSeek(String question, String systemPrompt, List<MatchedSource> retrieved, RuntimeConfig cfg)
            throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.min(5, cfg.timeoutSeconds())))
                .build();

        StringBuilder sys = new StringBuilder(systemPrompt);
        if (!retrieved.isEmpty()) {
            sys.append("\n\n【以下为本科室已审核知识库参考切片，请优先基于这些内容作答】\n");
            for (int i = 0; i < retrieved.size(); i++) {
                MatchedSource ms = retrieved.get(i);
                sys.append(i + 1).append(". 《").append(ms.title()).append("》：").append(ms.snapshot()).append("\n");
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", cfg.model());
        payload.put("temperature", cfg.temperature());
        payload.put("messages", List.of(
                Map.of("role", "system", "content", sys.toString()),
                Map.of("role", "user", "content", question)
        ));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl))
                .timeout(Duration.ofSeconds(cfg.timeoutSeconds()))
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

    private String buildKnowledgeFallback(String q, List<MatchedSource> retrieved) {
        if (retrieved != null && !retrieved.isEmpty()) {
            MatchedSource top = retrieved.get(0);
            StringBuilder sb = new StringBuilder();
            sb.append("依据科室已审核知识库《").append(top.title()).append("》为您解答：\n");
            sb.append(top.snapshot());
            if (q.contains("发红") || q.contains("渗漏") || q.contains("皮炎") || q.contains("底盘")) {
                sb.append("\n补充护理要点：可配合防漏膏与造口护肤粉，若 24 小时红肿未消退请点击「转人工咨询」上传照片。");
            }
            return sb.toString();
        }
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

    private static long elapsedMs(long startNs) {
        return Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
    }

    public record RuntimeConfig(
            String provider,
            String model,
            double temperature,
            int timeoutSeconds,
            String strategy,
            List<String> emergencyKeywords
    ) {}

    public record SourceDoc(Long articleId, String title, String snapshot) {}

    public record MatchedSource(Long articleId, String title, String snapshot, double score) {}

    public record AiReply(
            boolean emergency,
            boolean fallback,
            String mode,
            String model,
            String matchedKeyword,
            String answer,
            String disclaimer,
            List<MatchedSource> retrievedSources,
            long latencyMs
    ) {}
}
