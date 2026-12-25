> **【发给 Neon 的执行提示词 — 直接复制下方这一句】**
> ```text
> 请完整阅读 D:\CloudFlowPro\docs\prd-refactor\00-全局重构总纲与架构规范-PRD.md 与 D:\CloudFlowPro\docs\prd-refactor\05-客户关系CRM重构-PRD.md，严格沿用已定稿的 ui-vault 设计系统与全局架构红线（严禁 Java var、严格 DTO/Entity/VO 三层隔离、100% SQL 归位 XML、严禁跨微服务直连/锁改异库表、零私有 CSS），全量推倒重做 cloudflow-service-crm 后端与前端 CRM 及客户门户全部页面（修复公海池审批漏改 pool_flag 致命 Bug 与草稿报价单绕过审批直转合同高危漏洞，补齐线索导入、真实自动派单引擎与 crm_price_book_entry 价目表明细表并打通商机产品一键带入报价单，物理删除 crm_follow_up 旧跟进体系与 OWNER_V1 旧业绩口径，彻底解耦 22 个跨库锁改 oa_*/hr_*/sys_* 的越界 XML，补齐 12 个缺失 XML；前端物理删除 15 并发请求风暴 store.tsx 与空壳孤岛页，收口为 7 大高密度销售闭环工作台 + 客户门户），并完成第 4 节全仓终极净身总验收（卸载冗余旧前端包、重新生成 07 演示种子、全仓零 DynamicMapVO / 零 HrTypedCrudService / 零 records||rows / 零业务私有 CSS，前后端全量编译构建 100% 通过）。
> ```

# 客户关系管理 CRM 与客户门户重构 PRD（05-客户经营 CRM）

> 对应微服务：`cloudflow-service-crm`（53 个 Controller、250 个端点、65 个 Mapper 含 12 个无 XML 及 22 个跨服务锁表越界 XML、45 张物理表）
> 对应前端范围：根目录 17 个 `Crm*Page.tsx`（含 7 路由共用的 `CrmManagementPage.tsx`）、`src/pages/crm/*`（5 个页面）、`src/pages/portal/*`（6 个门户文件）、`src/components/crm/**`（47 个文件）、`src/services/api/crm.ts` + `src/services/api/crm/*`
> 重构准则：彻底净身（修复公海池审批漏改 `pool_flag` 致命 Bug、封堵草稿报价单绕过审批直转合同漏洞、落地真实自动派单与价目表明细表、解耦 22 个跨库锁改 `oa_*/hr_*/sys_*` 表的越界 XML、消灭 `store.tsx` 15 并发请求风暴与 11~43 行空壳凑验收页面）

---

## 1. 全量 L2C（从获客到回款服务）业务流程梳理与假闭环真修复

### 1.1 CRM 端到端标准 L2C 业务闭环图

```mermaid
flowchart LR
    M["1. 营销与获客<br/>目标受众SQL动态筛选 → 营销活动与EDM群发追踪 → 线索自动回流/行为加分 → 多模型ROI自动归因"]
    --> L["2. 线索孵化与派单<br/>录入/Excel批量导入 → 评分引擎 + 自动派单规则引擎(按区域/轮询/权重) → 唯一状态机资质判定 → 一键转客户+联系人+首阶段商机(继承活动时间线)"]
    --> C["3. 客户360与公海治理<br/>销售区域树(联动DataScope) + 客户分层 + 信用额度全入口刚性管控<br/>公海池统一进出状态机(自动掉公海/领取上限/审批原子回写pool_flag)"]
    --> O["4. 商机推进与报价闭环<br/>动态销售阶段推进 + 团队业绩分成(唯一TEAM口径) + 丢单竞品分析<br/>产品库 + 价目表明细定价 → 商机产品一键生成报价单 → 报价审批通过后外发与转合同"]
    --> R["5. 签约、回款核销与提成<br/>唯一入口转OA合同(自动同步生成CRM回款计划) → 到账水单分批/全额认领核销与OA发票双向同步 → 续约审批自动生成续签商机/合同 → 销售目标达成与HR算薪提成发放"]
    --> S["6. 统一跟进、邮件与售后门户<br/>统一跟进活动(会议/通话/任务) + 多收件人含抄送邮件归档<br/>工单分派与SLA工作时间计时告警 + 客户门户自助提单/回复/对账闭环"]
```

### 1.2 实测“假闭环 / 致命 Bug / 高危绕过漏洞”彻底修复清单

| L2C 环节 | 现状真实代码缺陷与假闭环证据（实测精确到类名行号） | 彻底净身与真闭环重构方案 |
| --- | --- | --- |
| **1. 【致命 Bug】公海池双轨制彻底断裂（退不进公海、领不出公海）** | `CrmCustomerPoolServiceImpl` 用 `pool_flag = '1'/'0'` 判定公海客户；但前端点“释放审批”和“申请领取”调的是 `POST /approval/customer-claim` → `CrmCustomerClaimApprovalHandler.java:72-85`！<br/>该 Handler 审批通过执行 `RELEASE` 时只改 `status='POOL', ownerId=null`，**漏写 `pool_flag='1'` 且不写日志** → 客户从私海消失却永远不进公海列表！执行 `CLAIM` 时只改 `ownerId, status='ACTIVE'`，**漏写 `pool_flag='0'` 且绕过单人持有上限 `CLAIM_LIMIT` 校验** → 客户已有负责人却一直挂在公海被人重复抢单！同时直通接口 `/release` 甚至没校验操作人是不是当前客户负责人！ | **收口为唯一公海池进出领域服务 `CrmCustomerPoolDomainService`**：无论直通领取/释放（校验负责人/主管权限与 `CLAIM_LIMIT`）还是触发审批回调，**100% 调同一个原子方法同步更新 `pool_flag`、`status`、`owner_id`、`pooled_time` 并写入 `crm_customer_pool_log`** |
| **2. 【高危漏洞】报价单未审批甚至已驳回可直接外发并转 OA 合同** | ① `CrmQuoteServiceImpl.sendQuote:260` (`POST /quote/{id}/send`) 允许 `DRAFT`、`REJECTED`、`APPROVED` 直接改成 `SENT`（且根本不发邮件！），接着 `acceptQuote:279` 把 `SENT` 改成 `ACCEPTED` 并生成 OA 合同——**彻底绕过 `quote_approval` 审批流**！<br/>② `CrmQuoteServiceImpl.createContractDraft:294` (`POST /quote/{id}/contract-draft`) **完全不校验报价单 `status`**，任意草稿或驳回单点一下就生成 OA 合同！ | **严格锁死报价单状态机**：`DRAFT` → `APPROVING`（必走 `quote_approval` 工作流）→ `APPROVED`（仅此状态允许外发客户邮件/门户确认 → `SENT` → `ACCEPTED`）→ **仅 `APPROVED` 或 `ACCEPTED` 状态允许转生 OA 合同草稿**！删除前端对 `DRAFT`/`REJECTED` 开放的违规发送与转合同按钮 |
| **3. 【100% 假功能】自动派单规则（`ASSIGN`）与价目表（`CrmPriceBook`）与续约（`CrmRenewal`）** | ① **自动派单纯摆设**：`CrmAssignmentRulePage` 允许建 `ruleType="ASSIGN"`，但全后端 **0 处代码读取执行 `ASSIGN` 规则**，新建线索/客户永远只把负责人设为当前创建人；且**缺失线索 Excel 导入 `LeadImport`**；<br/>② **价目表无明细空壳**：数据库只有头表 `crm_price_book`，**没有任何产品价格明细子表**，与产品、商机明细、报价行 **0 关联**，且用了 `userOnlyScope` 导致销售连公司公共价目表都看不见；商机维护好 `CrmOpportunityItem` 后新建报价单也**不带出产品明细**；<br/>③ **续约审批完即断头**：`RenewalApprovalHandler` 审批通过只把 `crm_renewal.status` 改成 `"WON"`，不建续签商机/合同，也不建新回款计划！ | 1. 补齐 `LeadImport`（线索异步导入）并实现 **`CrmAutoAssignmentEngine`**（新线索入库按生效规则匹配区域/行业/来源执行轮询或权重自动派单）；<br/>2. 新增 **`crm_price_book_entry`（价目表明细表：`book_id, product_id, list_price, min_discount_rate, currency`）**，价目表改为全租户可读；从商机新建报价单时**自动一键复制 `CrmOpportunityItem` 并按所选价目表带出阶梯单价**；<br/>3. 续约发起或审批通过时自动关联生成续签商机/OA 续签合同草稿及对应回款计划 |
| **4. 线索双状态精神分裂 & 转化丢阶段/丢活动** | 批次 E 建了 `CrmLead.status` 状态机，批次 H3 又叠了 `CrmLead.qualificationStatus`（`qualify()` 只改后者不推进前者），且前端 `CrmLeadPage.tsx:34` 硬编码后端根本不存在的 `'CLOSED'` 状态；线索转商机时硬编码 `stage="QUALIFIED", winRate=30`，无视租户动态阶段配置，且不迁移线索期跟进记录 | 废除双状态分裂，合并为单一线索生命周期枚举（`NEW` → `CONTACTED` → `QUALIFYING` → `QUALIFIED` → `DISQUALIFIED` / `CONVERTED`）；转化商机时自动取 `CrmSalesStage` 首个启用阶段及对应赢率，并将线索期 `crm_activity` 与邮件记录自动挂载至新客户与新商机 |
| **5. 4 套建合同入口打架、合同回款断链、信用管控漏口、双业绩口径不一致** | ① 4 个建合同入口中，工作台 `POST /customer/{id}/workspace/contract-draft` 生成脱离商机/报价/分成团队的孤儿合同，商机 `win` 调 OA 失败竟吞掉异常；<br/>② OA 合同审批生效后**不同步生成 `crm_receivable` 回款计划**；未绑发票的回款只能一次性全额确认、不支持分批部分收款；<br/>③ 手工建大额应收或工作台直建合同时**绕过了信用额度校验**；<br/>④ HR 离职交接漏掉线索、报价单、应收、工单、活动；<br/>⑤ 销售目标默认用 `TEAM_V2` 口径，给 HR 绩效内部接口却默认用 `OWNER_V1` 口径，两边业绩数对不上！ | 1. **砍掉脱离商机/报价的客户级直建游离合同入口**，标准建合同唯一收口至「已赢单商机 / 已批准报价单转合同」（Outbox 可靠投递，严禁吞异常），转合同时强制校验客户可用信用额度；<br/>2. OA 合同生效后自动按合同收款条款同步生成 CRM 期次回款计划，并支持**单笔回款计划多次分批到账认领（`crm_receipt_record`）**；<br/>3. 离职交接全量覆盖客户/线索/商机/报价/应收/工单/未完活动 7 类资产；<br/>4. **彻底砍掉 `OWNER_V1` 旧口径代码**，全平台（CRM 目标、提成、HR 绩效）统一采用团队分成台账口径（单人跟单即默认 `100%` 团队成员） |
| **6. 两套跟进表导致时间线双影、全表拉入 JVM 内存、门户工单 SLA 丢告警** | ① 旧 `crm_follow_up` 与新 `crm_activity` 并存，完成活动复制写一份 `crm_follow_up`，`CrmTimelineMapper.xml` 再把两张表 `UNION ALL`，**同一条跟进在时间线出现两次**！且 `timeline()` 把 7 张表全量拉进 JVM 内存做 `subList` 假分页，`CrmAudienceService` 和 `CrmProfileReportService` 也把整租户全表客户/线索拉入 JVM 内存过滤！<br/>② 客户邮件外发严禁填抄送（填 `cc` 直接报错）且只准发 1 人；<br/>③ 门户提工单写死 `P4/OTHER`，未分派时 `ownerId=null` 立即跑 SLA 计时却静默丢弃所有超时通知；内部解决 `solution` 与门户 `portalSolution` 割裂成两次操作；`CrmSlaService.scan` 定时任务全表 `FOR UPDATE` 锁死所有已关闭历史工单！ | 1. **彻底废弃并删除 `crm_follow_up` 表、`CrmFollowUpController/Service/Mapper`**，全站统一使用 `crm_activity`（会议/通话/任务/拜访记录），时间线与目标受众筛选、画像报表 100% 下沉至 XML 数据库分页与 `GROUP BY` 聚合；<br/>2. 放开客户往来邮件多收件人、抄送 `CC` 与自由正文编辑；<br/>3. 门户工单开放问题分类与优先级选择、支持客户追问与结单确认；未分派工单 SLA 告警默认路由至客服主管队列；解决工单弹窗提供「同步公开至客户门户」勾选一键完成；SLA 扫描 XML 严格限定 `status NOT IN ('RESOLVED', 'CLOSED')` |

---

## 2. 后端反模式、越界锁表 SQL 与 DTO/Entity/VO 清理详单

### 2.1 必须立即根除的 22 个跨微服务越界查库/锁表/改表 XML

实测 `cloudflow-service-crm` 有 **22 个 XML Mapper** 直接跨边界访问甚至写锁（`FOR UPDATE` / `UPDATE`）其他微服务的核心物理表：
- **越界写/锁 System 表**：`CrmPortalTicketMapper.xml:86` 与 `CrmFinancePublicationMapper.xml` **直接执行 `UPDATE sys_file`**！`CrmEmailRecordMapper.xml:73` 执行 `SELECT ... FROM sys_user ... FOR UPDATE`；`CrmSalesStageMapper.xml:38` 执行 `SELECT ... FROM sys_tenant ... FOR UPDATE`！
- **越界锁/查 OA 与 Workflow 表**：`CrmOpportunityReopenMapper.xml`、`CrmContractPerformanceMapper.xml`、`CrmReceiptMapper.xml` 直接 `SELECT ... FROM oa_contract FOR UPDATE / FOR SHARE` 并直连 `oa_invoice`、`oa_invoice_writeoff`、`wf_process_instance`！
- **越界查 HR 表**：`CrmCommissionMapper.xml`、`CrmDealAllocationMapper.xml`、`CrmSalesTargetMapper.xml` 直连 `hr_comp_change`、`hr_payroll_period`、`hr_audit_log`、`hr_employee`！

**净身解耦方案**：
1. 任何对 `sys_file` 的绑定状态更新、对 `oa_contract`/`oa_invoice` 的核销校验、对 `hr_comp_change` 的提成入账，**100% 改为调用对应归属微服务的 `/inner/{service}/**` 标准 Feign 接口或消费 Outbox 事件在本地维护只读投影快照表**；严禁在 CRM Mapper XML 中出现任何 `sys_*`、`oa_*`、`hr_*`、`wf_*` 表名！
2. 解决 `CrmCustomerServiceImpl.updateCustomer:160` 与 `CrmLeadServiceImpl.updateLead:109` 先 `updateById` 再绕过乐观锁发第二条 `LambdaUpdateWrapper` 强刷列的双写补丁，统一在 `Mapper.xml` 中编写带 `WHERE id = #{id} AND tenant_id = #{tenantId} AND version = #{version}` 的单条完整更新 SQL。
3. 修复 `RemoteHrFallbackFactory` / `RemoteOaFallbackFactory` 远程故障时伪造 `R.ok(List.of())` / `R.ok(null)` 的错误降级：远程不可用必须明确抛出服务不可用异常或返回带降级标识 `degradedModules` 的结构，绝不能把系统故障伪装成“该客户 0 合同、0 欠款”！
4. **修复仪表盘与客户 360 工作台的严重性能灾难**：
   - 删除 `CrmCustomerWorkspaceServiceImpl.buildWorkspace` 中的 `healthService.refresh()` 写库逻辑与逐项目循环 `loadBudgets` 的 Feign N+1；
   - **彻底重写 `getDashboardSummary`**：严禁在仪表盘接口里循环 `.limit(8).map(this::buildWorkspace)`（原逻辑既漏掉第 9 个客户以后的全部风险，又触发 60+ 条 SQL 与 30+ 次 Feign！），改为由 `CrmDashboardMapper.xml` 直接执行高性能聚合统计 SQL！

### 2.2 叠加 Controller 合并、补齐 12 个 XML 与全量强类型 DTO/VO

1. **双生/重复 Controller 合并（53 个 → 22 个规范 Controller）**：
   - `CrmLeadController` + `CrmLeadQualificationController`（把错挂在里面的 `/customer/{id}/unsubscribe` 移回客户 Controller）+ `CrmLeadScoreController` → 合并为 `CrmLeadController`；
   - `CrmCustomerController`（砍掉重复的 `/customer/dashboard/summary` 与工作台重复回款/发票代理接口）+ `CrmCustomerPoolController` + `CrmCreditController` + `CrmTerritoryController` → 收口为 `CrmCustomerController` 与 `CrmCustomerPoolController`；
   - `CrmOpportunityController` + `CrmOpportunityDetailController` + `CrmSalesStageController` + `CrmLostAnalysisController` → 收口为 `CrmOpportunityController` 与 `CrmSalesStageController`；
   - `CrmCampaignController`（删死接口 `POST /campaign/{id}/send`）+ `CrmMassEmailController` + `CrmTargetListController` → 收口为 `CrmCampaignController`；
   - `CrmServiceTicketController` + `CrmPortalTicketManagementController` + `CrmSlaController` → 收口为 `CrmTicketController` 与 `CrmSlaPolicyController`；
   - `CrmReceivableController` + `CrmFinancePublicationController` → 合并为 `CrmReceivableController`；
   - **物理删除 `CrmFollowUpController`、`CrmRuleWarningAdvice`**。
2. **SQL 归位与强类型化**：
   - 移除 `CrmSlaController.java:35` 直注 Mapper、移除 `CrmOpportunityController.java:100` 循环软删、移除 `CrmCustomerWorkspaceServiceImpl.java:200` 裸 `.apply("COALESCE...")` 与 `.last("LIMIT ...")`；补齐 `CrmOpportunityItemMapper`、`CrmQuoteLineMapper`、`CrmAssignmentRuleMapper`、`CrmSlaPolicyMapper` 等 **12 个缺失的 XML**；
   - 将暴露在 Controller 的 **30 个数据库 Entity**、**10 处 `Map<String, Object>`/`Map<String, String>`**（如 `CrmCampaignController.detail`、`CrmCreditController.detail`、`CrmProfileReportController.report`、`CrmCustomerPoolController.claim/release`）与 **`JsonNode` 参数** 100% 替换为强类型 DTO 与 VO。

---

## 3. 前端 CRM 页面大收口：终结 15 并发风暴与空壳孤岛页（28 页 → 7 个高密度销售闭环视图）

### 3.1 必须立即清除的前端重灾区文件

1. **彻底重写并删除 `src/components/crm/management/store.tsx`**：终结每次进入页面、每次打字搜索、每次保存弹窗都无脑并发请求 **15 个接口**（且重复拉 2 次客户、重复拉 2 次商机、写死 `pageSize: 50/100` 无真分页、在浏览器内存里用前 100 条联系人算客户联系人数导致第 101 条后全显示 `0`）的灾难设计！
2. **删除为凑验收新建的 3 个空壳孤岛页面**：
   - `src/pages/CrmCreditPage.tsx`（仅 11 行代码，进去一片空白先让你搜客户）→ 并入客户列表信用视图与客户 360 抽屉「信用管控」Tab；
   - `src/pages/crm/CrmDealTeamPage.tsx`（43 行代码，进去先选类型搜单据）→ 直接内嵌进商机抽屉、报价抽屉与合同抽屉的「销售团队与分成」Tab；
   - `src/pages/crm/CrmEmailPage.tsx`（24 行空壳）→ 内嵌进线索/客户/商机 360 抽屉的「往来邮件」Tab 及跟进中心。
3. **统一路由前缀与目录**：废除 `/office/crm/*` 与 `/crm/*` 双前缀分裂，全部归入 `src/pages/crm/`（路由统一 `/crm/*`），删除 `opportunity.css`、`operations.css`、`dealTeam.css`、`email.css`、`portal.css`、`portal-finance.css` 全部私有 CSS 及复制粘贴版 `components/crm/operations/OperationsKit.tsx`。

### 3.2 重构后 7 大 CRM 标准工作台与前端驱动单接口映射表

| 目标标准页面（`pages/crm/`，平铺 27 个菜单收敛为 7 个核心入口） | 合并收纳的原分散页面 | 首屏与抽屉单一聚合接口契约 |
| --- | --- | --- |
| **1. `CrmDashboardPage.tsx`（销售经营驾驶舱）** | `CrmManagementPage` 概览、`CrmStageAnalysisPage`、`CrmLostAnalysisPage`、`CrmProfileReportPage` | `GET /crm/dashboard/overview`（单条 XML 聚合漏斗转化、业绩目标达成、赢丢单分析、逾期回款与 SLA 预警，15 请求 → 1 请求） |
| **2. `CrmMarketingLeadPage.tsx`（营销获客与线索池）** | `CrmLeadPage`、`CrmCampaignPage`、`CrmTargetListPage`、`CrmLeadScorePage`、`CrmAssignmentRulePage` | 线索池（支持批量导入、一键资质判定与转化抽屉）/ 营销活动与群发追踪 / 目标受众名单 / 评分与自动派单规则配置抽屉；`GET /crm/leads`、`GET /crm/leads/{id}/drawer` |
| **3. `CrmCustomerWorkspacePage.tsx`（客户管理与公海池）**【阶段 0 样板页 3】 | `CustomerTab`、`CrmCustomerWorkspacePage`、`CrmCustomerPoolPage`、`CrmCreditPage`（11 行空壳）、`CrmTerritoryPage` | 私海客户高密度表（`kobra` `crm-table` + `filter-chips`） / 公海池抢单视图 / 区域与公海规则设置；点击任意客户滑出 **880px 客户 360 抽屉 `GET /crm/customers/{id}/drawer`**（含概览、联系人、统一活动时间线、往来邮件、商机报价、合同回款、信用额度） |
| **4. `CrmOpportunityQuotePage.tsx`（商机看板与报价中心）** | `OpportunityTab`（列表+阶段拖拽看板）、`QuoteTab`、`CrmSalesStagePage`、`CrmDealTeamPage`（43 行空壳） | 商机漏斗看板与列表切换 + 报价单台账 + 销售阶段配置抽屉；点开商机滑出抽屉（含阶段必填推进、产品明细、团队分成、**一键带明细生成报价单**）：`GET /crm/opportunities/{id}/drawer`、`GET /crm/quotes/{id}/drawer` |
| **5. `CrmProductPricePage.tsx`（产品目录与价目表）** | `CrmProductPage`、`CrmPriceBookPage`（补齐真实价目表明细行编辑器！） | 左产品分类/价目表列表 + 右产品定价明细矩阵（支持批量调价与最低折扣率控制）：`GET /crm/price-books/{id}/entries` |
| **6. `CrmReceivablePerformancePage.tsx`（回款核销、续约与业绩提成）** | `ReceivableTab`、`RenewalTab`、`CrmSalesTargetPage`、`CrmDealAllocationPage` | 回款计划与分批到账核销（联动 OA 发票与退款审批）/ 到期续约工作台 / 销售目标与团队业绩提成核算发薪：`GET /crm/receivables`、`GET /crm/commissions/workspace` |
| **7. `CrmActivityTicketPage.tsx`（跟进日程与售后工单中心）** + **`pages/portal/*`（外部客户门户）** | `CrmActivityPage`（列表+日历）、`CrmEmailPage`、`TicketTab`、`CrmSlaPage`、`portal/{PortalPage,PortalTicketPage,PortalContractPage,PortalFinancePage,PortalKnowledgePage}` | 跟进活动日历与待办 / 售后工单池（内外统一回复+SLA 实时倒计时徽标+SLA 策略抽屉）；门户端首屏合并 `/status`+`/session` 为单一 `GET /portal/{tenantCode}/bootstrap`，取消工单弹窗 30s 死轮询 |

---

## 4. 全仓终极净身收官验收门禁

本模块作为全站重构收官阶段，完成后须一并执行全仓清零核验：
1. 卸载前端已被 `ui-vault` 完全替代的遗留包（`lucide-react`、`react-window`）与旧手写组件目录残余，确认全站业务 `.css` 文件清零（仅保留 `src/styles/tokens.css` 与 `src/styles/globals.css`）；
2. 运行 `scripts/generate-demo-seed.ps1` 重新生成对齐最新表结构与菜单路由的 `07.cloudflow-demo-seed.sql`；
3. 全仓静态与构建门禁 100% 零错误通过：`mvn -DskipTests clean install`（含 `StaticRuleScanner` 与 `JavaExplicitTypeChecks` 零 `var`）、`npm run type-check`、`npm run check-imports`、`npm run check:charts`、`npm run build`，且全仓检索 `DynamicMapVO`、`HrTypedCrudService`、`records || rows` 结果均为 `0`。
