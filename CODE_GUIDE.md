# 《代码导读手册》—— 3 分钟看懂整个项目每个文件在干嘛

> 适用对象：重医附一院肠外科造口术后随访系统（`stoma-followup`）  
> 编写目的：用大白话讲清楚**每个文件夹、每个关键文件、每段核心代码**的作用，方便自己吃透代码，也方便老师抽查提问时直接照着指给老师看。

---

## 一、先看懂一张“请求旅行图”（最关键！）

当你在浏览器里点一个按钮（比如在 `P-12 患者档案总览` 点开“李明”的档案），请求是这样走完一圈的：

```text
浏览器界面（frontend/src/views/.../*.vue）
    ↓ 调用
API 封装层（frontend/src/api/client.js）自动带上 Authorization: Bearer <JWT>
    ↓ 通过 Vite 代理（/api → http://127.0.0.1:8080）
后端保安过滤器（JwtAuthFilter.java）验票 + 查 t_session 没退出没过期
    ↓ 放行
控制器（controller/*Controller.java）收参数 + 校验权限（DataScopeService）
    ↓ 调用
业务层（service/*.java 或 adapter/AiAdapterService.java）执行真正业务逻辑
    ↓ 调用
数据访问层（mapper/*Mapper.java，MyBatis-Plus 自动生成 SQL）
    ↓ 读写
MySQL 8.1 数据库（stoma_followup，共 35 张表，对应 entity/*.java）
    ↓ 返回统一 JSON
{ "code": 0, "message": "ok", "data": {...}, "requestId": "R..." }
```

**记住这一条链路，老师问任何文件，你都能立刻说出它在链路的第几环！**

---

## 二、后端代码导读（`backend/src/main/java/com/cqmu/stoma/`）

### 1. 启动入口
| 文件 | 干嘛用的 |
| :--- | :--- |
| `StomaFollowupApplication.java` | Spring Boot 后端唯一启动入口（`main` 函数）；`@EnableScheduling` 开启定时任务，`@MapperScan` 自动扫描所有数据库 Mapper。 |

### 2. `common/` —— 全项目通用的“基础设施”
| 文件 | 干嘛用的（里面代码做了什么） |
| :--- | :--- |
| `ApiResult.java` | **统一返回格式包装器**。所有接口都返回 `{ code, message, data, requestId }`，前端只判断 `code === 0` 就知道成功还是失败。 |
| `BizException.java` | **自定义业务异常**。业务不通过时（比如“密码连错5次”“无权看这个患者”）直接 `throw new BizException(状态码, 中文提示)`。 |
| `GlobalExceptionHandler.java` | **全局异常安全气囊**。统一接住所有异常转成标准 JSON，避免把 Java 报错堆栈直接抛给浏览器。 |
| `CryptoUtil.java` | **加密与脱敏保险箱**。① `sha256Hex`：给 JWT 令牌和一次性绑定码生成不可逆指纹存库；② `encryptAesGcm` / `decryptAesGcm`：患者和家属电话加密存库（随机 IV，同号码每次密文不同）；③ `maskPhone`：返回给前端前把中间 4 位遮成 `****`。 |

### 3. `security/` —— 安全认证与防越权防线
| 文件 | 干嘛用的（里面代码做了什么） |
| :--- | :--- |
| `SecurityConfig.java` | **大门保安规则**。配置 BCrypt 密码加密、无状态 JWT、CORS 跨域放行本地 `5173`；放行 `/health`、`/auth/login`、`/bind-codes/**`，其余所有接口必须带令牌。 |
| `JwtTokenProvider.java` | **印钞机/验钞机**。负责签发带过期时间（24h）和用户信息的 HS256 JWT 令牌，以及校验令牌签名有没有被篡改。 |
| `JwtAuthFilter.java` | **每个请求的验票员**。从请求头抠出 `Bearer <token>` → 验签名 → **查 `t_session` 表确认没退出没过期** → 组装 `LoginUser` 放到当前请求上下文里。 |
| `LoginUser.java` | **当前登录人的身份证对象**。装着 `userId / username / roleId / scope / departmentId / staffId / patientId / tokenDigest`。 |
| `DataScopeService.java` | **防越权防火墙（答辩高频！）**。`canAccessPatient()` 实现 3 档数据隔离：`scope=0` 患者只看本人；`scope=1` 医护只能看「当前主管绑定 / 未绑定本人建档 / 未过期限时专项授权 `t_patient_grant`」的患者；`scope=2` 管理员看本科室全部。 |

### 4. `service/` + `adapter/` + `task/` —— 核心业务逻辑大脑
| 文件 | 干嘛用的（里面代码做了什么） |
| :--- | :--- |
| `service/AuthService.java` | **登录/退出核心逻辑**。① 校验密码（BCrypt）；② 连续错 5 次写 `locked_until` 锁定 15 分钟；③ 登录成功把 JWT 的 SHA-256 指纹写入 `t_session`；④ 退出登录把 `t_session.revoked_at` 置为当前时间，**令牌立刻作废**。 |
| `service/FollowupPlanService.java` | **随访排期核心逻辑（答辩高频！）**。① `generateStandardPlans`：按 `(surgery_id, offset_days)` **幂等**生成 `D0 / +7 / +30 / +90 / +180` 五次计划，点两次也不会重复插入；② `correctDischargeDateAndReschedule`：更正出院日期时，**`state == 2`（已访）严格跳过不改，只重排未完成计划**。 |
| `service/AuditService.java` | **操作审计记录器**。关键操作统一写入 `t_audit` 表，并自动把详情格式化成合法 JSON（兼容 MySQL 8.0+ JSON 字段）。 |
| `adapter/AiAdapterService.java` | **AI 大模型与真 RAG 引擎（课次 13–14 压轴！）**。① 先过**急症红线词库**（如造口发黑、剧烈腹痛、大出血），命中直接阻断模型并提示拨打 120；② 从启用知识库切片 `t_source` 按关键词相关性检索 Top-3；③ 拼入当前启用提示词 `t_prompt` 调 DeepSeek API（硬设 10s 超时）；④ 无 API Key 或超时自动降级至已审核知识库回答。 |
| `task/FollowupScheduler.java` | **Spring Task 定时巡检器**。① 每日凌晨 00:05 扫 `t_followup_plan`，到期置 `state=1`、逾期置 `state=3`；② 每 5 分钟扫超过 24 小时未受理的人工咨询工单，幂等给管理员发预警 `t_notice`。 |

### 5. `controller/` —— 对外暴露 REST 接口的 8 个“业务窗口”
| 文件 | 对应功能模块 | 主要接口 |
| :--- | :--- | :--- |
| `HealthController.java` | 系统健康检查 | `GET /api/v1/health` |
| `AuthController.java` | 登录、退出、个人信息 | `/api/v1/auth/login`、`logout`、`profile` |
| `OrgController.java` | 单院科室、医护（**自动联建账号**）、用户管理、角色、字典、专项授权 | `/departments`、`/staff`、`/users`、`/roles`、`/methods`、`/authorizations` |
| `BindingController.java` | 24h 一次性绑定码、扫码核验与激活（含家属信息）、改绑/解绑审批 | `/bind-codes`、`/bind-codes/verify`、`/bind-codes/activate`、`/changes` |
| `PatientPlanController.java` | 患者建档/编辑（电话加密脱敏）、完整聚合档案、五次计划生成、出院日重排 | `/patients`、`/patients/{id}/archive`、`/plans/generate`、`/surgeries/{id}/discharge` |
| `ClinicalController.java` | 访前评估（版本修订）、手术登记、出院宣教、随访执行与逾期补录校验、01–05 量表与题目管理、管理端随访计划/记录明细 | `/assessments`、`/surgeries`、`/teachings`、`/plans`、`/admin/followup-plans`、`/admin/followup-records`、`/scales`、`/scale-records` |
| `EducationTicketController.java` | 宣教资料维护发布推送、知识库切片版本构建与回滚、提示词迭代与回滚、人工咨询工单全生命周期与转派 | `/articles`、`/pushes`、`/knowledge`、`/prompts`、`/tickets` |
| `AiController.java` | 大模型参数配置、连通性测试、**管理端在线 RAG 调试沙盒**、患者端问答留痕 | `/ai/config`、`/ai/test-connection`、`/ai/debug`、`/ai/questions` |
| `ActivitySurveyReportController.java` | 公益活动发布/防超额报名/签到/成果小结、满意度问卷与题目管理/统计、多版本康复报告、失败提醒重试、审计日志 | `/activities`、`/registrations`、`/surveys`、`/invitations`、`/reports`、`/notices`、`/audits` |

### 6. `entity/` 和 `mapper/` —— 35 张数据库表的一一映射
- **`entity/*.java`（35 个文件）**：每个类对应 MySQL 里的一张表（通过 `@TableName("t_xxx")` 绑定），里面的属性就是表的字段（下划线自动转驼峰，如 `family_contact` → `familyContact`）。
- **`mapper/*.java`（35 个文件）**：每个接口都继承 MyBatis-Plus 的 `BaseMapper<对应实体>`，**不用手写增删改查 SQL**，框架自动提供 `selectList`、`selectById`、`insert`、`updateById`、`deleteById`。

### 7. `src/test/java/com/cqmu/stoma/` —— 自动化测试
| 文件 | 测什么 |
| :--- | :--- |
| `CoreRulesTest.java` | **6 项纯算法/安全单元测试**：BCrypt 散列、AES-GCM 加解密与脱敏、JWT 签发防篡改、AI 急症拦截、无 Key 安全降级、随访计划初始状态判定。 |
| `EndToEndFlowTest.java` | **全链路 Spring Boot 端到端集成测试**：启动完整容器 + 内存 H2（MySQL 模式）加载 35 张表和演示数据，模拟真实 HTTP 请求把登录→数据隔离→扫码激活→建计划→重排保已访→量表定性/定量计分→RAG 调试→报告生成→注销失效全部跑一遍。 |

---

## 三、前端代码导读（`frontend/src/`）

| 文件/目录 | 干嘛用的 |
| :--- | :--- |
| `main.js` / `App.vue` | Vue 3 启动入口，注册 Element Plus（桌面端中文包）、Vant 4（患者移动端）、Pinia 状态库与路由。 |
| `router/index.js` | **页面导航地图 + 前端路由守卫**。定义了全部 **38 个页面（`P-01`–`P-38`）** 的地址，未登录自动跳回 `/login`，不同角色不能互相进对方端。 |
| `api/client.js` | **前端统一请求器**。封装全部 `/api/v1/**` 后端接口调用，自动携带 JWT；并提供 `syncIfConnected()` 实现“**本地连真后端，线上 GitHub Pages 自动走离线演示**”双模切换。 |
| `stores/appStore.js` | **Pinia 全局共享状态仓库**。保存登录会话、患者/医护/计划/量表等状态，保证离线演示和三端联动实时同步。 |
| `layouts/DesktopLayout.vue` | 医护端和管理端共用的桌面后台框架（左侧菜单按角色动态过滤 + 顶部快捷切换角色、重置演示数据、退出）。 |
| `layouts/PatientH5Layout.vue` | 患者端移动端 H5 框架（底部导航栏 + 适老化 150% 大字号开关）。 |
| `views/LoginView.vue` | `P-01` 三端统一登录页（本地自动探测后端是否在线，显示绿标「Spring Boot 后端在线」）。 |
| `views/ScanBindView.vue` | `P-02` 患者首次扫码核验绑定页（含家属信息填报，直连 `/bind-codes/verify` 与 `/bind-codes/activate`）。 |
| `views/admin/*.vue` | **课次 9–14 管理端全部页面**：组织/医护二维码/用户（`AdminOrgAuth.vue`）、患者完整档案（`AdminPatients.vue`）、改绑审批与随访计划/记录监控（`AdminBindAndMonitor.vue`）、量表题目与宣教推送（`AdminScaleAndEdu.vue`）、大模型配置/知识库切片/提示词与 **RAG 调试台**（`AdminAiAndTransfer.vue`）、公益活动签到成果与问卷题目统计（`AdminActivityAndSurvey.vue`）。 |
| `views/nurse/*.vue` | 医护端 13 个页面（工作台、建档发码、访前评估、手术登记、出院宣教、排期生成、执行随访、01–05 量表填写、咨询待办、发问卷、生成康复报告）。 |
| `views/patient/*.vue` | 患者端 H5 的 8 个页面（首页、我的随访、宣教资料、AI 智能问答、人工咨询、公益活动报名、填满意度问卷、查看康复报告）。 |

---

## 四、配置文件与数据库脚本
| 文件 | 干嘛用的 |
| :--- | :--- |
| `db/init.sql` | 完整 MySQL 8.0+ 建库脚本（35 张表 + 主外键/唯一约束/索引 + 脱敏演示数据）。 |
| `db/patch_demo_data.sql` | 增量演示数据补丁（不删库即可补齐 `STOMA2026` 绑定码、随访记录、报名名单、失败提醒等）。 |
| `backend/src/main/resources/application.yml` | 后端通用配置（端口 `8080`、MyBatis-Plus 驼峰映射、DeepSeek 超时 10s）。 |
| `backend/src/main/resources/application-local.yml.example` | 本地敏感配置模板；复制成 `application-local.yml` 填本机 MySQL 密码，**已被 `.gitignore` 严格忽略不会上传 GitHub**。 |
| `frontend/vite.config.js` | 前端开发服务器配置（端口 `5173`，把 `/api` 请求自动代理到后端 `8080` 解决跨域）。 |
