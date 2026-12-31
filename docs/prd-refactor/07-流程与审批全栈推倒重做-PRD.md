# CloudFlow Pro 流程与审批全栈推倒重做 PRD（07-流程与审批重做专项）

> 文档版本：v2.1（2026-12-30 全项业务决策 + 11 项高频企业级强化已全部定稿・终极施工基线）  
> 适用范围：前端「流程与审批」7 大模块及全站 27 个跨模块嵌入页面（`cloudflow-frontend`）、后端工作流引擎微服务与回调 SDK（`cloudflow-service-workflow`、`cloudflow-common-workflow-callback`）、数据库工作流库表（`cloudflow-backend/db/02.cloudflow-workflow.sql` 及 `06`/`07` 种子脚本），以及全站 OA / HR / CRM / Auth 跨模块审批集成契约。  
> 执行状态：**PRD 已终极定稿归档，等待用户下达正式开发启动指令后按 Phase 1 → Phase 4 分阶段实施。**

---

## 0. 已拍板核心决策锁定表（强制基线）

以下 5 项核心产品与架构决策已获最终拍板，后续前后端与数据库开发必须 100% 严格执行：

| 决策编号 | 决策主题 | 已锁定方案 | 工程执行刚性约束 |
| --- | --- | --- | --- |
| **D-01** | 数据库与历史数据策略 | **彻底清库重建（选项 A）** | 物理删除旧 46 张 `wf_*` 表（将 `wf_callback_side_effect` 归位业务侧 SQL），按全新 **27 张表**（26 张核心业务表 + 1 张不可篡改审计表，净减 19 张）重建 `02.cloudflow-workflow.sql`，彻底清除 `PROC-00-*` 等脏种子，重新灌入干净的 50 类标准业务预置流程、配套低代码表单、二级分类树与 12 套精选模板。 |
| **D-02** | 流程设计器交互形态 | **双模式无缝互通（选项 A）** | 默认进入「极简竖向流模式（基于 `affectui/flow-builder`）」服务行政与业务人员，右上角一键切换「专业自由画布模式（`@xyflow/react` v12 融合 `affectui/workflow-builder` 视觉规范）」服务复杂多分支汇聚编排，双模式共享唯一标准 `WorkflowGraphDSL v2`。 |
| **D-03** | 跨模块联动改造深度 | **后端全终态回调闭环 + 前端全站嵌入式审批进度（选项 A）** | 后端升级 `ApprovalResultDTO` 与 Outbox 终态总线，补齐全站 50 类业务单据在审批中心撤回/终止/作废时的自动资源释放回调并修复 CRM 404 接口；前端提供 `EmbeddedApprovalTimeline` 与 `ApprovalStatusBadge` 并嵌入工作台/消息/OA/HR/CRM/系统共 27 个业务页面（不改动业务模块原有非审批逻辑）。 |
| **D-04** | 企业 IM 交互审批范围 | **保持现有 IM 能力 100% 兼容不断并补齐卡片同步（选项 A）** | 企业微信继续支持交互式审批卡片直接同意/驳回，并补齐转办/改派/代理变更/撤回终止后的卡片实时刷新；钉钉与飞书继续支持消息通知并统一携带 `/workflow/task/{taskId}` 深链，点击自动定位展开响应式 `ApprovalDrawer`。 |
| **D-05** | 流程与表单企业级高频强化 | **11 项全量纳入本轮范围** | 流程设计器 5 项强化（经办办理节点、表单部门主管/职级封顶多级审批/全局去重、高敏手写签名与二次核验、退回重提智能重算与防重拦截、群机器人与邮件自动推送）+ 低代码表单 6 项强化（关联已有审批单防重引用、手写签名板与自动流水号、省市区/多级级联与工作日历时长计算、字段数据联动赋值与选项过滤、明细子表 Excel 批量粘贴导入与跨字段校验、纯表单独立数据台账与 Excel 导出）全部同步落地。 |

---

## 1. 项目背景、术语定义与现状全量诊断

### 1.1 重做动因与业务目标

当前「流程与审批」模块（对应左侧菜单：审批中心、发起申请、模板市场、流程治理、流程设计器、低代码表单、流程监控）由早期新人分批堆叠实现，在前后端架构、数据库范式、视觉交互及全站跨模块联动上均存在系统性硬伤。本次重构目标为**UI/UX、后端服务与数据库全栈推倒重做**：

1. **视觉与交互体验达到现代高密度 SaaS 标杆**：全面基于 `192.168.1.173:/opt/ui-vault`（`affectui` 339 组件 + `kobra` 86 组件）重构 7 大工作台，对齐全站 `tokens.css` 95% 黑白灰极简中性色 + 4 套品牌强调色 + 深浅双模，清除滥用的 AI 装饰组件与硬编码巨石代码。
2. **后端引擎领域驱动净身**：拆分 6 个千行级上帝类，根除终态丢回调、并发无锁、同步 HTTP 占锁、业务规则硬编码侵入引擎、P95 指标造假等 P0/P1 缺陷。
3. **数据库表结构彻底范式收敛**：将现有 46 张混乱、双写、含僵尸表的 `wf_*` 库表推倒重建为 **27 张正交核心表**（26 张核心业务表 + 1 张防篡改审计表，净减 19 张），清除脏种子数据，建立不可变版本冻结链、关联单据防重约束、原子发号与真实耗时分位统计。
4. **全站 50 类业务单据与 12 项平台能力双向闭环**：打通 OA / HR / CRM / Auth 所有审批单据的“发起 → 进度嵌入 → 审批办理 → 终态资源释放回调”完整闭环，严守既有平台内部契约不断裂。

### 1.2 核心技术术语操作级定义

- **BFF 聚合接口（Backend For Frontend Aggregated Endpoint）** = 按单个业务页面或抽屉一次渲染所需完整数据结构，由后端单接口拼装并返回强类型视图对象（VO），消除前端并发瀑布流请求。
- **Outbox 事务发件箱（Transactional Outbox）** = 业务状态更新与待投递跨服务事件在同一本地数据库事务内原子落库，由独立异步投递器幂等发送至消息通道，杜绝服务宕机或中间件瞬断导致的消息丢失。
- **DSL（Domain Specific Language，领域特定语言）** = 本文指流程画布与低代码表单前后端共享的标准化 JSON 结构协议，定义节点、连线、路由条件、控件、校验与权限语义。
- **DMN 决策表（Decision Model and Notation Table）** = 以“输入条件列 + 输出路由列 + 命中策略（首条命中/优先级/多条命中）”构成的表格化分支规则模型，替代手写晦涩条件表达式。
- **DLQ（Dead Letter Queue，死信队列）** = 异步回调或外部 HTTP 触发器超过最大重试次数后转存的持久化异常队列，支持运维排查载荷、一键重放或标记忽略。
- **P50 / P95 分位耗时（50th / 95th Percentile Latency）** = 将统计窗口内所有任务或实例的真实处理耗时从小到大排序后，位于 50%（中位数）和 95% 位置的耗时数值，用于精准衡量常规效率与长尾卡单风险。
- **数据投影裁剪（Schema & Data Projection）** = 服务端在返回表单结构与数据前，按当前用户与审批节点权限物理剔除不可见字段并对敏感字段执行掩码，禁止将敏感明文下发至浏览器。

### 1.3 现状三层全量病灶实测基线

| 层面 | 实测现状量化证据 | 核心缺陷与业务后果 |
| --- | --- | --- |
| **前端 UI/UX 与工程** | 7 大模块核心文件达 11,400+ 行（仅 `ProcessDesignerPage.tsx` 2,383 行 + `ProcessGraphCanvas.tsx` 2,232 行 = 4,615 行）；`@xyflow/react`、`@dnd-kit/*` 已安装但 0 引用 | 1. **流程设计器字段名割裂 Bug**：`CREW` 模式写入 `assigneeType`/`timeoutHours`，属性面板与序列化读写 `approverType`/`slaHours`，导致修改审批人/SLA 后摘要永不刷新；12 类节点中 8 类无属性面板；20+ 处硬编码色值在暗色模式下崩坏。<br>2. **低代码表单能力残缺**：不支持拖拽、`section` 容器无法嵌套子控件、无试填预览、违规使用原生 `<select>`、不支持系统字典/业务单据联动、版本对比靠手输版本号。<br>3. **审批/发起/模板/治理/监控缺陷**：审批中心泳道把无关单据强行首尾串连制造假依赖；审批抽屉缺附件预览下载、缺审批单套打、缺提交校验与高危操作二次确认；发起抽屉无法预演审批路径；模板市场无法配置或预览流程与表单；流程治理分类筛选仅滤当前页 20 条且按钮权限裸露；**流程监控 P50/P95 延迟曲线由前端公式 `avgSec * 1.65 + timeout * 180` 伪造**。<br>4. **视觉拼凑与实时失效**：滥用 `AgentCrew`、`TiltCard`、`GlassFolder`；WebSocket 失效 Key `['workflow','todo']` 与审批中心 `['stage0','approval-tasks']` 失配，审完不刷新。 |
| **后端架构与引擎** | 35 个 Controller（7 种混杂路由前缀）、47 个 Mapper、6 个千行上帝类（`WfTaskServiceImpl` 2,235 行、`WfInstanceServiceImpl` 1,811 行、`NodeExecutionServiceImpl` 1,444 行、`DeadlockDetectionService` 1,285 行、`CountersignServiceImpl` 937 行、`WfDefinitionServiceImpl` 902 行） | 1. **【P0】终态回调丢失与 48 类业务断层**：`ApprovalResultStreamPublisher` 在 `AFTER_COMMIT` `@Async` 直写 Redis Stream 不经 Outbox，宕机即永久丢回调；且仅发通过/驳回，**48/50 类业务在审批中心被撤回/终止/作废后无回调**，导致业务单据永久卡死、冻结预算/假期/库存不释放；对账 Job 已删空。<br>2. **【P0】锁不对称与事务长阻塞**：`recall`/`pause`/`resume`/`invalidateByBusiness` 无实例分布式锁；`TimeoutDetectionServiceImpl` 单事务扫全租户且无锁改派；同步 HTTP 触发器在数据库事务与实例锁内阻塞外调。<br>3. **【P0】跨模块契约错配**：`WorkflowBusinessTypeContributor`（大写 `OA_EXPENSE_CLAIM`）与 OA/CRM 实际发送值（小写 `expense_claim`）分裂，导致超时升级链误归模块；`RemoteWorkflowCrmClient` 调 `/invalidate-business` 直接 404。<br>4. **【P1】引擎强耦合业务 & 性能安全漏洞**：`WorkflowHParticipantPolicy`（709 行）与会议/离职结算发布器把特定业务硬编码进核心引擎；发起目录双层 N+1 查 `LONGTEXT model_json`；查表单权限全量拉实例 ID 拼 `IN`；`WorkflowDirectoryService` 缓存网络异常 30 秒；`WorkflowStreamConsumer` 写死 `PASS` 且不 ACK 死循环；Groovy 黑名单可绕过；WebSocket 允许 `*` 跨域。 |
| **数据库与种子** | `02.cloudflow-workflow.sql` 含 **46 张 `wf_*` 表**；远端 `cloud_flow_db` 线上实测存在大量脏演示数据 | 1. **僵尸与越界表**：6 张发布表（`wf_deploy_window/approval/approval_step/notification/rollback_history/impact`）源码引用 0；`wf_task_attachment` 0 调用；`wf_reconcile_alert` 无写入任务；`wf_callback_side_effect` 仅 HR 使用却放 workflow 脚本。<br>2. **双写镜像与过度碎片化**：`wf_process/task/node_monitor` 与业务主表双写易漂移；3 张告警表割裂；`wf_task_read`/`wf_urge_effect`/`wf_task_add_sign`/`wf_task_delegation` 碎片化。<br>3. **【P0】死信唯一键冲突**：`wf_callback_dead_letter` 建 `UNIQUE(process_instance_id)`，同实例二次外调失败或叠加回调失败必报主键冲突。<br>4. **冗余 JSON 与脏种子**：`wf_process_instance` 同时存 3 份重复变量 JSON；线上 `PROC-00-*` 种子把字典名“性别/审批状态”填进流程 `category` 列。 |

---

## 2. `ui-vault`（`affectui` + `kobra`）组件深度选型与视觉规范

### 2.1 组件库来源与集成规范

`192.168.1.173:/opt/ui-vault`（已验证本地缓存与远端 `http://192.168.1.173:8787/r/registry.json` 完全一致）包含：
- **`affectui`（339 个组件）**：111 个原始 `.tsx`（含全部 `*-clean` 免费组件）+ 268 个还原 `.jsx`，每个组件自带完整交互逻辑与 `docs.md` 文档。
- **`kobra`（96 个注册，86 个已完整提取）**：11 个免费原件 `.tsx`（`free/<slug>/`）+ 75 个高质感企业办公组件（位于 `components.bundle.js` 及 `allchunks/`，基于 `@base-ui/react`、`@tabler/icons-react`、`motion`、`Tailwind v4`）。

**强制集成铁律（防止再次拼凑与门禁违规）**：
1. **源码移植与令牌统一**：严禁直接裸拷自带独立 CSS 或硬编码十六进制色值的组件。所有引入 `src/components/ui/` 的 `affectui`/`kobra` 组件必须统一接入 `src/styles/tokens.css`（`--background`、`--card`、`--border`、`--primary`、`--aui-*`），响应浅/暗双模与 4 套主题强调色，图标 100% 替换为 `@tabler/icons-react`（1.75 描边），全仓仅保留 `tokens.css` 与 `globals.css` 两份样式文件。
2. **剥离全屏壳层**：对 `affectui` 中 `Screens · App screens` 类组件（如 `workflow-builder`、`agent-executions`、`agent-permissions`、`agent-step-inspector`），必须剥离其内置独立侧栏，仅提取核心工作区嵌入 CloudFlow 的 `AppShell`。
3. **淘汰不适配旧组件**：在流程与审批 7 大模块中**彻底移除**语义违和的 `AgentCrew`（AI 协作树）、`TiltCard`（3D 倾斜玩具卡）、`GlassFolder`（装饰文件夹）与 `AgentOverview`（AI 六维卡），改为面向企业流程审批的精准功能组件。
4. **启用已装专业底座**：真正激活 `package.json` 已安装但 0 引用的 `@xyflow/react` v12（专业自由流程图引擎）与 `@dnd-kit/core` + `@dnd-kit/sortable`（低代码表单拖拽与容器嵌套引擎）。

### 2.2 本次需从 `ui-vault` 新移植的核心组件清单

当前 `src/components/ui/` 已安装 30 个 `kobra` 基础原语（`button`, `crm-table`, `sheet`, `dialog`, `alert`, `filter-chips`, `tabs`, `select`, `popover`, `dropdown-menu`, `trace-waterfall`, `toast` 等）。本次重构需按以下清单从 `/opt/ui-vault` 精准补齐并改造：

| 来源库 | 组件标识（slug） | 源码形态（实测） | 核心业务用途与改写要点 |
| --- | --- | --- | --- |
| **kobra** | `grouped-table` | bundle(749KB) | 按分类/状态/风险分组折叠的高密表格（审批中心分组视图、流程治理、告警中心） |
| **kobra** | `resizable` | chunk(`snap-stops`) | 可拖拽缩放多栏分屏（流程设计器三栏、表单设计器三栏、流程治理左树右表） |
| **kobra** | `context-menu` | bundle(749KB) | 画布节点/连线、表单控件、分类树的右键快捷菜单 |
| **kobra** | `menubar` | bundle(749KB) | 流程设计器与表单设计器顶部专业工具菜单栏（文件/编辑/视图/校验/仿真） |
| **kobra** | `combobox` / `multi-select` | bundle / 导出链 `hj` | 可搜索单选与多选胶囊选择器（字典联动、流程范围多选、条件字段选择） |
| **kobra** | `attachment` / `lightbox` / `magnetic-dropzone` | bundle / 导出链 `xk` | 审批抽屉附件卡片预览与下载、图片全屏灯箱、磁吸拖拽上传控件 |
| **kobra** | `accordion` / `collapsible` | chunk / bundle | 节点与表单属性检查器分组折叠面板，消除超长属性页 |
| **kobra** | `toggle-group` / `radio-group` / `slider` / `color-picker` / `calendar` | bundle / chunk | 工具栏模式切换、表单渲染器 42 类控件标准原语（消灭原生 HTML 表单控件）；高敏节点 OTP 核验复用已装 `input-otp` |
| **kobra** | `hover-card` / `progress` / `item` / `drawer` / `qr-code` | bundle / chunk | 悬停看审批人与单据摘要、会签权重/SLA/热迁移进度条、移动端底部滑出审批抽屉、扫码审批 |
| **affectui** | `flow-builder` | JSX (49KB, 无侧栏) | **极简竖向流程编排器**（连线 `+` 号就地增节点、条件分支并排、试跑光束动画） |
| **affectui** | `workflow-builder` | JSX (149KB, 剥离侧栏) | 专业自由画布交互视觉参考（节点卡片规范、端口连线、评论图钉、快捷键体系），结合 `@xyflow/react` 落地 |
| **affectui** | `review-center` | JSX (105KB, 无侧栏) | **审批中心“专注快批工作台”**（按风险/SLA 排序队列 + 焦点审阅 + 快捷键 `A/R/S` + 撤销保护） |
| **affectui** | `approval-card` | JSX (27KB, 无侧栏) | 轻量审批确认卡（工作台快批、审批中心风险标签、SLA 倒计时与通过折叠动效） |
| **affectui** | `agent-trail` | JSX (36KB, 无侧栏) | **全站统一“审批流转轨迹”组件**（完成节点耗时、当前待审虚线环、会签/加签子步骤折叠展开、发起前路径预演） |
| **affectui** | `handoff-swimlanes` | JSX (42KB, 无侧栏) | **单实例跨部门/角色审批泳道图**（修复旧版错串多单据 Bug，清晰展现交接路径与菱形审批关口） |
| **affectui** | `decision-table` | JSX (38KB, 无侧栏) | **网关分支 DMN 条件决策表**（可视化配置条件优先级、字段规则、输出分支，支持输入测试值逐行亮灯演练） |
| **affectui** | `agent-checkpoints` / `commit-trail` | JSX (24KB / 44KB) | **版本历史分支演进轴与变更记录**（流程/表单版本 Git 式回滚分支标识、语义版本标签与校验摘要） |
| **affectui** | `diff-timeline` / `inline-diff` | JSX (42KB / 31KB) | **版本结构化差异对比**（可视化对比流程节点/连线/条件变更与表单字段增删改） |
| **affectui** | `app-directory` | JSX (60KB, 无侧栏) | **发起申请大厅 & 模板市场**（左分类导航 + 搜索 + 置顶常用 + 高密应用卡片，替代 `TiltCard`） |
| **affectui** | `stepper-form` | JSX (46KB, 无侧栏) | 多步骤流程发起向导、运行实例热迁移三步向导 |
| **affectui** | `delegate-board` | JSX (55KB, 无侧栏) | 可视化审批代理与任务改派调度板（展示目标审批人当前待办负载与预计空闲时间） |
| **affectui** | `latency-range` / `plan-vs-actual` | JSX (10KB / 36KB) | **流程监控真实小时级 P50~P95 延迟区间图** + **各节点 SLA 计划耗时 vs 实际平均耗时瓶颈对比** |
| **affectui** | `guardrail-funnel` / `root-cause-tree` | JSX (43KB / 31KB) | **审批流转转化漏斗**（各节点通过/驳回/撤回流失分析）+ **异常/死锁/卡单根因诊断树** |
| **affectui** | `tree-view-clean` / `filter-menu-clean` / `comment-thread-clean` / `code-block-clean` / `data-table` | TSX 原件 / JSX | 多级分类树、高级分组筛选器、审批评论讨论串、脚本/JSON 高亮、节点字段权限电子表格矩阵 |
| **affectui** | `form-field-clean` / `number-input-clean` / `date-picker-clean` / `date-range-picker` / `time-picker-clean` / `tag-input-clean` / `rating-clean` / `dropzone` | TSX 原件 / JSX | 低代码表单 42 类控件高一致性渲染原语 |

### 2.3 七大页面 → `ui-vault` 组件映射总览

| 所属页面 | 路由 | 主骨架组件（Kobra） | 核心特色组件（AffectUI + 专业引擎） |
| --- | --- | --- | --- |
| **1. 审批中心** | `/workflow/tasks` | `crm-table`、`grouped-table`、`filter-chips`、`toggle-group`、`sheet`/`drawer`、`attachment`、`lightbox`、`progress`、`hover-card`、`alert` | `segmented-control-clean`、`filter-menu-clean`、`review-center`、`approval-card`、`agent-trail`、`handoff-swimlanes`、`trace-waterfall`、`comment-thread-clean`、`delegate-board` |
| **2. 发起申请** | `/workflow/launch` | `sheet`/`drawer`、`item`、`magnetic-dropzone`、`combobox`、`alert` | `app-directory`、`stepper-form`、`agent-trail`（实时审批路径预演）、`form-field-clean` 全套控件 |
| **3. 模板市场** | `/workflow/templates` | `filter-chips`、`sheet`、`tabs`、`dialog`、`alert`、`badge` | `app-directory`、`flow-builder`（只读预览模式） |
| **4. 流程治理** | `/workflow/definitions` | `resizable`、`crm-table`、`grouped-table`、`context-menu`、`sheet`、`progress`、`alert` | `tree-view-clean`、`agent-checkpoints`、`commit-trail`、`diff-timeline`、`inline-diff`、`stepper-form`、`dropzone` |
| **5. 流程设计器** | `/workflow/designer` | `menubar`、`resizable`、`context-menu`、`accordion`、`combobox`、`multi-select`、`toggle-group` | `flow-builder`（极简模式）+ `@xyflow/react` 融合 `workflow-builder` 规范（专业模式）、`decision-table`、`data-table`（权限矩阵）、`code-block-clean` |
| **6. 低代码表单** | `/workflow/forms` | `resizable`、`menubar`、`crm-table`、`accordion`、`combobox`、`radio-group`、`slider`、`color-picker`、`calendar`、`sheet`、`qr-code` | `@dnd-kit/*`（真拖拽与容器嵌套）、`form-field-clean` / `number-input-clean` / `date-picker-clean` / `date-range-picker` / `time-picker-clean` / `tag-input-clean` / `rating-clean` / `dropzone`、`agent-checkpoints`、`inline-diff`、`code-block-clean` |
| **7. 流程监控** | `/workflow/monitor` | `crm-table`、`grouped-table`、`sheet`、`tabs`、`alert`、`progress` | `segmented-control-clean`、`kpi-board`、`metrics-dashboard`、`latency-range`、`plan-vs-actual`、`guardrail-funnel`、`root-cause-tree`、`code-block-clean` |

---

## 3. 前端七大模块 UI/UX 详细产品需求

### 3.1 模块一：审批中心（`/workflow/tasks`）

**定位**：全公司员工日常处理所有流程与业务单据审批的唯一主工作台，保留左侧菜单实时待办角标（通过 WebSocket 实时推流自动刷新）。

1. **顶部五段式视图与工具栏**：
   - 使用 `segmented-control-clean` 展示 5 个分段（全部带实时数字角标）：**待我审批（TODO）**、**我已审批（DONE）**、**我发起的（INITIATED）**、**抄送我的（CC）**、**草稿箱（DRAFTS）**。支持路由直达同步（`/workflow/tasks`、`/my-apps`、`/workflow/drafts`、`/workflow/my-agents`、`/workflow/task/:taskId` 均精确落位对应 Tab 或打开抽屉）。
   - 筛选栏：`filter-chips` 提供一键快筛（全部 / 紧急 / 即将超时 / 已超时 / 代理代办 / 所属业务域：通用流程、OA、HR、CRM、系统），右侧挂 `filter-menu-clean` 支持按流程分类、发起人、发起时间区间、状态多维筛选。
   - 右侧操作：视图模式切换（`toggle-group`：高密表格 / 分组表格 / **专注快批模式**）+ 「审批代理设置」入口按钮 + 「批量抄送已读」（仅 CC Tab）。
2. **三大主视图**：
   - **高密表格视图（`crm-table`）**：38px 紧凑行高，支持列宽拖拽与固定操作列；列含单号与标题、所属业务/流程分类标签、当前节点与停留时长（超 75% SLA 琥珀预警、超时红色标红）、发起人（`hover-card` 展示部门岗位）、优先级、状态、快捷动作。支持同节点/无必填项待办的**批量审批**。
   - **分组表格视图（`grouped-table`）**：支持按「业务模块 / 流程分类 / 紧急程度」一键分组折叠，适合审批大户集中清批同类单据（如批量处理 20 张报销单）。
   - **专注快批工作台（`review-center` + `approval-card`）**：专治高层/部门主管批量审批痛点——左侧按风险与超时紧迫度自动排序待办队列，右侧直接聚焦当前单据的摘要与审批卡，支持键盘快捷键（`A` 同意、`R` 驳回并选快捷理由、`S` 跳过、`Z` 撤销），大幅减少反复开关抽屉操作。
3. **沉浸式审批办理抽屉（桌面 `sheet` 920px / 移动端 `drawer` 底部全屏抽屉）**：
   - **单接口加载**：仅发 1 次 `GET /workflow/v2/approvals/workspace/{instanceId}?taskId=` 获取全部渲染上下文。
   - **头部**：流程标题、单号（一键复制）、状态徽标、SLA 剩余倒计时条（`progress`）、打印按钮（接入 `PrintPreviewModal` 支持通用审批单及对应业务单据套打）。
   - **左区（主单据，约 60% 宽）**：
     - 业务单据结构化摘要卡（由后端 `BusinessTypeRegistry` 标准化中文标签映射生成，**彻底消灭英文裸 Key**，附一键跳转对应 OA/HR/CRM 原始业务单据按钮）；
     - 动态低代码表单渲染区（`FormSchemaRenderer` v2：严格按当前节点字段权限呈现只读/可编辑/脱敏掩码；审批点击同意前执行前端必填校验并滚动定位报错字段）；
     - 附件清单区（`kobra/attachment` + `kobra/lightbox`：支持图片灯箱、PDF/Office 单步签名预览与下载，彻底补齐旧版只能看文件名的缺陷）。
   - **右区（流转与协同，约 40% 宽，4 个紧凑 Tab）**：
     - **流转轨迹**：`affectui/agent-trail`（按时间序展现发起、各节点耗时、当前待审人、会签/票签权重进度条 `progress`、加签/委派子步骤折叠）；
     - **跨部门泳道**：`affectui/handoff-swimlanes`（严格限定**当前单实例**，以参与部门/角色为泳道，展示单据流转交接箭头与菱形审批关口）；
     - **耗时瀑布图**：`kobra/trace-waterfall`（可视化每节点等待耗时 vs 处理耗时，一眼看出卡在哪一关）；
     - **流程图 & 评论**：只读高亮流程图（已完成绿、当前蓝脉动、驳回红）+ `comment-thread-clean` 审批过程协同讨论。
   - **底部吸底动作栏（按后端 `allowedActions` 与任务形态动态渲染，高危动作强制 `alert` 二次确认）**：
     - 常规审批人（`APPROVAL`）：同意、驳回（弹窗支持 5 种策略：退回发起人 / 退回上一节点 / 退回指定历史节点 / 驳回重审直返当前节点［关键路由字段变更自动重算分支］ / 驳回直接终止）、转办、委派征询、加签（前加签/后加签/并行加签，全部使用 `UnifiedOrgPicker` 选人，**0 手填 ID**）、减签；
     - 经办人（`HANDLING` 办理节点）：主按钮切换为「提交办理完成」（强制校验节点必填字段与必传回单凭证）、转办及可选「退回补材料」；
     - **高敏节点安全核验**：当节点开启手写签名或二次核验时，点“同意/提交办理”弹出手写电子签字板（支持鼠标/触屏签写与复用上次签名，签字图落 `sys_file` 并自动带入套打审批单）和/或登录密码、`kobra/input-otp` 短信/TOTP 二次验证码弹窗；
     - 发起人：催办（含防刷频次冷却提示）、撤回（二次确认并告知将同步释放关联业务单据状态）；
     - 流程管理员（仅限权限 `workflow:process:intervene`）：挂起、恢复、强制终止、强制转派。
4. **个人代理设置抽屉（`sheet` + `delegate-board`）**：
   - 支持**新建、编辑、停用、删除**（含二次确认）个人代理规则；
   - 支持选择代理模式（全权代理 `AGENT` / 协办意见 `AGENT_ASSIST`）、生效时间窗、代理人（`UnifiedOrgPicker`，实时展示对方负载）、**适用流程范围**（`multi-select` 选择全部流程或指定多个已发布流程，修复旧版写死 `[]` 的缺口），并提供冲突与影响任务预览。

### 3.2 模块二：发起申请（`/workflow/launch`）

**定位**：全员统一流程发起入口与草稿续填大厅，让员工“找得快、填得顺、发前看得清审批链路”。

1. **发起大厅（`affectui/app-directory`）**：
   - 左侧树形分类导航（真实读取 `wf_category`，含“全部流程 / 常用收藏 / 最近发起”虚拟分组）；
   - 顶部快捷条：展示用户最近 3 条未提交草稿（`kobra/item`，支持一键继续填报或删除）+ 实时防抖搜索（支持拼音首字母匹配，复用已装 `pinyin-match`）；
   - 主区域高密应用卡片：展示流程图标、名称、一句话说明、所属业务域标签、平均办结耗时、收藏星标；未配置完整模型的草稿流程不在发起大厅暴露。
2. **统一流程发起抽屉（`sheet` 880px，含实时审批路径预演）**：
   - 取消新旧两套割裂弹窗，全员默认支持自动草稿保存（防抖 3 秒自动存草稿 + 离开未保存提醒）。
   - **左右分栏（或超多字段时启用 `stepper-form` 分步填报）**：
     - 左侧：自动生成的默认标题（支持按规则模板如“{发起人}-{流程名}-{日期}”可改）、动态表单填报区（含完整前端实时校验与明细子表自动汇总）、附件磁吸上传（`magnetic-dropzone`）；
     - 右侧：**实时审批路径预演面板（`affectui/agent-trail`）**——当用户修改影响路由的关键字段（如报销金额、请假天数、部门）时，防抖调用后端 `POST /workflow/v2/launch/preview-route`，动态渲染将要经过的完整审批节点、实际审批人头像/姓名与条件分支命中的路径！若某节点配置为“发起人自选审批人”，直接在该节点下方内联 `UnifiedOrgPicker` 选择，并在提交前做强校验。

### 3.3 模块三：模板市场（`/workflow/templates`）

**定位**：沉淀企业高频审批最佳实践，实现“所见即所得预览 + 一键克隆落地（含流程与表单）”。

1. **模板广场（`affectui/app-directory` + `kobra/filter-chips`）**：
   - 左侧分类树复用统一 `wf_category`，支持按来源（官方预置 / 企业沉淀）、场景标签、安装热度/最新排序与关键词搜索。
2. **模板双视图预览抽屉（核心补齐旧版空洞缺陷）**：
   - 点击任意模板打开 `sheet`（860px）：
     - Tab 1 **流程结构预览**：渲染只读 `flow-builder` 节点流，清晰展示审批层级、条件分支与抄送人策略；
     - Tab 2 **配套表单预览**：以 `FormSchemaRenderer` 只读模式预览该模板自带的表单字段、布局与子表结构；
     - Tab 3 **适用说明与引用统计**：说明业务场景、安装次数及最近更新日志。
   - 点击「使用此模板」：弹窗输入新流程名称、自动生成唯一 `processKey`、选择目标分类与“是否同时克隆配套表单”，确认后原子创建流程草稿与表单并直达流程设计器。
3. **管理员模板治理（严格按 `workflow:template:manage` 权限控制）**：
   - 支持直接从已有流程定义「沉淀为模板」（自动打包最新 `graph_json` + 绑定表单 `schema_json`，解决旧版只能手填元数据的问题）、编辑模板元信息与标签、上下架及删除（二次确认）。

### 3.4 模块四：流程治理（`/workflow/definitions`）

**定位**：流程管理员全生命周期管理台账，将分类、定义、版本、差异对比、回滚、热迁移、导入导出与归档收口为一个高内聚控制台。

1. **左右可拖拽分屏（`kobra/resizable`）**：
   - **左侧多级分类树（`affectui/tree-view-clean` + `kobra/context-menu`）**：支持真实多级分类树创建、拖拽/编辑排序、重命名、停用/删除（有绑定流程时禁止删并提示迁移）。
   - **右侧流程定义台账（`crm-table` / `grouped-table`）**：**全部筛选（`categoryId`、`status`、`businessType`、`keyword`）与分页 100% 由服务端执行**，修复旧版仅滤当前页的 Bug；每行展示流程名称、`processKey`、绑定业务类型徽标、当前线上版本（如 `v3 · 1.2.0`）、是否存在未发布草稿徽标、在途运行实例数、状态（启用/停用/归档）、最近发布人；所有写按钮严格按 `@SaCheckPermission` / `hasPermission` 控制可见性。
   - 顶栏支持切换到「归档库」视图（一键恢复或永久清理，带在途实例安全校验与二次确认）及「批量导入/导出」（导出包含流程+表单+字段权限的标准化 `.cloudflow.json` 升级包，导入走 `dropzone` 预检冲突解决弹窗）。
2. **版本历史、结构差异与热迁移抽屉（`sheet` 860px）**：
   - **Tab 1 版本演进（`affectui/agent-checkpoints` + `commit-trail`）**：Git 分支式可视化呈现全部不可变历史版本、发布说明、语义版本、变更类型（`major/minor/patch`）、回滚来源关系、在途实例分布；点击任意历史版本可预览只读画布或发起一键回滚（生成新版本号，带二次确认）。
   - **Tab 2 版本结构差异对比（`affectui/diff-timeline` + `inline-diff`）**：通过两个**版本下拉选择器**（废除手输数字框）任选两个版本，逐项高亮展示新增节点、删除节点、修改审批人/SLA/条件表达式及表单字段权限差异。
   - **Tab 3 在途实例热迁移向导（`affectui/stepper-form`）**：
     - Step 1 选择源版本（自动带出该版本在途实例数）与目标已发布版本；
     - Step 2 兼容性分析（自动区分“节点完全兼容可平滑迁移”与“当前节点已删除需人工指定映射或跳过”的实例列表）；
     - Step 3 选择迁移模式（`COMPATIBLE` 仅兼容迁移 / `FORCE_REMAP` 按映射迁移 / `RESTART` 重启至新版本起点）并二次确认执行，实时展示 `progress` 迁移成功率与失败明细。

### 3.5 模块五：流程设计器（`/workflow/designer`）

**定位**：企业级零代码/低代码流程编排 IDE，兼顾业务人员的上手速度与 IT 架构师的复杂逻辑编排深度。

1. **整体布局与顶部控制栏**：
   - 顶部单行 `menubar` + 流程标题/状态/版本胶囊 + 4 大同屏模式切换（`segmented-control-clean`）：
     1. **极简流模式（默认）**：基于 `affectui/flow-builder` 改造的钉钉/飞书级竖向结构流，每条连线自带 `+` 按钮就地插入节点，条件分支自动并排对齐，支持拖拽调整分支优先级。
     2. **专业画布模式**：基于 `@xyflow/react` v12 渲染，1:1 遵循 `affectui/workflow-builder` 的卡片视觉、圆滑贝塞尔连线、缩放/自适应、快捷键、右键菜单（`context-menu`）与评论图钉，支持多入边自由汇聚、并行/包容网关、子流程等任意 DAG 拓扑；**双模式读写同一份标准 v2 `WorkflowGraphDSL`**（注：若专业画布绘制了无法转为树形的复杂交错拓扑，切回极简模式时明确提示原因并保持专业模式编辑）。
     3. **字段权限矩阵**：基于 `affectui/data-table` 改造，行=当前绑定表单全部字段（含明细子表列 `subTable.col`），列=开始节点（`__START__`）+ 全部审批/会签/抄送节点；单元格提供四态下拉（隐藏 / 只读 / 可编辑 / 必填）+ 脱敏规则（不脱敏 / 手机号 / 身份证 / 银行卡 / 金额遮罩）；支持**整列批量设置**与一键应用预设模板（参考 `affectui/agent-permissions`）。
     4. **分支条件决策表（DMN）**：基于 `affectui/decision-table` 改造，将流程中所有排他/包容网关条件聚合为清晰的条件决策表视图，可直接可视化编辑条件组合（且/或、等于/大于/包含/属于部门等，零手写语法）并输入模拟数值逐行亮灯演练命中分支。
   - 右上操作：保存草稿（支持 `Ctrl+S` + 未保存离开拦截）、静态预检（一键扫描孤立节点、无结束路径、死锁环路、空审批人、未配置条件等并点击定位到节点）、模拟试跑、发布新版本（弹窗填语义版本号与变更日志）。
2. **三栏可拖拽工作区（`kobra/resizable`）**：
   - **左栏（节点物料与表单大纲）**：折叠分组展示全量 **13 类正交节点**（开始 `START`、审批 `APPROVAL`［内置单人/或签/全员会签/比例会签/顺序签/权重票签］、**经办/办理 `HANDLING`**、抄送 `CC`、排他条件网关 `EXCLUSIVE_GATEWAY`、并行网关 `PARALLEL_GATEWAY`、包容网关 `INCLUSIVE_GATEWAY`、定时等待 `TIMER`、HTTP 触发器 `HTTP_TRIGGER`、安全脚本 `SCRIPT`、子流程 `SUB_PROCESS`、通知与群推送 `NOTIFICATION`、结束 `END`）+ 当前绑定表单字段快捷一览（支持就地“新建/编辑关联表单”直达抽屉，切换表单时智能校验并清理失效权限项）。
   - **右栏（全 13 类节点属性检查器，使用 `kobra/accordion` 分组折叠，彻底消除旧版字段名错位 Bug 与空白面板）**：
     - **全局流程属性**（未选节点时显示）：流程名称、`processKey`、所属分类树、绑定低代码表单（带预览入口）、关联业务类型（`BusinessType` 下拉选择，供 OA/HR/CRM 业务单据绑定）、标题模板、发起人权限范围（全员/指定部门/角色/人员）、**全流程同人去重策略**（不去重 / 仅相邻节点自动跳过 / 全流程仅首次审批后续跳过 / 全流程仅末次审批前面跳过；经办与强制手写签名节点默认受保护不跳过）、**流程防重与互斥规则**（支持按发起人+唯一字段组合互斥或日期区间重叠拦截，如禁止同一员工重叠日期重复请假）。
     - **审批节点属性（唯一规范字段名，杜绝双套 Key）**：
       - 审批人来源（**10 类全覆盖**）：指定成员 / 部门主管 / **表单所选部门的主管（`FORM_DEPT_MANAGER`，如费用承担部门主管）** / **连续多级主管（支持按层级数、目标职级、目标角色或距根部门深度封顶）** / 指定角色 / 指定部门 / 发起人本人 / 发起人自选（含候选池与人数上下限）/ 表单人员字段 / 调用方服务端冻结审批人（`FROZEN_FROM_CALLER`）；
       - 审批方式：单人 / 或签（ANY）/ 会签（ALL）/ 比例会签（PERCENT）/ 顺序签（SEQUENTIAL）/ 职级权重票签（WEIGHT，支持自定义成员权重或读取 HR 职级权重）；
       - 异常、自审与重提策略：审批人为空处理（自动跳过 / 转流程管理员 / 阻断提交）、自审策略（允许自审 / 自动通过 / 自动转上级）、节点级动作开关（允许退回及 5 种退回策略，**退回修改重提默认开启“关键路由字段变更时强制重算分支”**、允许转办/征询/加签/减签、必填审批意见）；
       - **高敏节点安全核验**：强制手写电子签名（可配置是否允许复用本人上次签名）、二次身份核验（无 / 登录密码 / 短信验证码 / TOTP 动态口令）；
       - SLA 超时配置：时限时长 + 计时模式（自然时 / 工作日历时 `WORKDAY`）+ 超时动作（仅提醒 / 自动通过 / 自动驳回 / 按升级链转派）。
     - **经办/办理节点属性（`HANDLING`）**：办理人来源（同审批人 10 类策略）、办理必填字段清单（绑定表单字段权限中的可编辑+必填项）、必传凭证说明、是否允许退回发起人补充材料、是否要求手写签收确认、SLA 办理时限。
     - **抄送节点属性**：抄送对象（指定人/角色/部门主管/表单部门主管/表单变量）+ 允许发起人补充抄送人开关。
     - **通知与群推送节点属性（`NOTIFICATION`）**：零代码配置 4 类通道——站内信、**外部/内部邮件（支持选表单邮箱字段）**、**企微/钉钉/飞书群机器人 Webhook（仅引用平台加密密钥别名，不存明文 URL/Secret）**、短信；内置 Markdown 富文本变量模板编辑器（支持插入 `{{process.title}}`、`{{starter.name}}`、`{{form.xxx}}`）及触发时机（流转经过 / 流程通过 / 节点超时）。
     - **网关节点属性**：排他/包容分支条件可视化配置器（字段 + 操作符 + 阈值，无需手写表达式）+ 默认分支标记；汇聚策略（等待全部激活分支 / 任意首个到达分支）。
     - **定时等待属性**：相对延时（分/时/天，支持工作日历）/ 指定表单日期字段 / 绝对时间点 / Cron 表达式。
     - **HTTP 触发器属性**：请求方法、URL（支持 `{{form.xxx}}` 模板变量）、请求头/密钥引用（仅选加密密钥别名，不存明文）、Body（`code-block-clean`）、执行模式（异步默认 / 同步受限超时）、失败策略（入死信队列 `TO_DLQ` / 忽略继续 / 挂起流程）。
     - **脚本节点属性**：受控安全表达式/Groovy 沙箱编辑器（`code-block-clean` + 变量提示 + 语法预检）。
     - **子流程节点属性**：选择已发布子流程、父子变量入参/出参映射表、同步等待/异步触发模式。
3. **底部内存仿真试跑控制台**：
   - 点击「试跑」滑出底部面板，自动按绑定表单生成测试输入表（可填模拟金额、天数、虚拟发起人），调用 `POST /workflow/v2/designer/simulate` 在服务端**纯内存执行**，画布沿实际命中的路径逐节点流光点亮，右侧展开每一步计算出的审批人、条件命中理由、潜在空审批人或死锁警告，零污染数据库。

### 3.6 模块六：低代码表单（`/workflow/forms`）

**定位**：企业级拖拽表单建模与数据采集平台，同时服务于流程审批与独立业务填报，支持 **42 类标准控件**（38 类业务与复合控件 + 4 类布局容器）、容器嵌套、数据联动、明细子表 Excel 批量导入、跨字段校验、版本治理及独立表单数据台账。

1. **表单资产台账与独立数据管理视图**：
   - 顶栏精简指标卡（表单总数、已发布、草稿、被流程引用数）+ 服务端真实分页筛选 `crm-table`（展示表单名称、`formKey`、最新版本、关联流程数、累计提交数、状态、更新时间）；
   - 操作：新建表单、设计画布、**数据管理（独立表单数据台账）**、一键克隆、版本历史与字段级差异对比（`agent-checkpoints` + `inline-diff` 下拉选版本精确列出增/删/改字段及属性变更）、删除（被运行中流程引用时安全拦截）、导出/导入 Schema JSON，严格按 `workflow:form:*` 权限控制；
   - **独立表单数据台账抽屉/子视图（面向纯低代码表单如 IT 报修、行政申报、意见征集）**：按当前表单 Schema 动态渲染业务列（支持自定义列显示、按任意表单字段值与流程状态多维组合筛选 `filter-menu-clean`）、点击行查看关联流程抽屉或单据详情，并支持基于 `cloudflow-common-excel`（`fastexcel`）**一键导出 Excel**（服务端强制执行字段权限与敏感脱敏裁剪，需 `workflow:form:data:export` 权限）。
2. **全屏拖拽表单设计器（`kobra/resizable` 三栏 + `@dnd-kit` 真拖拽）**：
   - **顶部工具栏（`kobra/menubar`）**：表单名称、`formKey`、撤销/重做、一键切换 4 种画布态：**设计态 / 桌面试填预览 / 移动端预览（390px 模拟框） / Schema JSON（`code-block-clean`）**、表单级规则设置（跨字段提交校验）、保存新版本（自动计算 `schema_digest`，无变更不产生冗余版本）。
   - **左栏（42 类标准化控件库，按 5 组折叠：10 + 14 + 7 + 7 + 4）**：
     - 基础输入（10）：单行文本、多行文本、富文本（DOMPurify 安全防护）、数字、金额（千分位+中文大写自动联动）、手机号、邮箱、链接、密码、**自动流水号（`serial-no`，配置前缀/日期格式/位数/按日或月或年归零，提交时服务端原子定号防重）**；
     - 选择与日期（14）：下拉单选、下拉多选、单选组、多选组、开关、日期、日期时间、时间、日期区间、**工作日历时长计算套件（`date-range-duration`，选起止日期/上午下午半天或小时粒度，调用后端节假日日历自动剔除周末与法定节假日计算真实天数/工时）**、**省市区行政区划级联（`region-cascader`）**、**通用多级级联选择（`cascader`，支持静态树/字典树）**、评分、滑块；
     - 组织与业务引用（7）：人员单选、人员多选、部门单选、部门多选、岗位/职级选择、**业务实体选择（关联 `BusinessEntityPicker`：客户/合同/项目/供应商/产品/预算）**、**关联已有审批单（`linked-process`，可选目标流程与允许状态，支持开启独占防重复引用，选单后回显摘要卡并可点开原单据）**；
     - 附件、签章与复合（7）：文件上传（`magnetic-dropzone`）、图片上传（带灯箱）、**手写电子签名板（`signature`，支持鼠标/触屏签写、复用上次签名、存入 `sys_file` 并印入套打模板）**、**地理位置定位/选点（`location`）**、**移动端扫码录入（`scan-code`，扫资产码/发票码）**、**明细子表（`sub-table`，支持子表列拖拽排序、行增删复制、列级汇总 SUM/AVG/COUNT/MIN/MAX，以及下载子表 Excel 模板、上传 Excel 批量导入与直接从 Excel `Ctrl+V` 多行粘贴解析校验）**、**公式计算字段（基于 `decimal.js`，支持引用主表与子表汇总字段如 `SUM(items.amount) * taxRate`）**；
     - 布局与展示容器（4）：**分组卡片（`section`）**、**多页签容器（`tabs`）**、**折叠面板（`collapse`）**、说明文本/分割线 —— **核心补齐：所有布局容器均作为 `@dnd-kit` Droppable 区域，支持真实嵌套拖入与跨容器移动！**
   - **中栏（24 栅格所见即所得画布）**：支持拖拽调整顺序、卡片右下角快捷切换栅格宽度（1/4、1/3、1/2、整行）、复制/删除、右键菜单；**渲染原语 100% 使用 `ui-vault` 组件，全文件 0 个原生 `<select>`**。
   - **右栏（控件属性、数据源与联动检查器，使用 `kobra/accordion`）**：
     - 基础属性：字段唯一 `id`、标签、占位符、默认值、栅格宽度、帮助提示；
     - 数据源与父子级联过滤（选择类控件）：静态选项列表 / **绑定系统数据字典（`sys_dict_type` 下拉动态加载）** / 绑定业务实体 / **绑定父级字段多级联动过滤（`parentFieldId`，选一级费用类动态过滤二级明细）**；
     - **字段数据联动自动赋值（`dataLinkage`）**：配置“当选人/选部门/选客户/选合同/选关联审批单变化时，自动回填目标字段”（如选人自动带出部门/岗位/工号；选客户自动带出税号与开户行；选关联出差单自动带出预算金额），后端安全白名单字段投影返回；
     - 校验与脱敏：必填、最小/最大值、长度、正则预设（身份证/税号/邮编等安全无回溯正则）、默认脱敏规则；
     - 联动与跨字段校验（可视化配置，无需手写代码）：条件显隐（`visibleExpr`）、条件禁用（`disabledExpr`）、公式编辑器（点选字段与函数插入）、**表单级跨字段提交校验规则（`crossFieldValidations`，如“实际报销总额 ≤ 关联出差单预算金额”“结束日期 ≥ 开始日期”，前后端双重强校验）**。
   - **试填预览态**：完整运行 `FormSchemaRenderer` v2，实时体验条件显隐、字段联动赋值、工作日历时长试算、子表 Excel 粘贴与合计、公式实时重算及点击“模拟提交”展示精确字段级与跨字段校验错误定位。

### 3.7 模块七：流程监控（`/workflow/monitor`）

**定位**：流程运维与管理层全景监控驾驶舱，消灭假数据和重复指标，建立“监测 → 定位 → 诊断 → 干预 → 重放”五步运维闭环。

1. **Tab 1：运行总览大盘（零重复精简 Bento 架构）**：
   - 顶层 `kpi-board`（4 项核心实时指标）：在途实例总数、今日完结数（含环比）、当前超时待办数、近 24h 异常与死信数；
   - 中左 `metrics-dashboard`（7/30/90 天真实发起/完结/驳回趋势面积柱图）；
   - 中右 **`affectui/latency-range`**：展示近 24 小时或 14 天**后端真实聚合的 P50~P95 审批耗时区间**与 SLA 红线（**彻底删除前端公式编造逻辑**）；
   - 下层 **`affectui/plan-vs-actual`**：Top 10 高频审批流程的“节点 SLA 计划耗时 vs 实际平均耗时”对比图，直击慢节点瓶颈。
2. **Tab 2：全量实例检索与运行态干预**：
   - 服务端全量分页 `crm-table` + `filter-menu-clean`（按业务模块、流程定义、状态、发起人、是否超期、时间范围组合筛选）；
   - 点击任意实例打开增强版 `ApprovalDrawer`（附管理员干预工具条：挂起、恢复、强制终止、改派当前任务、人工提前结束 `TIMER` 等待节点；所有干预强制填写原因并写入不可变 `wf_audit_log`）。
3. **Tab 3：告警、死信与业务对账中心（三合一运维闭环）**：
   - 分栏/子视图切换（`kobra/tabs`）：
     - **超时与异常告警（`grouped-table`，真实服务端分页）**：展示 `SLA_TIMEOUT`、`ENGINE_ANOMALY`、`BIZ_RECONCILE` 三类统一告警；每条告警支持**一键打开关联实例 `ApprovalDrawer`**、展开 **`affectui/root-cause-tree`** 查看故障根因诊断（如无审批人→组织缺失部门负责人→一键改派；或脚本异常→查看堆栈→重试节点）、执行 SLA 处置（催办/立即升级/强制转派）或标记解决；
     - **回调与触发器死信队列（DLQ）**：列表展示 `wf_dead_letter` 中投递失败的跨服务业务回调和 HTTP 外调死信，点击滑出抽屉用 `code-block-clean` 查看完整请求载荷与失败原因，支持勾选批量安全重放（`POST /workflow/v2/monitor/dlq/{id}/replay`）或标记忽略；
     - **SLA 升级链规则配置**：按业务模块（`OA / HR / CRM / AUTH / WORKFLOW`）可视化配置 L1/L2/L3 超时分钟数、动作（通知/改派/升级至上级或指定角色）与启停开关。
4. **Tab 4：审批效能与转化分析**：
   - **`affectui/guardrail-funnel`**：按所选流程展示“发起总数 → 初审通过 → 复审通过 → 终审完结”转化漏斗与各环节驳回/撤回占比；
   - 效能排行表（`crm-table`）：按流程定义、部门、审批人三个维度统计平均处理耗时、P95 耗时、超期率、催办响应提速比，支持按权限导出分析报表。

### 3.8 双模式流程 DSL、低代码表单 DSL 与前端模块化拆分规范（对应决策 D-02）

#### 3.8.1 标准 `WorkflowGraphDSL v2` 协议与双模式互通边界

前后端唯一共享同一份 `WorkflowGraphDSL v2`（存入 `wf_definition_version.graph_json`），所有节点属性键名统一固化，**严禁再出现 `assigneeType` 与 `approverType`、`timeoutHours` 与 `slaHours` 双套字段名**：

```json
{
  "schemaVersion": 2,
  "preferredMode": "SIMPLE",
  "layoutDirection": "TB",
  "nodes": [
    {
      "id": "node_start",
      "type": "START",
      "title": "发起申请",
      "position": { "x": 360, "y": 40 },
      "config": {}
    },
    {
      "id": "node_approve_1",
      "type": "APPROVAL",
      "title": "部门主管审批",
      "position": { "x": 360, "y": 180 },
      "config": {
        "approverSource": "DEPT_MANAGER",
        "approverIds": [],
        "roleCodes": [],
        "formDeptField": null,
        "escalationStopRule": { "mode": "MAX_LEVEL", "maxLevel": 2, "stopJobLevel": null, "stopRoleCode": null, "stopDeptDepth": null },
        "formUserField": null,
        "initiatorSelectConfig": { "candidateType": "ALL", "candidateIds": [], "min": 1, "max": 5 },
        "signMode": "SINGLE",
        "passPercent": 100,
        "weightConfig": { "mode": "HR_JOB_LEVEL", "passWeight": 2.0, "customWeights": [] },
        "emptyAssigneePolicy": "BLOCK",
        "selfApprovalPolicy": "ESCALATE_LEADER",
        "verification": { "requireSignature": false, "allowReuseSignature": true, "secondaryAuth": "NONE" },
        "actions": {
          "allowReject": true,
          "rejectStrategies": ["TO_INITIATOR", "TO_PREVIOUS_NODE", "TO_SPECIFIED_NODE", "RETURN_TO_CURRENT", "TERMINATE"],
          "recalculateOnRoutingFieldChange": true,
          "allowTransfer": true,
          "allowConsult": true,
          "allowAddSign": true,
          "allowRemoveSign": true,
          "commentRequiredOnApprove": false,
          "commentRequiredOnReject": true
        },
        "sla": {
          "enabled": true,
          "durationMinutes": 1440,
          "calendarMode": "WORKDAY",
          "timeoutAction": "ESCALATE"
        }
      }
    },
    {
      "id": "node_handle_1",
      "type": "HANDLING",
      "title": "财务打款上传回单",
      "position": { "x": 360, "y": 320 },
      "config": {
        "handlerSource": "ROLE",
        "roleCodes": ["finance_cashier"],
        "requiredFields": ["paymentVoucher", "paidDate"],
        "allowReturnForSupplement": true,
        "requireSignature": false
      }
    },
    {
      "id": "node_notify_1",
      "type": "NOTIFICATION",
      "title": "推送财务群播报",
      "position": { "x": 360, "y": 460 },
      "config": {
        "channels": ["IM_BOT", "EMAIL"],
        "botSecretAlias": "wecom_finance_group_bot",
        "emailTargets": ["finance@company.com"],
        "templateMarkdown": "【{{process.title}}】已打款完结，金额：{{form.totalAmount}} 元"
      }
    }
  ],
  "edges": [
    {
      "id": "edge_1",
      "source": "node_start",
      "target": "node_approve_1",
      "label": "",
      "priority": 1,
      "isDefault": true,
      "conditionGroup": {
        "logic": "AND",
        "rules": [
          { "field": "form.amount", "operator": "GTE", "value": 5000 }
        ]
      }
    }
  ],
  "settings": {
    "titleTemplate": "{starterName}-{processName}-{date}",
    "dedupMode": "KEEP_FIRST",
    "duplicateGuard": {
      "enabled": true,
      "mode": "DATE_RANGE_OVERLAP",
      "uniqueFields": [],
      "dateRangeField": "leaveRange",
      "scopeStatuses": ["RUNNING", "PASSED", "AUTO_PASSED"],
      "conflictMessage": "该日期区间已有在途或已通过的同类申请，请勿重复提交"
    },
    "allowInitiatorWithdraw": true,
    "allowApproverRecall": false,
    "allowUrgentUrge": true,
    "urgeCooldownMinutes": 60
  }
}
```

**极简竖向流（`SIMPLE`）↔ 专业自由画布（`PRO`）双向转换判定规则**：
1. **无损双向互转范围**：单起点 `START` → 线性串联节点 → 标准结构化分支（1 个 `EXCLUSIVE_GATEWAY`/`PARALLEL_GATEWAY`/`INCLUSIVE_GATEWAY` 分出 N 条路径并汇入同一个显式汇聚节点或各自直达 `END`）。在此范围内，极简流增删节点自动按 Dagre 层次算法同步更新 `position.{x,y}`，专业画布拖放编辑后切回极简流可 100% 无损还原树形结构。
2. **仅专业画布编辑边界（防静默丢边）**：当用户在专业画布绘制了**跨分支交错连线（交叉边）**、**非对称多入边自由汇聚（非网关节点同时拥有 ≥2 条入边）**或**显式回环边**时，序列化器自动将 `preferredMode` 标记为 `"PRO"`；若用户点击切回「极简流」，弹出清晰提示卡列出不兼容的具体节点/连线名称（如“审批节点 B 存在多条跨分支入边汇聚，仅支持在专业画布编辑”），**严禁静默丢弃或篡改连线**。
3. **节点类型统一正交表（13 类，0 语义重叠）**：`START`、`APPROVAL`、`HANDLING`、`CC`、`EXCLUSIVE_GATEWAY`、`PARALLEL_GATEWAY`、`INCLUSIVE_GATEWAY`、`TIMER`、`HTTP_TRIGGER`、`SCRIPT`、`SUB_PROCESS`、`NOTIFICATION`、`END`（原 `COUNTERSIGN` 收归 `APPROVAL.config.signMode`，消灭双节点歧义）。

#### 3.8.2 标准 `FormSchemaDSL v2` 协议（支持 42 控件、容器嵌套、子表导入、数据联动与跨字段校验）

```json
{
  "schemaVersion": 2,
  "layout": { "columns": 24, "labelPosition": "TOP", "gutter": 16 },
  "items": [
    {
      "id": "applyNo",
      "type": "serial-no",
      "label": "报销单号",
      "span": 12,
      "serialRule": { "prefix": "BX-", "datePattern": "YYYYMMDD", "digits": 4, "resetCycle": "DAILY" }
    },
    {
      "id": "linkedTrip",
      "type": "linked-process",
      "label": "关联出差申请单",
      "span": 12,
      "targetProcessKeys": ["business_trip"],
      "allowedStatuses": ["PASSED", "AUTO_PASSED"],
      "exclusiveLock": true,
      "dataLinkage": [
        { "sourceProp": "form.budgetAmount", "targetFieldId": "tripBudget" },
        { "sourceProp": "form.destination", "targetFieldId": "city" }
      ]
    },
    {
      "id": "sec_basic",
      "type": "section",
      "label": "申请基本信息",
      "span": 24,
      "collapsible": true,
      "children": [
        {
          "id": "expenseCategory",
          "type": "cascader",
          "label": "费用科目",
          "span": 12,
          "required": true,
          "dataSource": { "mode": "SYS_DICT_TREE", "dictType": "oa_expense_category" }
        },
        {
          "id": "leaveDuration",
          "type": "date-range-duration",
          "label": "出差/请假时段与天数",
          "span": 12,
          "granularity": "HALF_DAY",
          "useHolidayCalendar": true
        }
      ]
    },
    {
      "id": "expenseItems",
      "type": "sub-table",
      "label": "费用明细",
      "span": 24,
      "allowAdd": true,
      "allowDelete": true,
      "allowCopyRow": true,
      "allowSort": true,
      "allowExcelImport": true,
      "allowClipboardPaste": true,
      "maxRows": 100,
      "columns": [
        { "id": "itemName", "type": "text", "label": "费用说明", "required": true, "width": 220 },
        { "id": "amount", "type": "money", "label": "金额(元)", "precision": 2, "required": true, "width": 160 }
      ],
      "summaryColumns": [
        { "columnId": "amount", "aggregation": "SUM", "label": "合计金额" }
      ]
    },
    {
      "id": "totalAmount",
      "type": "formula",
      "label": "报销总额",
      "span": 12,
      "precision": 2,
      "showChineseUpper": true,
      "formulaExpr": "SUM(expenseItems.amount)"
    },
    {
      "id": "applicantSign",
      "type": "signature",
      "label": "申请人电子签名",
      "span": 12,
      "allowReuseLast": true
    }
  ],
  "crossFieldValidations": [
    {
      "id": "val_budget_cap",
      "expr": "form.tripBudget == null || form.totalAmount <= form.tripBudget",
      "message": "报销总额不得超过关联出差申请单的核定预算",
      "targetFieldIds": ["totalAmount", "linkedTrip"]
    }
  ]
}
```

#### 3.8.3 前端目录与代码规模拆分铁律（彻底终结 2,000+ 行巨石文件）

- **单文件行数红线**：新写页面与组件文件原则上控制在 **300~500 行**以内，严禁出现超过 800 行的单体巨石组件。
- **前端目录标准规划**：
  - `src/components/patterns/workflow/`（跨模块公共导出，供 OA / HR / CRM / Auth / Workplace 直接复用）：
    - `ApprovalDrawer.tsx` + 子面板（`ApprovalHeader.tsx`、`ApprovalBusinessCard.tsx`、`ApprovalAttachmentList.tsx`、`ApprovalActionBar.tsx`、`ApprovalTraceTabs.tsx`）
    - `EmbeddedApprovalTimeline.tsx`（嵌入业务单据详情抽屉的审批进度 Tab 组件）
    - `ApprovalStatusBadge.tsx`（表格审批状态徽章，点击直接就地打开 `ApprovalDrawer`）
    - `FormSchemaRenderer.tsx` + 控件渲染分发器（`FieldControlSwitch.tsx`、`SubTableField.tsx`、`FormulaEngine.ts`）
  - `src/pages/workflow/`（7 大路由页，每页拆独立 `_components/` 子目录）：
    - `ApprovalCenterPage.tsx`（子组件：`QuickReviewWorkspace.tsx`、`AgentRuleDrawer.tsx`、`BatchApproveDialog.tsx`）
    - `LaunchCatalogPage.tsx`（子组件：`WorkflowLaunchDrawer.tsx`、`RoutePreviewPanel.tsx`）
    - `TemplateMarketPage.tsx`（子组件：`TemplatePreviewDrawer.tsx`、`TemplateInstallDialog.tsx`）
    - `ProcessManagePage.tsx`（子组件：`CategoryTreeSidebar.tsx`、`VersionGovernanceDrawer.tsx`、`HotMigrationWizard.tsx`、`PackageImportDialog.tsx`）
    - `ProcessDesignerPage.tsx`（子组件：`SimpleFlowCanvas.tsx`、`ProXyFlowCanvas.tsx`、`DslConverter.ts`、`NodeInspectorPanel.tsx`、`FieldPermissionMatrix.tsx`、`ConditionDecisionTable.tsx`、`SimulationDock.tsx`）
    - `FormManagePage.tsx`（子组件：`FormDndDesigner.tsx`、`FormControlPalette.tsx`、`FormFieldInspector.tsx`、`FormVersionDiffDrawer.tsx`、`FormDataLedgerView.tsx`、`SignaturePadModal.tsx`）
    - `WorkflowMonitorPage.tsx`（子组件：`MonitorOverviewTab.tsx`、`InstanceInterveneTab.tsx`、`AlertDlqCenterTab.tsx`、`EfficiencyFunnelTab.tsx`、`SlaEscalationConfigModal.tsx`）

---

## 4. 全站跨模块集成全景梳理与治理方案

重做「流程与审批」绝不是孤岛改造。经全仓代码实测，`cloudflow-service-workflow` 与全站 **4 大微服务（OA / HR / CRM / Auth）、50 类业务审批单据、12 项平台级基础中枢、4 类外部事件流** 深度交织，必须逐项明确集成契约与改造边界。

### 4.1 全站 50 类业务单据审批接入矩阵与统一治理

#### 4.1.1 现存跨模块集成 4 大硬伤治理

| 跨模块问题 | 实测现状 | 本次重构治本方案 |
| --- | --- | --- |
| **1. 业务类型编码分裂** | `WorkflowBusinessTypeContributor` 写大写 `OA_EXPENSE_CLAIM`，OA/CRM 实际传小写 `expense_claim`；8 种业务未登记注册表，导致超时升级链错归模块、前端业务摘要卡乱显示英文 key | 在 `cloudflow-common-workflow-callback` 建立全站唯一权威枚举/注册契约 `StandardBusinessType`（含 `code`、`module`、`displayName`、`detailRouteTemplate`、`callbackStreamKey`、`summaryFieldSchema`），同步对齐 OA/HR/CRM/Auth 全部 50 类业务 |
| **2. 终态回调单向断层（P0）** | 审批中心撤回/终止/作废时仅硬编码通知会议与离职结算，其余 **48 类业务永不收到回调**，业务表永久卡死 `APPROVING` 且冻结资源不释放 | 引擎状态机所有终态（`PASSED/AUTO_PASSED/REJECTED/WITHDRAWN/TERMINATED/INVALIDATED/CANCELLED`）**100% 同事务写平台 `outbox_event`** → 统一中继至业务模块 Redis Stream；业务回调消费端统一扩展处理 `CANCELLED/WITHDRAWN/TERMINATED/INVALIDATED` 事件释放冻结预算/假期/库存/积分！彻底删除硬编码的会议/结算专用 Publisher |
| **3. CRM 撤回接口 404（P0）** | `RemoteWorkflowCrmClient` 调用 `/inner/workflow/process/invalidate-business`（`@RequestParam`），实际服务端为 `/invalidate-by-business`（`@RequestBody`） | 修正 `RemoteWorkflowCrmClient` 对齐标准 `POST /inner/workflow/process/invalidate-by-business` |
| **4. 跨模块前端零嵌入式体验** | 全站 OA/HR/CRM 提交审批后仅弹 toast，**0 处嵌入审批进度或跳转抽屉**，VO 已带 `instanceId` 却闲置 | 提供前端公共模式组件 `src/components/patterns/workflow/`：`EmbeddedApprovalTimeline`（嵌入单据详情抽屉「审批进度」Tab）与 `ApprovalStatusBadge`（表格状态徽章可点击就地弹出 `ApprovalDrawer`），全站统一接入 |

#### 4.1.2 全量 50 类跨模块业务单据审批生命周期全景表

| 所属模块 | 业务单据数 | 完整业务类型清单（标准化映射） | 发起/审批通过/驳回/撤回终态关键业务副作用 |
| --- | --- | --- | --- |
| **协同办公 OA** (`workflow:stream:approval-callback:oa`) | **19 类** | 费用报销(`OA_EXPENSE_CLAIM`)、付款申请(`OA_PAYMENT_REQUEST`)、采购申请(`OA_PURCHASE_REQUEST`)、预算计划(`OA_BUDGET_PLAN`)、预算调整(`OA_BUDGET_ADJUSTMENT`)、出差申请(`OA_BUSINESS_TRIP`)、合同审批(`OA_CONTRACT`)、耗材领用(`OA_CONSUMABLE_REQUEST`)、会议室预约(`OA_MEETING_BOOKING`)、资产异动(`OA_ASSET_MOVEMENT`)、资产维修(`OA_ASSET_REPAIR`)、项目立项(`OA_PROJECT`)、知识发布(`OA_KNOWLEDGE_DOCUMENT`)、用印申请(`OA_SEAL_APPLICATION`)、印章续期(`OA_SEAL_RENEWAL`)、证照借用(`OA_LICENSE_BORROW`)、证照续期(`OA_LICENSE_RENEWAL`)、用车申请(`OA_VEHICLE_USAGE`)、访客预约(`OA_VISITOR_APPROVAL`) | • 发起预占：报销/付款/采购冻结预算、耗材预占库存、会议锁定档期（携带 `oaRequestToken`）<br>• 通过：合同推送 CRM `CONTRACT_APPROVED`、出差推 HR 考勤事件、预算调整更新台账、知识发布上线<br>• **驳回/撤回/终止**：全量统一释放冻结预算、耗材预占库存、会议室档期与资产锁定 |
| **人力资源 HR** (`workflow:stream:approval-callback:hr`) | **23 类** | 请假/假勤(`HR_TIME_REQUEST`)、加班申请(`HR_OVERTIME`)、调班申请(`HR_SHIFT_REQUEST`)、考勤申诉(`HR_ATTENDANCE_APPEAL`)、工资补正(`HR_PAYROLL_CORRECTION`)、入转调离(`HR_LIFECYCLE`)、离职结算(`HR_SETTLEMENT`)、员工借款(`HR_ADVANCE`)、内推奖金(`HR_REFERRAL`)、招聘需求(`HR_RECRUITMENT`)、Offer 审批(`HR_OFFER`)、调薪审批(`HR_COMP_CHANGE`)、绩效计划(`HR_PERFORMANCE_PLAN`)、绩效结果(`HR_PERFORMANCE_RESULT`)、证明开具(`HR_CERTIFICATE_REQUEST`)、电子合同签署(`HR_CONTRACT_SIGN`)、培训报名(`HR_TRAINING_ENROLLMENT`)、人才盘点(`HR_TALENT_REVIEW`)、继任计划(`HR_TALENT_SUCCESSION`)、福利申领(`HR_BENEFIT_REQUEST`)、积分商城订单(`HR_MALL_ORDER`)、工伤认定(`HR_WORK_INJURY`)、劳动争议(`HR_LABOR_DISPUTE`) | • 发起预占：请假冻结假期额度、商城订单扣减积分与库存、结算锁定版本轮次 `R{rev}`、部分单据带业务分布式锁与服务端冻结审批人<br>• 通过：Offer 幂等转入待入职、入职自动建档建账号、调岗同步 `sys_user.dept_id`、借款推 OA 建付款单、证明自动生成 PDF、培训计数递增<br>• **驳回/撤回/终止**：统一释放冻结假期额度、退回积分与库存、解除结算预留与考勤锁 |
| **客户经营 CRM** (`workflow:stream:approval-callback:crm`) | **7 类** | 报价折扣审批(`CRM_QUOTE`)、续约审批(`CRM_RENEWAL`)、客户信用额度(`CRM_CUSTOMER_CREDIT`)、公海领取/退回(`CRM_CUSTOMER_CLAIM`)、客户分级变更(`CRM_CUSTOMER_LEVEL`)、商机降级/输单(`CRM_OPPORTUNITY_DOWNGRADE`)、原收款退款双级审批(`CRM_REFUND`) | • 通过：续约自动级联建商机 + 调 OA 建合同草稿 + 建回款计划；退款行锁校验余额并生成负向业绩事实 `crm_deal_event`；信用/分级/公海生效并刷新客户健康度<br>• **驳回/撤回/终止**：统一复位单据状态并解锁回款/客户操作锁 |
| **系统治理 Auth** (`workflow:stream:approval-callback:auth`) | **1 类** | 高风险字典变更审批(`AUTH_DICT_CHANGE`) | • 通过：原子生效字典变更并写入 `sys_dict_version` 快照；驳回/撤回保持原字典不变 |

#### 4.1.3 跨模块前端嵌入式审批落位清单（全站 27 个真实业务页面，对应决策 D-03）

严格遵循“只补审批进度展示与就地弹窗体验、不改业务模块既有非审批逻辑”原则，将公共组件 `ApprovalStatusBadge`（列表状态点击弹窗）与 `EmbeddedApprovalTimeline`（详情抽屉新增「审批进度」Tab）按以下清单全量挂载：

| 业务域 | 精确目标页面文件（`cloudflow-frontend/src/`） | 嵌入改造动作 |
| --- | --- | --- |
| **外壳与实时推送** | `components/patterns/app-shell/AppShell.tsx`、`app/App.tsx` | 1. 统一 WebSocket 推送主题 `WORKFLOW_TASK_CHANGED` 失效键集合：`['workflow','approvals']`、`['workflow','workplace-pending']`、`['stage0','workplace-overview']` 及对应 `['business', bizType, bizId]`；<br>2. 侧栏「审批中心」实时角标与顶栏 `RunningNow` 实时同步，移除失效旧离线路径 `/workflow/wf/*`（改用 `/workflow/v2/*`）。 |
| **综合工作台 & 消息中心（2 页）** | `pages/workplace/WorkplacePage.tsx`、`pages/workplace/MessageInboxPage.tsx` | 1. 工作台待审批卡片支持就地弹出 `ApprovalDrawer`（不再整页跳离），快捷发起按钮修正指向 `/workflow/launch`；<br>2. 消息中心收到待办/抄送/审批结果消息时，点击“查看审批单”支持直接弹出 `ApprovalDrawer`。 |
| **协同办公 OA（14 页）** | `pages/oa/finance/ExpensePaymentCenterPage.tsx`、`pages/oa/finance/BudgetCenterPage.tsx`、`pages/oa/contract/ContractCenterPage.tsx`、`pages/oa/procurement/ProcurementRfqPage.tsx`、`pages/oa/procurement/SupplierWorkspacePage.tsx`、`pages/oa/project/ProjectWorkspacePage.tsx`、`pages/oa/project/TimesheetCenterPage.tsx`、`pages/oa/asset/AssetWorkspacePage.tsx`、`pages/oa/consumable/ConsumableCenterPage.tsx`、`pages/oa/seal-license/SealLicenseCenterPage.tsx`、`pages/oa/vehicle/VehicleCenterPage.tsx`、`pages/oa/meeting/MeetingCenterPage.tsx`、`pages/oa/admin/VisitorManagePage.tsx`、`pages/oa/knowledge/KnowledgeBasePage.tsx` | 1. 表格审批状态列统一替换为 `ApprovalStatusBadge`（传入 `instanceId` 与状态，点击就地滑出 `ApprovalDrawer` 查看/催办/撤回）；<br>2. 各业务单据详情抽屉统一追加「审批进度」Tab 嵌入 `EmbeddedApprovalTimeline`；<br>3. `ContractCenterPage` 合同金额阈值配置中的 `processKey` 改为调用 `/workflow/v2/definitions?status=ACTIVE` 下拉选择；<br>4. 全量支持审批中心回跳 `?bizId=...` 参数自动打开对应单据详情抽屉。 |
| **人力资源 HR（7 页）** | `pages/hr/HrAttendanceLeavePage.tsx`、`pages/hr/HrLifecycleSettlementPage.tsx`、`pages/hr/HrPayrollAdvancePage.tsx`、`pages/hr/HrRecruitmentPage.tsx`、`pages/hr/HrPerformanceTalentPage.tsx`、`pages/hr/HrEmployeeRelationPage.tsx`、`pages/hr/HrEssCenterPage.tsx` | 1. 覆盖请假/加班/调班/申诉、入转调离/离职结算、算薪/调薪/借款/福利/商城订单、招聘需求/Offer、绩效计划与结果/培训/人才盘点、工伤/劳资争议、ESS 证明开具全部 23 类业务；<br>2. 消费已有 VO 的 `processInstanceId` 挂载 `ApprovalStatusBadge` 与 `EmbeddedApprovalTimeline`，支持 `?bizId=...` 路由直达。 |
| **客户经营 CRM（3 页）** | `pages/crm/CrmCustomerWorkspacePage.tsx`、`pages/crm/CrmOpportunityQuotePage.tsx`、`pages/crm/CrmReceivablePerformancePage.tsx` | 覆盖客户授信/公海领取/分级变更、商机降级/报价折扣、回款退款/续约共 7 类审批，在列表状态列与详情抽屉嵌入 `ApprovalStatusBadge` 和 `EmbeddedApprovalTimeline`，支持 `?bizId=...` 路由直达。 |
| **系统治理（1 页）** | `pages/system/config/DictManagePage.tsx` | 高风险字典变更记录行挂载 `ApprovalStatusBadge` 与审批轨迹查看。 |

#### 4.1.4 统一回调协议升级契约（`cloudflow-common-workflow-callback`）与企业 IM 边界锁定（决策 D-03 / D-04）

1. **`ApprovalResultDTO` 协议扩展（全量终态覆蓋）**：
   - `approvalResult` 字段由旧版仅 2 值（`APPROVED / REJECTED`）升级为标准 7 态枚举：
     - 正向终结：`APPROVED`（人工终审通过）、`AUTO_APPROVED`（规则或超时自动通过）；
     - 负向/中断终结：`REJECTED`（审批驳回终结）、`WITHDRAWN`（发起人撤回）、`TERMINATED`（管理员强制终止）、`INVALIDATED`（业务端撤单作废）、`CANCELLED`（父流程连带取消）；
   - 新增标准字段：`eventId`（Outbox 幂等事件 ID）、`terminalReason`（撤回/终止原因）、`callbackContext`（透传发起时提交的业务令牌，如 OA `oaRequestToken`、HR `settlementRevision`）。
2. **`ApprovalResultHandler` SPI 统一释放钩子**：
   - 新增默认方法 `default void onClosedWithoutApproval(ApprovalResultDTO dto) { onRejected(dto); }`，供 `WITHDRAWN` / `TERMINATED` / `INVALIDATED` / `CANCELLED` 统一触发；
   - 各业务模块（OA 19 个、HR 23 个、CRM 7 个、Auth 1 个）均按需覆写或继承该钩子，确保**审批中心任意方式终止单据均 100% 释放冻结预算、假期额度、耗材库存、会议室档期、商城积分与业务锁**，并在各自 `wf_callback_side_effect` 或业务表状态守卫中保证幂等。
3. **企业 IM 兼容边界精确锁定（决策 D-04）**：
   - **企业微信（交互式卡片审批）**：保留 `/inner/workflow/im-todo/{scan,project,status}` 与 `/inner/workflow/im-callback/complete` 完整双向验权与幂等链路；新增**6 类实时卡片同步触发事件**（任务生成、任务完成、任务转办、超时升级改派、代理规则生效/失效接管、实例撤回/终止），均由引擎经 Outbox 通知 `cloudflow-auth/im` 刷新对应卡片按钮状态，杜绝企微端出现“已转办或已撤回但卡片仍可点击”的陈旧状态；
   - **钉钉 & 飞书（消息通知 + 深链审批）**：通过统一消息中心推送带结构化摘要字段（经脱敏投影裁剪）的待办通知，统一跳转深链 `{webBaseUrl}/workflow/task/{taskId}`；前端访问该路由时自动鉴权（含 IM 免登网关拦截器）、解析实例并直接展开响应式 `ApprovalDrawer`（桌面侧滑 / 移动端底部全屏抽屉）。

### 4.2 12 项平台中枢与横切集成契约清单（重做红线：100% 保留与增强）

```mermaid
flowchart TB
    WF["cloudflow-service-workflow v2<br/>(流程与审批微服务 + WS 网关)"]

    subgraph BIZ["业务微服务群 (50 类审批单据)"]
        OA["cloudflow-service-oa<br/>(19 类单据 + 综合工作台聚合)"]
        HR["cloudflow-service-hr<br/>(23 类单据 + 职级/员工引用)"]
        CRM["cloudflow-service-crm<br/>(7 类单据 + 审批历史查询)"]
    end

    subgraph PLAT["平台中枢 cloudflow-auth & Gateway"]
        DIR["组织目录/权限/套餐<br/>/inner/auth/users/resolve"]
        MSG["统一消息中心 & 站内信<br/>sys_message_* + Outbox"]
        IM["企业 IM 集成<br/>企微卡片回调 + 钉钉/飞书通知"]
        JOB["定时任务调度平台<br/>@JobHandler 统一调度"]
        SEARCH["全局搜索 / BI 报表 / 打印 / 预览 / OAuth2 / 动态数据源"]
    end

    BIZ -- "Outbox + Feign /inner/workflow/process/*" --> WF
    WF -- "Outbox -> Redis Stream + DLQ" --> BIZ
    WF -- "Feign 批量解析组织/字典/文件/职级" --> DIR
    WF -- "Feign 员工/岗位/职级" --> HR
    PLAT -- "12 个 /inner/workflow/* 内部契约" --> WF
    MSG -- "Outbox SYSTEM_NOTICE_CREATED" --> WF
    WF -- "WebSocket /ws/notifications" --> FE["前端全站实时刷新"]
```

重做后端时必须 100% 兼容或同步演进以下 12 项跨服务集成契约：

| 序号 | 集成方 / 能力 | 内部接口或通道 | 重做要求与改造要点 |
| --- | --- | --- | --- |
| 1 | **综合工作台聚合** (`cloudflow-service-oa`) | `GET /inner/workflow/workplace/pending` | 保留并升级返回结构，增加 `urgentCount`、`overdueCount` 与前 5 条快办卡片摘要；前端工作台点击任务可就地滑出 `ApprovalDrawer` |
| 2 | **全站 WebSocket 推送通道** (`cloudflow-gateway` `/ws/**`) | `/ws/notifications` + `SYSTEM_NOTICE_CREATED` | **关键保护**：全站站内信实时推送寄宿在本服务 WS 网关，重做严禁删除！改造白名单 `AllowedOrigins`，统一推送事件主题（`NOTICE`、`WORKFLOW_TASK_CHANGED`），前端 `App.tsx` 收到后统一失效工作台、侧栏角标与审批中心查询缓存 |
| 3 | **组织架构与汇报线** (`cloudflow-auth`) | `POST /inner/auth/users/resolve` | 废除重复的 `RemoteUserService`；修复 `WorkflowDirectoryService` 异常不缓存；增加对 HR 汇报线（`hr_employee.manager_id`）可选扩展支持 |
| 4 | **员工离职与账号停用联动** (`hr` / `auth`) | Outbox `EMPLOYEE_OFFBOARDED`、`USER_DISABLED` | 合并离职双消费通道为唯一 Outbox；自动停用候选人、标记 `starter_left=1`、按交接人转办待办、停用账号释放任务并触发告警；保留 `WfUserDeletionGuard` 删除前检查 |
| 5 | **企业 IM 待办卡片与审批回调** (`cloudflow-auth/im`) | `/inner/workflow/im-todo/{scan,project,status}` & `/inner/workflow/im-callback/complete` | 100% 保留双向验权、摘要脱敏投影与幂等 `historyId` 审批回调；修复超时改派/转办后同步更新 IM 卡片状态 |
| 6 | **文件上传与安全预览鉴权** (`cloudflow-auth`) | `/inner/auth/workflow-form-files/*` & `/inner/workflow/file-preview/{authorize,download-authorize}` | 彻底删除死表 `wf_task_attachment`，所有流程与表单附件统一落 `sys_file` 并按表单字段可见权限控制预览/下载鉴权 |
| 7 | **打印模板字段级权限裁剪** (`cloudflow-auth`) | `POST /inner/workflow/print/filter` | 消除 `CERTIFICATE`/`EXPENSE_CLAIM`/`PURCHASE_ORDER` 硬编码映射，支持通用 `WORKFLOW_INSTANCE` 审批单套打与全业务类型字段脱敏裁剪 |
| 8 | **全局业务搜索** (`cloudflow-auth`) | `GET /inner/workflow/search` | 保留并同步适配新 `wf_instance` 表，返回权限过滤后的可见流程实例，前端点击直达 `/workflow/tasks?instanceId=...` |
| 9 | **自助 BI 受限报表** (`cloudflow-auth`) | `POST /inner/workflow/report/{code}/query` | 保留 `WF_INSTANCE`、`WF_TASK` 预注册数据集并适配新表结构，新增 `WF_EFFICIENCY` 效能数据集 |
| 10 | **OAuth2 开放资源** (`cloudflow-auth`) | `POST /inner/workflow/oauth2/instance` | 保留双向 Token 校验与受限字段返回契约 |
| 11 | **动态数据源运行时下发** (`cloudflow-auth`) | `POST /inner/workflow/data-source/apply` | 完整保留签名校验与运行时动态数据源切换端点 |
| 12 | **定时任务平台 & 租户套餐 & 节假日** (`cloudflow-auth` / `common`) | `@JobHandler` + `sys_tenant_package` + `HolidayCalendarService` | 定时任务收口为 6 个规范 `@JobHandler`；**SLA 截止时间全面接入 `HolidayCalendarService` 支持工作日历计时**；补齐 `sys_menu` 与租户套餐权限码，清理旧菜单残留路径 |

---

## 5. 后端服务架构彻底重做方案（`cloudflow-service-workflow` v2）

### 5.1 领域分层与包结构重组（消灭 6 个千行上帝类）

严格遵循《00-全局重构总纲》架构红线：1 类 1 文件、0 处 Java `var`、0 处 Controller 暴露 Entity 或 `Map<String, Object>`/`DynamicMapVO`、Mapper 与 XML 1:1 配齐且 Java 层 0 条 Wrapper/SQL 字符串。

```text
com.cloudflow.workflow/
├── api/                                # 外部 REST v2 控制器（仅限 DTO 入参、VO 出参，统一 /v2/** 前缀）
│   ├── ApprovalController.java         # /v2/approvals/** (审批中心、单接口工作台、全套任务/实例动作、代理)
│   ├── LaunchController.java           # /v2/launch/** (发起目录、发起工作台、路径预演、提交、草稿)
│   ├── TemplateController.java         # /v2/templates/** (模板广场、预览、一键安装、管理)
│   ├── DefinitionController.java       # /v2/definitions/** & /v2/categories/** (分类树、定义、版本、热迁移、导入导出、归档)
│   ├── DesignerController.java         # /v2/designer/** (画布加载、原子保存、预检、内存仿真、发布)
│   ├── FormController.java             # /v2/forms/** (低代码表单、版本对比回滚、引用数据、附件)
│   └── MonitorController.java          # /v2/monitor/** (运行大盘、P50/P95、实例干预、告警、DLQ、升级链、效能)
├── inner/                              # 跨服务内部控制器（严格 /inner/workflow/** + @Inner 白名单）
├── domain/                             # 纯物理表 Entity（0 非表字段）、强类型枚举、核心领域模型
│   ├── entity/                         # 严格对应 27 张新表
│   ├── enums/                          # InstanceStatus, TaskStatus, TaskKind, ActionType, NodeType, SignMode, AlertCategory...
│   ├── dsl/                            # 标准 v2 WorkflowGraphDsl, FormSchemaDsl (前后端同构强类型)
│   ├── dto/                            # 按子域分包 (approval, launch, designer, form, definition, monitor)
│   └── vo/                             # 按子域分包，零 Map 透传
├── engine/                             # 【核心引擎内核 — 100% 领域无关，0 业务模块硬编码】
│   ├── core/                           # ExecutionEngine, InstanceStateMachine, GraphCompiler, TopologyValidator
│   ├── executor/                       # NodeExecutor SPI + 13 个独立正交节点执行器 (含 HandlingNodeExecutor, 每个 <250 行)
│   ├── participant/                    # ParticipantResolver SPI + 10 种选人策略 (含 FormDeptManager + 职级/角色封顶多级主管) + DedupPolicy
│   ├── governance/                     # 声明式 GovernancePolicy + DuplicateGuardValidator (防重/日期互斥)
│   ├── gateway/                        # GatewayCoordinator (并行/包容分流与多入边自由汇聚)
│   ├── rewind/                         # RewindPlanner (5 种驳回策略 + 关键路由字段变更强制重算)
│   ├── countersign/                    # CountersignEngine (或签/全签/比例/顺序/权重票签)
│   ├── expression/                     # SafeExpressionEvaluator (无回溯安全 AST 条件求值器 + DMN 决策表求值)
│   ├── sandbox/                        # GroovyWhitelistSandbox (严格白名单 AST + 超时熔断)
│   ├── simulation/                     # InMemorySimulator (零落库内存试跑与发起路径预演)
│   └── migration/                      # HotMigrationEngine (兼容分析与在途实例版本热迁移)
├── service/                            # 领域应用服务（按子域拆小，单类控制在 300~500 行内）
│   ├── approval/                       # ApprovalQueryService, TaskActionService, SecondaryVerifyService, AgentRuleService, CopyService
│   ├── launch/                         # LaunchCatalogService, LaunchDraftService, ProcessStarterService, InstanceLinkService
│   ├── definition/                     # CategoryService, DefinitionService, VersionDiffService, TemplateService, PackageIoService
│   ├── form/                           # FormManageService, FormSchemaValidator, FormPermissionProjector, FormReferenceService, FormLinkageService, FormSequenceService, FormDataLedgerService
│   ├── callback/                       # OutboxLifecyclePublisher, CallbackStreamRelay, DeadLetterReplayService
│   ├── sla/                            # SlaClockCalculator (接入节假日), SlaScanService, EscalationService
│   ├── monitor/                        # MonitorQueryService, MetricAggregationService, AlertService, DeadlockScanner, ReconcileCoordinator
│   └── integration/                    # 组织目录、人员离职/停用、IM卡片、群机器人/邮件推送、打印裁剪(含签名图)、搜索、报表、OAuth2、WS 推送适配
├── lock/                               # 统一分布式锁与防栅栏切面 @WorkflowInstanceLock (Redisson + Fence)
├── client/                             # 精简干净的 Feign Client（删除死代码 RemoteOaService、去重 RemoteUserService）
├── job/                                # 收口为 6 个标准 @JobHandler
└── mapper/                             # 27 个 Mapper，与 resources/mapper/*.xml 100% 1:1 配齐
```

### 5.2 核心引擎状态机与关键机制重设计

#### 5.2.1 规范流程实例状态机（收敛为清晰 10 态）

```mermaid
stateDiagram-v2
    [*] --> RUNNING : 发起提交
    RUNNING --> PAUSED : 管理员挂起
    PAUSED --> RUNNING : 管理员恢复
    RUNNING --> PASSED : 正常终审通过
    RUNNING --> AUTO_PASSED : 规则/超时自动通过
    RUNNING --> REJECTED : 审批驳回终结
    RUNNING --> WITHDRAWN : 发起人撤回
    RUNNING --> TERMINATED : 管理员强制终止
    RUNNING --> INVALIDATED : 业务端撤单作废
    RUNNING --> CANCELLED : 父流程连带取消
    RUNNING --> FAILED : 不可恢复执行异常
    FAILED --> RUNNING : 运维修复重试
    PAUSED --> TERMINATED : 管理员强制终止
    PAUSED --> INVALIDATED : 业务端撤单作废
    PASSED --> [*]
    AUTO_PASSED --> [*]
    REJECTED --> [*]
    WITHDRAWN --> [*]
    TERMINATED --> [*]
    INVALIDATED --> [*]
    CANCELLED --> [*]
```

#### 5.2.2 统一事务性 Outbox 终态回调机制（根除 P0 丢消息与 48 类业务断层）

```mermaid
sequenceDiagram
    participant Op as "审批人 / 发起人 / 管理员"
    participant Eng as "Workflow 引擎 (@WorkflowInstanceLock)"
    participant DB as "workflow DB (本地事务)"
    participant Relay as "Outbox 异步中继器"
    participant Stream as "业务 Redis Stream + DLQ"
    participant Biz as "OA / HR / CRM / Auth 服务"

    Op->>Eng: 同意 / 驳回 / 撤回 / 终止 / 业务作废
    Eng->>DB: BEGIN 事务
    Eng->>DB: 1. 乐观锁更新 wf_instance 终态 + 关闭在途 wf_task
    Eng->>DB: 2. 写不可变 wf_task_action_log + wf_audit_log
    Eng->>DB: 3. 若关联业务单据，同事务写入 outbox_event (含终态枚举 + callbackContext)
    Eng->>DB: COMMIT 事务（原子成功或原子回滚）
    Eng-->>Op: 返回操作结果 + 推 WS 刷新前端
    Relay->>DB: 扫描待投递 outbox_event
    Relay->>Stream: 幂等写入对应业务模块 Stream
    Stream->>Biz: 消费并获取幂等租约 + 实例版本校验
    alt 消费成功
        Biz->>Biz: 更新业务状态 + 执行业务副作用 / 释放冻结预算/假期/库存
        Biz-->>Stream: ACK
    else 连续重试超限
        Stream->>DB: 自动转存 wf_dead_letter (支持同实例多条共存) + 写 wf_alert
    end
```

#### 5.2.3 声明式参与人治理策略（替代 709 行硬编码 `WorkflowHParticipantPolicy`）

所有特殊业务约束（如离职结算回避离职本人、薪酬/借款/退款服务端冻结财务复核人、防止发起人覆盖审批人、强校验业务发起时冻结的流程版本摘要）统一收敛为 `InternalProcessStartReq.governance` 标准结构：
- `immutableVariables: Map<String, Object>`：引擎将其落入独立的 `wf_instance.business_vars_json` 列，任何前端提交的 `formData` 均无法覆盖系统与业务不可变变量；
- `excludedUserIds: Set<Long>`：声明式回避人集合（含已离职/停用账号校验），引擎在所有选人、加签、转办、代理、改派入口统一强制拦截；
- `frozenNodeAssignees: Map<String, List<Long>>`：服务端冻结的节点审批人名单，禁止发起人自选覆盖、禁止超时自动改派与离职自动转交；
- `expectedDefinitionId + expectedModelDigest`：若调用方传入，引擎在启动时强校验目标流程定义与摘要完全匹配，防止发起瞬间流程被篡改。

#### 5.2.4 并发安全、触发器隔离与 SLA 精准化

1. **统一分布式实例锁**：所有修改实例与任务的写入口均挂 `@WorkflowInstanceLock`（Redisson 分布式锁 `wf:lock:inst:{tenantId}:{instanceId}` + 事务提交前锁有效性 Fence 校验），锁顺序恒定先拿分布式锁再开 DB 事务，彻底杜绝死锁与无锁竞态。
2. **外部 HTTP 触发器移出事务**：异步模式通过 Outbox 在事务提交后执行；同步模式先短暂提交进入 `WAITING_TRIGGER` 状态并释放锁，外调完成后再重新加锁推进下一节点，彻底杜绝外部超时拖垮数据库连接池。
3. **分租户短事务 SLA 巡检 + 工作日历计时**：`wfTaskSlaScan` Job 按租户、按任务独立小事务执行，单任务异常仅记入 `wf_alert` 不影响同批其他任务；节点配置 `slaCalendarMode = WORKDAY` 时，统一通过 `HolidayCalendarService` 扣除法定节假日与周末计算 `due_time`；所有系统到期前提醒同步写入 `wf_task_action_log`（类型 `SYSTEM_REMIND`），精确核算催办/提醒提速效果。
4. **安全与缓存加固**：Groovy 脚本启用严格白名单 `SecureASTCustomizer`（仅允许基础运算、集合、字符串、日期与受控只读上下文，超时 2 秒中断）；WebSocket 改为读取 Nacos 白名单 `cloudflow.ws.allowed-origins`；缓存采用按 `tenantId:key` 精细失效，Feign 失败直接降级抛出或返回临时降级信号，**绝不缓存错误结果为 `isAdmin=false`**。

#### 5.2.5 定时任务收口清单（10 个杂乱 Job → 6 个规范 `@JobHandler`）

| Job 标识 | 调度周期建议 | 职责说明 |
| --- | --- | --- |
| `wfTaskSlaScan` | 每 1 分钟 | 扫描到期提醒、超时标红、自动通过/驳回、多级升级链触发（单任务独立事务 + 实例锁） |
| `wfTimerNodeScan` | 每 1 分钟 | 扫描到期的 `TIMER` 定时等待节点并推进流转 |
| `wfAgentRuleSync` | 每 5 分钟 | 扫描生效/到期的个人代理规则并同步在途任务代理归属与 IM 卡片 |
| `wfMetricAggregate` | 每 15 分钟 | 增量聚合 `wf_metric_hourly` 真实运行指标与 P50/P95 分位耗时，并执行运行时死锁与长尾卡单扫描 |
| `wfBizReconcileScan` | 每 30 分钟 | 通过各业务模块轻量 `/inner/{mod}/workflow-reconcile/check` 批量对账在途状态，发现漂移写入统一 `wf_alert(BIZ_RECONCILE)`（**0 跨库直查 SQL**） |
| `wfHousekeeping` | 每日 03:00 | 清理 30 天过期草稿、历史版本无引用冗余数据、已完成网关到达记录归档 |

---

## 6. 数据库全新范式设计方案（46 张旧表 → 27 张正交核心表）

### 6.1 表结构推倒收敛总览（净减 19 张僵尸/双写/碎片表）

| 处置类别 | 涉及旧表（精确合计 46 张） | 新版落地表（精确合计 27 张） | 重构收益 |
| --- | --- | --- | --- |
| **物理删除僵尸与死表（9 → 0）** | `wf_deploy_window`、`wf_deploy_approval`、`wf_deploy_approval_step`、`wf_deploy_notification`、`wf_deploy_rollback_history`、`wf_deploy_impact`、`wf_task_attachment`、`wf_process_snapshot`、`wf_transaction_message` | 全部删除（附件走 `sys_file`，异步消息统一走平台 `outbox_event`） | 直接消除 9 张死表及 DDL 里的无效种子 |
| **移出越界表（1 → 0）** | `wf_callback_side_effect` | 移归业务消费侧脚本（`03.cloudflow-hr.sql` 等） | 严格守住微服务分库边界 |
| **主档与不可变版本解耦（6 → 5）** | `wf_process_category`、`wf_process_definition`、`wf_deploy_record`、`wf_template`、`wf_template_archive`、`wf_hot_update_record` | `wf_category`、`wf_definition`（逻辑主档）、`wf_definition_version`（不可变版本）、`wf_template`（含配套表单）、`wf_hot_migration_log` | 消灭多版本行混杂主档元数据、消灭归档双实体冲突、模板自带完整结构 |
| **低代码表单主档、版本与发号（3 → 5）** | `wf_form_definition`、`wf_form_field_permission`、`wf_form_draft` | `wf_form`、`wf_form_version`、`wf_node_field_permission`、`wf_launch_draft`、**新增 `wf_sequence`**（自动流水号原子发号器） | 历史版本字段权限彻底不可变冻结；高并发表单流水号不重号按周期归零 |
| **实例/任务/关联/轨迹去双写去碎片（16 → 9）** | `wf_process_instance` + `wf_process_monitor`；`wf_node_record` + `wf_node_monitor`；`wf_task` + `wf_task_monitor` + `wf_task_read`；`wf_task_history` + `wf_task_add_sign` + `wf_task_delegation` + `wf_task_urge` + `wf_urge_effect`；`wf_task_candidate`；`wf_countersign_task`、`wf_countersign_vote`；`wf_process_copy` | `wf_instance`、`wf_node_execution`、`wf_task`、`wf_task_action_log`（含签字图片与二次核验标记）、`wf_task_candidate`、`wf_countersign_group`、`wf_countersign_vote`、`wf_copy_record`、**新增 `wf_instance_link`**（关联审批单防重引用） | 根除主表与监控表状态漂移；统一动作流表承载签字/核验/轨迹；关联单据独占锁防重复报销 |
| **网关与个人代理（3 → 3）** | `wf_gateway_activation`、`wf_parallel_join`、`wf_agent_setting` | `wf_gateway_activation`、`wf_gateway_branch_arrival`、`wf_agent_rule` | 保留严格 CHECK 约束与唯一防重键，语义命名统一 |
| **SLA/告警/死信/效能/审计（8 → 5）** | `wf_escalation_chain`、`wf_escalation_log`、`wf_timeout_alert`、`wf_anomaly_alert`、`wf_reconcile_alert`、`wf_callback_dead_letter`、`wf_performance_stats`、`wf_audit_log` | `wf_sla_escalation_rule`、`wf_alert`（三类统一告警 + 根因诊断 JSON）、`wf_dead_letter`（修复唯一键冲突）、`wf_metric_hourly`（真实 P50/P95）、`wf_audit_log`（保留不可篡改触发器） | 消灭 3 张割裂告警表；根除死信表 `DuplicateKeyException`；为监控大盘提供真实分位统计 |

### 6.2 核心实体 ER 关系图

```mermaid
erDiagram
    wf_category ||--o{ wf_definition : "classifies"
    wf_definition ||--o{ wf_definition_version : "has_versions"
    wf_form ||--o{ wf_form_version : "has_versions"
    wf_definition_version }o--o| wf_form_version : "binds"
    wf_definition_version ||--o{ wf_node_field_permission : "defines_perms"
    wf_definition_version ||--o{ wf_instance : "instantiates"
    wf_instance ||--o{ wf_node_execution : "executes"
    wf_instance ||--o{ wf_task : "generates"
    wf_instance ||--o{ wf_task_action_log : "records"
    wf_instance ||--o{ wf_copy_record : "notifies"
    wf_instance ||--o{ wf_gateway_activation : "splits"
    wf_gateway_activation ||--o{ wf_gateway_branch_arrival : "joins"
    wf_task ||--o{ wf_task_candidate : "has_candidates"
    wf_countersign_group ||--o{ wf_countersign_vote : "collects"
    wf_instance ||--o{ wf_alert : "raises"
    wf_instance ||--o{ wf_dead_letter : "captures_failures"
    wf_instance ||--o{ wf_instance_link : "links_to"
    wf_form ||--o{ wf_sequence : "generates_serial"
```

### 6.3 27 张核心表详细设计清单（统一 `InnoDB`、`utf8mb4_0900_ai_ci`、含多租户 `tenant_id`）

| # | 表名 | 主键与核心唯一约束 | 关键业务字段（精要） | 核心索引与设计要点 |
| --- | --- | --- | --- | --- |
| 1 | `wf_category` | PK `category_id(BIGINT)`；UK `(tenant_id, category_code)` | `parent_id`, `ancestors`, `category_name`, `icon`, `sort_order`, `status`, `lock_version` | `idx_cat_tenant_parent(tenant_id, parent_id, sort_order)`；支持多级分类树 |
| 2 | `wf_definition` | PK `definition_id(VARCHAR64)`；UK `(tenant_id, process_key)` | `process_key`, `process_name`, `category_id`, `business_type`, `icon`, `description`, `tags_json`, `active_version_id`, `draft_version_id`, `start_perm_type`, `start_perm_json`, `status(DRAFT/ACTIVE/DISABLED/ARCHIVED)`, `archived_at`, `archived_by`, `lock_version`, `deleted` | `idx_def_cat_status(tenant_id, category_id, status, deleted)`；逻辑主档行独立，列表查询零 `LONGTEXT` 扫表 |
| 3 | `wf_definition_version` | PK `version_id(VARCHAR64)`；UK `(tenant_id, definition_id, version_no)` | `definition_id`, `process_key`, `version_no(INT)`, `semantic_version`, `status(DRAFT/PUBLISHED/DEPRECATED)`, `form_id`, `form_version_no`, `graph_json(LONGTEXT)`, `settings_json(JSON)`, `model_digest(CHAR64)`, `change_type`, `change_log`, `is_rollback`, `rollback_from_ver`, `published_by`, `published_at` | `idx_defver_def_status(tenant_id, definition_id, status, version_no DESC)`；发布后完全不可变 |
| 4 | `wf_template` | PK `template_id(VARCHAR64)` | `category_id`, `name`, `description`, `icon`, `tags_json`, `graph_json(LONGTEXT)`, `form_schema_json(LONGTEXT)`, `is_system`, `usage_count`, `status(ACTIVE/DISABLED)`, `lock_version` | `idx_tpl_cat_status(tenant_id, category_id, status, usage_count DESC)`；自带流程+表单双结构 |
| 5 | `wf_hot_migration_log` | PK `id(BIGINT)` | `definition_id`, `process_key`, `from_version_no`, `to_version_no`, `migration_mode`, `total_count`, `migrated_count`, `skipped_count`, `failed_count`, `detail_json`, `executed_by`, `executed_at` | `idx_hotmig_def(tenant_id, definition_id, executed_at DESC)` |
| 6 | `wf_form` | PK `form_id(VARCHAR64)`；UK `(tenant_id, form_key)` | `form_key`, `form_name`, `category_id`, `description`, `latest_version_no`, `published_version_no`, `status(DRAFT/PUBLISHED/DISABLED)`, `lock_version`, `deleted` | `idx_form_tenant_status(tenant_id, status, deleted)` |
| 7 | `wf_form_version` | PK `form_version_id(VARCHAR64)`；UK `(tenant_id, form_id, version_no)` | `form_id`, `form_key`, `version_no(INT)`, `schema_json(LONGTEXT)`, `schema_digest(CHAR64)`, `change_log`, `is_rollback`, `rollback_from_ver`, `create_by`, `create_time` | `idx_formver_form(tenant_id, form_id, version_no DESC)`；SHA-256 去重避免空版本膨胀 |
| 8 | `wf_node_field_permission` | PK `id(BIGINT)`；UK `(tenant_id, definition_version_id, node_key, field_id)` | `definition_version_id`, `node_key`（`__START__`表示发起）, `field_id`（支持 `subTable.col`）, `visible_flag`, `editable_flag`, `required_flag`, `mask_rule(NONE/PHONE/ID_CARD/BANK_CARD/AMOUNT)` | 强绑定不可变流程版本，历史单据权限永久不漂移 |
| 9 | `wf_launch_draft` | PK `draft_id(VARCHAR64)`；UK `(tenant_id, user_id, definition_id)` | `definition_id`, `definition_version_id`, `user_id`, `title`, `form_data_json(LONGTEXT)`, `node_assignees_json`, `snapshot_digest(CHAR64)`, `lock_version`, `last_saved_at`, `expire_at` | `idx_draft_user(tenant_id, user_id, last_saved_at DESC)`、`idx_draft_expire(expire_at)` |
| 10 | `wf_instance` | PK `instance_id(VARCHAR64)`；UK `(tenant_id, business_key)`、UK `(tenant_id, process_no)` | `definition_id`, `definition_version_id`, `process_key`, `process_name`, `form_id`, `form_version_no`, `process_no`, `title`, `business_type`, `business_id`, `business_no`, `business_key`, `callback_stream_key`, `priority`, `status`（10 态）, `current_node_keys`, `current_node_names`, `start_user_id`, `start_user_name`, `start_dept_id`, `starter_left`, `form_data_json(JSON)`, `business_vars_json(JSON)`, `engine_state_json(JSON)`, `governance_json(JSON)`, `parent_instance_id`, `parent_node_key`, `start_time`, `end_time`, `duration_ms`, `node_count`, `task_count`, `lock_version`, `deleted` | `idx_inst_starter(tenant_id, start_user_id, status, start_time DESC)`、`idx_inst_def_status(tenant_id, process_key, status, start_time DESC)`、`idx_inst_biz(tenant_id, business_type, business_id)`；三份 JSON 职责严格正交 |
| 11 | `wf_node_execution` | PK `execution_id(BIGINT)` | `instance_id`, `node_key`, `node_name`, `node_type`, `attempt_no`, `status(RUNNING/COMPLETED/FAILED/SKIPPED/CANCELLED)`, `executor_id`, `executor_name`, `start_time`, `end_time`, `duration_ms`, `error_message`, `meta_json`, `lock_version` | `idx_nodeexec_inst(tenant_id, instance_id, start_time)`；同时支撑画布高亮与瓶颈统计 |
| 12 | `wf_task` | PK `task_id(VARCHAR64)` | `instance_id`, `node_execution_id`, `node_key`, `node_name`, `task_kind(NORMAL/HANDLING/COUNTERSIGN/ADD_SIGN/CONSULT)`, `sign_mode`, `parent_task_id`, `countersign_group_id`, `assignee_id`, `assignee_name`, `proxy_user_id`, `proxy_user_name`, `agent_rule_id`, `disabled_from_user_id`, `disabled_release_ver`, `status(TODO/COMPLETED/REJECTED/TRANSFERRED/CANCELLED/SUSPENDED)`, `priority`, `read_at`, `create_time`, `claim_time`, `complete_time`, `wait_ms`, `handle_ms`, `due_time`, `next_check_time`, `sla_level(0/1/2/3)`, `is_timeout`, `execution_context_json`, `lock_version` | `idx_task_todo(tenant_id, assignee_id, status, create_time DESC)`、`idx_task_proxy(tenant_id, proxy_user_id, status)`、`idx_task_sla(tenant_id, status, next_check_time, due_time)`、`idx_task_inst(tenant_id, instance_id, status)` |
| 13 | `wf_task_action_log` | PK `action_id(VARCHAR64)` | `instance_id`, `task_id`, `node_key`, `node_name`, `action_type`（含 `COMPLETE_HANDLING` 等统一全动作枚举）, `operator_id`, `operator_name`, `on_behalf_of_user_id`, `on_behalf_of_user_name`, `target_user_ids_json`, `comment(1000)`, `signature_file_id(VARCHAR64)`（电子手写签字图）, `verified_mode(NONE/PASSWORD/SMS_OTP/TOTP)`, `form_delta_json`, `duration_ms`, `last_urge_action_id`, `source_channel(WEB/MOBILE/IM/SYSTEM)`, `source_dedup_key`, `create_time` | UK `(tenant_id, source_dedup_key)`（允许 NULL，供系统提醒/IM 回调幂等）；`idx_act_inst(tenant_id, instance_id, create_time)`、`idx_act_op(tenant_id, operator_id, create_time DESC)` |
| 14 | `wf_task_candidate` | PK `candidate_id(VARCHAR64)` | `instance_id`, `task_id`(可空), `node_key`, `source(NODE_CONFIG/INITIATOR_SELECTED/ADD_SIGN)`, `user_id`, `user_name`, `status(PENDING/CLAIMED/CANCELLED)`, `claim_time`, `lock_version` | `idx_cand_user(tenant_id, user_id, status)`、`idx_cand_inst_node(tenant_id, instance_id, node_key, source)` |
| 15 | `wf_countersign_group` | PK `group_id(VARCHAR64)` | `instance_id`, `node_key`, `node_name`, `sign_mode(ALL/ANY/PERCENT/SEQUENTIAL/WEIGHT)`, `pass_percent`, `total_count`, `voted_count`, `approve_count`, `reject_count`, `total_weight`, `approve_weight`, `reject_weight`, `pass_weight`, `assignee_order_json`, `current_index`, `status(VOTING/PASSED/REJECTED/CANCELLED)`, `complete_time`, `lock_version` | `idx_cs_inst(tenant_id, instance_id, node_key)` |
| 16 | `wf_countersign_vote` | PK `vote_id(VARCHAR64)`；UK `(group_id, voter_id)` | `group_id`, `task_id`, `voter_id`, `voter_name`, `vote_result(PENDING/APPROVE/REJECT/REMOVED/AUTO_PASS/AUTO_REJECT)`, `vote_weight(DECIMAL 8,2)`, `comment`, `vote_time` | `idx_csvote_voter(tenant_id, voter_id)` |
| 17 | `wf_copy_record` | PK `copy_id(BIGINT)`；UK `(tenant_id, instance_id, node_key, user_id)` | `instance_id`, `process_key`, `title`, `node_key`, `node_name`, `start_user_id`, `start_user_name`, `user_id`, `is_read`, `read_time`, `create_time` | `idx_copy_user(tenant_id, user_id, is_read, create_time DESC)`；不冗余存 `form_data` 杜绝越权 |
| 18 | `wf_gateway_activation` | PK `activation_id(VARCHAR64)` | `instance_id`, `gateway_id`, `join_node_key`, `join_type(PARALLEL/INCLUSIVE)`, `activated_branches_json`, `expected_count`, `parent_context_json`, `status(WAITING/RELEASED/CANCELLED)`, `released_at`, `lock_version` | `CHECK(expected_count > 0)`、`idx_gw_inst(tenant_id, instance_id, status)` |
| 19 | `wf_gateway_branch_arrival` | PK `id(BIGINT)`；UK `(tenant_id, activation_id, branch_key)` | `instance_id`, `gateway_id`, `activation_id`, `branch_key`, `arrived_at` | `idx_gwarr_inst(tenant_id, instance_id, gateway_id)` |
| 20 | `wf_agent_rule` | PK `rule_id(VARCHAR64)` | `principal_user_id`, `agent_user_id`, `agent_mode(AGENT/AGENT_ASSIST)`, `definition_ids_json`, `start_time`, `end_time`, `reason`, `status(ACTIVE/DISABLED)`, `lock_version` | `CHECK(end_time > start_time AND principal_user_id <> agent_user_id)`、`idx_agent_prin(tenant_id, principal_user_id, status, start_time, end_time)` |
| 21 | `wf_sla_escalation_rule` | PK `id(BIGINT)`；UK `(tenant_id, business_module, level_no)` | `business_module(OA/HR/CRM/AUTH/WORKFLOW)`, `level_no`, `timeout_minutes`, `action_type(NOTIFY/REASSIGN/ESCALATE)`, `action_target`, `enabled` | 支持监控中心可视化配置 |
| 22 | `wf_alert` | PK `alert_id(BIGINT)`；UK `(tenant_id, dedup_key)`（允许 NULL） | `alert_category(SLA_TIMEOUT/ENGINE_ANOMALY/BIZ_RECONCILE)`, `alert_code`, `severity(INFO/WARN/CRITICAL)`, `instance_id`, `task_id`, `process_key`, `node_key`, `business_module`, `business_type`, `business_id`, `assignee_id`, `level_no`, `summary`, `diagnostic_json(JSON)`（根因树与堆栈）, `resolved_flag`, `resolved_by`, `resolve_action`, `resolve_note`, `alert_time`, `resolved_at`, `lock_version` | `idx_alert_cat_res(tenant_id, alert_category, resolved_flag, alert_time DESC)`、`idx_alert_inst(instance_id)`；纳入 `ignore-tables` 的跨租户运维视图支持按租户筛选 |
| 23 | `wf_dead_letter` | PK `id(BIGINT)`；**UK `(tenant_id, source_type, instance_id, dedup_key)`** | `source_type(BIZ_CALLBACK/HTTP_TRIGGER)`, `stream_key`, `instance_id`, `node_key`, `business_type`, `business_id`, `dedup_key`, `payload_json(JSON)`, `retry_count`, `last_error`, `status(PENDING/REPLAYED/IGNORED)`, `lock_version` | 修复旧表 `UNIQUE(process_instance_id)` 冲突 Bug，支持同实例多条死信并存与安全重放 |
| 24 | `wf_metric_hourly` | PK `id(BIGINT)`；UK `(tenant_id, bucket_hour, process_key)` | `bucket_hour(DATETIME)`, `process_key`, `business_module`, `started_count`, `completed_count`, `rejected_count`, `withdrawn_count`, `timeout_count`, `anomaly_count`, `avg_duration_ms`, `p50_duration_ms`, `p95_duration_ms`, `max_duration_ms`, `node_metrics_json(JSON)` | 支撑监控大盘 7/30/90 天趋势、真实 P50~P95 区间图与 `plan-vs-actual` 瓶颈分析 |
| 25 | `wf_instance_link` | PK `id(BIGINT)`；UK `(tenant_id, source_instance_id, source_field_id, target_instance_id)`；条件独占唯一键 `(tenant_id, exclusive_lock_key)` | `source_instance_id`, `source_field_id`, `target_instance_id`, `target_process_key`, `exclusive_lock_flag(TINYINT)`, `exclusive_lock_key(VARCHAR128)`（独占且源单未撤回/驳回时填 `{targetInstanceId}:{sourceProcessKey}`，释放时置 `NULL`）, `status(ACTIVE/RELEASED)`, `create_time` | 支撑关联已有审批单控件的双向穿透查询与**独占防重复报销约束**（如同一出差单只能被一张有效报销单引用） |
| 26 | `wf_sequence` | PK `id(BIGINT)`；UK `(tenant_id, seq_key, period_key)` | `seq_key(VARCHAR100)`（如 `form:bx_claim:applyNo`）, `period_key(VARCHAR20)`（`20261230` / `202612` / `2026` / `ALL`）, `current_val(BIGINT)`, `lock_version`, `update_time` | 支撑低代码表单 `serial-no` 自动流水号高并发原子递增与按日/月/年归零 |
| 27 | `wf_audit_log` | PK `audit_id(VARCHAR64)` | `operation_type`, `target_type`, `target_id`, `target_name`, `operator_id`, `operator_name`, `operation_reason`, `operation_details_json`, `operation_result`, `ip_address`, `create_time` | 保留数据库 `BEFORE UPDATE`/`BEFORE DELETE` 防篡改触发器（26 张核心业务表 + 1 张合规审计日志表 = **27 张**，较旧版 46 张净减 19 张） |

> 同步清理要求：
> 1. 修正 `application.yml` 中过期 `ignore-tables`（移除不存在的 `workflow_template`、`template_category`，精准登记运维跨租户表 `wf_dead_letter`、`wf_alert`）；
> 2. 清理 `06.cloudflow-business-seed.sql` 与 `07.cloudflow-demo-seed.sql` 中所有 `PROC-00-*` 脏数据（如将“性别/合同类型”误填为流程分类的记录），仅保留干净的 50 类标准业务预置流程、配套低代码表单、多级分类树与精选流程模板；
> 3. 同步更新 `sys_menu`：清理残留旧组件路径（`pages/WorkflowAgentPage`、`pages/WorkflowDraftPage`），为 7 大启用菜单配齐全部细粒度按钮权限码并同步默认角色与租户套餐。

### 6.4 清库重建步骤与干净业务/演示种子规划（对应决策 D-01）

1. **数据库清库重建执行规约**：
   - 在 `cloudflow-backend/db/02.cloudflow-workflow.sql` 顶部显式执行 `DROP TABLE IF EXISTS` 清除全部 **46 张旧 `wf_*` 表**（同时清理旧 `wf_audit_log` 触发器）；
   - 将 `wf_callback_side_effect` 建表语句迁入业务消费侧脚本（`03.cloudflow-hr.sql`），确保 `02.cloudflow-workflow.sql` 100% 仅包含 `cloudflow-service-workflow` 自治的 **27 张新表** + 2 个防篡改触发器；
   - 同步更新 `cloudflow-backend/db/99.cloudflow-clear-all.sql` 中的 `wf_*` 清理清单。
2. **全新干净业务基线种子（`06.cloudflow-business-seed.sql`）**：
   - **二级多级分类树（`wf_category`）**：6 大一级分类 + 16 个二级分类（财务费控［报销/付款/预算/采购］、协同行政［合同/用印证照/用车会议/资产耗材/项目知识］、人力资源［假勤/入转调离/薪酬福利/招聘绩效/员工关系］、客户经营［客户授信/商机报价/回款续约］、系统治理［配置与字典变更］、通用审批［跨部门协作］）；
   - **50 类标准业务预置流程（`wf_definition` + `wf_definition_version` + `wf_form` + `wf_form_version` + `wf_node_field_permission`）**：严格按 4.1.2 全量 50 类业务逐一建立合法的 `WorkflowGraphDSL v2`（`status='ACTIVE'`、`version_no=1`、带真实 SHA-256 `model_digest`）与配套低代码表单，确保 OA/HR/CRM/Auth 任一业务单据发起审批即刻跑通；
   - **12 套模板市场精选模板（`wf_template`）**：通用请示、费用报销、对公付款、合同会签、采购立项、员工请假、加班调休、入转调离、用印申请、固定资产领用、客户授信审批、商机特价报价——每套均含完整 `graph_json` + `form_schema_json`（开箱即可预览与一键安装）；
   - **默认多级 SLA 升级链（`wf_sla_escalation_rule`）**：为 `OA` / `HR` / `CRM` / `AUTH` / `WORKFLOW` 5 大业务域预置标准 L1（超时 24h 提醒当前处理人）、L2（超时 48h 升级抄送直属上级）、L3（超时 72h 标记严重告警并通知流程管理员）。
3. **高质量演示数据重构（`07.cloudflow-demo-seed.sql`）**：
   - **彻底删除所有 `PROC-00-*` 及乱填字典名的脏脚本**；
   - 为默认演示租户（`tenant_id=100000`）生成规范、可验证的演示数据包：15 条涵盖待办/已办/我发起/抄送/草稿/会签中/即将超期/已驳回/已撤回的真实形态实例、30 条完整审批轨迹、近 14 天真实小时级 `wf_metric_hourly`（含合理分布的 `p50_duration_ms` 与 `p95_duration_ms`）、3 条不同类型示例告警（超时/异常/对账，含 `diagnostic_json` 根因树样本）及 2 条示例 DLQ 死信供监控中心开箱演练。

### 6.5 `sys_menu` 菜单树与 30 个细粒度权限码全景（同步清理历史残留）

1. **物理清理旧菜单残留**：修正或停用 `sys_menu` 中指向已不存在前端组件的旧记录（原 `1850` `pages/WorkflowAgentPage`、`1800` `pages/WorkflowDraftPage` 及重复失效菜单）。
2. **7 大启用菜单与 30 个按钮权限码定稿表（同步写入 `06.cloudflow-business-seed.sql` 及默认角色/租户套餐 `WORKFLOW` 模块）**：

| 一级分组 | 子菜单名称 | 路由路径 | 前端组件路径 | 菜单与按钮级权限码清单（全部以 `workflow:` 为前缀） |
| --- | --- | --- | --- | --- |
| **流程与审批** | 审批中心 | `/workflow/tasks` | `pages/workflow/ApprovalCenterPage` | `workflow:task:list`（菜单）、`workflow:task:approve`、`workflow:task:handle`（经办提交）、`workflow:task:reject`、`workflow:task:transfer`、`workflow:task:consult`、`workflow:task:add-sign`、`workflow:task:remove-sign`、`workflow:task:urge`、`workflow:process:withdraw`、`workflow:copy:read`、`workflow:agent:manage` |
| | 发起申请 | `/workflow/launch` | `pages/workflow/LaunchCatalogPage` | `workflow:process:start`（菜单）、`workflow:draft:manage` |
| | 模板市场 | `/workflow/templates` | `pages/workflow/TemplateMarketPage` | `workflow:template:list`（菜单）、`workflow:template:install`、`workflow:template:manage` |
| | 流程治理 | `/workflow/definitions` | `pages/workflow/ProcessManagePage` | `workflow:definition:list`（菜单）、`workflow:definition:edit`、`workflow:definition:publish`、`workflow:definition:archive`、`workflow:definition:migrate`、`workflow:definition:io`、`workflow:category:manage` |
| | 流程设计器 | `/workflow/designer` | `pages/workflow/ProcessDesignerPage` | `workflow:designer:access`（菜单，与 `workflow:definition:edit` 联动授权）、`workflow:designer:simulate` |
| | 低代码表单 | `/workflow/forms` | `pages/workflow/FormManagePage` | `workflow:form:list`（菜单）、`workflow:form:edit`、`workflow:form:publish`、`workflow:form:remove`、`workflow:form:data:view`（表单台账查询）、`workflow:form:data:export`（表单台账导出 Excel） |
| | 流程监控 | `/workflow/monitor` | `pages/workflow/WorkflowMonitorPage` | `workflow:monitor:list`（菜单）、`workflow:process:intervene`、`workflow:alert:handle`、`workflow:dlq:replay`、`workflow:sla:manage`、`workflow:audit:list` |

---

## 7. 规范化 RESTful API v2 契约总览

全面收敛旧版 7 种杂乱路径前缀，前端新代码 100% 对接 `/workflow/v2/**`（经网关转发至服务内 `/v2/**`），严格使用全局唯一分页结构 `PageResult<T>(items, total, pageNum, pageSize)` 与强类型 DTO/VO：

| 模块 | 核心端点 | 说明 |
| --- | --- | --- |
| **审批中心** | `GET /v2/approvals/tasks` | 统一查询 `TODO / DONE / INITIATED / CC / DRAFTS` 分页列表 + 五段角标数 |
| | `GET /v2/approvals/workspace/{instanceId}?taskId=` | 单接口聚合办理工作台（实例摘要、业务结构卡、裁剪后表单、附件预览元数据、全动作权限集、轨迹/泳道/瀑布/流程图、评论） |
| | `POST /v2/approvals/tasks/{taskId}/{approve\|handle\|reject\|transfer\|consult\|add-sign\|remove-sign\|urge}` | 统一任务动作接口（含经办提交 `handle`、高敏签名/二次核验令牌校验、批量审批 `POST /v2/approvals/tasks/batch-approve`） |
| | `GET/POST /v2/approvals/signatures/mine` | 查询/保存当前用户上次电子手写签名（用于一键复用） |
| | `POST /v2/approvals/instances/{instanceId}/{withdraw\|terminate\|pause\|resume}` | 实例控制接口（全部受 `@WorkflowInstanceLock` 保护，终态统一写 Outbox 回调） |
| | `POST /v2/approvals/instances/{instanceId}/comments` | 审批协同评论（支持 @成员站内信提醒） |
| | `POST /v2/approvals/copies/read` | 单条/批量抄送已读 |
| | `GET/POST/PUT/DELETE /v2/approvals/agent-rules` + `POST /preview` | 个人代理规则全量 CRUD + 影响预览 |
| **发起申请** | `GET /v2/launch/catalog` | 单 SQL 聚合发起大厅（分类树 + 流程摘要 + 常用收藏 + 草稿数，0 N+1） |
| | `POST /v2/launch/favorites/{definitionId}` | 收藏/取消收藏常用流程 |
| | `GET /v2/launch/workspace/{definitionId}?draftId=` | 发起工作台聚合加载（起始节点裁剪表单、自选节点定义、当前草稿） |
| | `POST /v2/launch/preview-route` | **实时审批路径预演**（根据当前填报表单值内存计算预计审批路径与候选人） |
| | `POST /v2/launch/submit` & `POST/DELETE /v2/launch/drafts` | 发起提交与草稿自动保存/删除 |
| **模板市场** | `GET/POST/PUT/DELETE /v2/templates` + `GET /v2/templates/{id}/preview` | 模板列表、双视图结构预览（流程图+表单）与管理 |
| | `POST /v2/templates/{id}/install` & `POST /v2/templates/from-definition/{defId}` | 一键安装模板为流程（可选克隆表单） & 从已有流程沉淀模板 |
| **流程治理** | `GET/POST/PUT/DELETE /v2/categories`（含 `/tree`） | 多级流程分类树维护 |
| | `GET/POST/PUT/DELETE /v2/definitions`（含 `/status`, `/archive`, `/restore`） | 流程定义服务端分页台账、启停、归档恢复 |
| | `GET /v2/definitions/{defId}/versions` + `GET /compare` + `POST /rollback` | 版本历史轴、结构化差异对比、一键回滚生成新版本 |
| | `POST /v2/definitions/{defId}/hot-migrate/{analyze\|execute}` + `GET /history` | 在途实例热迁移兼容性分析、执行与历史记录 |
| | `GET /v2/definitions/export` + `POST /v2/definitions/import/{validate\|apply}` | 流程+表单+权限一体化包导出与校验导入 |
| **流程设计器** | `GET /v2/designer/{definitionId}` | 一体化加载（草稿/最新图 DSL、全局配置、绑定表单字段树、全节点字段权限矩阵、业务类型列表） |
| | `POST /v2/designer/save` & `POST /v2/designer/publish` | 原子保存草稿 / 发布新不可变版本（内置拓扑与死锁校验） |
| | `POST /v2/designer/validate` & `POST /v2/designer/simulate` | 静态规则预检 + 内存沙箱仿真试跑（零落库） |
| **低代码表单** | `GET/POST/PUT/DELETE /v2/forms` + `POST /{formId}/clone` | 表单主档分页台账、创建、克隆、安全删除 |
| | `GET /v2/forms/{formId}/versions` + `GET /compare` + `POST /rollback` | 不可变表单版本链、字段级差异对比与回滚 |
| | `GET /v2/forms/references/{type}` & `POST/GET /v2/forms/files` | 字典/字典树/省市区/岗位/员工/业务实体/关联审批单选项解析与表单附件/签名图上传 |
| | `POST /v2/forms/calc-duration` & `POST /v2/forms/linkage-resolve` | 基于节假日日历计算起止区间真实天数/工时 & 安全白名单字段数据联动赋值解析 |
| | `GET /v2/forms/{formId}/subtable/{fieldId}/template` & `POST /import-parse` | 明细子表 Excel 模板下载 & Excel 上传批量解析校验 |
| | `GET /v2/forms/{formId}/records` & `POST /v2/forms/{formId}/records/export` | 独立低代码表单数据台账分页检索（支持按表内字段筛选）& 权限脱敏裁剪后的 Excel 导出 |
| **流程监控** | `GET /v2/monitor/overview` & `GET /v2/monitor/latency` & `GET /v2/monitor/bottlenecks` | 运行总览大盘、**真实 P50/P95 延迟区间**、SLA 计划 vs 实际瓶颈 |
| | `GET /v2/monitor/instances` + `POST /instances/{id}/intervene` | 全量实例检索与管理员干预（挂起/恢复/终止/改派/提前结束定时等待） |
| | `GET /v2/monitor/alerts` + `POST /alerts/{id}/{handle\|resolve}` | 三合一统一告警台（含根因诊断树数据与催办/升级/改派处置） |
| | `GET /v2/monitor/dlq` + `POST /dlq/{id}/{replay\|ignore}` | 回调与触发器死信查询、安全重放与忽略 |
| | `GET/PUT /v2/monitor/sla-rules` & `GET /v2/monitor/efficiency` | 多级 SLA 升级链配置 & 转化漏斗/效能排行 |

---

## 8. 分阶段实施路线与质量验收门禁

遵循《00-总纲》与开发测试范围公约，按 **“底座与数据库 → 核心引擎与回调闭环 → UI 样板与 7 大页面 → 跨模块嵌入与收口”** 4 个阶段稳健推进，不搞一次性失控大爆炸：

| 阶段 | 核心交付范围 | 阶段基本验证门禁 |
| --- | --- | --- |
| **Phase 1：数据库重建与核心引擎地基** | 1. 落地全新 **27 张表** `02.cloudflow-workflow.sql` 及干净预置种子；<br>2. 搭建 `cloudflow-service-workflow` v2 分层架构、`@WorkflowInstanceLock`、10 态状态机、**13 类正交 `NodeExecutor`（含 `HANDLING` 经办与群机器人/邮件通知）**、**10 类选人策略与 4 种去重模式**、声明式 `GovernancePolicy` + 防重拦截、退回重算、安全表达式与 Groovy 白名单沙箱、原子流水号与关联单据独占锁；<br>3. 落地统一事务性 Outbox 终态回调总线、修复 CRM 404 接口与 `BusinessType` 统一注册、保留全部 12 个 `/inner/workflow/*` 与 WS 网关。 | 后端 `workflow + oa + hr + crm + auth` 编译通过；`scripts/workflow-checks` 关键引擎语义、网关汇聚、并发锁、回调幂等与终态资源释放校验通过；0 处 Java `var`、0 处 Controller 暴露 Entity/Map。 |
| **Phase 2：`ui-vault` 组件移植与双核心工作台（审批中心 + 发起申请）** | 1. 按 §2.2 从 `/opt/ui-vault` 移植并 token 化缺失的 `kobra` 与 `affectui` 核心组件；<br>2. 重做 `ApprovalCenterPage`（含专注快批 `review-center`、单实例 `handoff-swimlanes`、新 `ApprovalDrawer` 含经办提交/高敏手写签名与二次核验/附件预览/套打含签字图/评论/强校验/二次确认、增强代理设置）与 `LaunchCatalogPage`（`app-directory` + 发起抽屉实时路径预演 + 关联审批单选单与防重提示）；<br>3. 修复 WebSocket 实时刷新链路。 | 前端 `type-check + check-imports + check:charts + build` 零错误；端到端跑通“发起预演 → 存草稿 → 提交 → 审批/经办/手写签名核验/退回重算/加签/转办/撤回 → 打印/附件预览 → 代理代办”。 |
| **Phase 3：建模双核心（流程设计器 + 低代码表单 + 模板市场 + 流程治理）** | 1. 重做 `ProcessDesignerPage`（`flow-builder` 极简模式 + `@xyflow/react` 专业模式互通、**全 13 类节点属性检查器含群机器人/职级封顶/高敏核验/防重配置**、`decision-table` 路由表、`data-table` 权限矩阵、内存流光仿真）；<br>2. 重做 `FormManagePage`（`@dnd-kit` 真拖拽与容器嵌套、**42 类控件含手写签名/流水号/关联审批单/级联/工作日历时长/定位扫码**、数据联动赋值与选项过滤、明细子表 Excel 批量粘贴导入、跨字段校验、双端试填预览、字段级版本 diff 及**独立表单数据台账与 Excel 导出**）；<br>3. 重做 `TemplateMarketPage`（双视图预览与一键安装）与 `ProcessManagePage`（多级分类树、服务端分页、`agent-checkpoints` 版本轴、`diff-timeline` 对比、`stepper-form` 热迁移）。 | 端到端跑通“拖拽建表单（容器+42控件+数据联动+子表Excel粘贴+跨字段校验）→ 建流程（双模式+13节点+决策表+权限矩阵+内存仿真）→ 发布 → 存为模板 → 版本回滚与热迁移 → 独立表单数据台账查询导出”。 |
| **Phase 4：流程监控与全站跨模块嵌入收口** | 1. 重做 `WorkflowMonitorPage`（真实 `latency-range` P50/P95、`plan-vs-actual` 瓶颈、`guardrail-funnel` 漏斗、`root-cause-tree` 根因诊断、DLQ 重放、SLA 升级链）；<br>2. 输出公共组件 `EmbeddedApprovalTimeline` 与 `ApprovalStatusBadge`，在 OA / HR / CRM 高频单据抽屉嵌入审批进度与就地打开 `ApprovalDrawer`；<br>3. 全站清理旧死代码（孤立 Store/Hook/Util、`RemoteOaService`、旧表残留配置），完成回归与测试服联调验收。 | 监控 P50/P95 数值与数据库真实抽样 100% 吻合；抽测 OA 报销/合同、HR 请假/离职结算、CRM 报价/退款 6 条跨模块端到端闭环（含审批中心撤回自动释放预算/假期）全部通过。 |

---

## 9. 非功能指标、架构门禁与全栈验收测试矩阵

### 9.1 性能、安全与代码质量刚性门禁（Claude 评审直检项）

| 维度 | 量化指标与强制红线 | 验证方式 |
| --- | --- | --- |
| **接口性能** | 审批中心/发起目录/设计器/监控单屏首屏请求数 `≤ 2` 次（核心抽屉严格 `1` 次 BFF）；发起目录查询 `0` 次 N+1（严禁列表扫描 `LONGTEXT graph_json`）；列表分页 P95 响应 `< 150ms`；内存仿真试跑 `< 300ms`；100 节点专业画布拖拽缩放稳定 `60fps` | 浏览器 Network 抓包 + 服务端 SQL 日志统计 + 大画布渲染测试 |
| **代码规范（后端）** | Java 局部变量 `var` = **`0`**；Controller 出入参暴露 `@TableName` Entity / `Map<String,Object>` / `DynamicMapVO` = **`0`**；Service/Controller 写 `QueryWrapper` 或 SQL 字符串 = **`0`**；Mapper 与 XML 配比 `27:27`；核心服务单类不超过 `600` 行；跨服务直连异库表 SQL = **`0`** | `StaticRuleScanner` 编译阻断 + `mvn -pl cloudflow-service-workflow,cloudflow-common/cloudflow-common-workflow-callback -am test` |
| **代码规范（前端）** | TypeScript `any` = **`0`**；业务私有 `.css` = **`0`**（全仓仅 `tokens.css` 与 `globals.css`）；页面与子组件原生 `<table>` / `<select>` / 硬编码 `#hex` 色值 = **`0`**；表单手填数字主键 ID = **`0`**；单组件文件严控 `≤ 800` 行；所有破坏性操作（撤回/终止/删除/回滚/热迁移/归档）100% 接入 `kobra/alert` 二次确认 | `npm run type-check` + `npm run check-imports` + `npm run check:charts` + `npm run build` |
| **安全合规** | 所有外部端点必带 `@SaCheckPermission`，内部端点必带 `/inner/workflow/**` + `@Inner` 白名单；所有写端点带 `@RepeatSubmit` + `@SysLog`，高危干预带 `@Audit(highRisk=true)` 并落防篡改 `wf_audit_log`；字段权限与敏感脱敏 100% 服务端投影裁剪；Groovy 白名单沙箱 2 秒超时阻断危险反射与 IO；WebSocket 仅允许白名单域名 | 安全单元测试 + 越权接口自动化验证 + 触发器防篡改 SQL 验证 |

### 9.2 分阶段 18 项端到端核心验收场景矩阵

| 阶段 | 编号 | 核心验收场景与预期结果（可逐条实测） |
| --- | --- | --- |
| **Phase 1** | **E2E-01** | **清库重建与种子验证**：全量执行 `01..07*.sql` 零报错；`cloud_flow_db` 存在精确 27 张新 `wf_*` 表、`0` 张旧僵尸表、`0` 条 `PROC-00-*` 脏数据；50 类预置流程与 12 套模板均通过 `TopologyValidator` 校验。 |
| | **E2E-02** | **并发锁与终态 Outbox 回调**：同一实例并发触发「审批同意 + 发起人撤回」，分布式锁串行化仅允许其一成功、另一方返回状态冲突；终态落库与 `outbox_event` 处于同一事务。 |
| | **E2E-03** | **全终态业务资源释放闭环**：OA 费用报销（冻结预算）、HR 请假（冻结假期额度）、HR 离职结算、CRM 报价/退款 5 类代表单据在审批中心执行「撤回」与「强制终止」后，100% 经 Outbox → Stream 自动复位业务状态并释放冻结资源；CRM 业务端撤回不再报 404。 |
| | **E2E-04** | **声明式治理策略与沙箱安全**：以 `governance` 传入回避人与冻结审批人，强制校验发起人无法覆盖、离职本人自动回避、超时无法改派冻结节点；向 Groovy 脚本注入 `Runtime.getRuntime()` / `java.io.File` 被白名单沙箱拦截。 |
| | **E2E-05** | **12 项平台契约回归**：验证综合工作台待办聚合、全站 WebSocket 推送、企微卡片投影与审批回调（含转办/撤回刷新卡片）、附件安全预览鉴权、打印字段脱敏裁剪、全局业务搜索、BI 报表数据集、OAuth2 受限读取、动态数据源下发、定时任务回调、员工离职/停用事件联动全部通过。 |
| **Phase 2** | **E2E-06** | **审批中心全视图与专注快批**：切换 5 段 Tab 与高密表格/分组表格/专注快批（`review-center`）视图；使用键盘快捷键 `A/R/S` 连续快批 3 条待办；WebSocket 推送后侧栏角标与工作台自动刷新。 |
| | **E2E-07** | **沉浸式抽屉完整动作链**：在 `ApprovalDrawer` 完成字段编辑前端必填校验、附件灯箱预览与下载、审批单套打预览、查看单实例泳道与耗时瀑布、协同评论 @提醒、前/并/后加签与减签（全程 `UnifiedOrgPicker` 选人）、5 种策略驳回、带二次确认的撤回/终止。 |
| | **E2E-08** | **个人代理规则全闭环**：新建指定 2 个流程范围的定时代理规则 → 编辑时间窗 → 生效期间新任务自动由代理人可见并标记“代 XXX 审批” → 停用/删除（二次确认）后待办归还。 |
| | **E2E-09** | **发起申请与实时审批路径预演**：在 `LaunchCatalogPage` 收藏常用流程、续填草稿；在发起抽屉输入金额从 3,000 改为 50,000，右侧 `agent-trail` 实时刷新预计审批链路从“部门主管”变为“部门主管 → 财务总监”；对自选审批节点未选人时提交被前端拦截。 |
| **Phase 3** | **E2E-10** | **低代码表单真拖拽与容器嵌套**：拖拽 `section`、`tabs` 容器至画布，向容器内部嵌套拖入字典绑定下拉框、业务实体选择器、明细子表（配 `SUM` 汇总）与公式字段；切换桌面/移动端试填预览验证公式实时重算与条件显隐；保存两版后下拉对比字段级 diff 并回滚。 |
| | **E2E-11** | **流程设计器双模式互通与全节点配置**：在极简流通过 `+` 号编排审批、条件分支、抄送、定时节点 → 一键切换专业画布配置并行/包容网关、HTTP 触发器、脚本与子流程 → 在 DMN 决策表输入测试数据逐行亮灯验证路由 → 在权限矩阵整列配置只读/脱敏 → 内存试跑流光验证路径且数据库零新增实例。 |
| | **E2E-12** | **模板市场双预览与流程治理**：在模板市场预览任意模板的流程图与配套表单 → 一键克隆生成新流程；在流程治理左树新建二级分类、验证跨页服务端分页准确、版本时间轴差异对比与一键回滚、完成在途实例热迁移三步向导。 |
| **Phase 4** | **E2E-13** | **流程监控真实指标与根因运维**：核对 `latency-range` P50/P95 与 `wf_metric_hourly` SQL 聚合值 100% 一致（0 前端估算）；点击告警行展开 `root-cause-tree` 并直达实例 `ApprovalDrawer` 完成改派/挂起/恢复；在 DLQ 面板查看死信载荷并成功重放 1 条回调死信；同实例制造 2 次外调死信无主键冲突。 |
| | **E2E-14** | **全站跨模块业务单据嵌入闭环**：抽测工作台、消息中心、OA（费用报销/合同/会议）、HR（请假/离职结算/借款）、CRM（报价/退款）、字典变更 10 个页面，确认列表状态点击就地弹出 `ApprovalDrawer`、详情抽屉「审批进度」实时展示轨迹、从审批中心点「查看业务单据」精准跳转 `?bizId=...` 打开原单据。 |
| | **E2E-15** | **暗色模式、4 套强调色与移动端响应**：切换浅色/暗色模式及 4 套强调色检查 7 大页面对比度与边框无异常；在 390px 移动视口验证审批抽屉以 `kobra/drawer` 底部形态正常办理全动作。 |
| | **E2E-16** | **权限隔离与死代码清零**：使用普通员工账号验证流程治理/设计器/表单/监控/模板管理按钮按 30 个权限码严格隐藏且接口返回 403；确认旧版死代码、孤立 Store/Hook/Util、`RemoteOaService` 已物理清空。 |
| **Phase 2~3** | **E2E-17** | **流程设计器 5 项强化闭环**：完整走通“表单承担部门主管审批 → 连续多级审批按总监职级封顶（同人全局仅首次审批跳过） → 高敏大额节点强制手写签字 + 密码/OTP 二次核验（签字图带入套打审批单） → 财务经办节点上传回单提交办理 → 群机器人/邮件推送播报”；同步验证退回后调高金额强制重算分支，及重叠日期请假防重拦截。 |
| | **E2E-18** | **低代码表单 6 项强化闭环**：发起报销单自动生成不重号流水号 → 关联已通过出差单自动带出预算金额（再次发起另一张报销单尝试关联同一出差单被独占锁拦截） → 工作日历时长控件跨周末/节假日自动算出正确天数 → 从 Excel 粘贴 10 行明细到子表自动汇总 → 故意填超预算总额触发跨字段校验拦截 → 提交后在独立表单数据台账按字段筛选并导出脱敏 Excel。 |

---

## 10. 本轮全栈重构交付与测试服联机验收记录

- **执行日期**：2026-12-30 ~ 2026-12-31
- **部署环境与版本**：测试服 `192.168.1.173`（前端入口 `http://192.168.1.173:18080`，6 个原生 systemd 微服务 `gateway / auth / workflow / oa / crm / hr` 与 Nacos `cloudflow-prod` 全量健康 `UP` / `6/6`；业务库 `cloud_flow_db`）。
- **数据库正式刷写与种子核验（已通过）**：
  - 已向测试服 `cloud_flow_db` 刷写 `02.cloudflow-workflow.sql`、`06.cloudflow-business-seed.sql`（含增补 `workflow:task:remove-sign` 权限与普通员工角色越权菜单回收）与 `07.cloudflow-demo-seed.sql`（含 5 条演示节点执行耗时样本）。
  - 实测核验：精确 27 张工作流新表 + 1 张 HR 归属 `wf_callback_side_effect`（0 张旧僵尸表、0 条 `PROC-00-*` 脏数据）；22 个二级分类、61 套流程与表单、403 条字段权限、12 套模板、15 条 SLA 规则；`wf_audit_log` 的 `BEFORE UPDATE` / `BEFORE DELETE` 触发器实测返回 MySQL 1644 `ERR.AUDIT_IMMUTABLE`。
- **后端编译、静态规则与单测（已通过）**：
  - 全量 29 模块 Maven 编译与 5 个可执行 fat JAR（`auth`、`workflow`、`oa`、`crm`、`hr`）打包部署通过；`WorkflowCoreEngineTest` 7/7、`SensitiveSerializationTest` 4/4 通过；`StaticRuleScanner` 0 报错（0 白名单）；Java `var` = 0。
  - 联机部署期发现并修复的缺陷：清理 `cloudflow-service-workflow/target` 残留旧版 XML 后纯净重编；为 7 个 Service 中 8 个高风险删除/减签/终止方法补齐 `@Audit(highRisk = true)` 通过 `HighRiskAuditVerifier` 启动期门禁；将 `GroovyWhitelistSandbox` 同步接入 `TopologyValidator` 与 `InMemorySimulator`；将外部配置 `cloudflow-common.yaml` 租户忽略表更新为 `wf_dead_letter / wf_alert` 并对齐 `cloudflow-service-workflow.yaml` 脚本沙箱与 WebSocket 白名单配置；将 `WorkflowBusinessTypeContributor` 全部 50 类跨模块穿透路由对齐前端 `router.tsx` 真实路由（校验 0 处 404 断链）。
- **前端编译、边界扫描与构建（已通过）**：
  - 移植 30 个 `ui-vault` 组件、重建 9 个 `/workflow/v2/**` API 模块、13 个共享模式组件、7 大流程页面及跨模块嵌入；`npm run type-check`（0 错误）、`npm run check-imports`（64 个新版样板页与 402 文件全通过）、`npm run check:charts`（硬编码 `#hex` = 0）、`npm run build`（20.46s 成功）；重构范围内 TypeScript `any` = 0。
  - 联机截图复查与手工体验期修复重部署：收紧 `ProcessManagePage` 列宽解决 1440px 下操作列微裁切；`ProcessManagePage` 与 `TemplateMarketPage` 分类树父节点改为递归聚合子分类计数；`WorkflowMonitorPage` `LatencyRange` 横轴格式化为 `MM-DD` 并补齐瓶颈节点样本；`ProXyFlowCanvas` 补齐 `onNodesChange`（`applyNodeChanges`）解决专业画布节点拖动按住不动松手瞬移与缩略图空白问题。
- **测试服联机接口与浏览器验收结论（已通过，测试态验证码开关已恢复开启）**：
  - 经用户授权在测试服临时关闭 `cloudflow.auth.captcha.enabled` 执行自动化回归并在验收结束后按原文件字节级恢复为 `true`（已验证 `/api/auth/bootstrap` 返回 `captchaEnabled: true`）。
  - **接口与引擎实测通过项**：`E2E-01`（27 表/种子/分类树/模板/SLA 校验）、`E2E-02`（发起提交 + 并发同意/撤回分布锁互斥无 500 + 撤回终态 `WITHDRAWN` 且待办清零 + `outbox_event` 事务写入）、`E2E-03`（OA 报销/合同、HR 假勤、CRM 报价列表接口均 200，`POST /inner/workflow/process/invalidate-by-business` 路由存在且受 `@Inner` 鉴权拦截不再返回 404）、`E2E-04`（`/v2/designer/validate` 与 `/simulate` 均拦截 `Runtime.exec` 与 `java.io.File`，安全表达式 `amount*2+50=300` 正常计算且 `wf_instance` 零落库污染）、`E2E-05`（工作台待办聚合、`/api/ws/notifications` HTTP 101 握手、表单附件上传下载字节一致、全局业务搜索）、`E2E-06 ~ E2E-09`（审批中心 5 Tab、工作区详情、催办、评论、加签、减签、征询与回复、转办、驳回 `END_PROCESS`、代理规则预览/创建/删除、发起目录收藏/草稿/路径预演）、`E2E-10 ~ E2E-12`（表单统计/列表/台账查询、模板双预览与安装删除、定义包导出、设计器加载、版本与热迁移历史）、`E2E-13`（监控总览/P50-P95/告警根因树/死信/SLA/暂停恢复终止与审计落库）、`E2E-16`（普通员工 `zhang` 管理类 9 组接口全 403、员工类 3 组接口全 200）、`E2E-17`（DMN + 多级主管 + 经办 + 通知 6 步内存仿真）、`E2E-18`（节假日感知时长 `calc-duration` 自动跳过 3 天节假日周末、`linkage-resolve` 脱敏联动、原子流水号 `BX-YYYYMMDDxxxx` 递增、关联出差单独占防重拦截 409、子表 Excel 模板与表单数据台账 `.xlsx` 导出）。
  - **无头 Chrome 浏览器与视觉实测通过项**：全部 7 大工作流页面（`/workflow/tasks`、`/workflow/launch`、`/workflow/templates`、`/workflow/definitions`、`/workflow/designer`、`/workflow/forms`、`/workflow/monitor`）及综合工作台 `/dashboard`、CRM 商机页 `/crm/opportunities` 均 0 控制台报错、0 接口失败、0 横向溢出；实测 `ApprovalDrawer` 抽屉交互（SLA 进度条、会签进度、业务卡片、全动作栏）、浅/深色真实主题切换、390px 移动视口（`scrollWidth=390` 无溢出）、普通员工 `zhang` 侧栏零管理入口且直访 4 个管理路由全部呈现 `403 权限不足` 拦截页。
  - **验收范围与遗留说明**：顺带观测到 HR 原有考勤打卡查询接口 `/attendance/records/page` 存在既有空指针（与工作流模块无关，未改动）；本轮及补充全量回归临时创建的测试单据、政策、模板与流程实例均已从测试库清理完毕。
- **2026-12-31 全面回归与缺陷修复复测记录（已通过，安全配置已还原）**：
  - **后端全量单测与静态门禁**：执行 `mvn -pl cloudflow-common/cloudflow-common-workflow-callback,cloudflow-service-oa,cloudflow-service-crm,cloudflow-service-hr,cloudflow-service-workflow,cloudflow-auth -am package`（29/29 模块全通过，含新增 `WorkflowCallbackMetadataTest` 覆盖 `WF:<uuid>` / 遗留 `F:<uuid>` 与非法令牌拦截）及 `cloudflow-common-static-rules` 静态门禁（0 报错、0 白名单、0 处 Java `var`）。
  - **回归发现并修复重部署的 6 类真实缺陷**：
    1. 跨模块穿透路由 404：`WorkflowBusinessTypeContributor` 补齐对齐 50 类业务 `detailRouteTemplate` 与前端 `router.tsx`（校验 50/50 零断链），实测审批中心 5 类代表单据（合同/报销/CRM 报价/HR 请假/用印）点击「跳转源业务单据」全部正常打开（0 报错）；
    2. 专业画布拖拽瞬移与缩略图空白：`ProXyFlowCanvas` 补齐受控本地节点状态 `rfNodes`、`onNodesChange`（`applyNodeChanges`）与主题令牌 `MiniMap` 配色，经真实 CDP 指针按住拖拽实测松手前即实时位移（`initX=760 -> midDragX=914(dx=154) -> dropX=914`、`dragging=True`），缩略图 `7/7` 节点完整渲染；
    3. 根部门/管理员发起审批无主管兜底缺失：在 `ApprovalNodeExecutor`、`HandlingNodeExecutor`、`InMemorySimulator` 补齐 `TRANSFER_ADMIN / ESCALATE_ADMIN / FALLBACK_ADMIN / ASSIGN_ADMIN` 兜底策略并统一 `NodeInspectorPanel` 展示，解除 OA 报销与 CRM 报价提交流程阻断；
    4. 低代码表单半宽字段标题裁切：`FormDndDesigner` 悬停操作条改为右上角悬浮定位（`absolute right-2 top-2 z-10`），复测确认「申请主题」「涉及金额(元)」等半宽标题完整显示无截断；
    5. OA 审批回调令牌格式校验拦截与全终态兼容：`WorkflowCallbackMetadata.TOKEN` 由仅允许 `F:<uuid>` 修正为同时支持 `OaWorkflowBridgeService` 统一生成的 `WF:<uuid>` 与遗留 `F:<uuid>`；同步对齐 `OaMeetingWorkflowService` / `OaMeetingApprovalHandler`、`ConsumableReadService` / `ConsumableRequestAccess` / `ConsumableApprovalService` / `ConsumableRequestApprovalHandler` 及 `CrmRefundApprovalHandler` 的令牌识别与非通过关闭终态（`WITHDRAWN / TERMINATED / INVALIDATED / CANCELLED`）处理；
    6. OA 报销异步回调误触用户数据权限导致预算释放回滚：`ExpenseClaimApprovalHandler.releaseBudget` 由调用带 HTTP `DataScopeUtils.listScope()` 的 `expenseClaimService.getClaimWithItems` 改为直查 `BizExpenseClaimMapper` + `BizExpenseItemMapper`，消除无登录线程回调回滚故障。
  - **OA / HR / CRM 跨模块真实发件箱与回调闭环实测（3/3 全通过）**：
    - **OA 报销**：创建并提交报销单 → 1 秒内经 `outbox_event` 自动绑定真实工作流实例 `wfi_*` → 审批中心撤回（`WITHDRAWN`）→ 1 秒内经 `CallbackStreamRelay` → `workflow:stream:approval-callback:oa` → `ExpenseClaimApprovalHandler` 自动复位为 `REJECTED`（`update_by=workflow-stream`）且预算释放无报错；
    - **HR 请假配额冻结与释放**：提交年假申请 → `hr_leave_quota.frozen_quota` 即时冻结 `+1.00`、`available_quota` 扣减 `-1.00` → 2 秒内经发件箱绑定 `wfi_*` → 工作流强制终止（`TERMINATED`）→ 1 秒内经 HR 回调消费者复位 `hr_time_request.status=CANCELLED`、落库 `wf_callback_side_effect(LEAVE_QUOTA_CANCELLED)` 幂等标记并将冻结配额精确释放还原（`frozen_quota` 归 `0.00`、`available_quota` 全额恢复）；
    - **CRM 报价**：由商机生成并提交报价 → 即时绑定 `wfi_*` → 工作流撤回（`WITHDRAWN`）→ 2 秒内经 CRM 回调消费者自动复位 `crm_quote.status=REJECTED`；三域闭环结束后 `wf:dlq:callback` 死信队列长度 `0`。
  - **全站浏览器跨模块页面巡检（45/45 全通过）**：使用真实登录态无头 Chrome 逐页巡检工作台、消息中心 `/system/message`、流程 7 页及 OA / HR / CRM / 系统治理共 45 条真实路由，全部 0 处 404/403、0 控制台错误、0 接口失败；同步复验审批中心 3 种视图（高密列表 / 按业务域分组 / 快速批阅 `review-center`）、专业/极简画布互切与低代码表单设计器。
  - **安全状态还原核验**：已按字节级备份将测试服 `/data/cloudflow/runtime/config/cloudflow-auth.yaml` 恢复为 `captcha.enabled: true` 并重启 `cloudflow-auth`，实测 6/6 微服务（`19100..19105`）`/actuator/health` 均为 `UP`、`/api/auth/bootstrap` 返回 `captchaEnabled: true`。
- **2026-12-31 双模式画布动态组件动效移植与复测记录（已部署生效）**：
  - **动效移植落地**：从 `ui-vault/affectui` 的 `workflow-builder`（13 组关键帧）与 `flow-builder`（14 组关键帧）提取并全部按主题令牌重写至 `cloudflow-frontend/src/styles/globals.css`（0 私有 CSS、0 硬编码 `#hex`、完整支持暗色模式/4 套强调色与 `prefers-reduced-motion: reduce`）；升级 `ProXyFlowCanvas.tsx`（自定义三层流光彗星连线 `AnimatedWorkflowEdge`、绘线动画、虚线流动连接草稿线 `AnimatedConnectionLine`、节点类型微标签、端口到达呼吸光晕、拖拽阴影抬升、左栏 13 类节点库拖入画布按坐标落点、`自动整理` 与 `居中视图` 悬浮工具条、状态联动 `MiniMap`）、`SimpleFlowCanvas.tsx`（交错入场、纵向连接线光束滴落流光、节点执行扫光进度条与跳过分支柔化虚显）及 `ProcessDesignerPage.tsx` / `SimulationDock.tsx`（每步 480ms 逐节点顺序点亮仿真路径 +「重播流光」按钮）。
  - **门禁、构建与实测验证**：`npm run type-check`（0 错误）、`npm run check-imports`（64 样板页与 402 文件通过）、`npm run check:charts`（`hardcoded_hex=0`）、`npm run build`（21.58s 成功）全量通过并已部署至 `192.168.1.173:/data/cloudflow/runtime/frontend`（线上核验 `index-BjTJdV0v.css`、`ProcessDesignerPage-DycaHBF_.js`、`SimpleFlowCanvas-CSDB9syZ.js` 及 `captchaEnabled: true`）。无头 Chrome 实测确认专业画布三层流光 `wf-pro-trace1`、端口光晕 `wf-pro-port-glow`、底部扫光 `wf-flb-sweep`、真实指针中段拖拽（`dx=126px`、`data-dragging="true"`）、节点库拖拽落点（`6 -> 7` 节点）及极简流纵向光束均生效，并顺带修复分支胶囊标签因 `wf-flb-tag` 占用 `transform` 偏移至左上角的问题（改为独立 CSS `scale` + 外层定位容器，复测坐标 `[592,356]` / `[749,358]` 精准落于曲线中点，0 控制台报错）。
- **临时产物清理与磁盘空间记录**：
  - 本地清理：初验已删除 `scratch/generate_wf_v2_seeds.py`、16 张初验 JPG 截图（`scratch/e2e_shots/`）及 5 个临时 Chrome CDP 目录；全面回归已删除 5 张回归复测 JPG 截图（`scratch/reg_shots/`）及 5 个临时目录；本轮画布动效验证结束后已删除临时验证入口（`__canvas_verify.html`、`src/__canvas_verify.tsx`）、3 张验证 JPG 截图（`scratch/canvas_shots/`，结论已记入本文档，原材料已清理未重新校验）及临时 Chrome CDP 目录（同盘空间波动不单列为本项目释放量）。
  - 测试服清理：已删除 `/tmp/wf_pre_v2_backup.sql.gz` 与 `/tmp/cloudflow-{common,service-workflow,auth}.yaml.bak`，清空回归临时产生的 Redis 死信/测试消息、测试单据及临时假期政策（`hr_leave_quota` 员工 `1001` 配额已精确还原为 `10.00/2.00/0.00/8.00`）；清理前后 `/` 分区可用空间均为 `70G`（已用 `845G -> 846G / 915G`，93%，同盘存在其他宿主机服务，未将磁盘波动归为本项目释放量）；全仓核实无明文口令残留。
