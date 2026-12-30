package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.adapter.AiAdapterService;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.entity.AiPrompt;
import com.cqmu.stoma.entity.AiQuestion;
import com.cqmu.stoma.entity.KnowledgeVersion;
import com.cqmu.stoma.mapper.AiPromptMapper;
import com.cqmu.stoma.mapper.AiQuestionMapper;
import com.cqmu.stoma.mapper.KnowledgeVersionMapper;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 居家智能问答接口：IF-11（急症词硬拦截 + DeepSeek 10s 超时降级知识库 + t_question 会话留痕）
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {
    private final AiAdapterService aiAdapterService;
    private final AiQuestionMapper questionMapper;
    private final KnowledgeVersionMapper knowledgeMapper;
    private final AiPromptMapper promptMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;

    public AiController(
            AiAdapterService aiAdapterService,
            AiQuestionMapper questionMapper,
            KnowledgeVersionMapper knowledgeMapper,
            AiPromptMapper promptMapper,
            DataScopeService dataScopeService,
            AuditService auditService) {
        this.aiAdapterService = aiAdapterService;
        this.questionMapper = questionMapper;
        this.knowledgeMapper = knowledgeMapper;
        this.promptMapper = promptMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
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
        AiAdapterService.AiReply reply = aiAdapterService.ask(req.question());

        Long savedId = null;
        if (current.getPatientId() != null) {
            KnowledgeVersion activeKb = knowledgeMapper.selectOne(new LambdaQueryWrapper<KnowledgeVersion>()
                    .eq(KnowledgeVersion::getDepartmentId, current.getDepartmentId())
                    .eq(KnowledgeVersion::getStatus, 1)
                    .orderByDesc(KnowledgeVersion::getId)
                    .last("LIMIT 1"));
            AiPrompt activePrompt = promptMapper.selectOne(new LambdaQueryWrapper<AiPrompt>()
                    .eq(AiPrompt::getDepartmentId, current.getDepartmentId())
                    .eq(AiPrompt::getStatus, 1)
                    .orderByDesc(AiPrompt::getId)
                    .last("LIMIT 1"));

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

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("questionId", savedId);
        result.put("emergency", reply.emergency());
        result.put("fallback", reply.fallback());
        result.put("mode", reply.mode());
        result.put("matchedKeyword", reply.matchedKeyword());
        result.put("answer", reply.answer());
        result.put("disclaimer", reply.disclaimer());
        return ApiResult.ok(result);
    }

    public record AskRequest(
            @NotBlank(message = "咨询问题不能为空") String question,
            String threadNo
    ) {}
}
