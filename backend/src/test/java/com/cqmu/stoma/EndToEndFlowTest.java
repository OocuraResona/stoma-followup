package com.cqmu.stoma;

import com.cqmu.stoma.task.FollowupScheduler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 端到端全链路 Spring Boot 集成测试（加载完整 35 张表建库结构 + 脱敏演示数据 + 真实 JWT/RBAC/数据隔离/业务闭环）
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FollowupScheduler scheduler;

    private String loginAs(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }

    @Test
    void fullClinicalAndGovernanceWorkflowPassesEndToEnd() throws Exception {
        // 1. 公开健康检查
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));

        // 2. 三角色真实登录（验证 init.sql 中 BCrypt 散列）
        String adminToken = loginAs("admin", "123456");
        String wangToken = loginAs("nurse_wang", "123456");
        String chenToken = loginAs("nurse_chen", "123456");
        String liToken = loginAs("patient_li", "123456");

        // 3. 数据范围隔离验证：
        // - admin (scope=2) 看到本科室全部 3 位患者（且手机号已脱敏）
        // - nurse_wang (scope=1) 看到李明（主管）+ 周芳（未绑定本人建档），看不到赵强
        // - nurse_chen (scope=1) 看到赵强（主管）+ 李明（专项授权有效），看不到周芳
        // - patient_li (scope=0) 只看到李明本人
        mockMvc.perform(get("/api/v1/patients").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[0].phoneMasked", containsString("****")));

        mockMvc.perform(get("/api/v1/patients").header("Authorization", "Bearer " + wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));

        mockMvc.perform(get("/api/v1/patients").header("Authorization", "Bearer " + chenToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));

        mockMvc.perform(get("/api/v1/patients").header("Authorization", "Bearer " + liToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].name").value("李明"));

        // 4. 绑定码签发 -> 公开校验 -> 周芳首次扫码激活账号
        MvcResult issueRes = mockMvc.perform(post("/api/v1/bind-codes")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").isNotEmpty())
                .andReturn();
        String bindCode = objectMapper.readTree(issueRes.getResponse().getContentAsString())
                .path("data").path("code").asText();

        mockMvc.perform(get("/api/v1/bind-codes/verify").param("code", bindCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true));

        mockMvc.perform(post("/api/v1/bind-codes/activate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + bindCode + "\",\"patientName\":\"周芳\",\"phoneLast4\":\"6677\",\"username\":\"patient_zhou\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.patientId").value(2));

        // 5. 访前评估（v1 + 修订 v2）& 出院宣教
        mockMvc.perform(post("/api/v1/assessments")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":2,\"itemsJson\":\"{\\\"stoma\\\":\\\"红润\\\",\\\"selfCare\\\":\\\"合格\\\"}\",\"opinion\":\"具备出院条件\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));

        mockMvc.perform(post("/api/v1/assessments")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":2,\"itemsJson\":\"{\\\"stoma\\\":\\\"红润\\\",\\\"selfCare\\\":\\\"家属协助\\\"}\",\"opinion\":\"复核补充家属照护\",\"revisionReason\":\"出院前家属实操复核\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));

        mockMvc.perform(post("/api/v1/teachings")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":2,\"topic\":\"造口袋更换与防渗漏\",\"mastery\":\"独立掌握\"}"))
                .andExpect(status().isOk());

        // 6. 为周芳的手术（surgeryId=2）幂等生成 5 次随访计划，验证重复生成仍为 5 条，再更正出院日重排
        mockMvc.perform(post("/api/v1/plans/generate")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"surgeryId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(5)));

        mockMvc.perform(post("/api/v1/plans/generate")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"surgeryId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(5)));

        // 李明手术（surgeryId=1）已有 D0/+7 两项 state=2（已访），更正出院日必须锁定已访记录不变，仅重排未完成项
        mockMvc.perform(put("/api/v1/surgeries/1/discharge")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dischargeDate\":\"2026-11-21\",\"reason\":\"病案首页日期更正\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].planDate").value("2026-11-19")) // D0 已访锁定
                .andExpect(jsonPath("$.data[1].planDate").value("2026-11-26")) // +7 已访锁定
                .andExpect(jsonPath("$.data[4].planDate").value("2027-05-20")); // +180 未访重排

        // 7. 随访执行：记录已接通联系 -> 提交 02 定量量表（分维计分）+ 05 定性量表（scores=null）-> 提交逾期补录随访结果
        MvcResult attemptRes = mockMvc.perform(post("/api/v1/plans/3/attempts")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"methodId\":2,\"reached\":true}"))
                .andExpect(status().isOk())
                .andReturn();
        long attemptId = objectMapper.readTree(attemptRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 02 自我护理量表（定量）
        mockMvc.perform(post("/api/v1/scale-records")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\":" + attemptId + ",\"scaleId\":2,\"reason\":\"术后第1个月自护复评\",\"answersJson\":\"{\\\"A1\\\":3,\\\"A2\\\":4,\\\"B1\\\":3}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scores", containsString("操作技能")));

        // 05 原发病监测（定性表不算分 -> scores 为 null）
        mockMvc.perform(post("/api/v1/scale-records")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\":" + attemptId + ",\"scaleId\":5,\"reason\":\"原发病预警排查\",\"answersJson\":\"{\\\"M1\\\":true,\\\"M2\\\":false}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scores").value(nullValue()));

        // 逾期计划补录缺少原因必须被拒（400）
        mockMvc.perform(post("/api/v1/attempts/" + attemptId + "/result")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"process\":\"电话随访\",\"outcome\":\"造口状态良好\"}"))
                .andExpect(status().isBadRequest());

        // 补填补录原因后提交成功
        mockMvc.perform(post("/api/v1/attempts/" + attemptId + "/result")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"process\":\"电话随访指导底盘裁剪\",\"outcome\":\"皮肤发红明显消退\",\"lateReason\":\"患者此前外出复查改约\"}"))
                .andExpect(status().isOk());

        // 8. 居家 AI 问答（急症拦截 + 安全降级入库 t_question）与人工咨询工单全生命周期
        mockMvc.perform(post("/api/v1/ai/questions")
                        .header("Authorization", "Bearer " + liToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"造口发黑并伴剧烈腹痛怎么办\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emergency").value(true))
                .andExpect(jsonPath("$.data.questionId").isNumber());

        MvcResult ticketRes = mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + liToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"更换造口袋时边缘有点发红\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state").value(0))
                .andReturn();
        long ticketId = objectMapper.readTree(ticketRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/tickets/" + ticketId + "/accept").header("Authorization", "Bearer " + wangToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state").value(1));
        mockMvc.perform(put("/api/v1/tickets/" + ticketId + "/reply")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reply\":\"建议温水清洗后薄涂造口护肤粉，裁剪孔径比造口大1-2mm\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state").value(2));

        // 9. 公益活动报名与取消释名额、满意度问卷发放与一次性答卷、多版本康复报告
        mockMvc.perform(post("/api/v1/activities/1/signup").header("Authorization", "Bearer " + liToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(1));
        mockMvc.perform(post("/api/v1/activities/1/cancel").header("Authorization", "Bearer " + liToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(0));

        MvcResult invRes = mockMvc.perform(post("/api/v1/invitations")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"surveyId\":1,\"followupPlanId\":1}"))
                .andExpect(status().isOk())
                .andReturn();
        long invId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/invitations/" + invId + "/respond")
                        .header("Authorization", "Bearer " + liToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answersJson\":\"{\\\"Q1\\\":\\\"非常满意\\\",\\\"Q2\\\":\\\"护理指导很清晰\\\"}\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/surveys/1/stats").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.respondedCount").value(1));

        // 连续生成同截止日康复报告 -> version 递增为 1 和 2
        mockMvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"surgeryId\":1,\"cutoff\":\"2026-12-30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.doneCount").value(3));

        mockMvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + wangToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"surgeryId\":1,\"cutoff\":\"2026-12-30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));

        // 10. 课次 9-14 管理端专项闭环验证（用户管理、医护联建账号、患者完整档案含家属、量表/问卷题目编辑、随访计划/记录明细、大模型配置+知识库切片+RAG调试）
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()", greaterThanOrEqualTo(4)));

        // 新增医护必须事务内自动创建关联 t_user，不再触发 user_id NOT NULL 冲突
        mockMvc.perform(post("/api/v1/staff")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"staffNo\":\"CY1009\",\"name\":\"李梅\",\"title\":\"护师\",\"phone\":\"13883001009\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("nurse_cy1009"))
                .andExpect(jsonPath("$.data.userId").isNumber());

        // 患者完整档案（基本 + 家属 + 手术 + 随访计划）
        mockMvc.perform(get("/api/v1/patients/1/archive").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.patient.familyContact").value("李小红（女儿）"))
                .andExpect(jsonPath("$.data.surgeries", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.plans", hasSize(5)));

        // 管理端随访计划明细 & 随访记录明细 & 量表题目维护 & 问卷题目维护 & 活动报名名单
        mockMvc.perform(get("/api/v1/admin/followup-plans").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].taskName").isNotEmpty());

        mockMvc.perform(get("/api/v1/admin/followup-records").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));

        mockMvc.perform(put("/api/v1/scales/2")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/surveys/1")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/activities/1/registrations").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/activities/1/summary")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"summary\":\"活动圆满结束，患者满意度极高\"}"))
                .andExpect(status().isOk());

        // 课次 13-14：大模型配置、连通性检测、知识库切片构建、在线 RAG 调试台（检索命中切片 + 急症拦截）
        mockMvc.perform(put("/api/v1/ai/config")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"DeepSeek\",\"model\":\"deepseek-chat\",\"temperature\":0.2,\"timeoutSeconds\":10,\"strategy\":\"AUTO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.temperature").value(0.2));

        mockMvc.perform(post("/api/v1/ai/test-connection").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reachable").value(true));

        mockMvc.perform(post("/api/v1/knowledge")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":\"KB-v2.0\",\"review\":\"复核通过\",\"articleIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sliceCount").value(2));

        mockMvc.perform(post("/api/v1/ai/debug")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"造口底盘剪口留多大合适？\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emergency").value(false))
                .andExpect(jsonPath("$.data.usedKnowledgeVersion").value("KB-v2.0"))
                .andExpect(jsonPath("$.data.retrievedSources", hasSize(greaterThanOrEqualTo(1))));

        // 11. 调度器可正常执行且管理员可查询审计日志，注销后令牌立即失效（401）
        assertDoesNotThrow(() -> scheduler.refreshPlanStatesDaily());
        assertDoesNotThrow(() -> scheduler.scanOverdueTickets24h());

        mockMvc.perform(get("/api/v1/audits").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()", greaterThan(5)));

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + liToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/profile").header("Authorization", "Bearer " + liToken))
                .andExpect(status().isUnauthorized());
    }
}
