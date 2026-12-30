# 重医附一院肠外科造口术后随访系统（stoma-followup）

> 软件综合项目实训个人项目 · 24 软工 14 班 · 罗灿（249971123）
>
> **三端交互原型在线预览（GitHub Pages）**：https://oocuraresona.github.io/stoma-followup/

## 项目简介

本项目面向**重医附一院肠外科**单院单科室造口术后随访场景，覆盖“院内建档与绑定 → 访前评估/手术登记/出院宣教 → D0/+7/+30/+90/+180 五次周期随访与多量表记录 → 居家 AI 问答（急症强拦截）与人工咨询 → 公益活动、满意度问卷与多版本康复报告”完整闭环。

## 设计基线（与系统设计说明书 100% 对齐）

- **功能规模**：6 大功能域、**38 个页面（`P-01`–`P-38`）**、**78 条唯一接口（`IF-01`–`IF-78`）**、**35 张 MySQL 数据表**
- **三端形态**：
  - **患者端 H5**：`Vue 3 + Vant 4`（微信浏览器适配，支持 150% 大字号切换）
  - **医护端 Web**：`Vue 3 + Element Plus 2.x`（桌面浏览器，与管理端共用工程按角色滤菜单）
  - **管理端 Web**：`Vue 3 + Element Plus 2.x`（科室负责人兼信息科职责）
- **后端技术栈**：`JDK 17+ / Spring Boot 3.3.5 / Spring Security (JWT + BCrypt) / MyBatis-Plus 3.5.9 / Spring Task / MySQL 8.0+ / DeepSeek API (10s 超时降级与 Mock)`

## 仓库目录结构

```text
stoma-followup/
├── frontend/               # Vue 3 三端全 38 页（P-01~P-38）可交互原型与前端工程
├── db/
│   └── init.sql            # 35 张 MySQL 8.0+ 建库脚本（含 PK/UQ/FK/组合约束）+ 脱敏演示数据
├── backend/                # Spring Boot 3.3.5 后端服务工程
│   ├── pom.xml
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── application-local.yml.example  # 本地敏感配置模板（复制为 application-local.yml 后填本机密码，已被 .gitignore 忽略）
│   ├── src/main/java/com/cqmu/stoma/
│   │   ├── common/         # 统一响应 ApiResult、全局异常、AES-GCM 脱敏加密与 SHA-256 摘要
│   │   ├── entity/ & mapper/ # 全部 35 张表对应的实体类与 MyBatis-Plus Mapper
│   │   ├── security/       # JWT 令牌、会话校验、Spring Security 配置、DataScopeService 数据隔离守卫
│   │   ├── service/        # 登录防爆破锁号、随访五次计划幂等生成与出院日重排、审计留痕
│   │   ├── adapter/        # 居家 AI 问答适配层（急症词硬拦截 + 10s 超时降级知识库）
│   │   ├── task/           # Spring Task 每日随访计划状态巡检 + 24h 未受理咨询工单预警调度器
│   │   └── controller/     # 8 个领域控制器（认证、组织授权、绑定激活、患者排期、临床量表、宣教工单、AI问答、活动问卷报告）
│   └── src/test/java/com/cqmu/stoma/
│       ├── CoreRulesTest.java     # BCrypt、AES-GCM、JWT、急症拦截、降级与排期规则单元测试
│       └── EndToEndFlowTest.java  # 全链路 Spring Boot + MockMvc 端到端集成测试（加载全部 35 张表与演示数据）
└── .github/workflows/      # GitHub Pages 自动构建与部署工作流
```

## 演示账号（前后端演示数据统一）

| 角色 | 登录端 | 账号 | 密码 | 数据范围 `scope` |
| :--- | :--- | :--- | :--- | :--- |
| 科室负责人（兼管理员） | 管理端 Web | `admin` | `123456` | `2`（本科室） |
| 主管随访医护 | 医护端 Web | `nurse_wang` | `123456` | `1`（主管患者+专项授权） |
| 同科非负责医护（可测隔离/专项授权） | 医护端 Web | `nurse_chen` | `123456` | `1`（主管患者+专项授权） |
| 已绑定患者（李明） | 患者端 H5 | `patient_li` | `123456` | `0`（本人） |

*(前端原型登录页提供一键角色快捷填充，同时支持使用预设绑定码 `STOMA2026` 体验 `P-02` 患者首次扫码激活全流程。)*

## 快速启动与验证

### 1. 前端原型（Vue 3）

```bash
cd frontend
npm install
npm run dev      # 本地开发预览
npm run build    # 静态构建（用于 GitHub Pages 部署）
```

### 2. 数据库初始化（MySQL 8.0+）

启动本地 MySQL 服务后，使用命令行或 Navicat 导入 `db/init.sql`（自动创建 `stoma_followup` 库、35 张表与脱敏演示数据）：

```bash
mysql -u root -p < db/init.sql
```

### 3. 后端服务（Spring Boot 3.3.5）

1. 复制 `backend/src/main/resources/application-local.yml.example` 为 `application-local.yml`（已被 `.gitignore` 忽略，不会进入 Git），填入本机 MySQL 密码（可选填写 `DEEPSEEK_API_KEY`，不填则自动走知识库安全降级）。
2. 运行单元测试与全链路 Spring Boot 端到端集成测试（基于内存 H2 MySQL 兼容模式加载全部 35 张表，不依赖本机 MySQL 即可一键全测）：

```bash
cd backend
mvn test
```

3. 启动后端服务（默认端口 `8080`，健康检查 `GET http://127.0.0.1:8080/api/v1/health`；同时启动 `frontend` 的 `npm run dev` 后登录页会自动识别本地后端并启用 JWT 联调）：

```bash
cd backend
mvn spring-boot:run
```
