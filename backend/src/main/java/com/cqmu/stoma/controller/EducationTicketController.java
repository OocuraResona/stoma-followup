package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 宣教资料、推送阅读、AI 知识库/提示词配置与居家人工咨询工单全生命周期接口：
 * - IF-08~10 / IF-40~41 / IF-60~63: 宣教资料发布撤回、定向推送与患者阅读回执
 * - IF-64~67: AI 知识库版本与提示词配置
 * - IF-12~15 / IF-42~43: 人工咨询工单（提交 -> 受理 -> 答复 -> 结束 / 超时转派）
 */
@RestController
@RequestMapping("/api/v1")
public class EducationTicketController {
    private final EduArticleMapper articleMapper;
    private final EduPushMapper pushMapper;
    private final KnowledgeVersionMapper knowledgeMapper;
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
        this.promptMapper = promptMapper;
        this.ticketMapper = ticketMapper;
        this.patientMapper = patientMapper;
        this.bindingMapper = bindingMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/articles")
    public ApiResult<List<EduArticle>> listArticles(@RequestParam(required = false) Integer state) {
        LoginUser user = dataScopeService.requireCurrentUser();
        LambdaQueryWrapper<EduArticle> qw = new LambdaQueryWrapper<EduArticle>()
                .eq(EduArticle::getDepartmentId, user.getDepartmentId())
                .eq(EduArticle::getDeleted, 0)
                .orderByDesc(EduArticle::getId);
        if (Integer.valueOf(0).equals(user.getScope())) {
            qw.eq(EduArticle::getState, 1); // 患者端只看已发布资料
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
        a.setTopic(req.topic());
        a.setTitle(req.title());
        a.setBody(req.body());
        a.setState(req.state() == null ? 0 : req.state());
        a.setDeleted(0);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        articleMapper.insert(a);

        auditService.record(user.getUserId(), "ARTICLE_CREATE", "t_article:" + a.getId(), req.title());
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
            throw new BizException(40315, HttpStatus.FORBIDDEN, "仅医护可向患者定向推送宣教资料");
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

    @GetMapping("/knowledge")
    public ApiResult<List<KnowledgeVersion>> listKnowledge() {
        LoginUser user = dataScopeService.requireCurrentUser();
        return ApiResult.ok(knowledgeMapper.selectList(new LambdaQueryWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getDepartmentId, user.getDepartmentId())
                .orderByDesc(KnowledgeVersion::getId)));
    }

    @PostMapping("/knowledge")
    public ApiResult<KnowledgeVersion> createKnowledge(@Valid @RequestBody CreateKnowledgeReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        KnowledgeVersion kv = new KnowledgeVersion();
        kv.setDepartmentId(user.getDepartmentId());
        kv.setReviewerId(user.getUserId());
        kv.setVersion(req.version());
        kv.setReview(req.review());
        kv.setStatus(1);
        kv.setCreatedAt(now);
        kv.setUpdatedAt(now);
        knowledgeMapper.insert(kv);

        auditService.record(user.getUserId(), "KNOWLEDGE_PUBLISH", "t_knowledge:" + kv.getId(), req.version());
        return ApiResult.ok(kv);
    }

    @GetMapping("/prompts")
    public ApiResult<List<AiPrompt>> listPrompts() {
        LoginUser user = dataScopeService.requireCurrentUser();
        return ApiResult.ok(promptMapper.selectList(new LambdaQueryWrapper<AiPrompt>()
                .eq(AiPrompt::getDepartmentId, user.getDepartmentId())
                .orderByDesc(AiPrompt::getId)));
    }

    @PostMapping("/prompts")
    public ApiResult<AiPrompt> createPrompt(@Valid @RequestBody CreatePromptReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        LocalDateTime now = LocalDateTime.now();
        AiPrompt p = new AiPrompt();
        p.setDepartmentId(user.getDepartmentId());
        p.setVersion(req.version());
        p.setBody(req.body());
        p.setStatus(1);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        promptMapper.insert(p);

        auditService.record(user.getUserId(), "PROMPT_PUBLISH", "t_prompt:" + p.getId(), req.version());
        return ApiResult.ok(p);
    }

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
        t.setState(0); // 待受理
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
            @NotBlank(message = "复核意见不能为空") String review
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
