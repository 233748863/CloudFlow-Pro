# 系统治理与跨模块自动化底座 V2 深度演进 PRD

> 文档编号：`PRD-V2-05` ｜ 覆盖条目：`V2-SYS-01` ~ `V2-SYS-04`  
> 归属微服务：`cloudflow-auth`、`cloudflow-gateway`、`cloudflow-common`（事件标准目录与公共拦截器）  
> 对应前端范围：`src/pages/system/automation/`（新增）、`src/pages/system/integration/WebhookCenterPage.tsx`（新增）、`src/pages/system/tenant/`（扩展灰度开关与用量看板）、`src/pages/system/security/`（扩展 JIT 临时提权）  
> 演进原则：**纯业务与平台工程深度打磨（无 AI）**，把第一版“静态基础治理后台”升级为具备无代码跨模块事件自动化、企业级标准 Webhook 开放交付、精细化 SaaS 运营治理与最小权限动态提权的现代化平台底座。

---

## 1. 模块现状实测基线与深化边界

### 1.1 第一版现状实测（2026-12-31）

| 能力维度 | 第一版真实基线（`01.cloudflow-common.sql` 73 表） | 第一版深度短板（V2 突破重点） |
| --- | --- | --- |
| **业务规则与跨模块联动** | `sys_business_rule` 仅支持单一数值阈值（`threshold_value`）返回 `PASS/WARN/BLOCK`；定时任务 `sys_job` 仅能调开发写死的 Java `@JobHandler` | 业务人员无法在无需人工审批的场景下可视化配置“当事件 A 发生且满足条件 B 时自动执行跨模块动作 C”（如商机赢单自动建交付项目+发群通知+建任务） |
| **对外集成与开放事件** | 仅支持 `sys_oauth2_*` 被动拉取数据，以及流程引擎内零散节点 HTTP 触发器 | 缺乏统一的租户级出站 Webhook 平台：无开放事件目录、无 HMAC 标准签名与双密钥平滑轮换、无端点级隔离队列与退避重试熔断、无故障时间段批量重放 |
| **多租户 SaaS 运营** | `sys_tenant_package` 仅控制菜单树集合与静态 `max_users`/`max_storage_mb` 上限 | 新版本能力上线缺乏按租户/套餐/比例动态控制的灰度开关（Feature Flags）；缺乏 API/自动化/Webhook/电子签/消息通道的多维资源用量计量与超额预警 |
| **数据权限与高危运维** | 传统单一 `sys_user.dept_id` + 角色静态 `DataScope` + `@Audit(highRisk=true)` 事后留痕 | 兼管多部门或矩阵式跨部门主管无法在不改主部门的前提下获得精准多部门数据域；高危权限（批量导出薪资/切数据源）常驻账号风险高，缺乏“用时申请、到期自动收回”的 JIT 临时提权机制 |

### 1.2 明确不做清单

1. 不构建面向公网第三方商业 SaaS（如 Stripe/Shopify/Slack 等上百个国外 App）的公有 iPaaS 连接器市场；无代码自动化聚焦 **CloudFlow 内部五大业务模块跨服务联动 + 通用受控入站/出站 HTTP Webhook**。
2. 不重写已建成的 Sa-Token 认证体系、网关限流黑名单与统一消息中心，所有新增能力均原生复用并强化既有底座。

---

## 2. GitHub 标杆项目拆解与移植边界

| 能力编号 | 对标开源项目 | 实测许可证 | 合规使用边界 | 移植核心机制 | 舍弃冗余部分 |
| --- | --- | --- | --- | --- | --- |
| `V2-SYS-01` | `activepieces/activepieces` + `nocobase/nocobase` | MIT / Apache-2.0 | 可借鉴 Trigger-Action 编排与集合事件触发架构 | 业务实体生命周期事件触发器、可视化条件/分支/延时/循环编排、跨模块白名单标准动作、全步执行日志与死循环级联深度熔断 | 舍弃任意不安全用户上传 NPM/JS 脚本沙箱代码执行 |
| `V2-SYS-02` | `svix/svix-webhooks` | MIT | 可直接借鉴其 Standard Webhooks 签名协议、重试曲线与端点隔离架构 | Standard Webhooks HMAC-SHA256 签名与双密钥宽限期平滑轮换、端点级隔离队列、8 阶指数退避+抖动重试、自动熔断禁用、单条与按时间窗批量重放、SSRF 出口防护 | 舍弃独立 Rust 微服务重建（基于本项目 Spring Boot + Redis + MySQL Outbox 实现同等语义） |
| `V2-SYS-03` | `Unleash/unleash` + `getlago/lago` | 商业分层 / AGPL-3.0 | 仅借鉴策略评估与用量计量业务模型，100% 自主编写代码 | 4 级优先级 Feature Flag 灰度评估 + Redis Pub/Sub 秒级热广播；6 维资源日/月用量计量与 80%/95%/100% 配额预警控制 | 舍弃第三方信用卡计费网关与多币种商业发票系统 |
| `V2-SYS-04` | 企业 IAM 最佳实践（AWS/Okta JIT 语义） | 行业通用规范 | 100% 自主编写 | 多部门兼管数据域动态并集、高敏权限审批式临时提权（TTL 毫秒级自动收回 + 窗口内操作强关联审计） | 舍弃复杂外部 SAML/Kerberos 域控代理 |

---

## 3. 端到端核心架构与事件流转图

```mermaid
flowchart LR
    subgraph BIZ["各业务微服务 (OA / HR / CRM / Workflow / Auth)"]
        E1["同事务落库业务表 + 写标准 outbox_event<br/>({module}.{entity}.{action})"]
    end

    E1 --> BUS["平台领域事件分发中枢<br/>(幂等去重 + 携带 cascadeDepth)"]

    BUS --> AUTO["V2-SYS-01 无代码自动化引擎<br/>(匹配触发规则 → 条件分支 → 延时/循环 → 调 /inner/** 动作)"]
    AUTO -- "触发派生事件 (cascadeDepth + 1 ≤ 5)" --> BUS

    BUS --> WH["V2-SYS-02 企业出站 Webhook 平台<br/>(匹配租户订阅端点 → 按 endpointId 隔离队列)"]
    WH --> SIGN["HMAC-SHA256 签名(支持双密钥轮换) + SSRF 防护外调"]
    SIGN -- "非2xx/超时" --> RETRY["8 阶指数退避+抖动重试 → 超限熔断 CIRCUIT_OPEN / 支持 Replay"]
```

---

## 4. 详细功能需求规范

### 4.1 `V2-SYS-01` 跨模块无代码事件自动化引擎

1. **标准领域事件目录（`sys_domain_event_catalog`）**：
   - 全站收敛并注册核心跨模块领域事件（首批预置 30+ 高频事件），采用统一命名 `{module}.{entity}.{action}` 及强类型 Schema 声明（供前端编排器自动提示可用字段变量）：
     - **CRM**：`crm.lead.created`、`crm.lead.converted`、`crm.opportunity.stage_changed`、`crm.opportunity.won`、`crm.opportunity.lost`、`crm.quote.accepted`、`crm.receivable.overdue`、`crm.ticket.created`、`crm.ticket.csat_low`
     - **OA**：`oa.contract.signed`、`oa.contract.expiring`、`oa.po.three_way_hold`、`oa.project.milestone_delayed`、`oa.budget.threshold_exceeded`、`oa.kb.mandatory_published`
     - **HR**：`hr.employee.onboarded`、`hr.employee.regularized`、`hr.employee.offboarded`、`hr.offer.accepted`、`hr.okr.at_risk`、`hr.payroll.sealed`
     - **Workflow**：`workflow.instance.completed`、`workflow.instance.rejected`、`workflow.form.record_created`
2. **可视化规则编排器（`/system/automation`，基于 `affectui/flow-builder` 竖向流）**：
   - **3 类触发器（Trigger）**：
     - `DOMAIN_EVENT`（选择目录中的业务事件，可选“仅当指定字段由 X 变为 Y 时触发”）；
     - `SCHEDULE_CRON`（按 Cron 定时触发，底层自动同步注册 `sys_job`）；
     - `INBOUND_WEBHOOK`（自动生成租户专属入站 URL 与 HMAC 验签密钥，接收外部系统推送 JSON 载荷触发内部动作）。
   - **3 类控制节点**：
     - `CONDITION_BRANCH`（可视化多条件组过滤，白名单操作符 `EQ/NEQ/GT/GTE/LT/LTE/IN/CONTAINS/CHANGED_TO`，严禁 `eval`）；
     - `DELAY`（延时等待 N 分钟/小时/工作日后再继续执行后续步骤，持久化唤醒时间交调度恢复，不阻塞线程）；
     - `LOOP_COLLECTION`（对载荷中的明细数组逐行迭代执行子动作，单次硬上限 `100` 条防资源耗尽）。
   - **6 类内置安全标准动作（Action，100% 经受控内部契约执行）**：
     - `SEND_NOTIFICATION`（调用统一消息中心，发站内信/邮件/短信/企微钉钉飞书群机器人，支持变量插值 `{{trigger.customerName}}`）；
     - `CREATE_OA_PROJECT_OR_TASK`（在 OA 自动按模板建交付项目或给指定人创建项目/日程任务）；
     - `CREATE_CRM_ACTIVITY_OR_ENROLL`（自动给销售建跟进待办或将客户加入指定销售剧本 Cadence）；
     - `START_WORKFLOW_INSTANCE`（自动按参数映射发起指定已发布工作流审批实例）；
     - `UPDATE_ENTITY_FIELD`（仅允许修改白名单安全非财务字段，如打标签、改状态备注、分配负责人，严禁绕过审批直接篡改已封存合同/工资/付款状态）；
     - `HTTP_REQUEST`（向外部系统发起受 SSRF 保护的 HTTP 请求，凭据仅引用平台加密密钥别名）。
3. **死循环防线与可观测排障**：
   - **硬防线**：每个事件携带 `automationTraceId`、`cascadeDepth`（初始 0，每次由自动化引发的新事件 `+1`，**超过硬上限 `5` 立即阻断并记录熔断告警**）与 `visitedRuleIds`（同一链路严禁重入已执行过的 `ruleId`）；
   - **运行历史抽屉**：展示每次触发的 `sys_auto_run` 状态（`SUCCESS / PARTIAL_FAILED / FAILED / LOOP_BLOCKED`）、总耗时与每一步的脱敏输入/输出 JSON，支持单步失败一键从断点重跑（Replay from failed step）。

### 4.2 `V2-SYS-02` 企业级出站 Webhook 开放交付平台

1. **端点管理与事件订阅（`/system/integration/webhooks`）**：
   - 租户管理员配置出站端点（`sys_webhook_endpoint`）：端点名称、目标 URL（生产强制 HTTPS）、订阅事件列表（引用 `sys_domain_event_catalog`，支持批量勾选）、自定义请求头（禁止覆写 `Host`/`Content-Length`/`webhook-*` 系统保留头）、请求超时（默认 `10s`，上限 `15s`）与并发上限（默认单端点最大 5 并发）；
   - 提供「发送测试事件」按钮，即时推送模拟标准事件包并实时回显 HTTP 状态码、响应耗时与签名校验示例（支持复制 Java / Python / Node.js 验签参考片段）。
2. **Standard Webhooks 加密签名与双密钥平滑轮换**：
   - 所有出站请求统一附加标准请求头：
     - `webhook-id`: `msg_<uuid>`（全局唯一，重试与重放保持同一消息语义或标注新 attemptId）
     - `webhook-timestamp`: Unix 秒级时间戳
     - `webhook-signature`: `v1,<Base64(HMAC-SHA256(secret, "{webhook-id}.{webhook-timestamp}.{rawBody}"))>`
   - **双密钥平滑轮换**：点击「轮换签名密钥」时，系统生成 `next_secret_cipher` 为主密钥，将旧密钥移入 `previous_secret_cipher` 并设置宽限过期时间（可选 1h / 24h / 72h）；宽限期内 `webhook-signature` 头同时输出两个空格分隔签名 `v1,<newSig> v1,<oldSig>`，宽限期满后自动清除旧密钥并记录高危审计日志。
3. **隔离队列、8 阶退避重试、自动熔断与批量重放**：
   - **端点隔离投递**：调度器按 `endpoint_id` 独立拉取与并发限流，某外部接收服务器宕机超时绝不影响同一租户其他健康端点，也不影响其他租户；
   - **精确 8 阶指数退避 + ±15% 随机抖动（Jitter）**：`T0(立即) → +5s → +5m → +30m → +2h → +5h → +10h → +10h`；收到 `2xx` 判定成功，其余状态码或超时判定失败；第 8 次仍失败置为 `EXHAUSTED`；
   - **连续失败自动熔断（Circuit Breaker）**：若同一端点连续失败达到 `50` 次且持续超过 `24` 小时无一次成功，系统自动将端点置为 `CIRCUIT_OPEN`（暂停后续投递，事件仍记入日志备查）并发送高优通知提醒租户管理员排查接收端；
   - **单条重放与时间窗批量恢复**：接收端修好重新启用端点后，管理员可在投递台账一键重放单条失败事件，或按故障起止时间窗（最多回溯 7 天、单次上限 5,000 条）发起异步批量补发任务，重放时自动使用当前时间戳重新计算合法签名。

### 4.3 `V2-SYS-03` 多租户功能灰度开关（Feature Flags）与资源用量计量（Metering）

1. **多级策略灰度开关（`/system/tenant/feature-flags`）**：
   - 平台级超级管理员维护全站特性目录（`sys_feature_flag`：如 `v2.oa.kb_space`、`v2.oa.three_way_match`、`v2.crm.cpq`、`v2.hr.okr`、`v2.sys.automation`、`v2.wf.cmmn`）；
   - 单个开关按确定性优先级评估（`1 > 2 > 3 > 4`）：
     1. 租户显式覆写（`TENANT_DENY` 强制关 / `TENANT_ALLOW` 强制开）；
     2. 所属租户套餐绑定列表（`package_codes`，如仅专业版/集团版开启）；
     3. 按 `CRC32(flagKey + ":" + tenantId) % 100 < rollout_pct` 的稳定百分比灰度放量；
     4. 全局默认开关值；
   - 变更保存后通过 Redis Pub/Sub 通道 `cloudflow:feature-flag:invalidate` 1 秒内广播至网关与全部业务微服务刷新本地 Caffeine 缓存；前端登录后由 `GET /auth/bootstrap` 一次性下发 `enabledFeatureFlags: string[]`，未启用的 V2 模块入口与接口同步受控隐藏/拦截（后端注解 `@RequireFeature("v2.crm.cpq")` 返回明确业务提示码）。
2. **多维资源用量计量与超额配额治理**：
   - 每日凌晨与准实时滑动窗口聚合 6 项核心租户用量写入 `sys_usage_metric_daily`：
     - `ACTIVE_USERS`（月活跃用户数）、`STORAGE_MB`（文件存储占用）、`OPEN_API_CALLS`（OAuth2/开放接口调用量）、`AUTOMATION_RUNS`（自动化引擎运行次数）、`WEBHOOK_DELIVERIES`（出站 Webhook 投递次数）、`ESIGN_ENVELOPES`（电子签封存份数）；
   - 扩展 `sys_tenant_package` 绑定各维度月度配额与超额策略（`WARN_ONLY` 仅提醒 / `THROTTLE` 限速降级 / `HARD_BLOCK` 硬拦截）；用量达 `80%`、`95%`、`100%` 时自动去重触发 `sys_quota_alert_log` 并推送给平台运营与租户管理员；租户管理页新增「资源用量趋势」ECharts 看板。

### 4.4 `V2-SYS-04` 跨组织动态数据域与高敏操作临时提权（JIT Access）

1. **跨部门兼管与动态数据域（`sys_user_dept_scope`）**：
   - 在「组织与成员工作台」用户抽屉新增「兼管部门授权」配置：允许在不改变员工主归属 `sys_user.dept_id` 的前提下，额外授予其对指定多个部门（可选含子部门）的数据权限并设置有效起止时间；
   - 公共数据权限切面（`DataScopeAspect`）在计算 `DEPT_AND_CHILD` / `DEPT_ONLY` 范围时自动合并当前有效兼管部门集合（带短期 Redis 缓存），到期自动失效无需人工清理。
2. **高敏操作临时提权审批（JIT Access）**：
   - 平台管理员可在「安全治理」中勾选标记需要走 JIT 管控的极高危权限码清单（如 `hr:payroll:export-all`、`crm:customer:export-plaintext`、`system:datasource:manage`、`system:tenant:suspend`）；
   - 运维或业务负责人需要执行上述操作时，发起 `sys_jit_access_request`（填写目标权限码、操作范围说明、申请原因、有效时长 `30分钟 ~ 24小时`），经工作流审批通过后（需安全管理员或指定审批人双重核验）激活临时授权窗口；
   - 窗口期内 Sa-Token 权限列表动态并入该临时权限，且 `SysAuditLogAspect` 自动将该窗口内的全部写/导出操作打上 `jit_request_id` 强关联标签；窗口到期秒级自动收回（并支持审批人提前一键紧急撤销）。

---

## 5. 数据模型与表结构演进设计（`01.cloudflow-common.sql` 增量）

| 新增/扩展表名 | 归属条目 | 核心字段设计（省略通用审计列） | 关键约束与索引 |
| --- | --- | --- | --- |
| `sys_domain_event_catalog` | `V2-SYS-01` / `02` | `event_type(PK, VARCHAR 96)`, `module`, `event_name`, `description`, `payload_schema_json`, `allow_automation_flag`, `allow_webhook_flag`, `status` | 平台全局事件字典 |
| `sys_auto_rule` | `V2-SYS-01` | `rule_id(PK)`, `rule_code`, `rule_name`, `trigger_type(DOMAIN_EVENT/SCHEDULE_CRON/INBOUND_WEBHOOK)`, `trigger_event_type`, `trigger_config_json`, `inbound_secret_cipher`, `flow_dsl_json`, `max_runs_per_minute`, `status(DRAFT/ACTIVE/PAUSED)`, `run_count`, `fail_count`, `last_run_time` | `UK(tenant_id, rule_code, deleted)`；`IDX(tenant_id, trigger_type, trigger_event_type, status)` |
| `sys_auto_run` | `V2-SYS-01` | `run_id(PK)`, `rule_id`, `trace_id`, `cascade_depth`, `trigger_event_id`, `trigger_payload_json`, `status(RUNNING/WAITING/SUCCESS/PARTIAL_FAILED/FAILED/LOOP_BLOCKED)`, `resume_time`, `error_message`, `duration_ms`, `started_time`, `finished_time` | `IDX(tenant_id, rule_id, started_time)`；`IDX(status, resume_time)` |
| `sys_auto_run_step` | `V2-SYS-01` | `step_run_id(PK)`, `run_id`, `node_id`, `node_type`, `step_order`, `input_snapshot_json`, `output_snapshot_json`, `status`, `error_message`, `duration_ms` | `IDX(tenant_id, run_id, step_order)` |
| `sys_webhook_endpoint` | `V2-SYS-02` | `endpoint_id(PK)`, `endpoint_name`, `target_url`, `subscribed_events_json`, `custom_headers_json`, `secret_cipher`, `previous_secret_cipher`, `previous_secret_expire_time`, `timeout_ms`, `max_concurrency`, `consecutive_fail_count`, `first_fail_time`, `status(ACTIVE/DISABLED/CIRCUIT_OPEN)` | `IDX(tenant_id, status)` |
| `sys_webhook_message` | `V2-SYS-02` | `msg_id(PK)`, `webhook_uid(VARCHAR 64)`, `endpoint_id`, `event_type`, `event_id`, `payload_json`, `attempt_count`, `next_retry_time`, `status(PENDING/DELIVERED/RETRYING/EXHAUSTED/CIRCUIT_SKIPPED)`, `last_http_status`, `delivered_time` | `UK(webhook_uid)`；`IDX(status, next_retry_time)`；`IDX(tenant_id, endpoint_id, create_time)` |
| `sys_webhook_attempt` | `V2-SYS-02` | `attempt_id(PK)`, `msg_id`, `endpoint_id`, `attempt_no`, `request_headers_json`, `response_status`, `response_body_snippet(VARCHAR 4096)`, `error_reason`, `duration_ms`, `is_replay_flag`, `attempt_time` | `IDX(tenant_id, msg_id, attempt_no)` |
| `sys_feature_flag` | `V2-SYS-03` | `flag_id(PK)`, `flag_key(VARCHAR 64)`, `flag_name`, `module`, `description`, `default_enabled`, `rollout_pct(0..100)`, `enabled_packages_json`, `status` | `UK(flag_key, deleted)` |
| `sys_feature_flag_override` | `V2-SYS-03` | `id(PK)`, `flag_key`, `target_tenant_id`, `override_mode(ALLOW/DENY)`, `remark` | `UK(flag_key, target_tenant_id, deleted)` |
| `sys_usage_metric_daily` | `V2-SYS-03` | `id(PK)`, `stat_date`, `metric_code`, `usage_value`, `quota_limit` | `UK(tenant_id, stat_date, metric_code)` |
| `sys_quota_alert_log` | `V2-SYS-03` | `alert_id(PK)`, `period_month`, `metric_code`, `threshold_level(80/95/100)`, `usage_value`, `quota_limit`, `action_taken`, `notified_time` | `UK(tenant_id, period_month, metric_code, threshold_level)` |
| `sys_user_dept_scope` | `V2-SYS-04` | `id(PK)`, `user_id`, `dept_id`, `include_children_flag`, `effective_start`, `effective_end`, `remark` | `UK(tenant_id, user_id, dept_id, deleted)` |
| `sys_jit_access_request` | `V2-SYS-04` | `jit_id(PK)`, `jit_no`, `applicant_user_id`, `permission_codes_json`, `target_scope_desc`, `reason`, `duration_minutes`, `instance_id`, `grant_start_time`, `grant_expire_time`, `revoked_by`, `revoked_time`, `status(APPROVING/ACTIVE/EXPIRED/REVOKED/REJECTED)` | `IDX(tenant_id, applicant_user_id, status, grant_expire_time)` |

---

## 6. 核心接口契约与权限码设计

### 6.1 权限码规划（严守 `system:{resource}:{action}`）

- 自动化引擎：`system:automation:list`、`system:automation:manage`、`system:automation:run-view`、`system:automation:replay`
- Webhook 平台：`system:webhook:list`、`system:webhook:manage`、`system:webhook:secret`、`system:webhook:replay`
- 灰度与计量：`system:feature-flag:manage`、`system:usage:view`、`system:quota:manage`
- 动态授权与 JIT：`system:dept-scope:manage`、`system:jit:apply`、`system:jit:revoke`、`system:jit:audit`

### 6.2 代表性接口清单

| 接口路径 | 方法 | 权限码 / 访问域 | 核心契约说明 |
| --- | --- | --- | --- |
| `/system/automation/events/catalog` | GET | `system:automation:list` | 返回可用领域事件目录及字段 Schema |
| `/system/automation/rules` | GET / POST / PUT | `system:automation:manage` | 管理无代码自动化规则与启停；`/rules/{id}/runs` 查看执行轨迹与断点重跑 |
| `/public/automation/inbound/{ruleCode}` | POST | 独立入站验签限流域 | 接收外部系统 HMAC 签名触发请求，异步入队执行自动化规则 |
| `/system/webhooks/endpoints/{id}/rotate-secret` | POST | `system:webhook:secret` | 双密钥平滑轮换（高危审计 `@Audit(highRisk = true)`） |
| `/system/webhooks/endpoints/{id}/replay-window` | POST | `system:webhook:replay` | 按故障时间窗口异步批量重放失败 Webhook 消息 |
| `/system/feature-flags` | GET / PUT | `system:feature-flag:manage` | 平台管理灰度开关与租户覆写，自动广播热刷新 |
| `/system/usage/overview` | GET | `system:usage:view` | 租户 6 维资源月度用量与配额水位总览 |
| `/system/jit-access/requests` | GET / POST | `system:jit:apply` | 发起高敏临时提权审批；`POST /{id}/revoke` 紧急提前收回 |

---

## 7. 非功能需求与安全红线

1. **全面 SSRF 出口防御（P0）**：自动化 `HTTP_REQUEST` 与出站 Webhook 均使用统一 `SafeOutboundHttpClient`——DNS 解析后强校验所有解析出的 IPv4/IPv6 地址，禁止访问 `127.0.0.0/8`、`10.0.0.0/8`、`172.16.0.0/12`、`192.168.0.0/16`、`169.254.169.254`、IPv6 本地环回/链路本地地址，且强制禁用 HTTP 重定向自动跟随（`followRedirects=false`），彻底封堵 DNS Rebinding 与 302 跳转 SSRF 攻击。
2. **自动化引擎防无限递归与租户隔离**：单链最大级联深度 `5`、同链规则禁止重入、单租户每分钟默认上限 `300` 次运行，防止误配置规则打垮微服务集群。
3. **JIT 提权强审计与零残留**：JIT 临时权限实时校验数据库/Redis 中 `status == ACTIVE && now < grant_expire_time`，不写入持久 `sys_user_role` 表；提前撤销立即推送失效信号使正在活跃的会话立刻丧失该高危权限。

---

## 8. 可测试验收标准矩阵

| 验收编号 | 对应条目 | 明确、可量化的通过标准 |
| --- | --- | --- |
| `AC-SYS-01` | `V2-SYS-01` | 编排规则“CRM 商机赢单且金额 ≥ 50 万 → 自动发群通知并在 OA 创建项目”；真实赢单 60 万商机在 3 秒内成功自动建项目并落库完整步骤轨迹；故意配置规则 A 与规则 B 互相循环触发，执行至第 2 轮重入检测立即熔断标记 `LOOP_BLOCKED` 且无死循环 |
| `AC-SYS-02` | `V2-SYS-02` | 注册 HTTPS Webhook 端点订阅 `oa.contract.signed`，接收端用标准 HMAC-SHA256 验签通过；执行密钥轮换（24h 宽限期）后响应头同时带新旧双签名，旧接收端验签仍通过；目标地址指向 `http://127.0.0.1:9001` 或 `169.254.169.254` 被 SSRF 防线拦截报错；模拟目标返回 500 触发指数退避重试，恢复 200 后按时间窗批量重放成功补齐全部漏单 |
| `AC-SYS-03` | `V2-SYS-03` | 将开关 `v2.crm.cpq` 设为仅对租户 100001 开启，1 秒内租户 100001 调用受 `@RequireFeature` 保护接口返回 200、租户 100002 返回未开通提示；租户自动化用量达到月配额 `80%` 与 `100%` 分别精确触发去重告警与对应限流保护 |
| `AC-SYS-04` | `V2-SYS-04` | 为用户配置兼管部门 B（有效期至明日），该用户无需更改主部门即在 OA/CRM 列表自动看见主部门+部门 B 数据；发起 30 分钟 JIT 提权审批通过后可执行高敏导出并打上 `jit_request_id` 审计关联，管理员点击紧急撤销后 1 秒内再次调用即返回 403 |
