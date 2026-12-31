package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.entity.*;
import com.cqmu.stoma.mapper.*;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 宣教资料维护与推送、AI 知识库切片构建（t_knowledge + t_source）、提示词版本迭代与人工咨询工单全生命周期接口
 */
@RestController
@RequestMapping("/api/v1")
public class EducationTicketController {
    private final EduArticleMapper articleMapper;
    private final EduPushMapper pushMapper;
    private final KnowledgeVersionMapper knowledgeMapper;
    private final KnowledgeSourceMapper sourceMapper;
    private final AiPromptMapper promptMapper;
    private final ConsultTicketMapper ticketMapper;
    private final PatientMapper patientMapper;
    private final BindingMapper bindingMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public EducationTicketController(
            EduArticleMapper articleMapper,
            EduPushMapper pushMapper,
            KnowledgeVersionMapper knowledgeMapper,
            KnowledgeSourceMapper sourceMapper,
            AiPromptMapper promptMapper,
            ConsultTicketMapper ticketMapper,
            PatientMapper patientMapper,
            BindingMapper bindingMapper,
            DataScopeService dataScopeService,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.articleMapper = articleMapper;
        this.pushMapper = pushMapper;
        this.knowledgeMapper = knowledgeMapper;
        this.sourceMapper = sourceMapper;
        this.promptMapper = promptMapper;
        this.ticketMapper = ticketMapper;
        this.patientMapper = patientMapper;
        this.bindingMapper = bindingMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    // ==================== 宣教资料维护、发布、撤回与定向推送 ====================
    @GetMapping("/articles")
    public ApiResult<List<EduArticle>> listArticles(@RequestParam(required = false) Integer state) {
        LoginUser user = dataScopeService.requireCurrentUser();
        LambdaQueryWrapper<EduArticle> qw = new LambdaQueryWrapper<EduArticle>()
                .eq(EduArticle::getDepartmentId, user.getDepartmentId())
                .eq(EduArticle::getDeleted, 0)
                .orderByDesc(EduArticle::getId);
        if (Integer.valueOf(0).equals(user.getScope())) {
            qw.eq(EduArticle::getState, 1);
        } else if (state != null) {
            qw.eq(EduArticle::getState, state);
        }
        return ApiResult.ok(articleMapper.selectList(qw));
    }

    @PostMapping("/articles")
    public ApiResult<EduArticle> createArticle(@Valid @RequestBody CreateArticleReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        EduArticle a = new EduArticle();
        a.setDepartmentId(user.getDepartmentId());
        a.setTopic(req.topic().trim());
        a.setTitle(req.title().trim());
        a.setBody(req.body().trim());
        a.setState(req.state() == null ? 0 : req.state());
        a.setDeleted(0);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        articleMapper.insert(a);

        auditService.record(user.getUserId(), "ARTICLE_CREATE", "t_article:" + a.getId(), req.title());
        return ApiResult.ok(a);
    }

    @PutMapping("/articles/{id}")
    public ApiResult<EduArticle> updateArticle(@PathVariable Long id, @Valid @RequestBody CreateArticleReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        EduArticle a = articleMapper.selectById(id);
        if (a == null) throw new BizException(40409, HttpStatus.NOT_FOUND, "宣教资料不存在");
        a.setTopic(req.topic().trim());
        a.setTitle(req.title().trim());
        a.setBody(req.body().trim());
        if (req.state() != null) a.setState(req.state());
        a.setUpdatedAt(LocalDateTime.now());
        articleMapper.updateById(a);

        auditService.record(user.getUserId(), "ARTICLE_UPDATE", "t_article:" + id, req.title());
        return ApiResult.ok(a);
    }

    @PutMapping("/articles/{id}/state")
    public ApiResult<EduArticle> updateArticleState(@PathVariable Long id, @Valid @RequestBody StateReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        EduArticle a = articleMapper.selectById(id);
        if (a == null) throw new BizException(40409, HttpStatus.NOT_FOUND, "宣教资料不存在");
        a.setState(req.state());
        a.setUpdatedAt(LocalDateTime.now());
        articleMapper.updateById(a);
        auditService.record(user.getUserId(), "ARTICLE_STATE", "t_article:" + id, "state=" + req.state());
        return ApiResult.ok(a);
    }

    @GetMapping("/pushes")
    public ApiResult<List<EduPush>> listPushes(@RequestParam(required = false) Long patientId) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(user.getScope())) {
            if (user.getPatientId() == null) return ApiResult.ok(List.of());
            return ApiResult.ok(pushMapper.selectList(new LambdaQueryWrapper<EduPush>()
                    .eq(EduPush::getPatientId, user.getPatientId()).orderByDesc(EduPush::getId)));
        }
        LambdaQueryWrapper<EduPush> qw = new LambdaQueryWrapper<EduPush>().orderByDesc(EduPush::getId);
        if (patientId != null) {
            Patient p = patientMapper.selectById(patientId);
            dataScopeService.assertCanAccessPatient(user, p);
            qw.eq(EduPush::getPatientId, patientId);
        }
        return ApiResult.ok(pushMapper.selectList(qw));
    }

    @PostMapping("/pushes")
    public ApiResult<EduPush> pushArticle(@Valid @RequestBody PushArticleReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (user.getStaffId() == null) {
            throw new BizException(40315, HttpStatus.FORBIDDEN, "仅医护或管理员可向患者定向推送宣教资料");
        }
        Patient p = patientMapper.selectById(req.patientId());
        if (p == null) throw new BizException(40403, HttpStatus.NOT_FOUND, "患者档案不存在");
        dataScopeService.assertCanAccessPatient(user, p);

        LocalDateTime now = LocalDateTime.now();
        EduPush push = new EduPush();
        push.setArticleId(req.articleId());
        push.setStaffId(user.getStaffId());
        push.setPatientId(p.getId());
        push.setCreatedAt(now);
        push.setUpdatedAt(now);
        pushMapper.insert(push);

        auditService.record(user.getUserId(), "ARTICLE_PUSH", "t_push:" + push.getId(),
                "articleId=" + req.articleId() + ",patientId=" + p.getId());
        return ApiResult.ok(push);
    }

    @PutMapping("/pushes/{id}/read")
    public ApiResult<EduPush> markPushRead(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        EduPush push = pushMapper.selectById(id);
        if (push == null) throw new BizException(40410, HttpStatus.NOT_FOUND, "推送记录不存在");
        if (Integer.valueOf(0).equals(user.getScope()) && !push.getPatientId().equals(user.getPatientId())) {
            throw new BizException(40316, HttpStatus.FORBIDDEN, "仅可标记本人的宣教推送为已读");
        }
        if (push.getReadAt() == null) {
            push.setReadAt(LocalDateTime.now());
            push.setUpdatedAt(LocalDateTime.now());
            pushMapper.updateById(push);
        }
        return ApiResult.ok(push);
    }

    // ==================== AI 知识库版本与切片构建（课次 13-14） ====================
    @GetMapping("/knowledge")
    public ApiResult<List<Map<String, Object>>> listKnowledge() {
        LoginUser user = dataScopeService.requireCurrentUser();
        List<KnowledgeVersion> versions = knowledgeMapper.selectList(new LambdaQueryWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getDepartmentId, user.getDepartmentId())
                .orderByDesc(KnowledgeVersion::getId));
        Map<Long, EduArticle> artMap = new HashMap<>();
        articleMapper.selectList(null).forEach(a -> artMap.put(a.getId(), a));

        List<Map<String, Object>> result = new ArrayList<>();
        for (KnowledgeVersion kv : versions) {
            List<KnowledgeSource> sources = sourceMapper.selectList(new LambdaQueryWrapper<KnowledgeSource>()
                    .eq(KnowledgeSource::getKnowledgeId, kv.getId()).orderByAsc(KnowledgeSource::getId));
            List<Map<String, Object>> srcViews = sources.stream().map(s -> {
                EduArticle art = artMap.get(s.getArticleId());
                Map<String, Object> sm = new LinkedHashMap<>();
                sm.put("id", s.getId());
                sm.put("articleId", s.getArticleId());
                sm.put("title", art != null ? art.getTitle() : "宣教资料 #" + s.getArticleId());
                sm.put("topic", art != null ? art.getTopic() : "造口护理");
                sm.put("snapshot", s.getSnapshot());
                return sm;
            }).toList();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", kv.getId());
            row.put("version", kv.getVersion());
            row.put("review", kv.getReview());
            row.put("status", kv.getStatus());
            row.put("createdAt", kv.getCreatedAt());
            row.put("updatedAt", kv.getUpdatedAt());
            row.put("sources", srcViews);
            result.add(row);
        }
        return ApiResult.ok(result);
    }

    @PostMapping("/knowledge")
    @Transactional
    public ApiResult<Map<String, Object>> createKnowledge(@Valid @RequestBody CreateKnowledgeReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        // 停用同科室旧启用版本，确保始终单一版本生效
        knowledgeMapper.update(null, new LambdaUpdateWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getDepartmentId, user.getDepartmentId())
                .eq(KnowledgeVersion::getStatus, 1)
                .set(KnowledgeVersion::getStatus, 0)
                .set(KnowledgeVersion::getUpdatedAt, now));

        KnowledgeVersion kv = new KnowledgeVersion();
        kv.setDepartmentId(user.getDepartmentId());
        kv.setReviewerId(user.getUserId());
        kv.setVersion(req.version().trim());
        kv.setReview(req.review().trim());
        kv.setStatus(1);
        kv.setCreatedAt(now);
        kv.setUpdatedAt(now);
        knowledgeMapper.insert(kv);

        List<Long> artIds = req.articleIds();
        if (artIds == null || artIds.isEmpty()) {
            artIds = articleMapper.selectList(new LambdaQueryWrapper<EduArticle>()
                            .eq(EduArticle::getDepartmentId, user.getDepartmentId())
                            .eq(EduArticle::getDeleted, 0))
                    .stream().map(EduArticle::getId).toList();
        }
        int sliceCount = 0;
        for (Long artId : new LinkedHashSet<>(artIds)) {
            EduArticle art = articleMapper.selectById(artId);
            if (art == null) continue;
            String customSnap = req.snapshotOverrides() != null ? req.snapshotOverrides().get(String.valueOf(artId)) : null;
            KnowledgeSource src = new KnowledgeSource();
            src.setKnowledgeId(kv.getId());
            src.setArticleId(artId);
            src.setSnapshot((customSnap != null && !customSnap.isBlank()) ? customSnap.trim() : art.getBody());
            src.setCreatedAt(now);
            src.setUpdatedAt(now);
            sourceMapper.insert(src);
            sliceCount++;
        }

        auditService.record(user.getUserId(), "KNOWLEDGE_PUBLISH", "t_knowledge:" + kv.getId(),
                req.version() + ",slices=" + sliceCount);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id", kv.getId());
        resp.put("version", kv.getVersion());
        resp.put("review", kv.getReview());
        resp.put("status", kv.getStatus());
        resp.put("sliceCount", sliceCount);
        return ApiResult.ok(resp);
    }

    @PutMapping("/knowledge/{id}/activate")
    @Transactional
    public ApiResult<KnowledgeVersion> activateKnowledge(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        KnowledgeVersion kv = knowledgeMapper.selectById(id);
        if (kv == null) throw new BizException(40423, HttpStatus.NOT_FOUND, "知识库版本不存在");
        LocalDateTime now = LocalDateTime.now();
        knowledgeMapper.update(null, new LambdaUpdateWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getDepartmentId, user.getDepartmentId())
                .set(KnowledgeVersion::getStatus, 0)
                .set(KnowledgeVersion::getUpdatedAt, now));
        kv.setStatus(1);
        kv.setUpdatedAt(now);
        knowledgeMapper.updateById(kv);

        auditService.record(user.getUserId(), "KNOWLEDGE_ACTIVATE", "t_knowledge:" + id, kv.getVersion());
        return ApiResult.ok(kv);
    }

    // ==================== AI 提示词版本管理与回滚（课次 13-14） ====================
    @GetMapping("/prompts")
    public ApiResult<List<AiPrompt>> listPrompts() {
        LoginUser user = dataScopeService.requireCurrentUser();
        return ApiResult.ok(promptMapper.selectList(new LambdaQueryWrapper<AiPrompt>()
                .eq(AiPrompt::getDepartmentId, user.getDepartmentId())
                .orderByDesc(AiPrompt::getId)));
    }

    @PostMapping("/prompts")
    @Transactional
    public ApiResult<AiPrompt> createPrompt(@Valid @RequestBody CreatePromptReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        promptMapper.update(null, new LambdaUpdateWrapper<AiPrompt>()
                .eq(AiPrompt::getDepartmentId, user.getDepartmentId())
                .eq(AiPrompt::getStatus, 1)
                .set(AiPrompt::getStatus, 0)
                .set(AiPrompt::getUpdatedAt, now));

        AiPrompt p = new AiPrompt();
        p.setDepartmentId(user.getDepartmentId());
        p.setVersion(req.version().trim());
        p.setBody(req.body().trim());
        p.setStatus(1);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        promptMapper.insert(p);

        auditService.record(user.getUserId(), "PROMPT_PUBLISH", "t_prompt:" + p.getId(), req.version());
        return ApiResult.ok(p);
    }

    @PutMapping("/prompts/{id}/activate")
    @Transactional
    public ApiResult<AiPrompt> activatePrompt(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        AiPrompt p = promptMapper.selectById(id);
        if (p == null) throw new BizException(40424, HttpStatus.NOT_FOUND, "提示词版本不存在");
        LocalDateTime now = LocalDateTime.now();
        promptMapper.update(null, new LambdaUpdateWrapper<AiPrompt>()
                .eq(AiPrompt::getDepartmentId, user.getDepartmentId())
                .set(AiPrompt::getStatus, 0)
                .set(AiPrompt::getUpdatedAt, now));
        p.setStatus(1);
        p.setUpdatedAt(now);
        promptMapper.updateById(p);

        auditService.record(user.getUserId(), "PROMPT_ACTIVATE", "t_prompt:" + id, p.getVersion());
        return ApiResult.ok(p);
    }

    // ==================== 人工咨询工单全生命周期 ====================
    @GetMapping("/tickets")
    public ApiResult<List<ConsultTicket>> listTickets() {
        LoginUser user = dataScopeService.requireCurrentUser();
        if (Integer.valueOf(0).equals(user.getScope())) {
            if (user.getPatientId() == null) return ApiResult.ok(List.of());
            return ApiResult.ok(ticketMapper.selectList(new LambdaQueryWrapper<ConsultTicket>()
                    .eq(ConsultTicket::getPatientId, user.getPatientId()).orderByDesc(ConsultTicket::getId)));
        }
        if (Integer.valueOf(1).equals(user.getScope())) {
            return ApiResult.ok(ticketMapper.selectList(new LambdaQueryWrapper<ConsultTicket>()
                    .eq(ConsultTicket::getStaffId, user.getStaffId()).orderByDesc(ConsultTicket::getId)));
        }
        return ApiResult.ok(ticketMapper.selectList(new LambdaQueryWrapper<ConsultTicket>()
                .orderByDesc(ConsultTicket::getId)));
    }

    @PostMapping("/tickets")
    public ApiResult<ConsultTicket> createTicket(@Valid @RequestBody CreateTicketReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        Long patientId = Integer.valueOf(0).equals(user.getScope()) ? user.getPatientId() : req.patientId();
        if (patientId == null) {
            throw new BizException(40015, HttpStatus.BAD_REQUEST, "患者ID不能为空");
        }
        Binding binding = bindingMapper.selectOne(new LambdaQueryWrapper<Binding>()
                .eq(Binding::getPatientId, patientId)
                .eq(Binding::getActiveSlot, 1)
                .last("LIMIT 1"));
        if (binding == null) {
            throw new BizException(40016, HttpStatus.BAD_REQUEST, "当前患者尚未绑定主管医护，无法发起人工咨询");
        }

        LocalDateTime now = LocalDateTime.now();
        ConsultTicket t = new ConsultTicket();
        t.setPatientId(patientId);
        t.setStaffId(binding.getStaffId());
        t.setQuestionId(req.questionId());
        t.setContent(req.content());
        t.setState(0);
        t.setTransferLog("[]");
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        ticketMapper.insert(t);

        auditService.record(user.getUserId(), "TICKET_CREATE", "t_ticket:" + t.getId(),
                "staffId=" + binding.getStaffId());
        return ApiResult.ok(t);
    }

    @PutMapping("/tickets/{id}/accept")
    public ApiResult<ConsultTicket> acceptTicket(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        ConsultTicket t = requireTicketAccess(user, id);
        if (!Integer.valueOf(0).equals(t.getState())) {
            throw new BizException(40908, HttpStatus.CONFLICT, "工单当前不是待受理状态");
        }
        LocalDateTime now = LocalDateTime.now();
        t.setState(1);
        t.setAcceptedAt(now);
        t.setUpdatedAt(now);
        ticketMapper.updateById(t);
        auditService.record(user.getUserId(), "TICKET_ACCEPT", "t_ticket:" + id, "accepted");
        return ApiResult.ok(t);
    }

    @PutMapping("/tickets/{id}/reply")
    public ApiResult<ConsultTicket> replyTicket(@PathVariable Long id, @Valid @RequestBody ReplyTicketReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        ConsultTicket t = requireTicketAccess(user, id);
        LocalDateTime now = LocalDateTime.now();
        if (t.getAcceptedAt() == null) t.setAcceptedAt(now);
        t.setState(2);
        t.setReply(req.reply());
        t.setRepliedAt(now);
        t.setUpdatedAt(now);
        ticketMapper.updateById(t);
        auditService.record(user.getUserId(), "TICKET_REPLY", "t_ticket:" + id, "replied");
        return ApiResult.ok(t);
    }

    @PutMapping("/tickets/{id}/close")
    public ApiResult<ConsultTicket> closeTicket(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        ConsultTicket t = requireTicketAccess(user, id);
        LocalDateTime now = LocalDateTime.now();
        t.setState(3);
        t.setClosedAt(now);
        t.setUpdatedAt(now);
        ticketMapper.updateById(t);
        auditService.record(user.getUserId(), "TICKET_CLOSE", "t_ticket:" + id, "closed");
        return ApiResult.ok(t);
    }

    @PutMapping("/tickets/{id}/transfer")
    public ApiResult<ConsultTicket> transferTicket(@PathVariable Long id, @Valid @RequestBody TransferTicketReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        ConsultTicket t = ticketMapper.selectById(id);
        if (t == null) throw new BizException(40411, HttpStatus.NOT_FOUND, "咨询工单不存在");
        Long fromStaff = t.getStaffId();
        LocalDateTime now = LocalDateTime.now();

        List<Map<String, Object>> logs = new ArrayList<>();
        try {
            if (t.getTransferLog() != null && !t.getTransferLog().isBlank()) {
                logs = objectMapper.readValue(t.getTransferLog(), new TypeReference<>() {});
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("fromStaffId", fromStaff);
            entry.put("toStaffId", req.targetStaffId());
            entry.put("operatorId", user.getUserId());
            entry.put("reason", req.reason());
            entry.put("time", now.toString());
            logs.add(entry);
            t.setTransferLog(objectMapper.writeValueAsString(logs));
        } catch (Exception ignored) {}

        t.setStaffId(req.targetStaffId());
        t.setUpdatedAt(now);
        ticketMapper.updateById(t);
        auditService.record(user.getUserId(), "TICKET_TRANSFER", "t_ticket:" + id,
                "from=" + fromStaff + ",to=" + req.targetStaffId());
        return ApiResult.ok(t);
    }

    private ConsultTicket requireTicketAccess(LoginUser user, Long id) {
        ConsultTicket t = ticketMapper.selectById(id);
        if (t == null) throw new BizException(40411, HttpStatus.NOT_FOUND, "咨询工单不存在");
        if (Integer.valueOf(2).equals(user.getScope())) return t;
        if (Integer.valueOf(1).equals(user.getScope()) && t.getStaffId().equals(user.getStaffId())) return t;
        if (Integer.valueOf(0).equals(user.getScope()) && t.getPatientId().equals(user.getPatientId())) return t;
        throw new BizException(40317, HttpStatus.FORBIDDEN, "无权操作该咨询工单");
    }

    public record CreateArticleReq(
            @NotBlank(message = "主题不能为空") String topic,
            @NotBlank(message = "标题不能为空") String title,
            @NotBlank(message = "正文不能为空") String body,
            Integer state
    ) {}

    public record StateReq(@NotNull(message = "目标状态不能为空") Integer state) {}

    public record PushArticleReq(
            @NotNull(message = "宣教资料ID不能为空") Long articleId,
            @NotNull(message = "患者ID不能为空") Long patientId
    ) {}

    public record CreateKnowledgeReq(
            @NotBlank(message = "版本号不能为空") String version,
            @NotBlank(message = "复核意见不能为空") String review,
            List<Long> articleIds,
            Map<String, String> snapshotOverrides
    ) {}

    public record CreatePromptReq(
            @NotBlank(message = "版本号不能为空") String version,
            @NotBlank(message = "提示词正文不能为空") String body
    ) {}

    public record CreateTicketReq(
            Long patientId,
            Long questionId,
            @NotBlank(message = "咨询内容不能为空") String content
    ) {}

    public record ReplyTicketReq(@NotBlank(message = "答复内容不能为空") String reply) {}

    public record TransferTicketReq(
            @NotNull(message = "目标医护ID不能为空") Long targetStaffId,
            @NotBlank(message = "转派原因不能为空") String reason
    ) {}
}
