> **【发给 Neon 的执行提示词 — 直接复制下方这一句】**
> ```text
> 请完整阅读 D:\CloudFlowPro\docs\prd-refactor\00-全局重构总纲与架构规范-PRD.md 与 D:\CloudFlowPro\docs\prd-refactor\03-协同办公OA重构-PRD.md，严格沿用已定稿的 ui-vault 设计系统与全局架构红线（严禁 Java var、一类一文件、严禁 Controller 暴露 Entity 或 Map/DynamicMapVO、100% SQL 归位 XML、严禁 GET 接口写库、零私有 CSS），全量推倒重做 cloudflow-service-oa 后端与前端 OA 协同办公全部页面（终结 4 套混乱工作流轨道统一收归 OaWorkflowBridgeService，修复项目/预算 GET 写库与预算超标吞异常不回滚及付款单无校验删除漏洞，砍掉旧会议室预订与旧耗材代码及用车绕过工作流后门，合并合同双轨履约并补齐固定资产盘点，拆分 OaBatch2P1Controllers 并将 73 个 Controller 收口、补齐 31 个缺失 XML，将前端 38 个割裂页收口为 16 个高密度工作台并清零全部 16+ 个私有 CSS），同步更新 SQL 与菜单种子并确保 mvn -DskipTests install 与前端 npm run type-check && npm run build 零错误通过。
> ```

# 协同办公 OA 模块重构 PRD（03-协同办公 OA）

> 对应微服务：`cloudflow-service-oa`（73 个 `@RestController` 类分布在 70 个文件中、533 个端点、115 个 Mapper 仅 84 个 XML、91 张物理表）
> 对应前端范围：`Dashboard.tsx`、`SchedulePage`、`Meeting*`、`pages/meeting/*`、`Seal*`、`License*`、`pages/admin/{asset,consumable,seal-license,supplier,vehicle,operations}/*`、`VisitorPage`、`DutySchedulePage`、`AnnouncementPage`、`KnowledgePage`、`ContactPage`、`ProjectManagementPage`、`ContractPage`、`pages/oa/ContractThresholdPage`、`PurchaseRequestPage`、`BudgetManagementPage`、`ExpenseClaimPage`、`PaymentRequestPage`、`InvoiceManagementPage`、`components/{oa,contract,finance,knowledge}/*`
> 重构准则：彻底净身（终结 4 套工作流混乱轨道、修复 GET 接口写数据库与预算吞异常假回滚、补齐固定资产盘点闭环、清除两代会议与四页耗材重复代码、清空 16 套页面私有 `.css`）

---

## 1. 全量业务功能端到端流程梳理与断点/缺陷修复

### 1.1 六大业务子域全链路闭环图

```mermaid
flowchart TD
    subgraph S1["1. 行政与办公协同"]
        M1["会议室档案/预订规则/忙闲看板 → 单次与周期会议预约(含CRM忙闲校验) → 参会签到与会议纪要"]
        M2["证章台账(印章+证照统一底座) → 用印/借阅/续期审批 → 交接登记/逾期催还/关联合同盖章"]
        M3["车辆档案 → 用车申请(唯一走工作流) → 调度派车 → 归还里程 → 车务费用转报销"]
        M4["访客预约(统一审批/邀约码) → 签到签退 | 值班排班与双方确认调班 | 知识库文档发布与门户共享"]
        M5["办公耗材分类与台账(移动加权平均成本) → 领用申请审批 → 分批发料/退库/盘点调整"]
    end
    subgraph S2["2. 固定资产全生命周期"]
        A1["资产分类树与建档/导入 → 领用借还/调拨审批 → 报修(资本化/延寿审批)与预防性维保 → 三法折旧计提过账 → 资产盘点计划与盈亏处置 → 离职回收与报废"]
    end
    subgraph S3["3. 采购、供应商与询价比价"]
        P1["供应商分类与建档 → 资质核验与周期评分卡 → 准入红黄绿灯拦截(黑名单/例外放行审批)"]
        P2["采购申请(预占预算+审批) ⇄ 询价比价单(多渠道邀请/截止前密封报价/比价矩阵/定标审批) → 收货入库(联动耗材/资产) → 转付款单"]
    end
    subgraph S4["4. 项目、WBS 与双轨工时"]
        J1["项目模板/立项审批 → 成员与WBS任务树(基线/依赖/里程碑) → 活动费率(内部成本价+外部计费价) → 周工时矩阵填报/冲正审批 → 事件驱动项目成本毛利重算"]
    end
    subgraph S5["5. 合同履约与签署"]
        C1["合同模板/金额分级阈值 → 起草(或CRM商机/报价一键转入继承分成团队) → 审批 → 用印联动 → 签署存证(服务端取真实IP) → 统一履约与收付款条款计划 → 业绩确认同步CRM"]
    end
    subgraph S6["6. 费控预算与财务票据"]
        F1["预算科目 → 部门/项目预算编制与调整审批 → 三级阈值控制(80%提醒/90%预警/100%刚性阻断)"]
        F2["差旅出差申请(同步HR考勤) / 费用标准(职级×城市×科目) → 费用报销 & 付款申请(含HR借款/离职结算防篡改打款) → 预算核销"]
        F3["进销项发票台账 → 绑报销/付款/合同/CRM应收 → 分次核销与门户公开"]
    end
```

### 1.2 实测重大业务缺陷、工作流四轨分裂与流程重塑清单

| 病灶位置 | 现状真实代码缺陷与割裂表现 | 重构修复与流程重塑方案 |
| --- | --- | --- |
| **工作流衔接 4 套轨道并存且静默丢单** | 1. **轨道一（14 类传统 Outbox）吞异常**：`OaSealApplicationServiceImpl:598`、`BusinessTripServiceImpl:208`、`PurchaseRequestServiceImpl:514`、`OaProjectServiceImpl:610`、`OaContractServiceImpl:292`、`PaymentRequestServiceImpl:227` 在 `@Transactional submit*` 中把 `outboxPublisher.publish` 用 `try-catch` 吞掉仅打 `log.warn`！一旦发件失败，单据永久卡死在 `PENDING` 且无流程；<br/>2. **降级重试 SQL 跨租户且必崩**：`WorkflowStartFallbackRetryConsumer:192` 裸跑 `JdbcTemplate.update("UPDATE %s SET ... WHERE id = ?")`，既无 `tenant_id` 条件，又硬编码 `WHERE id = ?`，遇到主键是 `contract_id`/`project_id`/`usage_id`/`budget_id` 的表直接报 SQL 语法崩溃；<br/>3. **撤单不撤流程（孤儿待办）**：`cancelTrip`/`cancelContract`/`cancelUsage` 及员工离职撤单 `OaEmployeeOffboardService` 直接改本地状态 `CANCELLED`，不调工作流终止实例；<br/>4. **轨道二（Batch-F 另造 `OaApprovalOutboxService` + `F:<UUID>`）**、**轨道三（半截 `StateMachine` 回调绕过）**、**轨道四（用车双轨后门：`VehicleUsageList.tsx:596` 直接调 `PUT /vehicle/usage/{id}/approve` 绕过工作流硬改数据库状态 `"1"`/`"2"`；访客用配置开关分叉同步调远程工作流）** | **彻底废除 4 轨乱象，全模块 20+ 类审批单据统一收敛至唯一 `OaWorkflowBridgeService`**：<br/>1. 物理删除 `WorkflowStartFallbackRetryConsumer`、`OaStateMachineConfig`（半截状态机）、用车后门接口 `PUT /vehicle/usage/{id}/approve` 及访客双轨开关；<br/>2. 单据状态枚举全模块统一为 `DRAFT` / `APPROVING` / `APPROVED` / `REJECTED` / `CANCELLED`（废除用车 `"0"~"5"` 数字字符串与工时 `SUBMITTED`+`APPROVING` 双态）；<br/>3. `submit()` 事务内写 `APPROVING` + 写 Outbox（异常严禁捕获吞掉，确保原子回滚）；取消/离职撤单强制同步发送终止流程实例命令 |
| **高危反模式：GET 查询接口大量写库加锁** | 1. `OaProjectServiceImpl.getProjectDetail` (`GET /project/{id}/detail`) 每次打开详情都执行 `accounting.recalculate(projectId)`（内含 `SELECT ... FOR UPDATE`、`UPDATE oa_project`、`UPDATE oa_project_task`、写审计表）！<br/>2. `OaBudgetServiceImpl.queryBudgetPage` (`GET /budget/plan/list`) 每次查分页列表都对**返回的每一行**执行 `UPDATE oa_budget_plan` + 3 次远程规则 Feign 调用！ | **GET 接口 100% 纯只读化**：项目成本毛利重算仅在「工时审批通过、采购单/报销单核销、开票核销」事件发生时触发落库；预算已用/预占汇总金额仅在 `oa_budget_ledger` 发生预占/释放/核销写操作时原子更新 `oa_budget_line` 与 `oa_budget_plan` |
| **高危财务脏账 Bug：预算超标吞异常未回滚 + 付款单任意物理软删** | 1. `OaBudgetServiceImpl.reserveBudgetWithFallback:333` 在事务内先往 `oa_budget_ledger` 插 `VALID` 流水并扣减 `oa_budget_line`，随后 `evaluateThreshold` 抛超预算异常被 `catch` 吞掉返回 `rejected`，**导致业务单据被拒但预算额度已被白白扣走不回滚**！<br/>2. `PaymentRequestController.remove:118` (`DELETE /payment/request/{ids}`) 在 Controller 层直接 `new BizPaymentRequest()` 设 `deleted=1` 更新，**不校验租户、不校验归属人、不校验状态（审批中或已打款单据也能直接删且不退回预算）**！ | 1. 预算预占改为：**先只读计算阈值校验 → 通过后才执行台账写入与额度扣减**（校验不通过绝不写库或显式抛异常回滚事务）；<br/>2. 所有单据删除统一收归 Service + XML，严格校验 `tenant_id`、本人/管理员权限及 `status IN ('DRAFT', 'REJECTED')`，关联预占预算必须在作废/撤回时原子释放 |
| **两套会议室预约并存冲突** | 旧 `SysScheduleController` (`/schedule/room/*`, `/my-bookings`, `/free-slots`, `/room-stats` + 1843 行 `MeetingRoomPage.tsx`) 与新 `MeetingController` (`/meeting/booking`, `/board`, `/mine`, `/usage` + `MeetingBoardPage.tsx`) 并存，两套冲突检测规则互不一致；会议纪要分页还存在循环查参会人数的 N+1 | **彻底砍掉 `SysScheduleController` 中的旧会议预订接口、`createLegacy/updateLegacy` 及 `src/pages/MeetingRoomPage.tsx`（含 `admin-meeting.css`）**！`SysScheduleController` 仅纯粹负责个人/团队日程日历；会议室档案、规则、看板预约、我的会议、会议纪要与使用率分析全部收归唯一「智能会议中心」 |
| **两代耗材管理 4 页并存** | 旧 `ConsumableController` (`/consumable/{id}/reduce` 等 + 872 行 `ConsumablePage.tsx`) 与新 `ConsumableLedgerController` + `ConsumableRequestController`（双写 `OaConsumableLedger` 和 `SysAssetLog`）并存 | **彻底砍掉旧 `ConsumableController`、旧 `ConsumablePage.tsx`、`consumable.ts` 及对 `SysAssetLog` 的冗余双写**！唯一保留基于 `OaConsumableLedger` 移动加权平均成本核算的耗材台账与领用发料体系 |
| **合同双轨履约堆叠** | 旧里程碑+付款计划（`OaContractMilestone` + `OaContractPaymentSchedule`）与新履约条款（`OaContractFulfilmentTerm`）互不打通，同时硬塞进同一个合同详情弹窗 | **合并为单一「合同履约与收付款计划」模型**（在 `oa_contract_fulfilment_term` 统一承载收付款节点、交付里程碑、金额比例、到期提醒与完成确认，自动联动 CRM 应收计划），下线 `OaBatch2P1Controllers` 中的旧里程碑/付款 Controller |
| **固定资产缺失盘点闭环 & 印章证照 90% 重复代码** | 1. 固定资产具备折旧/维保/调拨/报废，但**完全缺失盘点单闭环**；<br/>2. `OaSeal*ServiceImpl` 与 `OaLicense*ServiceImpl` 存在 90% 复制粘贴代码（甚至 `OaSealApplicationServiceImpl:369` 写了 `A ? SEALED : SEALED` 死代码），`VehicleServiceImpl:81` 近 30 天车费漏传日期统计成全量历史 | 1. 补齐轻量标准「资产盘点任务」（创建盘点单 → 扫码/批量盘点确认 → 盘亏自动转资产丢失/报废异动审批）；<br/>2. 抽象印章与证照共享的「保管品借还续期交接引擎」消除重复克隆代码；修复车辆 30 天统计 SQL；打通差旅出差审批通过后发送 Outbox 事件同步 HR 考勤引擎 |

---

## 2. 后端架构违规清理详单（`cloudflow-service-oa`）

### 2.1 碎片 Controller 合并收口表（73 个 → 28 个标准领域 Controller）

1. **立即拆分消除多类单文件 `OaBatch2P1Controllers.java`**：其中 `OaContractMilestoneController`、`OaContractPaymentController` 合并下线；`OaKnowledgeTemplateController` 并入 `KnowledgeController`；`OaMeetingMinutesController` 独立为规范 `MeetingMinutesController.java`。
2. **合同域 11 个 Controller 收口为 3 个**：
   - `ContractController`（合并原 `ContractController`、`ContractFulfilmentController`、`ContractPerformanceController`［砍掉为改单个字段建的独立 Controller！］、`ContractPortalPublicationController`、`OaContractTemplateController`、`OaContractAmountThresholdController` 的合同生命周期与配置接口）；
   - `InnerContractController`（合并 `InnerContractTeamController`、`InnerCrmContractController`）；
   - `InnerPortalContractController`（原 `PortalContractController`）。
3. **会议与日程 9 个 Controller 收口为 4 个**：
   - `MeetingRoomController`（合并 `MeetingRoomController`、`MeetingRoomRuleController`、`MeetingRoomPhotoController`）；
   - `MeetingBookingController`（合并 `MeetingController`、`MeetingSeriesController`、`MeetingMinutesController`）；
   - `ScheduleController`（纯个人/团队日程 + ICS 同步，合并 `SyncController`，剔除全部旧会议室代码）；
   - `InnerMeetingScheduleController`（合并 `InnerMeetingApprovalController`、`InnerScheduleController`）。
4. **资产、供应商、耗材、项目、证章、工作台叠加接口合并**：
   - **资产**：`AssetController` 与 `AssetLifecycleController` 合并，单一 `GET /oa/assets/{id}/drawer` 一次返回资产卡片+折旧计划+维保+维修+异动时间线（消灭前端 `AssetLifecyclePanel` 串行 `await` 6 个接口！）；
   - **供应商**：`SupplierController` 与 `SupplierGovernanceController` 合并，单一 `GET /oa/suppliers/{id}/drawer` 一次返回档案+资质+评分卡+准入状态（消灭前端重复拉取 3 个接口）；
   - **项目与工时**：删除与 `GET /project/{id}/detail` 重叠的裸 `GET /project/{id}`，抽屉接口一次返回立项概览+成员+WBS 树+核算汇总（只读）；将 `ProjectCostResponseAdvice`（`ResponseBodyAdvice` 反射擦除字段）改为在 `ProjectViewAssembler` 按 `SecurityUtils.hasPermi("oa:activity-cost:list")` 显式构造 VO；将独立游离的 `WorkTaskController` (`/task`) 收归个人轻量待办或并入项目任务，不再污染工作流审批页；
   - **证章借还**：合并 `BorrowManagementController` 中前端每次必须 `Promise.all` 同时调的 `/summary` 与 `/stats` 为单一统计字段（内嵌于列表分页摘要 VO）；
   - **工作台**：合并 `WorkplaceController` 的 `/summary` + `/summary/enrichment` + `/recent-tasks` + `/timeline` 为唯一 `GET /oa/workplace/overview`；
   - **规则软警告**：删除篡改 `R.msg` 字符串的 `OaRuleWarningAdvice`，改为显式填入 `R.warnings`。

### 2.2 SQL 100% 归位 XML 与强类型 DTO/Entity/VO 清单

1. **清除 Java 层 SQL 与缺失 XML（补齐 `115 - 84 = 31` 个 XML）**：
   - 移除 `OaContractTemplateMapper.java:16` 的 `@Select` 注解 SQL，迁入 `OaContractTemplateMapper.xml`；
   - 移除 `AssetController.java:63` 与 `InnerCrmContractController.java:122` 在 Controller 内直写 `LambdaQueryWrapper` 查库的代码；
   - 物理删除裸写 `JdbcTemplate` 的 `WorkflowStartFallbackRetryConsumer.java`；
   - 将 `ExpenseClaimServiceImpl.getMonthlyExpenseByDept` 等全表查出后用 Java Stream 内存分组求和的代码，全部重写为 XML `GROUP BY` 聚合 SQL；为 `MeetingRoomMapper`、`OaExpenseStandardMapper`、`OaInvoiceWriteoffMapper`、`OaProjectMemberMapper`、`OaProjectRiskMapper`、`VisitorMapper` 等 31 个无 XML 的 Mapper 补齐标准 XML。
2. **清空 43 个 Controller 直出 Entity 与 20+ 处 `DynamicMapVO`/`Map`/`Object`/`JsonNode`**：
   - 彻底删除 `DynamicMapVO` 在 `AssetController`、`ExpenseClaimController`、`PaymentRequestController`、`SysScheduleController`、`VehicleController`、`ContactController` 等 9 个 Controller 的全部 16 处引用；
   - 将 `OaOperationsReportController` 6 个返回 `R<Map<String, List<Map<String, Object>>>>` 的报表接口改造为强类型 `AssetReportVO`、`SupplierReportVO`、`ProjectEffortReportVO`、`ContractReportVO`、`RfqReportVO`；
   - 将 `InvoiceController.voidInvoice`、`OaContractTemplateController.render`、`ContractFulfilmentController.sign`、`OaFinancePublicationController.confirm`、`RfqController`、`ConsumableController` 中的 `Map`/`JsonNode`/`R<Object>` 全部替换为 `@Valid` 请求 DTO 与响应 VO；
   - 为 `SysAsset`、`SysSupplier`、`OaProject`、`OaContract`、`OaBudgetPlan`、`BizExpenseClaim`、`BizPaymentRequest`、`BizPurchaseRequest`、`OaInvoice`、`MeetingRoom`、`SysVehicle`、`Visitor`、`KnowledgeDocument` 等全部数据库实体剥离非表字段并建立独立 DTO/VO。

---

## 3. 前端 OA 页面整合、去私有 CSS 与单接口驱动对照表（38 页 → 16 页）

> **强制清零 OA 全部 16 个私有 `.css` 文件**：删除 `admin-meeting.css`、`meeting.css`、`ProjectManagementPage.css`、`ProjectTaskTree.css`、`KnowledgePage.css`、`ExpenseClaimPage.css`、`PurchaseRequestPage.css`、`admin-business.css`、`InvoiceManagementPage.css`、`BudgetManagementPage.css`、`PaymentRequestPage.css`、`ContactPage.css`、`LicenseBorrowPage.css`、`admin-vehicle.css`、`TimesheetPage.css`、`RfqComparisonPanel.css`、`operations.css`、`contract-portal.css`，全部统一使用 `ui-vault` 组件与全局 Token！

| 原割裂/重复页面（现状） | 处置与合并方案 | 重构后标准页面（`pages/oa/`） | 前端驱动后端的聚合接口消除瀑布流方案 |
| --- | --- | --- | --- |
| `Dashboard.tsx`（发 8 个请求，公告/日程各拉 2 次） | **阶段 0 样板页 2**：重写为统一工作台 | `pages/workplace/WorkplacePage.tsx` | 单一 `GET /oa/workplace/overview`（8 请求 → 1 请求） |
| `MeetingRoomPage.tsx` (1843 行旧版) + `MeetingBoardPage` + `MeetingMinePage` + `MeetingUsagePage` + `MeetingMinutesPage` | **物理删除 1843 行 `MeetingRoomPage.tsx`**；其余 **4 页合 1**（预约看板 / 我的会议 / 会议纪要 / 会议室与效能配置 Tabs） | `pages/oa/meeting/MeetingCenterPage.tsx` | `GET /oa/meetings/board`（一次返回会议室列表+时段占用+当前规则） |
| `SchedulePage.tsx` (1858 行) + `ContactPage.tsx`（企业通讯录） | 分别重写为纯净高密度 FullCalendar 日程页与组织通讯录名片页（与 CRM 客户联系人明确区分命名） | `pages/oa/schedule/ScheduleCalendarPage.tsx`、`pages/oa/directory/EmployeeDirectoryPage.tsx` | `GET /oa/schedules/range`、`GET /oa/directory/employees` |
| `SealApplicationPage` + `LicenseBorrowPage` + `admin/seal-license/{SealListPage,LicenseListPage,BorrowManagementPage}` | **5 页合 1**：「印章与证照中心」（我的用印与借阅 / 印章台账 / 证照台账 / 交接与逾期台账 Tabs + 详情抽屉） | `pages/oa/seal-license/SealLicenseCenterPage.tsx` | 列表接口内嵌统计摘要（消除 `/summary`+`/stats` 双请求）；抽屉单接口返回交接+催还日志 |
| `admin/vehicle/{VehicleList,VehicleBooking,VehicleUsageList}.tsx` | **3 页合 1**：「车辆与用车管理」（用车申请与调度 / 车辆档案 / 车务维保加油违章费用 Tabs，**砍掉绕过工作流的直接审批弹窗**） | `pages/oa/vehicle/VehicleCenterPage.tsx` | `GET /oa/vehicles/workspace`；修正菜单种子，删除 `menuRouteFixes.ts` |
| `VisitorPage.tsx` + `DutySchedulePage.tsx` | 合并归入行政服务目录（或保留两个轻量标准页，统一状态枚举与调班确认流） | `pages/oa/admin/{VisitorManagePage,DutyRosterPage}.tsx` | 标准 `PageResult<VO>` 接口 |
| `KnowledgePage.tsx` (1162 行) | 重写为左分类目录树 + 中文档列表/阅读器 + 右版本 Diff/评论/门户共享抽屉（接入模板管理） | `pages/oa/knowledge/KnowledgeBasePage.tsx` | `GET /oa/knowledge/tree-workspace` + `GET /oa/knowledge/docs/{id}/detail` |
| `admin/consumable/ConsumablePage.tsx` (旧) + `admin/{ConsumableLedgerPage,ConsumableRequestPage,ConsumableReportsPage}` | **物理删除旧 `ConsumablePage.tsx` 与 `consumable.ts`**；新 **3 页合 1**：「办公耗材中心」（领用与发料 / 库存台账与盘点 / 耗材分类与报表 Tabs） | `pages/oa/consumable/ConsumableCenterPage.tsx` | `GET /oa/consumables/requests`、`GET /oa/consumables/items` |
| `admin/asset/AssetList.tsx` + `admin/operations/AssetCategoryPage.tsx` + `AssetLifecyclePanel.tsx` | **2 页合 1 + 补盘点 Tab**：「固定资产工作台」（左侧资产分类树 + 资产台账 / 异动维保 / 折旧过账 / 资产盘点 Tabs + 详情抽屉） | `pages/oa/asset/AssetWorkspacePage.tsx` | 抽屉调 **1 个** `GET /oa/assets/{id}/drawer`（消灭子面板串行 `await` 6 个接口） |
| `admin/supplier/SupplierPage.tsx` + `SupplierCategoryPage.tsx` + `PurchaseRequestPage.tsx` + `RfqPage.tsx` | 收口为 **2 个闭环页**：①「供应商管理」（左分类树 + 台账 + 资质/评分卡/准入抽屉）；②「采购与询价比价中心」（采购申请 / 询价比价矩阵 Tabs，表单内下拉改用远程轻量搜索 `OptionVO`，**严禁进页面狂拉 5 个全表 200 条列表**！） | `pages/oa/procurement/{SupplierWorkspacePage,ProcurementRfqPage}.tsx` | `GET /oa/suppliers/{id}/drawer`、`GET /oa/rfqs/{id}/comparison-workspace` |
| `ProjectManagementPage.tsx`（重复挂载在 2 个菜单上！）+ `ProjectTemplatePage` + `TimesheetPage` + `ActivityCatalogPage` | **取消重复菜单挂载，4 页收口为 2 页**：①「项目与 WBS 工作台」（项目列表 + WBS 甘特任务树/成员/成本毛利抽屉 + 模板弹窗）；②「工时填报与费率中心」（周工时矩阵填报/审批 + 活动费率目录 Tab） | `pages/oa/project/{ProjectWorkspacePage,TimesheetCenterPage}.tsx` | `GET /oa/projects/{id}/workspace`（纯只读聚合）、`GET /oa/timesheets/week-matrix` |
| `ContractPage.tsx` + `oa/ContractThresholdPage.tsx`（打开详情狂发 9 个并发请求 + 每 5 秒轮询！） | **合并为唯一「合同全生命周期中心」**（合同台账 / 合同模板与审批阈值配置 Tabs；点击合同滑出统一视觉的 `ContractDetailDrawer`，取消无脑 5 秒轮询） | `pages/oa/contract/ContractCenterPage.tsx` | 抽屉调 **1 个** `GET /oa/contracts/{id}/drawer`（一次返回主信息+统一履约收付款计划+签署存证+用印状态+业绩同步记录+门户共享状态，**9 请求 → 1 请求**） |
| `BudgetManagementPage` + `ExpenseClaimPage` + `PaymentRequestPage` + `InvoiceManagementPage` + `BusinessTripPage` | 收口至 `pages/oa/finance/` **3 个高密度中心**：①「预算管控中心」（科目/编制/调整/执行台账）；②「差旅报销与付款中心」（出差申请 / 费用报销 / 付款申请 / 差旅费用标准［补齐前端缺失的 `/expense/standard` 配置界面！］）；③「进销项发票台账」（按需远程检索关联单据，**严禁进页面并发拉 4×100 条报销/付款/回款/合同**！） | `pages/oa/finance/{BudgetCenterPage,ExpensePaymentCenterPage,InvoiceCenterPage}.tsx` | 抽屉按单据 ID 单接口聚合返回明细与关联核销流水 |
| `admin/operations/OperationsReportPage.tsx`（同一个页面在侧栏重复挂了 5 个菜单！）+ `admin/RiskAlertPage.tsx` | **砍掉 5 个重复菜单**，经营统计并入各业务工作台顶栏分析视图或统一 BI 中心；风控预警收口为单一行政合同风控抽屉/面板 | 并入对应工作台 | 强类型统计 VO 接口 |
