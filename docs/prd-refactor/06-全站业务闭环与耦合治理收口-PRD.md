# CloudFlow Pro 全站业务闭环补齐、耦合治理与架构收口 PRD（06-收口专项）

> 文档版本：v1.0（2026-12-26 全仓代码实测版）  
> 承接文档：[00-全局重构总纲与架构规范-PRD.md](00-全局重构总纲与架构规范-PRD.md)（00~05 重构套装后的全量收口与质量补齐基线）  
> 适用范围：`cloudflow-frontend`（全部 64 个工作台页面与公共组件）、`cloudflow-backend`（`auth` / `workflow` / `oa` / `hr` / `crm` 五大微服务及 `db/06.cloudflow-business-seed.sql`）  
> 执行原则：**严格按 P0 → P1 → P2 顺序分批推进；每批内先打通公共基座与后端契约，再完成页面交互与编译基本测试，杜绝只读空壳、硬编码数字主键与跨库直连债。**

---

## 1. 背景与术语操作级定义

### 1.1 问题总览与精确量化基线

前序全栈重构已完成 `ui-vault` 视觉底座与页面归并（150+ 旧页收敛为 64 个工作台），但在全仓代码实测审计中暴露出三类影响实际业务可用性与代码架构合规性的结构性缺口：

| 审查维度 | 实测精确数量 | 典型表现与业务后果 | 整改目标精确值 |
| --- | --- | --- | --- |
| 多路由合并页未按路径切换页签 | **50** 个多路由页面组件（共 51 个，仅 `PortalPage` 正常） | 点「费用报销」进出差页、点「请假申请」进打卡明细、点「公海池」进全部客户、点「我发起的」进待我审批 | **0** 个路径与默认页签错位 |
| 业务无关或视角冲突的强耦合页 | **5** 个高冲突页面（值班/风控混页 + 印章/车辆/耗材/薪酬员工自助与后台管理混页） | 顶部风险告警错跳 `/crm/customers`；普通员工借章/领耗材/换积分被迫面对无权操作的后台台账 | 值班与风控彻底拆分；自助申请与台账管理按权限/视图清晰隔离 |
| 手填数据库数字主键 ID 的页面 | **11** 个核心页面（共 39 处数字 ID 输入框） | 加签转办填用户 ID、商机/回款/工单填客户 ID、报销/发票填合同和项目 ID、会议/值班填用户 ID | **0** 处业务表单要求用户手填数字主键 ID |
| 缺失的公共模式组件 | **5/9** 缺失（`UnifiedOrgPicker`、`UnifiedFileUploader`、`ImportTaskModal`、`PrintPreviewModal`、`Chart`） | 无法统一选人选部门、无法统一导入/预览/打印/渲染标准图表 | **9/9** 公共模式组件齐全并全站复用 |
| 跨服务/前后端契约与数据同步阻断 | **4** 处硬阻断（门户邀请 400、员工调岗未同步 `sys_user`、审批单跳转仅覆盖 4 类前缀、`15` 个权限码漏写种子 SQL） | 邀请客户门户 100% 报 400；员工调岗后审批找主管与部门数据权限失真；非超管审批/申诉报 403 | **0** 处硬阻断，全链路端到端跑通 |
| 前端退化为只读空壳的核心业务页 | HR **7** 页 + CRM **3** 页 + 系统支撑 **8** 页 = **18** 个页面 | 后端控制器已有完整写接口（HR 单服务即有 200+ 写端点），前端仅保留只读表格或缺失关键流转按钮 | **100%** 恢复核心增删改提交审批与跨模块流转闭环 |
| 底层架构与死代码耦合债 | 后端跨库 XML **52** 个（OA `26` + HR `22` + WF `3` + CRM `1`）+ `OaRuleWarningAdvice` 1 个；前端废弃 `services/api` **74/87** 个（仅 13 个仍有外部引用） | 违反微服务数据库隔离铁律；前端新旧两套请求层并存（`ImportCenterPage` 等绕过 `http.ts`） | 跨库直连 XML 归 **0**；废弃旧接口文件归 **0**；移除响应体篡改拦截器 |

### 1.2 核心术语操作级定义

- **路径-页签双向同步（Route-Tab Sync）** = 当多个菜单路由指向同一个合并工作台组件时，组件依据当前浏览器路径（`location.pathname`）或路由传入的 `defaultTab` 初始化对应激活页签，并在切换页签或点击浏览器前进/后退时保持页面展示内容与目标业务一致。
- **数据契约（DTO Contract）** = 前端发送 JSON 字段名、数据类型、必填项与后端 Spring Controller 接收对象（含严格校验注解 `@Valid`、`@JsonAnySetter`）之间的精确字段一致约定。
- **跨库直连 SQL（Cross-Service Direct SQL）** = 某微服务的 MyBatis XML 直接在 `FROM`、`JOIN`、`UPDATE`、`INSERT` 中读写另一微服务归属前缀的数据库表（例如 OA 服务直查 `crm_*`/`hr_*`/`sys_*`），破坏服务边界与独立分库演进能力。
- **员工自助视图（ESS / Self-Service View）与后台治理视图（Admin View）隔离** = 普通员工发起个人高频申请（请假、加班、用印、领用、用车、积分兑换、申诉）的界面仅展示本人单据与申请表单，不暴露无权访问的管理员台账、配置项和他人数据。

---

## 2. 总体推进路线与依赖关系

```mermaid
flowchart TD
    P0["P0 批次：阻断修复、耦合拆分与公共组件基座<br/>(消除报错、错页、手填 ID、数据同步失真)"]
    P1["P1 批次：CRM 与 HR 核心业务操作闭环补齐<br/>(把 10 个只读/半残主工作台恢复为可用业务系统)"]
    P2["P2 批次：系统支撑页补齐与前后端架构彻底解耦<br/>(补全 8 个系统工具页 + 清理 74 个旧接口 + 根除 52 个跨库 XML)"]

    P0 --> P1 --> P2
```

> **每批验收门禁（依据 `development_test_scope_contract`）**：  
> 每完成一个子模块即执行对应范围编译检查（前端 `npm run type-check && npm run build`，后端按改动模块 `mvn -pl <module> -am -DskipTests compile`）与核心功能基本验证（正常流程 + 必要权限/租户校验）；编译成功与基本测试通过分别记录，不以全站回归阻断后续批次推进。

---

## 3. P0 批次：阻断修复、耦合页面治理与公共组件基座

**批次目标**：彻底解决「一点就报错」「点菜单进错页」「必须手填数据库 ID」「调岗后审批找错人」四大高影响体验与阻断问题，为 P1/P2 提供统一选人、选单、上传、预览组件。

### 3.1 P0-1：50 个多路由合并页面路径-页签自动对齐与入口纠偏

1. **统一路由参数机制**：
   - 在 [router.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/app/router.tsx#L189-L395) 中，凡同一页面组件承载 2 个及以上业务含义不同的路由，必须采用统一机制：`router.tsx` 显式传入 `defaultTab`（或 `defaultView`）属性，同时组件内部通过 `useEffect([defaultTab, location.pathname, searchParams])` 响应侧边栏同组件跨路由切换（解决 React Router 复用同组件实例时不重新执行 `useState` 初始值的问题）。
2. **必须逐项对齐的核心路径映射清单（代表性高危组，其余同规则全覆盖）**：

| 工作台组件 | 路由路径 | 目标默认激活页签 / 筛选视图 |
| --- | --- | --- |
| `ExpensePaymentCenterPage` | `/office/business-trip` / `/expense/claim` / `/payment/request` | `trips`（出差）/ `expenses`（费用报销）/ `payments`（付款申请） |
| `ApprovalCenterPage` | `/workflow/tasks` / `/workflow/drafts` / `/my-apps` / `/workflow/my-agents` | `TODO` / `DRAFTS` / `INITIATED` / 打开代理设置抽屉 |
| `ProfilePage` | `/profile` / `/workspace/im-bindings` / `/workspace/oauth2-grants` | `profile` / `im` / `oauth2` |
| `MessageInboxPage` | `/message/mine` / `/message/subscribe` / `/announcement` | `inbox` / `subscribe` / `announcements` |
| `OrganizationUsersPage` | `/system/users` / `/system/dept` / `/system/post` | `users` / `depts` / `posts` |
| `MessageAdminPage` | `/message/record` / `/message/channel` / `/message/template` | `records` / `channels` / `templates` |
| `FileManagePage` | `/system/file` / `/system/file/config` | `files` / `configs` |
| `ImIntegrationPage` | `/system/im/config` / `/system/im/sync` / `/system/im/bindings` | `config` / `sync` / `bindings` |
| `LogAuditCenterPage` | `/system/log/operation` / `/system/log/login` / `/system/log/audit` | `operation` / `login` / `audit` |
| `AccessControlPage` | `/system/online` / `/system/ip-acl` / `/system/api-ratelimit` / `/system/user-blacklist` | `online` / `ipAcl` / `ratelimit` / `blacklist` |
| `MeetingCenterPage` | `/admin/meeting-board` / `/office/my-meetings` / `/office/meeting-minutes` / `/admin/meeting-usage` | `board` / `mine` / `minutes` / `usage` |
| `SealLicenseCenterPage` | `/office/seal-application` / `/office/license-borrow` / `/admin/seal` / `/admin/license` / `/admin/borrow-management` | `sealApply` / `licenseBorrow` / `seals` / `licenses` / `borrows` |
| `VehicleCenterPage` | `/admin/vehicle/booking` / `/admin/vehicle/usage` / `/admin/vehicle/list` | `booking` / `usage` / `vehicles` |
| `ConsumableCenterPage` | `/admin/consumable-request` / `/admin/consumable` / `/admin/consumable-ledger` / `/admin/consumable-reports` | `requests` / `catalog` / `ledger` / `reports` |
| `ContractCenterPage` | `/office/contracts` / `/oa/contract-threshold` / `/office/contracts/term-templates` / `/admin/reports/contracts` | `contracts` / `thresholds` / `templates` / `reports` |
| `CrmMarketingLeadPage` | `/crm/leads` / `/office/crm/campaigns` / `/office/crm/assignment-rules` | `leads` / `campaigns` / `rules` |
| `CrmCustomerWorkspacePage` | `/crm/customers` / `/office/crm/pool` | `filterView='ALL'` / `filterView='POOL'` |
| `CrmOpportunityQuotePage` | `/crm/opportunities` / `/office/crm/quotes` / `/office/crm/sales-stages` | `opportunities` / `quotes` / `stages` |
| `CrmProductPricePage` | `/crm/products` / `/office/crm/price-books` | `products` / `priceBooks` |
| `CrmReceivablePerformancePage` | `/crm/receivables` / `/office/crm/renewals` / `/office/crm/sales-targets` / `/office/crm/commissions` | `receivables` / `renewals` / `targets` / `commissions` |
| `CrmActivityTicketPage` | `/crm/service` / `/office/crm/emails` / `/office/crm/tickets` | `activities` / `emails` / `tickets` |
| `HrPeopleOrgPage` | `/hr/people` / `/hr/organization` / `/hr/skills` / `/hr/skill-gap` | `employees` / `org` / `skills` / `skillGap`（新增差距视图） |
| `HrLifecycleSettlementPage` | `/hr/lifecycle` / `/hr/final-settlements` / `/hr/exit-interviews` / `/hr/severance-rules` | `applications` / `settlements` / `interviews` / `rules` |
| `HrRecruitmentPage` | `/hr/recruitment` / `/hr/referrals` | `requisitions` / `referrals` |
| `HrAttendanceLeavePage` | `/hr/attendance` / `/leave/apply` / `/hr/overtime` / `/hr/shift-requests` / `/hr/attendance-appeals` | `records` / `leaves` / `overtime` / `shifts` / `appeals` |
| `HrPayrollAdvancePage` | `/hr/payroll` / `/hr/advances` / `/hr/benefits` / `/hr/mall` | `batches` / `advances` / `benefits` / `mall` |
| `HrPerformanceTalentPage` | `/hr/performance` / `/hr/appraisal-cycles` / `/hr/training` / `/hr/training-recoveries` / `/hr/talent` | `appraisal` / `appraisal` / `training` / `recoveries` / `talent` |
| `HrEmployeeRelationPage` | `/hr/relations` / `/hr/grievances` / `/hr/labor-disputes` / `/hr/work-injuries` | `grievances` / `grievances` / `disputes` / `injuries` |

3. **顶部栏风控跳转纠偏**：修正 [AppShell.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/components/patterns/app-shell/AppShell.tsx#L218)，点击顶部 `RunningNow` 风险预警项跳转至独立风控告警页 `/admin/risk-alerts`（并按需携带 `alertId` 定位展开对应告警抽屉）。

### 3.2 P0-2：高冲突耦合页面拆分与角色视图隔离

1. **彻底拆分「值班排班」与「全域风险告警」**：
   - 将 [DutyRosterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/oa/admin/DutyRosterPage.tsx)（1,846 行）拆分为两个独立页面组件：
     - `pages/oa/admin/DutyRosterPage.tsx`（纯行政值班排班、调班/替班、值班日志，绑定 `/admin/duty-schedule`，权限 `oa:duty:list`）；
     - `pages/oa/admin/RiskAlertCenterPage.tsx`（全域风险告警监控、分级筛选、指派责任人、处置闭环，绑定 `/admin/risk-alerts`，权限 `oa:risk:list`）。
2. **员工日常自助申请与后台台账管理按权限分流**：
   - 针对 `SealLicenseCenterPage`、`VehicleCenterPage`、`ConsumableCenterPage`、`HrPayrollAdvancePage`、`HrAttendanceLeavePage`：
     - 每个页面内的管理类页签（如「印章台账」「车辆档案与派车调度」「库存盘点」「算薪批次」「商城商品管理」「班次与假期规则配置」）必须按当前用户 `hasPermission(...)` 条件渲染与禁发后台查询请求；
     - 普通员工访问 `/leave/apply`、`/office/seal-application`、`/office/license-borrow`、`/admin/consumable-request`、`/admin/vehicle/booking`、`/hr/mall` 时，仅渲染员工本人可用的申请/兑换/个人记录视图，禁止触发管理接口引发 403 提示。

### 3.3 P0-3：补齐 5 个公共模式组件，彻底消灭 11 个页面 39 处手填数字 ID

在 `cloudflow-frontend/src/components/patterns/` 下补齐 `00-PRD` 规范缺失的 5 个标准组件，并统一替换业务表单手填数字主键：

1. **`org-picker/UnifiedOrgPicker.tsx`（统一选人 / 选部门 / 选角色组件）**：
   - 能力：支持单选/多选员工（返回 `userId` + `nickName` + `deptName`）、单选/多选部门（`deptId`）、单选 HR 员工档案（`employeeId` + `empNo` + `name`），支持拼音/姓名/工号防抖远程检索与左侧部门树筛选；
   - 后端复用/补充轻量候选查询接口（仅返回 `id / name / code / deptName / avatar` 最小字段集，禁止拉全表详情）。
2. **`entity-picker/BusinessEntityPicker.tsx`（统一业务单据远程选择器）**：
   - 能力：支持按业务类型 `customer`（CRM 客户）、`contact`（CRM 联系人）、`contract`（OA 合同）、`project`（OA 项目）、`budget`（预算项）、`payment`（付款单）、`supplier`（供应商）、`product`（CRM 产品）进行关键字防抖搜索与卡片式回显（名称 + 编号 + 状态胶囊）。
3. **`file-uploader/UnifiedFileUploader.tsx`（统一附件上传与预览组件）**：
   - 能力：封装 `POST /auth/system/file/upload`、大小/格式校验、进度条、下载与基于 `POST /auth/system/file/preview-ticket` 的在线预览弹窗。
4. **`import-export/ImportTaskModal.tsx`（统一 Excel 导入向导弹窗）**：
   - 能力：封装「下载标准模板 → 上传 Excel → 轮询导入任务状态 → 展示成功/失败行数并下载错误行 Excel」四步闭环。
5. **`print-preview/PrintPreviewModal.tsx` & `chart/StandardChart.tsx`**：
   - `PrintPreviewModal`：封装模板选择 + `POST /auth/system/print/{bizType}/{bizId}` 渲染与浏览器打印；
   - `StandardChart`：基于 ECharts 封装折线、柱状、饼图、漏斗、仪表盘，色板 100% 读取全局 CSS 变量 Token，满足 `npm run check:charts`。
6. **11 个手填 ID 页面全量替换清单**：
   - 工作流：[ApprovalDrawer.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/workflow/_components/ApprovalDrawer.tsx)（加签/减签/征询/转办）、[WorkflowLaunchDrawer.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/workflow/_components/WorkflowLaunchDrawer.tsx)（自选审批人）、[ApprovalCenterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/workflow/ApprovalCenterPage.tsx)（代理人）；
   - CRM：[CrmOpportunityQuotePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/crm/CrmOpportunityQuotePage.tsx)、[CrmReceivablePerformancePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/crm/CrmReceivablePerformancePage.tsx)、[CrmActivityTicketPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/crm/CrmActivityTicketPage.tsx)（全部客户字段替换为 `BusinessEntityPicker(type="customer")`）；
   - OA：[DutyRosterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/oa/admin/DutyRosterPage.tsx) & 新拆分的 `RiskAlertCenterPage.tsx`（值班人/备班人/替班人/责任人）、[MeetingCenterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/oa/meeting/MeetingCenterPage.tsx)（参会人/纪要负责人/指定审批人）、[ExpensePaymentCenterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/oa/finance/ExpensePaymentCenterPage.tsx)（项目/合同/预算）、[InvoiceCenterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/oa/finance/InvoiceCenterPage.tsx)（合同/付款单）；
   - 系统：[AccessControlPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/security/AccessControlPage.tsx)（黑名单用户选择）。

### 3.4 P0-4：四大跨服务硬阻断与权限种子修复

1. **修复客户门户账号邀请 100% 报 HTTP 400 缺陷**：
   - 前端 [PortalAccountPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/integration/PortalAccountPage.tsx) 与 `services/system/integration.ts`：
     - 对接 `GET /auth/system/portal-user/readiness`（未开启门户时在页头展示明确横幅提示原因）和 `GET /auth/system/portal-user/contacts`（邀请弹窗提供可搜索的 CRM 客户联系人选择器）；
     - 邀请提交严格发送后端 `PortalRequests.Invite` 要求的精确结构 `{ contactId: number, loginAccount: string }`，删除非法字段 `email` 与 `displayName`。
2. **补齐 HR 员工调岗/档案变更向 Auth `sys_user` 的同步闭环**：
   - 在 [AuthServiceClient.java](file:///D:/CloudFlowPro/cloudflow-backend/cloudflow-service-hr/src/main/java/com/cloudflow/hr/client/AuthServiceClient.java) 新增调用 `PUT /inner/auth/users/{userId}/sync-profile`（`cloudflow-auth` 内部接口同步更新 `deptId`、`nickName`、`phone`、`email`、`postIds` 并刷新该用户的权限与部门数据范围缓存）；
   - 在 HR 调岗审批通过回调（`HrLifecycleService` `TRANSFER` 生效分支）与员工基础档案编辑保存时原子/可靠触发该同步，确保 `hr_employee.dept_id` 与 `sys_user.dept_id` 强一致。
3. **补齐审批详情抽屉全业务路由穿透**：
   - 升级 [ApprovalWorkspaceServiceImpl.java](file:///D:/CloudFlowPro/cloudflow-backend/cloudflow-service-workflow/src/main/java/com/cloudflow/workflow/service/impl/ApprovalWorkspaceServiceImpl.java#L448-L466) 的 `resolveRoutePath(prefix, businessKey)`：
     - 建立完整业务前缀路由映射表，覆盖 CRM（`quote` → `/office/crm/quotes`、`customer`/`credit` → `/crm/customers`、`receivable`/`refund` → `/crm/receivables`）、OA（`contract` → `/office/contracts`、`expense` → `/expense/claim`、`payment` → `/payment/request`、`trip` → `/office/business-trip`、`purchase`/`rfq` → `/office/purchase-request`、`seal` → `/admin/seal`、`license` → `/admin/license`、`vehicle` → `/admin/vehicle/usage`、`consumable` → `/admin/consumable-request`、`asset` → `/admin/asset`、`project` → `/office/project`、`timesheet` → `/office/project/timesheets`、`meeting` → `/office/my-meetings`、`visitor` → `/admin/visitor`）、HR（`leave` → `/leave/apply`、`overtime` → `/hr/overtime`、`shift` → `/hr/shift-requests`、`appeal` → `/hr/attendance-appeals`、`lifecycle`/`regularization`/`transfer`/`resignation` → `/hr/lifecycle`、`settlement` → `/hr/final-settlements`、`advance` → `/hr/advances`、`benefit` → `/hr/benefits`、`payroll` → `/hr/payroll`、`offer`/`requisition` → `/hr/recruitment`、`training` → `/hr/training`、`grievance`/`dispute`/`injury` → `/hr/relations`）；
     - 携带 `?bizId=...` 参数并在目标工作台支持按 `bizId` 自动打开对应详情抽屉。
4. **修复权限种子与 `admin` 访问 IM 配置 403 问题**：
   - 在 `cloudflow-backend/DB/06.cloudflow-business-seed.sql` 补齐缺失的 **15** 个权限码定义及默认角色授权（重点补齐内部菜单/按钮权限：`workflow:definition:edit`、`workflow:task:approve`、`workflow:task:delegate`、`workflow:task:todo`、`hr:grievance:ess:add`、`hr:grievance:ess:list`，并核对门户与 OAuth2 协议域 9 个独立作用域权限码的颁发逻辑）；
   - 核查 [ImActors.java](file:///D:/CloudFlowPro/cloudflow-backend/cloudflow-auth/src/main/java/com/cloudflow/auth/im/ImActors.java#L65-L71) 中 `mapper.administrator(tenantId, userId)` 及租户套餐交集 `permissions.intersect(tenantId, granted)`：修复 `admin` 账号在标准租户下访问 `GET /api/auth/system/im/config/list` 报 403 的原因（对齐种子中 `admin` 的管理员角色标识与租户套餐中 `system:im:*` 权限集合）。

---

## 4. P1 批次：CRM 与 HR 核心业务操作闭环补齐

**批次目标**：后端微服务已具备完整领域控制器与写接口，本批次将前端退化为「只读看板/半残表单」的 10 个核心业务页全面恢复为可增删改、可提交审批、可跨模块流转的真实业务系统。

### 4.1 P1-1：CRM 全链路 L2C 业务动作补齐（3 个核心工作台）

1. **客户管理与公海池 [CrmCustomerWorkspacePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/crm/CrmCustomerWorkspacePage.tsx)**：
   - 客户列表与 360 抽屉补齐写操作（对接 `CrmCustomerController` 已有接口）：
     - 私海操作：编辑客户档案（`PUT /crm/customer`）、删除/作废客户、退回公海（`POST /crm/customer-pool/release`）、转移/指派负责人（`POST /crm/customer-pool/assign`，使用 `UnifiedOrgPicker`）；
     - 公海视图（`/office/crm/pool` 或 `POOL` 筛选胶囊）：行操作与批量操作增加「领取客户（`POST /crm/customer-pool/claim`）」、查看公海流转日志（`GET /crm/customer-pool/logs`）；
     - 客户 360 抽屉子 Tab 补齐：联系人页签增加「新增/编辑/设为主要联系人」；信用管控页签增加「发起授信额度调整审批（`POST /crm/credit/customer/{customerId}/submit`）」；区域管理增加区域树维护弹窗（`/crm/territory`）。
2. **商机看板与报价中心 [CrmOpportunityQuotePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/crm/CrmOpportunityQuotePage.tsx)**：
   - 新建/编辑商机弹窗及商机详情抽屉补齐「产品明细行编辑器」（通过 `BusinessEntityPicker(type="product")` 选产品、填数量与单价，自动汇总预计金额，调用 `PUT /crm/opportunity/{id}/items`）；
   - 商机抽屉增加「销售团队与分成比例」Tab（调用 `GET/PUT /crm/deal-team/OPPORTUNITY/{id}`，使用 `UnifiedOrgPicker` 选销售成员并校验分成合计 `100%`）；
   - 报价单抽屉补齐完整状态流转按钮：草稿提交审批 → 审批通过后「发送给客户（`POST /crm/quote/{id}/send`）」→ 客户确认「标记已接受（`POST /crm/quote/{id}/accept`）」→ **「一键生成 OA 合同草稿（`POST /crm/quote/{id}/contract-draft`）」**并支持一键跳转到 `/office/contracts` 查看新生成的合同。
3. **回款核销、续约与业绩提成 [CrmReceivablePerformancePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/crm/CrmReceivablePerformancePage.tsx)**：
   - 回款抽屉补齐「绑定 OA 发票（`POST /crm/receivable/{id}/bind-invoice/{invoiceId}`）」「到账核销（`POST /crm/receivable/{id}/writeoff`）」与**「发起退款双级审批」**入口；
   - 业绩提成 Tab 补齐核心业财-人资联动动作：**「核定提成（`POST /crm/commission/confirm`）」**与**「推送 HR 薪资核算（`POST /crm/commission/post`）」**，展示已推薪资批次编号与状态回执。

### 4.2 P1-2：HR 人力资源 7 大主工作台与员工自助中心操作闭环补齐

遵循「后端优先复用已有 200+ 端点、前端按 `services/hr/*.ts` 补齐强类型 API 函数与标准 Drawer/Dialog 交互」原则，逐页清零只读空壳：

| 序号 | 目标页面 | 后端对应 Controller（已就绪） | 必须补齐的完整业务动作清单 |
| --- | --- | --- | --- |
| 1 | [HrAttendanceLeavePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrAttendanceLeavePage.tsx) | `HrAttendanceController`、`HrLeaveController`、`HrOvertimeController`、`HrShiftScheduleController` | ① 考勤页签：手工补录/校准考勤、触发重算（`/attendance/recalculate`）、月度汇总与封账确认；② 请假页签：发起请假申请（联动余额校验与工作流提交/撤回）、假期额度手动调整；③ 加班页签：发起加班申请（含工时试算预览 `/overtime-requests/preview`）、工时/薪资复核；④ 调班与排班页签：班次管理、排班日历调整、调换班申请；⑤ 申诉页签：提交补卡/异常申诉与审批处理；⑥ 规则抽屉：假期类型与规则配置。 |
| 2 | [HrLifecycleSettlementPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrLifecycleSettlementPage.tsx) | `HrLifecycleController`、`HrSettlementController`、`HrExitInterviewController`、`HrSeveranceRuleController` | ① 异动申请弹窗彻底替换手输姓名：用 `UnifiedOrgPicker(mode="employee")` 绑定真实 `employeeId`，按类型（转正/调岗/离职）动态展示目标部门、目标职位、生效日期、原因并支持提交/撤回/任务完成勾选；② 离职结算页签：新建结算单、刷新源数据（考勤/借款/培训追偿）、一键试算、提交审批、冲销；③ 离职面谈页签：新建/编辑面谈记录与附件上传；④ 补偿金规则页签：新建/编辑规则、挂接制度附件与确认生效。 |
| 3 | [HrPeopleOrgPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrPeopleOrgPage.tsx) | `HrEmployeeController`、`HrOrganizationController`、`HrSkillController` | ① 组织架构页签：职族（Family）、职级（Level）、职位（Position）、部门编制完整 CRUD；② 员工 360 抽屉子 Tab 补齐写入：编辑基础档案、新增/续签/终止劳动合同、证件档案上传与维护、工资卡维护、紧急联系人/家庭成员增删改；③ 技能与差距页签：技能库 CRUD、岗位技能要求配置、员工技能自评/复核，以及 `/hr/skill-gap` 路由专属的「岗位-个人技能差距矩阵」视图。 |
| 4 | [HrPayrollAdvancePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrPayrollAdvancePage.tsx) | `HrPayrollBatchController`、`HrCompensationConfigController`、`HrAdvanceController`、`HrAdvanceApplicationController`、`HrBenefitMallController` | ① 薪酬核算页签：算薪期间创建/关账、薪资方案/税率表配置、算薪批次试算/确认/封存/发薪；② 员工借款页签：发起借款申请、提交审批/撤回、上传放款凭证、登记还款与核销；③ 福利申请页签：发起/提交/取消福利申请；④ 积分商城页签：管理员可新建/编辑/上下架商品及手工调分，普通员工视图提供「积分兑换下单」与「我的兑换订单」；⑤ 补齐个税专项附加扣除填报入口。 |
| 5 | [HrPerformanceTalentPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrPerformanceTalentPage.tsx) | `HrAppraisalController`、`HrPerformanceController`、`HrTrainingController`、`HrTrainingRecoveryController`、`HrTalentController` | ① 绩效周期页签：新建/编辑/启动考核周期、配置 KRA/目标与正态分布比例、发起 360 环评与结果校准、触发调薪联动；② 培训中心页签：新建/审批培训计划、维护课程分类/讲师/班期、报名签到与证书发放；③ 培训追偿页签：登记培训协议、发起违约追偿单与确认扣款；④ 人才盘点页签：创建盘点期次、拉取绩效快照、调整九宫格落位、发布盘点与维护继任计划。 |
| 6 | [HrRecruitmentPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrRecruitmentPage.tsx) | `HrRecruitmentController`、`HrReferralController` | ① 招聘需求/职位发布与状态推进；② 候选人库新增/编辑简历、阶段流转、安排面试与录入面试评价；③ 发起 Offer 审批、发送 Offer 与入职转化；④ 员工内推页签（`/hr/referrals`）：提交内推表单与简历上传、HR 筛选推进、转入候选人库与发放内推奖金。 |
| 7 | [HrEmployeeRelationPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrEmployeeRelationPage.tsx) | `HrGrievanceController`、`HrLaborDisputeController`、`HrWorkInjuryController` | ① 员工申诉页签：受理、指派调查人、录入处理结论、上传佐证附件与结案；② 劳动争议页签：登记案件、提交/结案，详情抽屉内直接增删改「调解记录」「仲裁记录」与证据附件；③ 工伤管理页签：登记工伤、提交工伤认定、结案，详情抽屉内直接增删改「事故调查」「医疗救治」「赔付明细」「康复记录」。 |
| 8 | [HrEssCenterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/hr/HrEssCenterPage.tsx) | `HrEssWorkspaceController` | 全面打通快捷办理入口与积分余额点击跳转：在线打卡（含拍照/定位）、快速请假/加班/调班、工资条查看与确认、个税专项附加扣除申报、在职/收入证明 PDF 开具、银行卡/家庭成员维护、员工借款/内推/申诉提交、积分商城兑换直达。 |

---

## 5. P2 批次：系统支撑页补齐与前后端架构彻底解耦

**批次目标**：补齐平台级支撑工具的最后 8 个半成品页面，并完成前端旧接口清零、后端 52 处跨库直连 SQL 治理与违规拦截器清除，确保代码结构达到高标准评审要求。

### 5.1 P2-1：系统治理与集成支撑 8 个半成品页面补齐

1. **数据导入中心 [ImportCenterPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/file/ImportCenterPage.tsx)**：
   - 接入 `ImportTaskModal`：支持选择业务导入类型（员工、客户、线索、产品、资产等）、下载标准 Excel 模板、上传文件启动异步导入、查看任务进度与失败原因、下载错误行文件；同时改用新版 `services/http.ts`，切断对旧 `services/api/request.ts` 的依赖。
2. **企业 IM 集成与个人自助绑定 [ImIntegrationPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/integration/ImIntegrationPage.tsx) & [ProfilePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/profile/ProfilePage.tsx)**：
   - 管理端：补齐企微/钉钉/飞书配置的新建与编辑抽屉（对接 `POST/PUT /auth/system/im/config` 及本地/远端部门范围选择）、触发「组织同步预览（`POST /system/im/config/{id}/sync-preview`）→ 展示新增/变更/停用差异表 → 执行同步（`POST /system/im/sync/{runId}/apply`）」全闭环、管理员代绑/解绑操作；
   - 个人中心（`/workspace/im-bindings`）：对接 `ImBindingController`（`/system/im/binding/mine`），提供员工扫码/授权自助绑定企业微信与自助解绑操作。
3. **业务规则引擎升级 [BusinessRuleServiceImpl.java](file:///D:/CloudFlowPro/cloudflow-backend/cloudflow-auth/src/main/java/com/cloudflow/auth/service/impl/BusinessRuleServiceImpl.java) & [BusinessRulePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/config/BusinessRulePage.tsx)**：
   - 后端：在保持既有 `actualValue >= thresholdValue` 单阈值评估兼容的基础上，扩展结构化条件组（`logic: AND/OR` + 条件数组 `{ field, operator: EQ/NE/GT/GTE/LT/LTE/IN/CONTAINS, value }`），支持多字段组合规则求值与命中日志落库；
   - 前端：补齐草稿编辑弹窗（可视化的条件组配置器 + 动作配置 `BLOCK / WARN / REQUIRE_APPROVAL`）、版本历史列表与一键回滚（`POST /system/rules/{ruleId}/rollback/{versionId}`）、规则命中拦截记录页签（`GET /system/rules/hit-records`）。
4. **BI 报表与仪表盘编排 [BiDashboardPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/bi/BiDashboardPage.tsx)**：
   - 新建/编辑图表弹窗补齐可视化配置器：选择数据集/数据源、图表类型（柱状/折线/饼图/漏斗/指标卡/明细表）、维度字段、指标字段与聚合方式（SUM/COUNT/AVG），生成有效 `config`；
   - 仪表盘视图补齐「添加图表到画布」「调整卡片栅格宽/高与排序」「保存布局」「分享设置（`POST /share`）」能力，图表渲染统一替换为 `StandardChart`（ECharts），淘汰原始 HTML 进度条模拟图表。
5. **消息、文件、打印、数据源 4 个配置页补齐完整 CRUD**：
   - [MessageAdminPage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/message/MessageAdminPage.tsx)：补齐消息渠道的新建/编辑/连通测试，消息模板的新建/编辑/变量预览（`POST /preview`），发送记录失败重发；
   - [FileManagePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/file/FileManagePage.tsx)：文件库补齐上传、下载与在线预览（复用 `UnifiedFileUploader`）；存储配置页签补齐本地/MinIO/OSS 新建与编辑弹窗；
   - [PrintTemplatePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/file/PrintTemplatePage.tsx)：补齐已有打印模板的编辑（`PUT /system/print/template/{id}`）与实时数据预览渲染（`POST /system/print/template/{id}/preview`）；
   - [DataSourcePage.tsx](file:///D:/CloudFlowPro/cloudflow-frontend/src/pages/system/tenant/DataSourcePage.tsx)：补齐数据源新建、编辑、注册启用（`POST /{id}/register`）、停用（`POST /{id}/disable`），并迁离旧 `services/api/request.ts`。

### 5.2 P2-2：前端旧接口层与死代码清零

1. **迁移剩余 13 个被引用旧接口至标准 `src/services/{auth,oa,hr,system,workflow}/` 模块**：
   - 逐一迁出并重构：`announcement`、`auth`、`businessSearch`、`dict`、`file`、`hr`、`hr/self-service`、`menu`、`oaOperations`、`oauth2`、`print`、`request`、`workflow/users`；
   - 确保全站 HTTP 请求 100% 走唯一 `src/services/http.ts`（统一 Token 注入、租户头、401 刷新与错误归一化）。
2. **物理删除全量废弃代码**：
   - 整目录删除 `src/services/api/` 全部 **87** 个旧接口文件（含 74 个已零引用文件 + 迁完后的 13 个文件）；
   - 清理确认零引用的 **16** 个废弃 Hook 与 **13** 个废弃 Util 文件，执行 `npm run type-check && npm run check-imports && npm run build` 零告警通过。

### 5.3 P2-3：后端 52 处跨服务查表 XML 与违规拦截器彻底解耦

按微服务边界分 4 个独立子任务推进，严禁出现跨前缀直接 `JOIN / SELECT / UPDATE / INSERT`：

1. **CRM 服务（1 个 XML）**：
   - 治理 `CrmReceiptMapper.xml` 跨查 `oa_invoice_receipt` → 改为通过 `OaInvoiceFeignClient` 批量内部接口 `/inner/oa/invoices/receipts/by-ids` 查询或在回款同步事件中落库冗余发票号快照。
2. **Workflow 服务（3 个 XML）**：
   - 治理 `WorkflowFormFileMapper.xml`（`sys_file`）、`WorkflowFormReferenceMapper.xml`（`hr_employee`/`hr_position`/`sys_dict_*`/`sys_post`）、`WorkflowImCallbackMapper.xml`（`sys_im_*`/`sys_tenant`/`sys_user_blacklist`） → 全部替换为调用 `cloudflow-auth` `/inner/auth/**` 与 `cloudflow-service-hr` `/inner/hr/**` 批量强类型 Feign 接口（配合短时本地/Redis 缓存）。
3. **HR 服务（22 个 XML）**：
   - 按依赖域归类替换：
     - 查 `sys_user`/`sys_dept`/`sys_post`/`sys_dict_*`/`sys_role`/`sys_menu`/`sys_holiday_*`/`sys_message_record`（12 个 XML：`HrDirectoryMapper`、`HrImportMapper`、`HrHMapper`、`HrGrievanceMapper`、`HrSkillMapper`、`HrAppraisalCycleMapper`、`HrReportMapper`、`HrMessageRecordMapper` 等）→ 统一收口走 `AuthServiceClient` 批量查询 `/inner/auth/users/batch`、`/inner/auth/depts/tree`、`/inner/auth/holidays/range` 与权限定向查询；
     - 查 `sys_file`（6 个 XML：`HrEmployeeAdvanceMapper`、`HrEmployeeReferralMapper`、`HrExitInterviewMapper`、`HrFileStorageMapper`、`HrSettlementFundsMapper`、`HrSeveranceRuleMapper`、`HrTrainingRecoveryMapper`）→ 统一走 `AuthFileClient` `/inner/auth/files/meta/batch`；
     - 查 `wf_process_*`/`wf_task*`/`wf_callback_side_effect`（4 个 XML：`HrAdvanceApplicationMapper`、`HrOfferMapper`、`HrSettlementApprovalMapper`、`WfCallbackSideEffectMapper`）→ 统一走 `WorkflowInnerClient` `/inner/workflow/instances/summary/batch` 并将回调幂等表收口至工作流回调公共 SDK；
     - 查 `crm_commission*`/`crm_deal_*`（3 个 XML：`HrCommissionMapper`、`HrCompChangeMapper`、`InnerCrmHrMapper`）→ 提成推薪时由 CRM 经 `/inner/hr/comp-change/commission` 传入完整强类型快照（含客户名、合同号、提成归属人），HR 本地仅读本库 `hr_*` 表。
4. **OA 服务（26 个 XML）+ 废除 `OaRuleWarningAdvice`**：
   - 物理删除 [OaRuleWarningAdvice.java](file:///D:/CloudFlowPro/cloudflow-backend/cloudflow-service-oa/src/main/java/com/cloudflow/oa/config/OaRuleWarningAdvice.java)，规则软警告由业务 Service 显式写入 `R.warnings` 字段返回，严禁全局篡改响应体；
   - 26 个跨库 XML 分三类解耦：
     - 查 `sys_*`（14 个 XML：`ContactMapper`、`KnowledgeDocumentMapper`、`KnowledgeExternalMapper`、`OaConsumable*Mapper`、`OaIdentityReferenceMapper`、`OaMeeting*Mapper`、`OaMessageRecordMapper`、`SysAnnouncementMapper`、`SysConsumableMapper`、`SysVehicleMapper`、`VehicleUsageMapper`、`WorkplaceOverviewMapper`）→ 走 `AuthInnerClient` 批量翻译用户/部门/字典/文件/节假日/未读消息数；
     - 查 `crm_*` 与门户（7 个 XML：`OaContractMapper`、`OaContractPerformanceMapper`、`OaContractTeamMapper`、`OaFinancePublicationMapper`、`OaInvoiceReceiptMapper`、`PortalContractMapper`、`PortalKnowledgeMapper`、`InnerCrmOaMapper`）→ 合同/发票主表落地冗余 `customer_name`、`crm_quote_no` 等展示快照，门户可见性校验经 `AuthPortalInnerClient` + `CrmPortalInnerClient` 获取可见 `customerId` 后仅查本库 `oa_*` 表；
     - 查 `hr_*` 与 `wf_*`（4 个 XML：`OaHrPaymentMapper`、`OaSettlementPaymentMapper`、`OaOperationsReminderMapper`、`OaOperationsReportMapper`）→ HR 借款打款与离职结算打款由 HR 侧通过 Outbox/Feign 推送完整打款请求落入 OA 本库付款单表，OA 不再反查 `hr_final_settlement`/`hr_employee_advance`/`wf_process_instance`。

---

## 6. 编码红线与各批次验收清单

### 6.1 强制编码与架构红线

1. **Java 代码铁律**：所有新增或修改的 Java 变量必须显式声明真实类型，禁止使用 `var`，保留完整泛型；Controller 出入参禁止出现数据库 `@TableName` Entity、`Map<String, Object>`、`DynamicMapVO`；Mapper 查询 SQL 100% 写入 XML 且显式列清单。
2. **权限与安全铁律**：新增/改造接口必须显式标注 `@SaCheckPermission`（外部）或 `@Inner`（内部 Feign）；写接口保留 `@RepeatSubmit` 与 `@SysLog`；跨租户查询强制校验 `tenantId`。
3. **前端交互铁律**：严禁使用原生态 `<select>`、`<table>` 与私有 `.css`；严禁出现任何让业务用户手填数据库主键 ID 的 `<Input type="number" />`；多页签合并页必须同时支持 URL 路径直达与浏览器前进后退。

### 6.2 分批次验收门禁表

| 批次 | 编译门禁 | 核心功能基本验证项（逐项实测） | 静态清零指标 |
| --- | --- | --- | --- |
| **P0** | 前端 `type-check + build` 零错误；后端 `auth / hr / workflow` 编译零错误 | 1. 抽测全部 28 组代表性子菜单直达对应页签；2. 顶部风险告警直达 `/admin/risk-alerts`；3. 邀请客户门户选择 CRM 联系人成功返回 200；4. HR 员工调岗通过后 `sys_user.dept_id` 同步变更；5. 审批加签/转办、新建商机/回款/报销/会议/值班全部通过选择器选人选单；6. 普通员工登录验证审批与申诉无 403、`admin` 访问 IM 配置返回 200。 | 多路由错位 = `0`；页面手填 ID = `0`；缺失权限码 = `0` |
| **P1** | 前端 `type-check + build` 零错误；后端 `crm / hr` 编译零错误 | 1. CRM：客户新建→编辑→退回公海→公海领取→新增联系人→发起授信；商机填产品明细→转报价→发送接受→转 OA 合同；回款核销→提成核定→推送 HR 薪资；2. HR：员工自助打卡/请假/加班/积分兑换；HR 端考勤封账、选择真实员工发起转正调岗离职与结算试算、候选人面试发 Offer、员工申诉与工伤/争议抽屉子记录增删改、绩效周期与培训计划创建。 | HR/CRM 只读空壳页 = `0` |
| **P2** | 全仓后端 `mvn -DskipTests clean install` 零错误；前端 `type-check + check-imports + check:charts + build` 零错误 | 1. 导入中心下载模板并完成一次 Excel 导入；2. IM 配置保存、组织同步预览、个人中心绑定入口正常；3. 业务规则多条件草稿编辑、发布、回滚与命中记录查询；4. BI 创建真实维度指标图表并编排到仪表盘通过 ECharts 渲染；5. 消息/文件/打印/数据源增删改与预览可用。 | `services/api/**` 文件数 = `0`；跨库直连 XML = `0`；`OaRuleWarningAdvice` = 已删除 |
