package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.adapter.AiAdapterService;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.entity.*;
import com.cqmu.stoma.mapper.*;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 居家智能问答与管理端 AI 治理接口（课次 13-14）：
 * - GET/PUT /api/v1/ai/config: 大模型选择（模型/温度/超时/策略/急症拦截词库）
 * - POST /api/v1/ai/test-connection: 连通性与降级状态检测
 * - POST /api/v1/ai/debug: 管理端在线 RAG 沙盒调试（支持草稿提示词对比测试）
 * - GET/POST /api/v1/ai/questions: 患者端问答与会话留痕（动态使用启用知识库与提示词）
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {
    private final AiAdapterService aiAdapterService;
    private final AiQuestionMapper questionMapper;
    private final KnowledgeVersionMapper knowledgeMapper;
    private final KnowledgeSourceMapper sourceMapper;
    private final EduArticleMapper articleMapper;
    private final AiPromptMapper promptMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;

    public AiController(
            AiAdapterService aiAdapterService,
            AiQuestionMapper questionMapper,
            KnowledgeVersionMapper knowledgeMapper,
            KnowledgeSourceMapper sourceMapper,
            EduArticleMapper articleMapper,
            AiPromptMapper promptMapper,
            DataScopeService dataScopeService,
            AuditService auditService) {
        this.aiAdapterService = aiAdapterService;
        this.questionMapper = questionMapper;
        this.knowledgeMapper = knowledgeMapper;
        this.sourceMapper = sourceMapper;
        this.articleMapper = articleMapper;
        this.promptMapper = promptMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
    }

    @GetMapping("/config")
    public ApiResult<Map<String, Object>> getConfig() {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);
        return ApiResult.ok(toConfigView(aiAdapterService.getConfig()));
    }

    @PutMapping("/config")
    public ApiResult<Map<String, Object>> updateConfig(@RequestBody UpdateConfigReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        AiAdapterService.RuntimeConfig updated = aiAdapterService.updateConfig(
                req.provider(), req.model(), req.temperature(), req.timeoutSeconds(), req.strategy(), req.emergencyKeywords());
        auditService.record(current.getUserId(), "AI_CONFIG_UPDATE", "ai:config",
                "model=" + updated.model() + ",temp=" + updated.temperature() + ",strategy=" + updated.strategy());
        return ApiResult.ok(toConfigView(updated));
    }

    @PostMapping("/test-connection")
    public ApiResult<Map<String, Object>> testConnection() {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);
        return ApiResult.ok(aiAdapterService.testConnection());
    }

    @PostMapping("/debug")
    public ApiResult<Map<String, Object>> debugRag(@Valid @RequestBody DebugRequest req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        KnowledgeVersion activeKb = findActiveKnowledge(current.getDepartmentId());
        AiPrompt activePrompt = findActivePrompt(current.getDepartmentId());
        List<AiAdapterService.SourceDoc> docs = loadSourceDocs(activeKb);

        String promptToUse = (req.promptOverride() != null && !req.promptOverride().isBlank())
                ? req.promptOverride()
                : (activePrompt != null ? activePrompt.getBody() : null);
        AiAdapterService.AiReply reply = aiAdapterService.askWithContext(req.question(), promptToUse, docs);

        Map<String, Object> result = buildReplyMap(null, reply);
        result.put("usedKnowledgeVersion", activeKb != null ? activeKb.getVersion() : "NONE");
        result.put("usedPromptVersion", (req.promptOverride() != null && !req.promptOverride().isBlank())
                ? "草稿预览"
                : (activePrompt != null ? activePrompt.getVersion() : "DEFAULT"));
        return ApiResult.ok(result);
    }

    @GetMapping("/questions")
    public ApiResult<List<AiQuestion>> listQuestions() {
        LoginUser current = dataScopeService.requireCurrentUser();
        LambdaQueryWrapper<AiQuestion> qw = new LambdaQueryWrapper<AiQuestion>()
                .orderByDesc(AiQuestion::getId);
        if (Integer.valueOf(0).equals(current.getScope()) && current.getPatientId() != null) {
            qw.eq(AiQuestion::getPatientId, current.getPatientId());
        }
        return ApiResult.ok(questionMapper.selectList(qw));
    }

    @PostMapping("/questions")
    public ApiResult<Map<String, Object>> askQuestion(@Valid @RequestBody AskRequest req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        KnowledgeVersion activeKb = findActiveKnowledge(current.getDepartmentId());
        AiPrompt activePrompt = findActivePrompt(current.getDepartmentId());
        List<AiAdapterService.SourceDoc> docs = loadSourceDocs(activeKb);

        AiAdapterService.AiReply reply = aiAdapterService.askWithContext(
                req.question(),
                activePrompt != null ? activePrompt.getBody() : null,
                docs);

        Long savedId = null;
        if (current.getPatientId() != null) {
            LocalDateTime now = LocalDateTime.now();
            AiQuestion q = new AiQuestion();
            q.setPatientId(current.getPatientId());
            q.setKnowledgeId(activeKb != null ? activeKb.getId() : null);
            q.setPromptId(activePrompt != null ? activePrompt.getId() : null);
            q.setThreadNo(req.threadNo() != null && !req.threadNo().isBlank()
                    ? req.threadNo()
                    : "TH" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
            q.setContent(req.question());
            q.setAnswer(reply.answer());
            q.setAnsweredAt(now);
            q.setMode(reply.emergency() ? 3 : (reply.fallback() ? 0 : 1));
            q.setCreatedAt(now);
            q.setUpdatedAt(now);
            questionMapper.insert(q);
            savedId = q.getId();
        }

        auditService.record(current.getUserId(), "AI_QUESTION",
                savedId != null ? "t_question:" + savedId : "ai:question",
                "mode=" + reply.mode() + ",emergency=" + reply.emergency());

        return ApiResult.ok(buildReplyMap(savedId, reply));
    }

    private KnowledgeVersion findActiveKnowledge(Long deptId) {
        return knowledgeMapper.selectOne(new LambdaQueryWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getDepartmentId, deptId)
                .eq(KnowledgeVersion::getStatus, 1)
                .orderByDesc(KnowledgeVersion::getId)
                .last("LIMIT 1"));
    }

    private AiPrompt findActivePrompt(Long deptId) {
        return promptMapper.selectOne(new LambdaQueryWrapper<AiPrompt>()
                .eq(AiPrompt::getDepartmentId, deptId)
                .eq(AiPrompt::getStatus, 1)
                .orderByDesc(AiPrompt::getId)
                .last("LIMIT 1"));
    }

    private List<AiAdapterService.SourceDoc> loadSourceDocs(KnowledgeVersion kb) {
        if (kb == null) return List.of();
        List<KnowledgeSource> sources = sourceMapper.selectList(new LambdaQueryWrapper<KnowledgeSource>()
                .eq(KnowledgeSource::getKnowledgeId, kb.getId()));
        if (sources.isEmpty()) return List.of();
        Map<Long, EduArticle> artMap = new HashMap<>();
        articleMapper.selectList(null).forEach(a -> artMap.put(a.getId(), a));
        List<AiAdapterService.SourceDoc> docs = new ArrayList<>();
        for (KnowledgeSource s : sources) {
            EduArticle art = artMap.get(s.getArticleId());
            docs.add(new AiAdapterService.SourceDoc(
                    s.getArticleId(),
                    art != null ? art.getTitle() : "宣教资料 #" + s.getArticleId(),
                    s.getSnapshot()));
        }
        return docs;
    }

    private Map<String, Object> toConfigView(AiAdapterService.RuntimeConfig cfg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("provider", cfg.provider());
        m.put("model", cfg.model());
        m.put("temperature", cfg.temperature());
        m.put("timeoutSeconds", cfg.timeoutSeconds());
        m.put("strategy", cfg.strategy());
        m.put("emergencyKeywords", cfg.emergencyKeywords());
        m.put("baseUrl", aiAdapterService.getBaseUrl());
        m.put("apiKeyConfigured", aiAdapterService.isApiKeyConfigured());
        return m;
    }

    private Map<String, Object> buildReplyMap(Long questionId, AiAdapterService.AiReply reply) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("questionId", questionId);
        result.put("emergency", reply.emergency());
        result.put("fallback", reply.fallback());
        result.put("mode", reply.mode());
        result.put("model", reply.model());
        result.put("matchedKeyword", reply.matchedKeyword());
        result.put("answer", reply.answer());
        result.put("disclaimer", reply.disclaimer());
        result.put("retrievedSources", reply.retrievedSources());
        result.put("latencyMs", reply.latencyMs());
        return result;
    }

    public record AskRequest(
            @NotBlank(message = "咨询问题不能为空") String question,
            String threadNo
    ) {}

    public record DebugRequest(
            @NotBlank(message = "测试问题不能为空") String question,
            String promptOverride
    ) {}

    public record UpdateConfigReq(
            String provider,
            String model,
            Double temperature,
            Integer timeoutSeconds,
            String strategy,
            List<String> emergencyKeywords
    ) {}
}
