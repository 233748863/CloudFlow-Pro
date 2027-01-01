# 协同办公 OA 模块 V2 深度演进 PRD

> 文档编号：`PRD-V2-01` ｜ 覆盖条目：`V2-OA-01` ~ `V2-OA-05`  
> 归属微服务：`cloudflow-service-oa`（联动 `cloudflow-common-esign`、`cloudflow-service-workflow`、`cloudflow-service-hr`、`cloudflow-service-crm`）  
> 对应前端范围：`src/pages/oa/knowledge/`、`src/pages/oa/project/`、`src/pages/oa/procurement/`、`src/pages/oa/finance/`、`src/pages/oa/contract/`  
> 演进原则：**纯业务深度打磨（无 AI）**，在保护第一版 93 张表与既有稳定功能（资产全生命周期、耗材台账、供应商评分、询价比价、车辆/印章证照/会议/访客）前提下，攻克知识协作、专业项目排期、采购三单财务内控、费用分摊与合同电子签存证 5 大业务深度短板。

---

## 1. 模块现状实测基线与深化边界

### 1.1 第一版现状实测（2026-12-31）

| 子模块 | 现有核心物理表与页面 | 第一版已实现能力（保留复用） | 第一版深度短板（V2 突破重点） |
| --- | --- | --- | --- |
| **知识库** | `oa_knowledge_document`（26 列）、`oa_knowledge_doc_version`、`oa_knowledge_read`、`oa_knowledge_template`；`KnowledgeBasePage.tsx` | 6 种固定分类文档发布审批、线性版本列表、阅读计数、外部客户门户发布 | 仅扁平列表无法建多空间层级文档树；无空间/文档级读写协作权限；单框富文本缺块级编辑与双向引用；无划词批注；无强制制度必读签收与未读催办 |
| **项目与工时** | `oa_project`（46 列）、`oa_project_task`（33 列，含 `baseline_start/end`）、`oa_project_dependency`（14 列）、`oa_timesheet`；`ProjectWorkspacePage.tsx` | 项目立项审批、WBS 树表、任务基础状态与进度汇总、双轨成本/计费周工时 | 仅有静态表格，无交互式甘特图拖拽与依赖自动顺延重算；无关键路径（CPM）识别与多版本基线对比；无敏捷迭代（Cycle）燃尽图与看板泳道；无跨项目成员工时资源过载预警 |
| **采购与应付** | `biz_purchase_request`、`oa_purchase_rfq`、`biz_purchase_receipt`、`oa_invoice`、`biz_payment_request`；`ProcurementRfqPage.tsx` | 采购申请预算预占、RFQ 多轮密封询价比价定标、简单收货与转付款 | 缺少独立采购订单（PO）执行层（无法一请拆多单给不同供应商、无法做订单数量/单价变更）；缺少 PO-GRN-Invoice 三单数量与单价容差自动校验与超差拦截 |
| **费控与预算** | `biz_expense_claim`、`oa_budget_plan`、`oa_budget_line`、`oa_budget_ledger`、`oa_invoice_writeoff`；`ExpensePaymentCenterPage.tsx`、`BudgetCenterPage.tsx` | 差旅费用标准校验、三级预算阈值控制（80%/90%/100%）、发票核销 | 单张报销单/付款单只能归属单一部门与单一项目，无法按比例或金额多维分摊至多个成本中心；预算缺乏滚动预测与期末结转治理 |
| **合同管理** | `oa_contract`（60 列）、`oa_contract_fulfilment_term`（33 列）、`oa_contract_template`；`ContractCenterPage.tsx` | 合同金额分级审批、用印联动、统一履约收付款计划、简单签署 IP 留痕 | 合同起草审核阶段缺条款级红线修订建议与批注协作；签署环节停留在传扫描件或单次点击留痕，缺可视化 PDF 坐标域编排、多方顺序/并行外部电子签与防篡改哈希存证证书 |

### 1.2 明确不做清单（范围控制）

1. 不重写已深度建成的资产折旧维保盘点、耗材移动加权成本、车辆管理、访客与值班排班模块。
2. 不引入实时多人光标 OT/CRDT 协同写冲突引擎（如 Yjs 独立集群）；知识库 V2 采用「块级编辑 + 编辑锁提示/乐观锁版本防覆盖 + 定时草稿快照 + 划词批注」的轻运维高可靠方案。
3. 不引入需向第三方 CA 机构付费的司法级数字证书托管（如 e 签宝商业托管），电子签 V2 采用「平台级 PAdES/SHA-256 哈希封存 + OTP 实名意愿核验 + 不可篡改审计证书页」的企业内部与商事签署存证架构，预留外部 CA 签名提供器 SPI 接口。

---

## 2. GitHub 标杆项目拆解与移植边界

| 能力编号 | 对标开源项目 | 实测许可证 | 合规使用边界 | 移植核心机制 | 舍弃冗余部分 |
| --- | --- | --- | --- | --- | --- |
| `V2-OA-01` | `ueberdosis/tiptap` + `BookStackApp/BookStack` + `outline/outline` + `docmost/docmost` | MIT / MIT / BSL-1.1 / AGPL-3.0 | Tiptap 核心直接 npm 依赖；BookStack 可借鉴权限架构；Outline/Docmost 仅借鉴业务模型，禁抄代码 | 多空间树、空间→页面继承覆写权限、Slash 块级编辑、`[[` 双向引用 Backlinks、划词批注、必读签收 | 舍弃重型独立 WebSocket 协同光标集群与第三方商业存储插件 |
| `V2-OA-02` | `opf/openproject` + `makeplane/plane` | GPL-3.0 / AGPL-3.0 | 仅借鉴领域模型与交互语义，100% 自主编写代码 | 交互甘特图与 FS/SS/FF/SF 自动排期、CPM 关键路径、多基线快照偏差对比、敏捷 Cycle/Module/看板泳道、资源负载热力图 | 舍弃 GitHub/Jira 外部研发代码仓同步与工单 Intake 冗余模块 |
| `V2-OA-03` / `04` | `frappe/erpnext`（Buying & Accounting） | GPL-3.0 | 仅借鉴三单容差公式与成本中心分摊模型，100% 自主编写 | 独立 PO 拆单与变更审批、PO-GRN-Invoice 数量/单价/金额三单容差匹配与异常挂起、多维费用比例分摊、滚动预算预测与结转 | 舍弃完整制造业 BOM 仓库总账复式记账凭证系统（保持轻量 OA 费控定位） |
| `V2-OA-05` | `documenso/documenso` + `docusealco/docuseal` | AGPL-3.0 | 仅借鉴信封/签署方/坐标域/审计证书模型，100% 自主编写 | PDF 归一化坐标签署域拖拽、顺序/并行多方签署信封、外部 OTP 受控签署链接、终稿 PDF 合成与 SHA-256 防篡改审计证书页 | 舍弃商业计费订阅体系与多租户白标代理层 |

---

## 3. 端到端核心业务流程与状态机

### 3.1 采购到付款三单匹配内控闭环（`V2-OA-03`）

```mermaid
flowchart LR
    PR["采购申请 PR / 询价比价定标 RFQ"] --> PO["生成独立采购订单 PO<br/>(支持拆单给多供应商/订单变更审批)"]
    PO --> GRN["分批收货质检 GRN<br/>(记录实收/合格/拒收数，校验超收容差)"]
    GRN --> INV["登记进项发票并关联 PO/GRN"]
    INV --> MATCH{"三单自动匹配引擎<br/>(数量/单价/绝对金额容差)"}
    MATCH -- "完全匹配 / 容差内通过" --> PAY["解锁转付款申请<br/>(自动回写预算核销与发票状态)"]
    MATCH -- "超出数量或单价容差" --> HOLD["自动冻结挂起 EXCEPTION_HOLD<br/>(生成三单差异报告)"]
    HOLD --> EX_WF["发起容差例外放行审批<br/>(走 workflow 引擎)"]
    EX_WF -- "特批通过" --> PAY
    EX_WF -- "驳回退回供应商重开票或补货" --> INV
```

### 3.2 合同红线审阅与多方电子签存证状态机（`V2-OA-05`）

```mermaid
stateDiagram-v2
    [*] --> DRAFT: 起草合同/选用模板
    DRAFT --> IN_REVIEW: 发起内部协作审阅
    IN_REVIEW --> IN_REVIEW: 逐条红线修订建议/批注讨论
    IN_REVIEW --> APPROVING: 全部红线已清零 → 提交合同审批流
    APPROVING --> IN_REVIEW: 审批驳回退回修改
    APPROVING --> SIGN_PREPARING: 审批通过 → 编排 PDF 签章坐标域与签署顺序
    SIGN_PREPARING --> SIGNING: 派发电子签信封 (顺序/并行触发各方 OTP 签署)
    SIGNING --> SIGNED: 全部签署方签毕 → 服务端合成防篡改 PDF + 审计证书页
    SIGNING --> SIGN_VOIDED: 任一方拒签 / 过期 / 发起方作废
    SIGN_VOIDED --> SIGN_PREPARING: 修订后重新发起签署信封
    SIGNED --> EXECUTING: 自动激活合同履约收付款计划并同步 CRM
```

---

## 4. 详细功能需求规范

### 4.1 `V2-OA-01` 现代协作知识空间

1. **空间与无限层级文档树（`KnowledgeBasePage.tsx` 全面重构）**：
   - 左侧可拖拽分屏（`kobra/resizable`）：顶部「知识空间切换器」展示用户有权限访问的所有空间（如公司制度库、研发规范、产品手册、客服 FAQ 空间），下方采用 `affectui/tree-view-clean` + `@dnd-kit` 展示当前空间无限层级文档树（支持拖拽调整父子层级与同级排序、右键菜单 `context-menu` 新建子页/复制/移动/归档/设置权限）。
   - 平滑迁移：既有 `oa_knowledge_document` 的 6 种 `category` 自动初始化为对应默认空间，老链接 `?docId=` 无缝重定向至新空间文档视图。
2. **细粒度继承权限模型**：
   - 空间级别支持可见性模式：`PRIVATE`（仅显式授权成员/部门/角色可见）、`TENANT_READ`（全员只读，授权人可编辑）、`TENANT_EDIT`（全员可协作编辑）；
   - 权限角色分 5 级：`NO_ACCESS` < `VIEWER`（只读） < `COMMENTER`（只读+批注） < `EDITOR`（编辑+建子页） < `ADMIN`（管理空间与授权）；
   - 子页面默认 `permission_mode = INHERIT` 继承父页面/空间权限；文档管理员可将其切为 `CUSTOM` 独立覆写特定成员或部门权限（遵循“显式覆盖优先于继承，同一主体多角色取高权限，显式 `NO_ACCESS` 拒绝优先”）。
3. **块级编辑器与双向引用（基于 `@tiptap/react` MIT）**：
   - 正文同时持久化结构化 JSON（`content_json`）与纯文本检索索引字段（`content_plain`，剥离标签供全文搜索高亮，输出 HTML 仍强制经 `DOMPurify` 净化）；
   - 支持 Slash `/` 命令面板插入：一级至三级标题、无序/有序/任务勾选列表、信息/警告/危险高亮提示块（Callout）、可视化表格、语法高亮代码块、Mermaid 流程图、附件卡片（复用 `UnifiedFileUploader`）；
   - **双向链接（Backlinks）**：正文输入 `[[` 实时模糊搜索当前租户有权限查看的文档并插入引用胶囊；保存时服务端解析所有引用节点并原子刷新 `oa_kb_page_link`；文档右侧抽屉「关联引用」Tab 实时展示“本文引用了哪些文档”与“哪些文档引用了本文（反向链接，自动过滤当前用户无权查看的源文档）”。
4. **编辑并发防覆盖、自动快照与划词批注**：
   - 进入编辑态时向后端申请软编辑锁（Redis 租约 120s、前端每 45s 续期），若有他人正在编辑则在顶栏明确横幅提示编辑人姓名，保存强制校验 `version` 乐观锁；
   - 编辑期间前端防抖 30s 自动保存草稿；正式发布新版本生成 `oa_knowledge_doc_version` 快照，支持任意两版本结构化 Diff 对比（`affectui/inline-diff`）与一键回滚；
   - 阅读态选中任意正文段落可发起划词批注（保存 `block_id`、选中引用文本 `quote_text` 与讨论串），支持 `@提及` 触发站内信通知、支持标记「已解决」折叠归档。
5. **制度强制必读签收与对外话术复用**：
   - 发布制度/SOP 文档时可勾选「设为强制必读」、选定目标范围（全员/指定部门/指定岗位）与签收截止日期；目标员工在工作台收到必读待办，阅读页滚动到底部后点击「我已完整阅读并知悉」记录带时间戳的签收凭证；管理员可查看实时签收率进度条并一键向未读人员群发催办消息；
   - 开放内部接口 `GET /inner/oa/knowledge/snippets?keyword=`，仅检索 `status = PUBLISHED` 且 `crm_snippet_flag = 1` 的标准文档段落，供 CRM 客服工单会话一键引用。

### 4.2 `V2-OA-02` 专业项目管理深化

1. **四视图合一项目工作台（`ProjectWorkspacePage.tsx` 升级）**：
   - 在项目详情工作台顶栏通过 `segmented-control-clean` 提供 4 种无缝切换视图（读写同一份 `oa_project_task` 数据源）：① **WBS 树表视图**（既有增强）、② **交互式甘特图视图**、③ **敏捷迭代与看板视图**、④ **成员资源负载视图**。
2. **交互式甘特图、依赖自动顺延与关键路径（CPM）**：
   - 时间轴支持日/周/月/季缩放，甘特条支持直接拖拽平移起止日期、拖拽左右边缘调整工期、拖拽连线端口创建 `FS / SS / FF / SF` 依赖并设置提前/滞后天数（`lag_days`）；
   - **服务端自动排期引擎**：当某任务时间变更且项目开启自动排期时，服务端按有向无环图（DAG）拓扑遍历下游任务（先执行环路检测，存在循环依赖直接 `400` 拦截并指出成环任务编号），结合 `HolidayCalendarService` 跳过周末与法定节假日自动计算下游 `planned_start`/`planned_end`；支持单任务切为 `scheduling_mode = MANUAL` 锁定日期不受上游推动；
   - **关键路径高亮**：服务端按前推法（ES/EF）与后推法（LS/LF）计算总浮动时间 `total_float_days`，所有 `total_float_days <= 0` 的未完结任务链在甘特图以高对比度警戒色描边高亮；
   - **多版本基线对比**：项目经理可随时点击「冻结当前计划为基线」（如“立项初始基线”“一期变更基线”），写入 `oa_project_baseline` + `oa_project_baseline_task`；在甘特图工具栏勾选任一历史基线，每个任务条下方即渲染灰色半透明基线投影条，并精确标注延期天数（如 `+4天`）。
3. **敏捷迭代（Cycle）、功能模块（Module）与燃尽图**：
   - 支持在项目内创建周期迭代（`oa_project_cycle`：名称、起止日期、目标、状态 `UPCOMING / ACTIVE / COMPLETED`）与功能模块（`oa_project_module`：负责人、目标交付日、进度自动汇总）；
   - 看板视图按任务状态列分组（支持按模块/优先级/负责人切换泳道），基于 `@dnd-kit` 拖拽改状态并同步触发父任务与项目整体进度重算；
   - 迭代详情抽屉内嵌 **燃尽图（Burndown Chart）**：每日 23:55 由定时任务（接入 `sys_job`）落库当日剩余计划工时/任务数快照，对比理想燃尽直线，采用 `StandardChart` 渲染。
4. **跨项目成员资源负载热力图**：
   - 资源中心视图按「成员 × 周/日」矩阵展示各成员在所有进行中项目的工时分配占比：`负载率 = 当日各任务均摊计划工时之和 ÷ 员工当日可用标准工时`（调用 HR 内部接口扣减已审批通过的请假与公休时段）；
   - `≤80%` 浅蓝、`81%~100%` 翠绿、`>100%` 警示红；点击任意红色过载格滑出明细抽屉，列出冲突任务列表并支持直接调整负责人或重排日期。

### 4.3 `V2-OA-03` 独立采购订单（PO）与三单容差自动匹配内控

1. **采购订单独立执行与拆单变更**：
   - 采购申请（`biz_purchase_request`）审批通过或询价比价（`oa_purchase_rfq`）定标后，采购员可执行「生成采购订单（PO）」，支持将同一采购申请的不同明细行拆单发往多家不同中标供应商，或合并同一供应商的多条已批采购申请生成一张集中 PO；
   - PO 状态机：`DRAFT` → `APPROVING`（超额/非标走审批流）→ `ISSUED`（已下达供应商）→ `PARTIALLY_RECEIVED` → `FULLY_RECEIVED` → `CLOSED` / `CANCELLED`；
   - **PO 变更单（`oa_purchase_order_change`）**：已下达 PO 需调整数量、单价或交期时严禁直接覆盖原单，必须发起变更单（校验新数量 ≥ 已收货数量、已开票数量），走审批通过后原子刷新 PO 版本号与行金额并同步调整预算预占差额。
2. **收货质检（GRN）升级**：
   - 升级 `biz_purchase_receipt` 绑定 `po_id` 与 `po_item_id`，拆分 `received_qty`（到货数）、`accepted_qty`（合格入库数）、`rejected_qty`（质检拒收数）与 `return_qty`（退货冲减数）；收货提交时按采购容差配置拦截超量收货，合格数自动联动耗材台账入库或固定资产待建档池。
3. **三单匹配引擎（PO ↔ GRN ↔ Invoice）**：
   - 租户财务管理员可在「采购内控设置」配置分层容差规则（全局默认规则 + 按物料分类/供应商分级覆盖）：
     - `qty_tolerance_pct`（数量超开票容差百分比，默认 `0.00%`）
     - `price_tolerance_pct`（单价上浮容差百分比，默认 `2.00%`）
     - `amount_tolerance_abs`（绝对金额容差上限，如 `50.00` 元）
     - `over_receipt_pct`（允许超收百分比，默认 `5.00%`）
     - `service_two_way_flag`（服务类/无实物收货品类允许自动降级为 PO-Invoice 两单匹配）
   - 进项发票登记关联 PO 行并触发核销或转付款申请前，服务端强制执行行级三单校验并落库 `oa_three_way_match_record`：
     - 数量校验：`本行开票数 + 历史已匹配开票数 ≤ 对应 PO 行累计合格净收货数 × (1 + qty_tolerance_pct / 100)`；
     - 单价校验：`发票不含税单价 ≤ PO 核定不含税单价 × (1 + price_tolerance_pct / 100)`；
     - 总额校验：`|发票行含税额 - PO核定行单价×发票数| ≤ amount_tolerance_abs`；
   - **拦截与例外放行**：校验超差自动置 `match_status = EXCEPTION_HOLD`，付款申请按钮置灰并弹出三单差异对照明细表（并排展示 PO / GRN / Invoice 数量、单价、金额与差异额）；授权角色可发起「三单容差例外放行审批」（走工作流，接入 `OA_THREE_WAY_EXCEPTION`），特批通过后标注 `EXCEPTION_APPROVED` 解锁付款并写入高危审计日志。

### 4.4 `V2-OA-04` 费用多维分摊与滚动预算预测结转

1. **报销/付款/发票多维费用分摊**：
   - 在费用报销单、付款申请单与进项发票填报页新增「启用费用分摊」开关，支持按「比例分摊（%）」或「精确金额分摊」添加多行成本归属（目标部门 + 可选关联项目 + 预算科目）；
   - 服务端使用 `BigDecimal` 强制校验比例之和严格等于 `100.00%` 或金额之和严格等于单据总额；按比例折算时前 `N-1` 行四舍五入至分，第 `N` 行采用倒挤法确保分摊总额零 1 分钱尾差；
   - 提交审批时，按每条分摊行分别校验并原子预占对应目标部门/项目的 `oa_budget_line` 额度，任一目标预算触发 `BLOCK` 红线时整单回滚并明确指出超支的目标部门与科目；撤回/驳回全额原子释放各分摊行预占。
2. **滚动预算预测与期末结转**：
   - 预算中心新增「滚动执行与预测」工作区：按财年 12 个月横向展示每个预算科目的「年初预算 / 调整后预算 / 已预占 / 实际发生 / 剩余可用 / 后续月份滚动预测值」，并自动计算预计期末盈余或超支缺口；
   - 预算周期末支持发起「结余结转任务」，按配置的结转规则（全额结转 / 按比例结转 / 封顶金额结转 / 过期清零）预览各部门待结转明细，经审批流确认后写入下一财年 `oa_budget_plan` 结转调整项并记录 `oa_budget_carryover_log`。

### 4.5 `V2-OA-05` 合同条款红线审阅与 PDF 坐标签章存证

1. **条款级红线审阅协作**：
   - 在合同详情抽屉新增「条款审阅」Tab，基于合同版本正文块模型支持法务/业务/财务切换「修订建议模式」：删除文字自动标红加删除线、新增文字自动标蓝加下划线，每条修订生成独立 `oa_contract_clause_review` 记录（记录条款编号、原文、建议改后文、理由、提出人、风险等级）；
   - 合同负责人或法务可对每条红线点击「接受修订（自动合入当前正文草稿）」或「拒绝修订（需填原因）」；配置开关「存在未处理高风险红线禁止提交合同审批」默认开启。
2. **PDF 坐标域编排与多方电子签存证（公共引擎 `cloudflow-common-esign` + OA 落地）**：
   - 合同审批通过进入 `SIGN_PREPARING` 后，法务或经办人进入全屏「电子签章编排台」：
     - 添加签署方列表（内部签署人选公司员工/印章管理员，外部签署人填对方公司名、签署代表姓名、手机号或邮箱），设置签署模式（`PARALLEL` 并行 / `SEQUENTIAL` 按 `sign_order` 逐级派发）；
     - 左侧拖拽签署控件（手写签名、电子印章［需校验用印审批通过的印章权限］、签署日期、姓名、文本填报、勾选框）放置到右侧 PDF 任意页码与位置，保存归一化百分比坐标 `(x_ratio, y_ratio, w_ratio, h_ratio)`，确保不同屏幕分辨率 100% 精准落位；
   - **安全外部签署体验**：
     - 轮到外部签署方时，通过统一消息中心发送邮件/短信签署通知，附带高熵一次性受控访问令牌（仅存 SHA-256 哈希，有效期可配默认 7 天，支持重新发送作废旧链）；
     - 外部代表打开独立匿名签署页（无需公司账号），必须先通过手机/邮箱 6 位 OTP 验证码（`kobra/input-otp`）完成签署意愿核验，方可查阅 PDF、完成手写签字或上传授权章并点击「确认签署」；支持「拒绝签署并填写退回理由」；
   - **防篡改封存与审计证书**：
     - 当所有签署方均为 `SIGNED` 时，服务端后端 PDF 引擎将所有签章按精确坐标合成嵌入 PDF，并自动追加尾页《电子签署存证审计证书》（包含：信封唯一编号、原件 SHA-256、终稿 SHA-256、所有签署方实名/脱敏手机号/角色/OTP 核验时间/签署完成时间/服务端采集真实 IP 与 User-Agent）；
     - 终稿 PDF 写入 `sys_file` 设为不可删除归档态，回写 `oa_contract.archive_attachment_url` 与状态 `SIGNED`，并发送领域事件驱动 CRM 同步与履约计划生效。

---

## 5. 数据模型与表结构演进设计（`04.cloudflow-oa.sql` 增量）

所有新增表均强制包含：`tenant_id BIGINT NOT NULL`、`deleted TINYINT NOT NULL DEFAULT 0`、`version INT NOT NULL DEFAULT 0`、`create_by`、`create_time`、`update_by`、`update_time` 及 `INDEX idx_tenant_...`；严禁跨微服务外键或跨库直连。

| 新增/扩展表名 | 归属条目 | 核心字段设计（省略通用审计列） | 关键约束与索引 |
| --- | --- | --- | --- |
| `oa_kb_space` | `V2-OA-01` | `space_id(PK)`, `space_key`, `space_name`, `icon`, `description`, `visibility_mode(PRIVATE/TENANT_READ/TENANT_EDIT)`, `owner_id`, `sort_no`, `status` | `UK(tenant_id, space_key, deleted)` |
| `oa_kb_space_member` | `V2-OA-01` | `id(PK)`, `space_id`, `subject_type(USER/DEPT/ROLE)`, `subject_id`, `role_level(NO_ACCESS/VIEWER/COMMENTER/EDITOR/ADMIN)` | `UK(tenant_id, space_id, subject_type, subject_id, deleted)` |
| `oa_kb_page` | `V2-OA-01` | `page_id(PK)`, `space_id`, `parent_page_id`, `tree_path`, `legacy_doc_id`, `title`, `content_json(LONGTEXT)`, `content_plain(LONGTEXT)`, `permission_mode(INHERIT/CUSTOM)`, `mandatory_read_flag`, `read_deadline`, `crm_snippet_flag`, `external_visible_flag`, `status`, `sort_no`, `current_version_no` | `IDX(tenant_id, space_id, parent_page_id, sort_no)`；`FULLTEXT(title, content_plain)` |
| `oa_kb_page_permission` | `V2-OA-01` | `id(PK)`, `page_id`, `subject_type`, `subject_id`, `role_level` | `UK(tenant_id, page_id, subject_type, subject_id, deleted)` |
| `oa_kb_page_link` | `V2-OA-01` | `id(PK)`, `source_page_id`, `target_page_id`, `link_label` | `UK(tenant_id, source_page_id, target_page_id)`；`IDX(tenant_id, target_page_id)`（反向链接快查） |
| `oa_kb_page_comment` | `V2-OA-01` | `comment_id(PK)`, `page_id`, `parent_comment_id`, `block_id`, `quote_text`, `content`, `mention_user_ids`, `resolved_flag`, `resolved_by`, `resolved_time`, `author_id`, `author_name` | `IDX(tenant_id, page_id, resolved_flag)` |
| `oa_kb_read_receipt` | `V2-OA-01` | `id(PK)`, `page_id`, `page_version_no`, `user_id`, `user_name`, `dept_id`, `required_flag`, `ack_status(PENDING/ACKNOWLEDGED)`, `ack_time`, `last_remind_time` | `UK(tenant_id, page_id, page_version_no, user_id)` |
| `oa_project_baseline` | `V2-OA-02` | `baseline_id(PK)`, `project_id`, `baseline_no`, `baseline_name`, `snapshot_by`, `snapshot_time`, `remark` | `UK(tenant_id, project_id, baseline_no)` |
| `oa_project_baseline_task` | `V2-OA-02` | `id(PK)`, `baseline_id`, `task_id`, `planned_start`, `planned_end`, `planned_hours`, `progress` | `UK(tenant_id, baseline_id, task_id)` |
| `oa_project_cycle` | `V2-OA-02` | `cycle_id(PK)`, `project_id`, `cycle_name`, `goal`, `start_date`, `end_date`, `status(UPCOMING/ACTIVE/COMPLETED)` | `IDX(tenant_id, project_id, status)` |
| `oa_project_module` | `V2-OA-02` | `module_id(PK)`, `project_id`, `module_name`, `lead_user_id`, `target_date`, `status`, `description` | `IDX(tenant_id, project_id)` |
| `oa_project_cycle_burndown` | `V2-OA-02` | `id(PK)`, `cycle_id`, `snapshot_date`, `total_hours`, `remaining_hours`, `total_tasks`, `remaining_tasks` | `UK(tenant_id, cycle_id, snapshot_date)` |
| `oa_project_task`（扩展） | `V2-OA-02` | 新增列：`cycle_id`, `module_id`, `scheduling_mode(AUTO/MANUAL)`, `early_start`, `early_finish`, `late_start`, `late_finish`, `total_float_days`, `is_critical_flag` | `IDX(tenant_id, project_id, cycle_id)` |
| `oa_purchase_order` | `V2-OA-03` | `po_id(PK)`, `po_no`, `purchase_request_id`, `rfq_id`, `supplier_id`, `supplier_name`, `contract_id`, `dept_id`, `project_id`, `currency`, `total_amount`, `tax_amount`, `received_amount`, `invoiced_amount`, `paid_amount`, `delivery_date`, `status`, `change_version`, `instance_id` | `UK(tenant_id, po_no)`；`IDX(tenant_id, supplier_id, status)` |
| `oa_purchase_order_item` | `V2-OA-03` | `po_item_id(PK)`, `po_id`, `pr_item_id`, `item_name`, `spec`, `unit`, `item_category(GOODS/SERVICE)`, `order_qty`, `unit_price`, `tax_rate`, `line_amount`, `accepted_qty`, `rejected_qty`, `invoiced_qty` | `IDX(tenant_id, po_id)` |
| `oa_purchase_order_change` | `V2-OA-03` | `change_id(PK)`, `po_id`, `change_no`, `before_snapshot_json`, `after_snapshot_json`, `amount_delta`, `reason`, `status`, `instance_id` | `IDX(tenant_id, po_id, status)` |
| `oa_three_way_match_rule` | `V2-OA-03` | `rule_id(PK)`, `rule_name`, `scope_type(GLOBAL/CATEGORY/SUPPLIER)`, `scope_value`, `qty_tolerance_pct`, `price_tolerance_pct`, `amount_tolerance_abs`, `over_receipt_pct`, `service_two_way_flag`, `priority`, `enabled` | `IDX(tenant_id, enabled, priority)` |
| `oa_three_way_match_record` | `V2-OA-03` | `match_id(PK)`, `invoice_id`, `po_id`, `po_item_id`, `po_qty`, `grn_accepted_qty`, `invoice_qty`, `po_unit_price`, `invoice_unit_price`, `qty_variance`, `price_variance_pct`, `amount_variance`, `match_status(MATCHED/WARN_PASSED/EXCEPTION_HOLD/EXCEPTION_APPROVED)`, `exception_instance_id`, `hold_reason` | `IDX(tenant_id, invoice_id)`；`IDX(tenant_id, po_id, match_status)` |
| `biz_purchase_receipt`（扩展） | `V2-OA-03` | 新增列：`po_id`, `po_item_id`, `accepted_qty`, `rejected_qty`, `return_qty`, `qc_remark` | `IDX(tenant_id, po_id, po_item_id)` |
| `oa_cost_allocation` | `V2-OA-04` | `allocation_id(PK)`, `biz_type(EXPENSE/PAYMENT/INVOICE)`, `biz_id`, `dept_id`, `dept_name`, `project_id`, `project_name`, `budget_line_id`, `subject_code`, `alloc_mode(RATIO/AMOUNT)`, `alloc_ratio`, `alloc_amount` | `IDX(tenant_id, biz_type, biz_id)` |
| `oa_budget_forecast` | `V2-OA-04` | `forecast_id(PK)`, `budget_id`, `budget_line_id`, `forecast_month(YYYY-MM)`, `forecast_amount`, `remark` | `UK(tenant_id, budget_line_id, forecast_month)` |
| `oa_budget_carryover_log` | `V2-OA-04` | `carryover_id(PK)`, `from_budget_id`, `to_budget_id`, `carryover_mode`, `carryover_ratio`, `cap_amount`, `total_carryover_amount`, `status`, `instance_id` | `IDX(tenant_id, from_budget_id)` |
| `oa_contract_clause_review` | `V2-OA-05` | `review_id(PK)`, `contract_id`, `clause_ref`, `change_type(INSERT/DELETE/REPLACE/COMMENT)`, `original_text`, `suggested_text`, `risk_level(LOW/MEDIUM/HIGH)`, `comment_body`, `reviewer_id`, `reviewer_name`, `status(OPEN/ACCEPTED/REJECTED/RESOLVED)`, `handled_by`, `handled_time` | `IDX(tenant_id, contract_id, status)` |
| `oa_esign_envelope` | `V2-OA-05` | `envelope_id(PK)`, `envelope_no`, `biz_type(OA_CONTRACT/CRM_QUOTE/HR_OFFER)`, `biz_id`, `title`, `signing_order_mode(PARALLEL/SEQUENTIAL)`, `source_file_id`, `source_sha256`, `signed_file_id`, `signed_sha256`, `expire_time`, `status(DRAFT/SENT/COMPLETED/DECLINED/EXPIRED/VOIDED)`, `completed_time` | `UK(tenant_id, envelope_no)`；`IDX(tenant_id, biz_type, biz_id)` |
| `oa_esign_recipient` | `V2-OA-05` | `recipient_id(PK)`, `envelope_id`, `recipient_type(INTERNAL/EXTERNAL)`, `user_id`, `signer_name`, `company_name`, `contact_mobile_cipher`, `contact_email`, `sign_order`, `access_token_hash`, `token_expire_time`, `otp_verified_time`, `sign_status(PENDING/WAITING/SIGNED/DECLINED)`, `signed_time`, `signed_ip`, `signed_user_agent`, `decline_reason` | `UK(access_token_hash)`；`IDX(tenant_id, envelope_id, sign_order)` |
| `oa_esign_field` | `V2-OA-05` | `field_id(PK)`, `envelope_id`, `recipient_id`, `field_type(SIGNATURE/SEAL/DATE/NAME/TEXT/CHECKBOX)`, `page_no`, `x_ratio`, `y_ratio`, `w_ratio`, `h_ratio`, `required_flag`, `field_value`, `signature_file_id` | `IDX(tenant_id, envelope_id, recipient_id)` |
| `oa_esign_audit_event` | `V2-OA-05` | `event_id(PK)`, `envelope_id`, `recipient_id`, `event_type`, `actor_name`, `actor_ip`, `actor_ua`, `event_payload_json`, `event_time` | `IDX(tenant_id, envelope_id, event_time)`（只追加不可删改） |

---

## 6. 核心接口契约与权限码设计

### 6.1 权限码规划（严守 `oa:{resource}:{action}`）

- 知识空间：`oa:kb-space:manage`、`oa:kb-page:read`、`oa:kb-page:write`、`oa:kb-page:comment`、`oa:kb-page:mandatory`
- 项目深化：`oa:project-gantt:edit`、`oa:project-baseline:manage`、`oa:project-cycle:manage`、`oa:project-resource:view`
- 采购三单：`oa:po:list`、`oa:po:manage`、`oa:po:change`、`oa:three-way:rule`、`oa:three-way:override`
- 费用分摊与预算预测：`oa:budget-forecast:manage`、`oa:budget-carryover:submit`
- 合同红线与电子签：`oa:contract-review:manage`、`oa:esign:send`、`oa:esign:void`、`oa:esign:view`

### 6.2 代表性 BFF 聚合接口清单

| 接口路径 | 方法 | 权限码 / 访问域 | 核心契约说明 |
| --- | --- | --- | --- |
| `/oa/kb/spaces/{spaceId}/workspace` | GET | `oa:kb-page:read` | 单接口返回空间信息、当前用户权限等级、完整文档树及未签收必读计数 |
| `/oa/kb/pages/{pageId}/detail` | GET | `oa:kb-page:read` | 单接口返回正文 JSON、当前用户有效权限、版本摘要、反向链接列表、未解决批注与本人签收状态 |
| `/oa/projects/{projectId}/gantt` | GET | `oa:project:list` | 返回项目全量任务、依赖连线、CPM 关键路径标识、可选对比基线坐标与节假日不可用区间 |
| `/oa/projects/{projectId}/gantt/reschedule` | POST | `oa:project-gantt:edit` | 提交单任务拖拽变更，服务端执行 DAG 环检与工作日历自动顺延，返回受影响任务增量列表 |
| `/oa/projects/resources/workload` | GET | `oa:project-resource:view` | 聚合跨项目成员日/周负载热力矩阵（内部调 HR 接口扣减请假） |
| `/oa/purchase-orders/from-source` | POST | `oa:po:manage` | 从已批准 PR 或已定标 RFQ 拆单/合单生成 PO |
| `/oa/three-way-match/evaluate` | POST | `oa:invoice:edit` | 对指定进项发票执行 PO-GRN-Invoice 三单容差比对并返回行级差异结果 |
| `/oa/contracts/{contractId}/clauses/reviews` | GET / POST | `oa:contract-review:manage` | 获取/提交条款级红线修订建议与接受/拒绝处理 |
| `/oa/esign/envelopes` | POST | `oa:esign:send` | 创建并派发电子签信封（校验 PDF 归属、签署坐标与内部印章授权） |
| `/public/esign/{token}/session` | GET | 匿名限流域（Token 哈希校验） | 外部签署方加载脱敏信封摘要、发送/校验 OTP 及提交签署动作 |
| `/inner/oa/knowledge/snippets` | GET | `@Inner` | 供 CRM 客服会话按关键词检索对外 FAQ 片段 |
| `/inner/oa/esign/envelopes` | POST | `@Inner` | 供 CRM 报价单与 HR Offer 复用同一电子签存证引擎 |

---

## 7. 非功能需求与安全红线

1. **知识库安全与防越权**：反向链接（Backlinks）与全局检索接口必须在 SQL 层关联 `oa_kb_space_member` 与 `oa_kb_page_permission` 过滤，严禁把无权访问页面标题暴露在反向链接列表中；所有富文本/Mermaid 渲染禁止内联执行脚本，强制过 `DOMPurify`。
2. **三单匹配资金安全与并发锁**：PO 变更、GRN 收货与三单核销必须对 `oa_purchase_order_item` 加行级分布式锁/数据库乐观锁，防止并发两张发票同时核销同一批收货数量导致超付；容差例外放行操作强制写入高危审计日志。
3. **电子签外部暴露面防线**：外部签署接口归入独立网关限流规则（单 IP 60 次/分、单 Token OTP 校验失败 5 次锁定 30 分钟）；`access_token_hash` 采用 SHA-256 存储绝不存明文；签署 IP 100% 由后端从网关可信头获取，禁止信任前端传值；终稿 PDF 合成过程禁用一切外部 URL 图像抓取以防 SSRF。
4. **性能指标**：甘特图 500 个任务节点 + 300 条依赖的拓扑顺延与 CPM 计算服务端耗时 `≤ 200ms`；知识空间 2,000 篇文档树加载 `≤ 300ms`。

---

## 8. 可测试验收标准矩阵

| 验收编号 | 对应条目 | 明确、可量化的通过标准 |
| --- | --- | --- |
| `AC-OA-01` | `V2-OA-01` | 创建私有空间并设置某子文档为 `CUSTOM` 仅 A 可见：B 无法通过树、URL 直访、搜索或反向链接看到该文档；A 在文档内输入 `[[` 引用文档 C 后，文档 C 的反向链接列表实时显示文档 A |
| `AC-OA-02` | `V2-OA-01` | 发布强制必读制度指定部门 5 人：5 人均收到待办，3 人签收后管理后台准确显示 `60%` 进度及精确 2 人未读名单，点击催办成功下发统一消息中心通知 |
| `AC-OA-03` | `V2-OA-02` | 甘特图建立 `T1 -> T2 (FS, lag=1)` 依赖，把 `T1` 延后 3 个工作日，服务端自动把 `T2` 跳过法定节假日顺延 3 个工作日；尝试建立 `T2 -> T1` 闭环依赖被服务端拦截报错；冻结基线后改期，甘特图精确显示偏差天数与红色关键路径 |
| `AC-OA-04` | `V2-OA-02` | 某成员同周在两个项目分配总工时达 `48h`（标准 `40h`），跨项目负载热力图该周呈红色 `120%`，若该成员当周请假 1 天（可用 `32h`），负载率自动重算为 `150%` |
| `AC-OA-05` | `V2-OA-03` | PO 核定 100 件 × 100 元，容差规则为数量 `0%`、单价 `2%`；合格收货 80 件后登记发票 80 件 × 101 元返回 `WARN_PASSED` 允许付款；登记 85 件或单价 105 元自动触发 `EXCEPTION_HOLD` 阻断付款，仅经例外审批通过后解锁 |
| `AC-OA-06` | `V2-OA-04` | 报销 100.00 元按 33.33% / 33.33% / 33.34% 分摊至 3 个部门，分摊总额精确等于 `100.00`（0 尾差），提交审批时 3 个部门对应预算行同时原子预占，任一部门超 100% 红线时 3 部门均回滚 0 扣减 |
| `AC-OA-07` | `V2-OA-05` | 合同存在 1 条未决高风险红线时提交审批被阻断；红线清零审批通过后派发顺序电子签（我方→外部客户），外部方在未完成 OTP 验证前无法提交签字，双方签毕后下载终稿 PDF 包含精准落位签名、前后 SHA-256 哈希与完整审计证书页 |
