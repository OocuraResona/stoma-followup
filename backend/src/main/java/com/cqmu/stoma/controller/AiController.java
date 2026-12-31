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
 * 【AI 智能问答与大模型治理控制器】（对应课次 13–14 压轴功能！）
 * 所有接口地址都以 /api/v1/ai 开头，包含 6 个具体接口：
 * 1. GET  /api/v1/ai/config           → 管理员读取当前大模型参数（模型名、温度、超时秒数、急症词库）
 * 2. PUT  /api/v1/ai/config           → 管理员修改大模型参数并记入审计日志
 * 3. POST /api/v1/ai/test-connection  → 管理员一键测试大模型 API 连通性与降级兜底状态
 * 4. POST /api/v1/ai/debug            → 管理端 P-34 右侧「在线 RAG 调试沙盒」（返回命中切片、相关度、耗时与急症拦截）
 * 5. GET  /api/v1/ai/questions        → 查询 AI 问答历史记录（患者只看自己的）
 * 6. POST /api/v1/ai/questions        → 患者端 P-06 正式提问并把问答记录落库 t_question
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {
    /** 真正负责急症词拦截、RAG 检索和调用 DeepSeek API 的适配引擎 */
    private final AiAdapterService aiAdapterService;
    private final AiQuestionMapper questionMapper;        // 操作 t_question（问答记录表）
    private final KnowledgeVersionMapper knowledgeMapper; // 操作 t_knowledge（知识库版本表）
    private final KnowledgeSourceMapper sourceMapper;     // 操作 t_source（知识库切片快照表）
    private final EduArticleMapper articleMapper;         // 操作 t_article（宣教资料表）
    private final AiPromptMapper promptMapper;            // 操作 t_prompt（提示词版本表）
    private final BindingMapper bindingMapper;          // 操作 t_binding（主管医护绑定表）
    private final ConsultTicketMapper ticketMapper;     // 操作 t_ticket（人工咨询工单表）
    private final NoticeRecordMapper noticeMapper;      // 操作 t_notice（告警通知表）
    private final StaffMapper staffMapper;              // 操作 t_staff（医护档案表）
    private final RoleMapper roleMapper;                // 操作 t_role（角色表）
    private final UserMapper userMapper;                // 操作 t_user（账号表）
    private final DataScopeService dataScopeService;      // 权限守卫
    private final AuditService auditService;              // 操作审计日志

    public AiController(
            AiAdapterService aiAdapterService,
            AiQuestionMapper questionMapper,
            KnowledgeVersionMapper knowledgeMapper,
            KnowledgeSourceMapper sourceMapper,
            EduArticleMapper articleMapper,
            AiPromptMapper promptMapper,
            BindingMapper bindingMapper,
            ConsultTicketMapper ticketMapper,
            NoticeRecordMapper noticeMapper,
            StaffMapper staffMapper,
            RoleMapper roleMapper,
            UserMapper userMapper,
            DataScopeService dataScopeService,
            AuditService auditService) {
        this.aiAdapterService = aiAdapterService;
        this.questionMapper = questionMapper;
        this.knowledgeMapper = knowledgeMapper;
        this.sourceMapper = sourceMapper;
        this.articleMapper = articleMapper;
        this.promptMapper = promptMapper;
        this.bindingMapper = bindingMapper;
        this.ticketMapper = ticketMapper;
        this.noticeMapper = noticeMapper;
        this.staffMapper = staffMapper;
        this.roleMapper = roleMapper;
        this.userMapper = userMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
    }

    /** 【接口 1】管理员查询当前大模型配置 */
    @GetMapping("/config")
    public ApiResult<Map<String, Object>> getConfig() {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current); // 仅允许管理员（scope=2）查看
        return ApiResult.ok(toConfigView(aiAdapterService.getConfig()));
    }

    /** 【接口 2】管理员保存大模型配置（模型型号、温度、超时熔断、策略、急症红线词库） */
    @PutMapping("/config")
    public ApiResult<Map<String, Object>> updateConfig(@RequestBody UpdateConfigReq req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        AiAdapterService.RuntimeConfig updated = aiAdapterService.updateConfig(
                req.provider(), req.model(), req.temperature(), req.timeoutSeconds(), req.strategy(), req.emergencyKeywords());
        // 记录审计日志，方便追溯是谁什么时候改了模型参数
        auditService.record(current.getUserId(), "AI_CONFIG_UPDATE", "ai:config",
                "model=" + updated.model() + ",temp=" + updated.temperature() + ",strategy=" + updated.strategy());
        return ApiResult.ok(toConfigView(updated));
    }

    /** 【接口 3】管理员点击“连通性测试”按钮时调用 */
    @PostMapping("/test-connection")
    public ApiResult<Map<String, Object>> testConnection() {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);
        return ApiResult.ok(aiAdapterService.testConnection());
    }

    /**
     * 【接口 4】管理端 P-34 在线 RAG 调试沙盒
     * 支持传入 promptOverride（左侧草稿提示词），不正式发布也能先测试对比回答效果
     */
    @PostMapping("/debug")
    public ApiResult<Map<String, Object>> debugRag(@Valid @RequestBody DebugRequest req) {
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        // 第 1 步：找到当前处于启用状态的知识库版本和提示词版本
        KnowledgeVersion activeKb = findActiveKnowledge(current.getDepartmentId());
        AiPrompt activePrompt = findActivePrompt(current.getDepartmentId());
        // 第 2 步：加载该知识库下的所有已审核切片（t_source）
        List<AiAdapterService.SourceDoc> docs = loadSourceDocs(activeKb);

        // 第 3 步：如果前端传了草稿提示词就优先用草稿，否则用当前正式启用的提示词
        String promptToUse = (req.promptOverride() != null && !req.promptOverride().isBlank())
                ? req.promptOverride()
                : (activePrompt != null ? activePrompt.getBody() : null);
        // 第 4 步：交给 AiAdapterService 执行急症词拦截 + RAG 检索 + 大模型/降级回答
        AiAdapterService.AiReply reply = aiAdapterService.askWithContext(req.question(), promptToUse, docs);

        Map<String, Object> result = buildReplyMap(null, reply);
        result.put("usedKnowledgeVersion", activeKb != null ? activeKb.getVersion() : "NONE");
        result.put("usedPromptVersion", (req.promptOverride() != null && !req.promptOverride().isBlank())
                ? "草稿预览"
                : (activePrompt != null ? activePrompt.getVersion() : "DEFAULT"));
        return ApiResult.ok(result);
    }

    /** 【接口 5】查询 AI 问答历史（患者只能看自己的，管理员/医护可看本科室） */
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

    /**
     * 【接口 6】患者端正式发起 AI 提问
     * 与 /debug 的区别：这里会把提问、回答、命中的知识库版本 ID、提示词版本 ID 正式存进 t_question 表
     */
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

        // 如果是患者账号提问，就把记录持久化保存到 t_question 表，方便后续溯源和转人工咨询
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
            // mode 编码：0 模拟/降级知识库、1 大模型实答、3 急症拦截固定提示
            q.setMode(reply.emergency() ? 3 : (reply.fallback() ? 0 : 1));
            q.setCreatedAt(now);
            q.setUpdatedAt(now);
            questionMapper.insert(q);
            savedId = q.getId();
        }

        // 如果是急症红线预警：自动生成加急人工咨询工单 + 双端告警主管医护与科室管理员
        Long emergencyTicketId = null;
        int notifiedCount = 0;
        if (reply.emergency() && current.getPatientId() != null) {
            LocalDateTime now = LocalDateTime.now();
            Binding binding = bindingMapper.selectOne(new LambdaQueryWrapper<Binding>()
                    .eq(Binding::getPatientId, current.getPatientId())
                    .eq(Binding::getActiveSlot, 1)
                    .last("LIMIT 1"));
            Long targetStaffId = binding != null ? binding.getStaffId() : null;
            if (targetStaffId == null) {
                Staff fallback = staffMapper.selectOne(new LambdaQueryWrapper<Staff>()
                        .eq(Staff::getDepartmentId, current.getDepartmentId())
                        .eq(Staff::getStatus, 1)
                        .last("LIMIT 1"));
                targetStaffId = fallback != null ? fallback.getId() : 1L;
            }

            // 1. 自动创建【急症高危】加急人工咨询工单
            ConsultTicket ticket = new ConsultTicket();
            ticket.setPatientId(current.getPatientId());
            ticket.setStaffId(targetStaffId);
            ticket.setQuestionId(savedId);
            ticket.setContent("【急症高危·" + reply.matchedKeyword() + "】" + req.question());
            ticket.setState(0); // 待受理（置顶告警）
            ticket.setTransferLog("[]");
            ticket.setCreatedAt(now);
            ticket.setUpdatedAt(now);
            ticketMapper.insert(ticket);
            emergencyTicketId = ticket.getId();

            // 2. 通知主管医护账号
            Staff primaryStaff = staffMapper.selectById(targetStaffId);
            if (primaryStaff != null && primaryStaff.getUserId() != null) {
                sendEmergencyNotice(primaryStaff.getUserId(),
                        "EMERGENCY_TICKET:" + ticket.getId() + ":STAFF",
                        "【急症告警】患者触发高危关键词「" + reply.matchedKeyword() + "」，请立即电话联系患者或家属核实！工单 #" + ticket.getId(),
                        now);
                notifiedCount++;
            }

            // 3. 抄送本科室负责人/管理员账号（scope=2）
            Role adminRole = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                    .eq(Role::getScope, 2).last("LIMIT 1"));
            if (adminRole != null) {
                User adminUser = userMapper.selectOne(new LambdaQueryWrapper<User>()
                        .eq(User::getDepartmentId, current.getDepartmentId())
                        .eq(User::getRoleId, adminRole.getId())
                        .last("LIMIT 1"));
                if (adminUser != null && (primaryStaff == null || !adminUser.getId().equals(primaryStaff.getUserId()))) {
                    sendEmergencyNotice(adminUser.getId(),
                            "EMERGENCY_TICKET:" + ticket.getId() + ":ADMIN",
                            "【急症抄送】患者触发高危关键词「" + reply.matchedKeyword() + "」，已自动建加急工单 #" + ticket.getId() + "，请重点督办！",
                            now);
                    notifiedCount++;
                }
            }

            auditService.record(current.getUserId(), "EMERGENCY_ESCALATE",
                    "t_ticket:" + ticket.getId(),
                    "keyword=" + reply.matchedKeyword() + ",staffId=" + targetStaffId + ",notified=" + notifiedCount);
        }

        auditService.record(current.getUserId(), "AI_QUESTION",
                savedId != null ? "t_question:" + savedId : "ai:question",
                "mode=" + reply.mode() + ",emergency=" + reply.emergency());

        Map<String, Object> result = buildReplyMap(savedId, reply);
        result.put("emergencyTicketId", emergencyTicketId);
        result.put("notifiedCount", notifiedCount);
        return ApiResult.ok(result);
    }

    /** 辅助方法：幂等写入一条急症高优先级站内告警到 t_notice 表 */
    private void sendEmergencyNotice(Long userId, String eventRef, String body, LocalDateTime now) {
        Long exists = noticeMapper.selectCount(new LambdaQueryWrapper<NoticeRecord>()
                .eq(NoticeRecord::getUserId, userId)
                .eq(NoticeRecord::getEventRef, eventRef));
        if (exists != null && exists > 0) return;
        NoticeRecord notice = new NoticeRecord();
        notice.setUserId(userId);
        notice.setEventRef(eventRef);
        notice.setBody(body);
        notice.setState(1);
        notice.setRetries(0);
        notice.setCreatedAt(now);
        notice.setUpdatedAt(now);
        noticeMapper.insert(notice);
    }

    /** 辅助方法：查询本科室当前启用（status=1）的最新知识库版本 */
    private KnowledgeVersion findActiveKnowledge(Long deptId) {
        return knowledgeMapper.selectOne(new LambdaQueryWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getDepartmentId, deptId)
                .eq(KnowledgeVersion::getStatus, 1)
                .orderByDesc(KnowledgeVersion::getId)
                .last("LIMIT 1"));
    }

    /** 辅助方法：查询本科室当前启用（status=1）的最新提示词版本 */
    private AiPrompt findActivePrompt(Long deptId) {
        return promptMapper.selectOne(new LambdaQueryWrapper<AiPrompt>()
                .eq(AiPrompt::getDepartmentId, deptId)
                .eq(AiPrompt::getStatus, 1)
                .orderByDesc(AiPrompt::getId)
                .last("LIMIT 1"));
    }

    /** 辅助方法：把指定知识库版本下的所有 t_source 切片拼上对应的宣教标题，交给 RAG 检索引擎使用 */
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

    /** 辅助方法：把运行时配置转成返回给前端的 Map（注意：绝不把 API Key 明文返回给前端！） */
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

    /** 辅助方法：统一组装 AI 回复结果（供 /debug 和 /questions 复用） */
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

    public record AskRequest(@NotBlank(message = "咨询问题不能为空") String question, String threadNo) {}
    public record DebugRequest(@NotBlank(message = "测试问题不能为空") String question, String promptOverride) {}
    public record UpdateConfigReq(String provider, String model, Double temperature,
                                  Integer timeoutSeconds, String strategy, List<String> emergencyKeywords) {}
}
