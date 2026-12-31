# AGENTS.md — 项目级 AI Agent 开发约束规范

> 项目：重医附一院肠外科造口术后随访系统（`stoma-followup`）  
> 适用范围：所有在本仓库内执行需求理解、架构设计、代码生成、数据库变更、测试与部署的 AI Agent（Antigravity / Codex / 其他编码代理）  
> 作用：作为 `Spec-Driven`（规范驱动开发）的项目级硬约束基准，与《需求规格说明书》《系统设计说明书》（61 页定稿版）及《项目进度计划表》保持 100% 一致。

---

## 一、核心架构与设计基线（不可随意突破）

1. **单院单科室试点**
   - 仅面向**重庆医科大学附属第一医院（重医附一院）肠外科**部署。
   - **禁止**新增多院层级或 `t_hospital` 表；组织结构起点固定为 `t_department`（`UQ: name`）。
2. **规模与编号对齐**
   - **数据库**：固定 **35 张 MySQL 8.0+ 数据表**（详见 `db/init.sql`）。变更字段时优先保持 35 表总数不变，并在 `db/patch_demo_data.sql` 提供增量补丁。
   - **前端页面**：固定 **38 个页面（`P-01`–`P-38`）**。
   - **后端接口**：统一前缀 `/api/v1/**`，统一响应体 `{ "code": 0, "message": "ok", "data": {}, "requestId": "R..." }`。
3. **固定技术栈**
   - **患者端 H5**：`Vue 3 + Vant 4`（微信浏览器适配，支持 150% 适老化大字号切换）。
   - **医护端与管理端 Web**：`Vue 3 + Element Plus 2.x`（共用 `frontend/` 工程，按角色动态过滤菜单）。
   - **后端**：`JDK 17+ / Spring Boot 3.3.5 / Spring Security (JWT + BCrypt) / MyBatis-Plus 3.5.9 / Spring Task / MySQL 8.0+`。
   - **大模型适配**：DeepSeek Chat Completions API（必须带 RAG 知识切片检索、10s 超时熔断与离线知识库安全降级）。

---

## 二、安全与隐私硬约束（P0 红线）

1. **严禁密钥与本地密码入库 Git**
   - 数据库密码、JWT 生产密钥、`DEEPSEEK_API_KEY` 等敏感信息**只允许**通过环境变量或被 `.gitignore` 忽略的 `backend/src/main/resources/application-local.yml` 注入。
   - 提交前必须确认未暂存 `application-local.yml`、`.env`、`target/`、`dist/`。
2. **密码、令牌与绑定码保护**
   - 账号密码必须使用 `BCryptPasswordEncoder(10)` 加盐散列存储。
   - JWT 令牌与 24h 一次性绑定码在数据库（`t_session`、`t_bind_code`）中**仅存 SHA-256 摘要**；用户退出或管理员停用/重置密码时必须立即注销 `t_session`。
   - 登录连续失败 5 次自动锁定账号 15 分钟。
3. **患者隐私加密与脱敏**
   - 患者手机号、家属电话落库必须经 `CryptoUtil.encryptAesGcm` 加密（随机 12 字节 IV）；接口返回列表前必须经 `CryptoUtil.maskPhone` 脱敏为 `139****2233`。
4. **防越权数据范围隔离（`DataScopeService`）**
   - `scope=0`（患者）：仅可访问本人档案。
   - `scope=1`（医护）：仅可访问当前有效主管绑定（`t_binding.active_slot=1`）、未绑定时的本人建档患者、或未过期有效的管理员限时专项授权（`t_patient_grant`）患者。
   - `scope=2`（科室负责人/管理员）：可访问本科室全部档案。

---

## 三、临床与业务规则约束

1. **随访计划幂等与重排保护**
   - 基于出院日期按 `(surgery_id, offset_days)` **幂等**生成 `D0 / +7 / +30 / +90 / +180` 五次随访计划。
   - 更正出院日期时，**已完成随访（`state = 2`）必须严格锁定保留历史**，仅重排未完成计划并记录 `adjust_reason`。
2. **临床量表独立计分**
   - `01 出院前评估` 与 `05 原发病监测` 为定性评估/预警表，`scores` 必须为 `null`（不算分）。
   - `02 自我护理`、`03 心理社会`、`04 健康教育` 仅允许同表分维度独立计分，**严禁跨量表累加总分**。
3. **AI 问答医疗安全双保险**
   - 收到提问**优先**过急症红线关键词库（如`造口发黑`、`大出血`、`剧烈腹痛`、`晕厥`等）；命中立即硬阻断外部模型并提示拨打 120 急诊就医。
   - 未配置 `DEEPSEEK_API_KEY` 或外部 API 超过 10 秒超时/异常时，必须自动降级至已审核知识库切片（`t_knowledge` + `t_source`）作答，并附临床免责声明。
4. **审计留痕**
   - 关键写操作（登录、锁号、改权、专项授权、建档、排期变更、量表/问卷/知识库/提示词变更、工单转派）均须通过 `AuditService` 写入 `t_audit`（合法 JSON `detail`）。

---

## 四、前端双模运行约束

- 本地开发（`localhost` / `127.0.0.1`）且启动 Spring Boot `8080` 后，前端通过 `frontend/src/api/client.js` 与 Vite `/api` 代理直连真实后端并落库 MySQL。
- GitHub Pages 静态部署环境下，自动回退 Pinia + `localStorage` 演示数据层，确保无后端时依然零报错可交互。
- 多 Tab 共用同一组件路由时，**必须**使用 `watch(() => props.tab, loadTab, { immediate: true })`，避免路由复用导致不重新拉取数据。

---

## 五、变更与验收流程（Definition of Done）

1. **后端改动**：必须运行 `mvn test`，保证 `CoreRulesTest`（安全与算法单测）及 `EndToEndFlowTest`（35 表全链路端到端集成测试）**全部通过（0 Failure, 0 Error）**。
2. **前端改动**：必须运行 `npm run build` 零报错；涉及页面交互/联调改动时，尽可能在真实浏览器中核查零 HTTP 4xx/5xx 报错。
3. **真实性规范**：严格区分“已实测通过”“部分验证”与“未验证范围”，禁止虚报测试结果或伪造运行截图。
4. **提交前安全自检**：确认 `git status` 不包含任何本地密码、密钥或编译产物后再 `commit` 与 `push`。
