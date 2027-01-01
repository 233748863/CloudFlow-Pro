# 客户经营 CRM 模块 V2 深度演进 PRD

> 文档编号：`PRD-V2-02` ｜ 覆盖条目：`V2-CRM-01` ~ `V2-CRM-05`  
> 归属微服务：`cloudflow-service-crm`（联动 `cloudflow-service-oa`、`cloudflow-common-esign`、`cloudflow-auth` 自动化与门户网关）  
> 对应前端范围：`src/pages/crm/**`、`src/pages/portal/**`  
> 演进原则：**纯业务深度打磨（无 AI）**，把第一版固定字段的 L2C 台账升级为“可按行业自主扩展字段与视图、自动化驱动销售节奏、专业 CPQ 定价签收、全渠道协同会话客服”的现代商业级 CRM。

---

## 1. 模块现状实测基线与深化边界

### 1.1 第一版现状实测（2026-12-31）

| 子模块 | 现有核心物理表与页面 | 第一版已实现能力（保留复用） | 第一版深度短板（V2 突破重点） |
| --- | --- | --- | --- |
| **核心对象与列表** | `crm_lead`、`crm_customer`、`crm_contact`、`crm_opportunity`、`crm_service_ticket`；7 大工作台页 | 固定字段分页表、基础筛选胶囊、客户 360 抽屉、公海池、区域与信用管控 | 全部对象字段写死，不同行业租户无法自主加扩展字段；页面仅有固定表格，缺少用户自定义列组合、筛选视图保存共享与按字段动态切换看板/分组视图 |
| **线索孵化与销售推进** | `crm_lead`、`crm_assignment_rule`、`crm_activity`、`crm_sales_stage`、`crm_campaign` | 线索评分与自动派单、单次跟进活动登记、营销一次性群发、阶段推进 | 销售跟进完全依赖人工记忆，缺多步骤自动化销售剧本（Cadence）；缺少多维度线索/客户模糊查重与无损合单合并机制，重复建档导致撞单与数据割裂 |
| **产品定价与报价** | `crm_product`、`crm_price_book`、`crm_price_book_entry`、`crm_quote`、`crm_quote_line` | 基础价目表（单产品单一目录价+最低折扣）、商机带出报价单、报价审批与转合同 | 无法按采购数量/金额分档自动执行阶梯折扣；无产品捆绑套餐（必选/可选配件）；议价修改直接覆盖原报价，无多版本 Diff 对比；客户无法在线互动勾选可选配件并签章确认报价 |
| **售后工单与客户门户** | `crm_service_ticket`、`crm_sla_policy`；`CrmActivityTicketPage.tsx`、`pages/portal/*` | 工单创建、SLA 工作日历计时与暂停、单一 `description`/`solution` 文本框、门户查看 | 客服与客户缺乏来回追问的真实会话线程；内部跨部门排查无私密备注，容易误发给客户；重复操作无一键宏；工单分派仅手工指派缺技能组负载均衡；结单后无客户满意度（CSAT）评价闭环 |

### 1.2 明确不做清单

1. 不自建电信级 VoIP 呼叫中心软交换或微信公众号/抖音社交私信中台；全渠道会话 V2 聚焦企业 B2B 最高频的「客户门户会话 + 往来邮件回复入站解析 + 内部手工录入/企微通知联动」三类真实通道，渠道适配器预留扩展接口。
2. 不破坏第一版已收口的单一业绩口径（`TEAM` 分成台账）、报价审批状态机防绕过锁死及 0 跨库直连 XML 红线。

---

## 2. GitHub 标杆项目拆解与移植边界

| 能力编号 | 对标开源项目 | 实测许可证 | 合规使用边界 | 移植核心机制 | 舍弃冗余部分 |
| --- | --- | --- | --- | --- | --- |
| `V2-CRM-01` | `twentyhq/twenty` | AGPL-3.0 | 仅借鉴元数据与视图交互模型，100% 自主编写代码 | 元数据驱动自定义字段定义与强类型校验、Saved Views（列/筛选/排序/分组看板持久化与团队共享）、“我的/全部”非破坏性快切 | 舍弃为每个租户物理 DDL 动态建 Postgres Schema 的高运维风险做法（改用强类型索引 EAV 投影表） |
| `V2-CRM-02` | `krayin/laravel-crm` + `espocrm/espocrm` | MIT / AGPL-3.0 | Krayin 可借鉴流水线设计；EspoCRM 仅借鉴规则语义，禁抄代码 | 多步骤跟进剧本（Cadence + 自动退出条件）、多维查重规则与字段级对比无损合单事务 | 舍弃第三方商业外呼拨号插件 |
| `V2-CRM-03` | `frappe/erpnext`（Pricing Rule）+ `documenso` | GPL-3.0 / AGPL-3.0 | 仅借鉴业务规则与签收流语义，100% 自主编写 | 阶梯量价分档 Pricing Rule、产品捆绑套餐（Bundle）、报价多版本 Diff、外部交互式报价确认与电子签收 | 舍弃复杂制造业 BOM 多层工艺配置器 |
| `V2-CRM-04` / `05` | `chatwoot/chatwoot` + `zammad/zammad` | MIT（核心）/ AGPL-3.0 | Chatwoot 可借鉴数据模型与路由架构；Zammad 仅借鉴交互语义 | 会话消息线程、内部私密备注（`@提及` 对客物理隔离）、一键宏操作（Macros）、多标签并发工作台、技能组负载自动派单、CSAT 评价闭环 | 舍弃 C 端社媒（Instagram/Twitter）渠道连接器与内置 AI 自动回复 |

---

## 3. 端到端核心业务流程与状态机

### 3.1 CPQ 阶梯报价、版本修订与客户在线签收闭环（`V2-CRM-03`）

```mermaid
flowchart LR
    OPP["商机明细 / 选择产品或捆绑套餐"] --> CALC["CPQ 定价引擎自动算价<br/>(匹配价目表 + 阶梯量价规则 + 套餐折扣)"]
    CALC --> DRAFT["报价单草稿 v1<br/>(支持配置可选增值配件)"]
    DRAFT --> APPR["提交报价审批流<br/>(低于阶梯底价自动升级高阶审批)"]
    APPR -- "审批通过 APPROVED" --> SHARE["生成受控外链发给客户<br/>(或同步至客户门户)"]
    SHARE --> CLIENT{"客户在线交互查看"}
    CLIENT -- "勾选可选配件并手写电子签接受" --> ACC["固化防篡改报价 PDF 存档<br/>自动置 ACCEPTED 并一键转 OA 合同"]
    CLIENT -- "要求议价/退回" --> REV["销售一键「修订新版本 v2」<br/>(查看 v1 vs v2 字段级 Diff)"]
    REV --> APPR
```

### 3.2 全渠道会话式工单与 CSAT 闭环（`V2-CRM-04` & `05`）

```mermaid
flowchart LR
    IN["多渠道来单<br/>(客户门户 / 邮件入站 / 销售代提)"] --> ROUTE["智能路由引擎<br/>(按分类/VIP/关键词匹配技能组 → 选最少负载在线客服)"]
    ROUTE --> INBOX["客服多标签会话工作台"]
    INBOX --> NOTE["内部私密备注 @研发/销售协同<br/>(仅内部可见，严格隔离客户)"]
    INBOX --> MACRO["一键执行宏 / 插入 OA 知识库 FAQ 话术<br/>(公开回复客户并自动触发 SLA 状态切换)"]
    MACRO --> RES["工单标记已解决 RESOLVED<br/>(支持客户门户追问重开)"]
    RES --> CSAT["自动推送一次性 CSAT 满意度评价<br/>(1~5星 + 标签)"]
    CSAT -- "≤ 2星差评" --> ALERT["自动触发主管服务复盘预警"]
    CSAT -- "确认结单/超期自动闭环" --> CLOSED["工单归档并计入团队 FCR/CSAT 统计"]
```

---

## 4. 详细功能需求规范

### 4.1 `V2-CRM-01` 对象自定义字段元数据与可保存共享多视图系统

1. **租户级对象自定义字段管理（系统/CRM 配置页）**：
   - 支持在 `LEAD`（线索）、`CUSTOMER`（客户）、`CONTACT`（联系人）、`OPPORTUNITY`（商机）、`TICKET`（工单）5 大对象上在线新增、停用、排序自定义字段（单对象有效字段上限 `50` 个，防过度膨胀）；
   - 支持 9 种强类型字段：`TEXT`、`TEXTAREA`、`NUMBER`、`CURRENCY`、`DATE`、`SELECT`（单选）、`MULTI_SELECT`（多选）、`BOOLEAN`、`USER_REF`（内部员工）；
   - 字段元数据配置项：字段键名（`^[a-z][a-z0-9_]{1,31}$` 严格正则校验防注入）、显示名称、分组标签、必填开关、是否允许列表筛选（`filterable_flag`）、列表默认显示开关、枚举选项 JSON；
   - **高性能存储策略（杜绝动态 ALTER TABLE 锁表与 JSON 慢查询）**：
     - 业务主表保留只读扩展快照或独立明细表 `crm_custom_field_value`，对 `filterable_flag = 1` 的字段按类型分别落入带索引的类型列（`value_str`、`value_num`、`value_date`、`value_bool`），查询筛选通过标准 MyBatis XML `EXISTS` 走复合索引 `(tenant_id, object_type, field_id, value_str/num/date)`。
2. **可保存共享多视图（Saved Views）**：
   - 在 5 大核心工作台左上角提供「视图切换器」，默认内置系统视图（如“全部商机”“本月预计签约”“即将掉入公海客户”），用户点击「另存为新视图」可持久化：
     - `view_type`：`TABLE`（高密表格）/ `KANBAN`（动态看板，按所选单选字段如阶段/优先级/状态分列并显示列统计金额或件数）/ `GROUPED`（按字段分组折叠表）；
     - `visible_columns`（显示列集合与列宽顺序，同时支持系统标准列与自定义字段列）；
     - `filter_dsl`（结构化白名单条件组：支持 `AND/OR`、等于/包含/范围/为空/相对日期如“近7天/本月”）；
     - `sort_config` 与 `share_scope`（`PRIVATE` 个人 / `DEPT` 部门共享 / `TENANT` 全员共享）；
   - 顶栏保留「我的 / 团队 / 全部」快切胶囊（`segmented-control-clean`），动态叠加负责人过滤条件，**不破坏当前视图本身保存的筛选条件**；看板拖拽卡片变更分组字段时走对应领域服务的严格状态校验接口（如商机阶段必填字段校验）。

### 4.2 `V2-CRM-02` 销售自动化跟进剧本（Cadence）与线索/客户无损合单

1. **多步骤销售跟进剧本（Cadence）**：
   - 管理者在「营销与线索」工作台创建剧本模板（如“B2B 高意向线索 14 天转化剧本”“续约前 60 天防流失剧本”），按顺序编排步骤节点（上限 15 步）：
     - `delay_days`（距上一步等待天数，可选按工作日历跳过节假日）；
     - `step_type`：`AUTO_EMAIL`（按消息中心模板自动发跟进邮件）、`CREATE_CALL_TASK`（在负责人日程生成通话 `crm_activity` 待办）、`CREATE_VISIT_TASK`（生成拜访/演示任务）、`INTERNAL_ALERT`（给负责人或主管发停滞预警站内信）；
   - **自动入组与强制退出安全阀**：
     - 支持手工勾选线索/客户批量加入剧本，或通过 `V2-SYS-01` 自动化引擎在“新线索分配完成”时自动加入；
     - 配置全局与剧本级退出条件（满足任一立即置 `enrollment.status = EXITED` 并取消所有未执行步骤）：① 线索已转化/淘汰；② 商机已赢单/输单；③ 客户/联系人已回复往来邮件（通过 `In-Reply-To` 邮件回执识别）；④ 客户标记 `unsubscribe_flag = 1` 退订；⑤ 人工暂停或移出。
   - **商机阶段停滞监控**：实时对比当前阶段停留天数与 `crm_sales_stage.overdue_days`，在商机看板卡片顶部展示琥珀/红色停滞徽标并触发提醒。
2. **线索与客户多维查重与无损合单**：
   - 查重规则引擎（`crm_dedupe_rule`）：可按租户配置启用规则组合（信用代码精确匹配、手机号/邮箱精确匹配、公司名规范化去除空格/中英文括号/省市后缀后的高相似度匹配）；
   - **事前拦截**：新建线索/客户或 Excel 批量导入时实时匹配疑似重复清单，按策略决定「强阻断」或「黄牌警告并展示现有归属人」；
   - **事后无损合单**：销售管理员可勾选 2~5 条重复客户或重复线索打开「并排对比合单抽屉」，先指定主保留记录（Master），再逐字段点选保留哪条记录的值（含自定义字段），确认后通过 `@Transactional` + 全部目标行 `SELECT ... FOR UPDATE` 悲观锁原子执行：
     - 将被合并记录下所有联系人、商机、报价、合同引用、回款计划、活动、工单、邮件、公海日志全部重挂至主记录 ID；
     - 被合并记录标记 `status = MERGED`、`merged_into_id = masterId`（保留不可篡改合并前后 JSON 快照至 `crm_merge_audit_log`，确保历史审批单与打印单据穿透不报 404）。

### 4.3 `V2-CRM-03` CPQ 阶梯量价、产品捆绑套餐、多版本报价与在线交互签收

1. **阶梯量价与促销规则引擎（Pricing Rules）**：
   - 规则维度：`scope_target`（全部产品 / 指定产品分类 / 指定产品）× `customer_scope`（全部客户 / 指定客户分级 / 指定销售区域 / 指定价目表）× 生效起止时间 × 优先级；
   - 阶梯档位（`crm_pricing_rule_tier`）：按 `min_qty ~ max_qty`（数量阶梯）或 `min_amount ~ max_amount`（金额阶梯）定义 `discount_type`（固定特价 `FIXED_PRICE` / 折扣率 `DISCOUNT_PCT` / 直减金额 `DISCOUNT_AMOUNT`）；
   - 在报价单编辑器中修改产品数量时，实时调用 `POST /crm/quotes/calculate-pricing` 由服务端统一使用 `BigDecimal` 计算命中规则、自动折后单价、税额与行合计，并标注命中规则名称；若销售手动改价低于 `min_discount_rate` 或规则底价，系统标记 `override_floor_flag = 1` 并在审批流中自动路由至更高职级审批人。
2. **产品捆绑套餐（Product Bundle）**：
   - 在「产品与价目表」工作台新增「产品套餐」Tab，定义套餐主项与子项构成（每个子项标记 `required_flag` 必选/可选、`default_qty`、`qty_editable_flag`、`bundle_discount_rate`）；
   - 报价单加入套餐时自动生成分组折叠树行（`parent_line_id` 指向套餐主行），必选配件自动锁入，可选增值配件由销售或客户按需勾选。
3. **报价单多版本迭代与字段级 Diff 对比**：
   - 任意 `SENT / EXPIRED / REJECTED` 报价单点击「修订新版本」，服务端深拷贝报价头与行项生成新记录（共享 `root_quote_id`，`version_no + 1`，原版本标记 `is_latest_flag = 0` 且只读封存）；
   - 报价抽屉内嵌「版本对比」Tab，下拉任选两个版本（如 `v1` vs `v2`），采用并排差异表高亮展示新增/删除产品行、数量/单价/折扣变动与含税总额差额。
4. **客户在线交互报价单与电子签收**：
   - 仅 `status = APPROVED` 的报价单允许点击「发送在线报价」，生成短期加密访问外链（同时同步展示于外部客户门户）；
   - 客户访问独立报价页面可查看规范排版报价书、对商家标记为 `client_selectable_flag = 1` 的可选增值配件进行勾选（服务端即时重算含税总价与税额，防篡改单价）；
   - 客户点击「接受并签署报价」后复用 `cloudflow-common-esign` 完成 OTP 验证与手写签名，固化防篡改 PDF 存档，报价自动变更为 `ACCEPTED` 并通知销售一键转生 OA 合同草稿；客户点击「退回议价」则填写反馈意见自动通知销售发起修订版本。

### 4.4 `V2-CRM-04` 全渠道会话式工单工作台

1. **会话式工单线程与多标签并发工作台**：
   - `CrmActivityTicketPage.tsx` 售后工单区重构为「左待办工单队列 + 中会话交互主区 + 右客户 360 与 SLA 侧栏」，顶部支持**多工单标签栏**（同时打开最多 8 个工单并行处理，切换标签保留未发送输入草稿）；
   - 会话流（`crm_ticket_message`）按时间正序展示所有交互事件：客户消息（标识来源通道：门户 / 邮件 / 内部代录）、客服公开回复、**内部私密备注**（明确琥珀色背景 + 锁图标标记“仅内部可见”）及系统状态变更轨迹（指派、升级、SLA 暂停）。
2. **内部私密备注与跨部门协同**：
   - 客服在输入框切换「内部备注」模式，支持 `@提及` 任意内部员工（如研发、售后经理、销售负责人），提交后仅发送站内信/IM 通知给被提及同事，**绝对不推送邮件、绝对不对客户门户返回**（SQL 与 VO 映射层双重 `visibility = 'PUBLIC'` 硬过滤）。
3. **一键宏操作（Macros）与知识库话术卡片**：
   - 客服管理员可配置复用宏（`crm_ticket_macro`），单个宏包含一组有序动作：插入模板回复内容、变更工单状态、变更优先级、指派指定技能组/负责人、增删工单标签；客服点击「应用宏」一次性原子执行全部动作并写入单条审计轨迹；
   - 在回复编辑器输入 `/` 唤起快捷话术浮层，实时查询 OA 知识空间对外 FAQ（调 `/inner/oa/knowledge/snippets`）与客服本地常用语，点击一键插入正文。
4. **邮件双向线索归档绑定**：
   - 工单外发客户邮件在邮件头注入标准 `Message-ID` 与主题工单号标识（如 `[TK-20261231-0088]`），客户直接邮件回复后由入站邮件解析任务（复用 `crm_email_record` 接收机制）自动追加为该工单的新一条客户消息，若工单处于 `WAITING_CUSTOMER` 则自动恢复为 `IN_PROGRESS` 并重启 SLA 计时。

### 4.5 `V2-CRM-05` 客服技能组负载均衡路由与 CSAT 评价闭环

1. **技能组容量管理与智能路由**：
   - 维护客服技能组（`crm_support_team`，如“财税账务组”“技术排障组”“VIP 专属组”）及成员容量配置（`max_concurrent_tickets` 最大并发未结工单数、当前在线状态 `ONLINE / BUSY / OFFLINE`）；
   - 路由规则（`crm_ticket_routing_rule`）按优先级匹配工单问题分类、客户等级、来源渠道，命中后自动按策略分派给目标组内客服：
     - `LEAST_BUSY`（当前未结工单数最少且未达容量上限的在线客服）；
     - `ROUND_ROBIN`（组内在线客服轮询，记录游标）；
     - 当目标组全员离线或满载时，工单置入 `UNASSIGNED_QUEUE` 并立即通知技能组长，同时当任意客服释放名额或上线时自动抢占分配。
2. **CSAT 满意度评价与差评预警闭环**：
   - 工单变更为 `RESOLVED` 时，自动生成 `crm_ticket_csat` 待评记录与一次性评价短链，随结单通知同步发送至客户门户与客户邮箱；
   - 客户可进行 1~5 星评分、多选标准评价标签（响应迅速 / 解决彻底 / 沟通耐心 / 等待过久 / 未彻底解决）及补充建议（评价 24 小时内允许修改 1 次，过期自动锁定）；
   - 收到 `1~2` 星差评时，自动向对应技能组长及客户负责人下发「低分服务复盘预警」消息，并支持组长在工单抽屉登记复盘改进结论。

---

## 5. 数据模型与表结构演进设计（`05.cloudflow-crm.sql` 增量）

所有表强制包含 `tenant_id`、`deleted`、`version` 与标准审计列；严禁在 CRM XML 中直连 `oa_*`、`hr_*`、`sys_*` 物理表。

| 新增/扩展表名 | 归属条目 | 核心字段设计（省略通用审计列） | 关键约束与索引 |
| --- | --- | --- | --- |
| `crm_custom_field_def` | `V2-CRM-01` | `field_id(PK)`, `object_type(LEAD/CUSTOMER/CONTACT/OPPORTUNITY/TICKET)`, `field_key`, `field_label`, `field_type`, `group_name`, `options_json`, `required_flag`, `filterable_flag`, `default_visible_flag`, `sort_no`, `status` | `UK(tenant_id, object_type, field_key, deleted)` |
| `crm_custom_field_value` | `V2-CRM-01` | `val_id(PK)`, `object_type`, `record_id`, `field_id`, `value_str(VARCHAR 500)`, `value_num(DECIMAL 18,4)`, `value_date(DATETIME)`, `value_bool(TINYINT)`, `value_json(TEXT)` | `UK(tenant_id, object_type, record_id, field_id)`；`IDX(tenant_id, object_type, field_id, value_str)`；`IDX(tenant_id, object_type, field_id, value_num)` |
| `crm_saved_view` | `V2-CRM-01` | `view_id(PK)`, `object_type`, `view_name`, `view_type(TABLE/KANBAN/GROUPED)`, `group_by_field`, `visible_columns_json`, `filter_dsl_json`, `sort_config_json`, `share_scope(PRIVATE/DEPT/TENANT)`, `owner_id`, `dept_id`, `is_default_flag`, `sort_no` | `IDX(tenant_id, object_type, share_scope, owner_id)` |
| `crm_sales_cadence` | `V2-CRM-02` | `cadence_id(PK)`, `cadence_name`, `target_type(LEAD/CUSTOMER)`, `exit_rules_json`, `use_workday_flag`, `status(DRAFT/ACTIVE/PAUSED)`, `enrolled_count`, `completed_count`, `replied_count` | `IDX(tenant_id, target_type, status)` |
| `crm_sales_cadence_step` | `V2-CRM-02` | `step_id(PK)`, `cadence_id`, `step_no`, `step_name`, `delay_days`, `step_type(AUTO_EMAIL/CREATE_CALL_TASK/CREATE_VISIT_TASK/INTERNAL_ALERT)`, `template_code`, `task_title_template`, `config_json` | `UK(tenant_id, cadence_id, step_no)` |
| `crm_cadence_enrollment` | `V2-CRM-02` | `enrollment_id(PK)`, `cadence_id`, `target_type`, `target_id`, `owner_id`, `current_step_no`, `next_run_time`, `status(ACTIVE/PAUSED/COMPLETED/EXITED)`, `exit_reason`, `exited_time` | `UK(tenant_id, cadence_id, target_type, target_id, status)`（防重复运行态入组）；`IDX(tenant_id, status, next_run_time)` |
| `crm_dedupe_rule` | `V2-CRM-02` | `rule_id(PK)`, `object_type(LEAD/CUSTOMER)`, `rule_name`, `match_fields_json`, `match_mode(EXACT/NORMALIZED)`, `action_on_create(WARN/BLOCK)`, `enabled` | `IDX(tenant_id, object_type, enabled)` |
| `crm_merge_audit_log` | `V2-CRM-02` | `merge_id(PK)`, `object_type`, `master_id`, `merged_ids_json`, `field_decisions_json`, `relinked_counts_json`, `before_snapshots_json`, `operator_id`, `operator_name`, `merge_time` | `IDX(tenant_id, object_type, master_id)` |
| `crm_customer` / `crm_lead`（扩展） | `V2-CRM-02` | 新增列：`merged_into_id BIGINT NULL` | `IDX(tenant_id, merged_into_id)` |
| `crm_pricing_rule` | `V2-CRM-03` | `rule_id(PK)`, `rule_code`, `rule_name`, `scope_target`, `target_ids_json`, `customer_levels_json`, `territory_ids_json`, `price_book_id`, `tier_basis(QTY/AMOUNT)`, `stackable_flag`, `priority`, `effective_start`, `effective_end`, `status` | `IDX(tenant_id, status, priority)` |
| `crm_pricing_rule_tier` | `V2-CRM-03` | `tier_id(PK)`, `rule_id`, `min_val`, `max_val`, `discount_type(FIXED_PRICE/DISCOUNT_PCT/DISCOUNT_AMOUNT)`, `discount_value` | `IDX(tenant_id, rule_id, min_val)` |
| `crm_product_bundle` | `V2-CRM-03` | `bundle_id(PK)`, `bundle_code`, `bundle_name`, `parent_product_id`, `bundle_discount_rate`, `description`, `status` | `UK(tenant_id, bundle_code)` |
| `crm_product_bundle_item` | `V2-CRM-03` | `item_id(PK)`, `bundle_id`, `product_id`, `default_qty`, `required_flag`, `qty_editable_flag`, `item_discount_rate`, `sort_no` | `IDX(tenant_id, bundle_id)` |
| `crm_quote` / `crm_quote_line`（扩展） | `V2-CRM-03` | `crm_quote` 新增：`root_quote_id`, `version_no`, `is_latest_flag`, `override_floor_flag`, `esign_envelope_id`；`crm_quote_line` 新增：`parent_line_id`, `bundle_id`, `pricing_rule_id`, `optional_flag`, `client_selected_flag` | `IDX(tenant_id, root_quote_id, version_no)` |
| `crm_quote_public_share` | `V2-CRM-03` | `share_id(PK)`, `quote_id`, `access_token_hash`, `allow_option_toggle_flag`, `expire_time`, `view_count`, `last_viewed_time`, `client_decision(PENDING/ACCEPTED/DECLINED)`, `client_feedback`, `decided_time` | `UK(access_token_hash)`；`IDX(tenant_id, quote_id)` |
| `crm_ticket_message` | `V2-CRM-04` | `msg_id(PK)`, `ticket_id`, `channel(PORTAL/EMAIL/INTERNAL/SYSTEM)`, `visibility(PUBLIC/INTERNAL_NOTE)`, `sender_type(CUSTOMER/AGENT/SYSTEM)`, `sender_id`, `sender_name`, `content_html`, `attachment_file_ids`, `mention_user_ids`, `external_message_id` | `IDX(tenant_id, ticket_id, create_time)` |
| `crm_ticket_macro` | `V2-CRM-04` | `macro_id(PK)`, `macro_name`, `scope(PERSONAL/TEAM/TENANT)`, `owner_id`, `actions_json`, `usage_count`, `status` | `IDX(tenant_id, scope, status)` |
| `crm_support_team` | `V2-CRM-05` | `team_id(PK)`, `team_name`, `lead_user_id`, `routing_strategy(LEAST_BUSY/ROUND_ROBIN)`, `rr_cursor_user_id`, `status` | `UK(tenant_id, team_name, deleted)` |
| `crm_support_team_member` | `V2-CRM-05` | `id(PK)`, `team_id`, `user_id`, `user_name`, `availability(ONLINE/BUSY/OFFLINE)`, `max_concurrent_tickets` | `UK(tenant_id, team_id, user_id, deleted)` |
| `crm_ticket_routing_rule` | `V2-CRM-05` | `rule_id(PK)`, `rule_name`, `condition_json`, `target_team_id`, `priority`, `enabled` | `IDX(tenant_id, enabled, priority)` |
| `crm_ticket_csat` | `V2-CRM-05` | `csat_id(PK)`, `ticket_id`, `customer_id`, `agent_id`, `team_id`, `rating_token_hash`, `score(1..5)`, `tags_json`, `comment`, `submitted_time`, `expire_time`, `review_note`, `reviewed_by` | `UK(tenant_id, ticket_id)`；`UK(rating_token_hash)` |

---

## 6. 核心接口契约与权限码设计

### 6.1 权限码规划（严守 `crm:{resource}:{action}`）

- 自定义字段与视图：`crm:custom-field:manage`、`crm:view:manage`、`crm:view:share`
- 销售剧本与合单：`crm:cadence:manage`、`crm:cadence:enroll`、`crm:dedupe:manage`、`crm:record:merge`
- CPQ 报价：`crm:pricing-rule:manage`、`crm:bundle:manage`、`crm:quote:revise`、`crm:quote:share`
- 会话工单与客服路由：`crm:ticket:note`、`crm:ticket-macro:manage`、`crm:support-team:manage`、`crm:csat:view`

### 6.2 代表性 BFF 聚合接口清单

| 接口路径 | 方法 | 权限码 / 访问域 | 核心契约说明 |
| --- | --- | --- | --- |
| `/crm/metadata/{objectType}/workspace` | GET | 对应对象列表权限 | 一次返回该对象自定义字段定义 + 当前用户可见的 Saved Views 列表与默认视图配置 |
| `/crm/{objectType}/query` | POST | 对应对象列表权限 | 按视图 `filter_dsl`（含标准列与自定义字段索引列）与 `view_type` 执行真分页或看板分组聚合返回 |
| `/crm/cadences/{id}/enroll` | POST | `crm:cadence:enroll` | 批量将线索/客户加入销售剧本，服务端自动跳过退订/已转化记录 |
| `/crm/dedupe/merge` | POST | `crm:record:merge` | 原子合并 2~5 条重复客户或线索并迁移全部关联子业务（需高危审计 `@Audit(highRisk = true)`） |
| `/crm/quotes/calculate-pricing` | POST | `crm:quote:edit` | CPQ 服务端实时试算阶梯定价、套餐展开与底价红线标记 |
| `/crm/quotes/{quoteId}/revise` | POST | `crm:quote:revise` | 基于历史报价生成新版本并保留版本链；`GET /crm/quotes/diff?v1=&v2=` 返回结构化差异 |
| `/public/quotes/{token}` | GET / POST | 匿名限流域（Token 哈希校验） | 客户在线查看报价、切换可选配件重算与触发电子签接受/退回 |
| `/crm/tickets/{ticketId}/thread` | GET | `crm:ticket:list` | 单接口返回工单详情、完整会话线程（含内部备注）、SLA 计时、客户 360 摘要与可用宏列表 |
| `/crm/tickets/{ticketId}/macros/{macroId}/apply` | POST | `crm:ticket:edit` | 单事务原子执行宏内全部组合动作 |
| `/public/csat/{token}` | GET / POST | 匿名限流域（Token 哈希校验） | 客户提交 1~5 星工单满意度评价与原因标签 |

---

## 7. 非功能需求与安全红线

1. **自定义字段防注入防膨胀**：`field_key` 与筛选操作符严格白名单校验，所有值通过 MyBatis `#{}` 参数绑定，严禁动态拼列名或 SQL 片段；单租户单对象最多 50 个自定义字段。
2. **内部备注物理隔离（P0 安全红线）**：所有外部门户（`PortalTicketController`）与对外邮件发送模板的查询 SQL 必须在 `WHERE` 子句硬编码 `visibility = 'PUBLIC'`，并编写单元测试断言 `INTERNAL_NOTE` 永不出现在门户接口响应中。
3. **在线报价与合单防篡改**：客户在线勾选可选配件时，客户端仅提交选中的 `quoteLineId` 集合，服务端严格从数据库重新读取已审批单价与税率计算总价，禁止信任客户端回传价格；客户/线索合单必须加全量目标行悲观锁并校验全部记录属于同一 `tenant_id`。
4. **性能要求**：带 3 个自定义字段筛选条件 + 20 万客户记录的分页查询耗时 `≤ 400ms`；工单会话工作台切换标签抽屉响应 `≤ 250ms`。

---

## 8. 可测试验收标准矩阵

| 验收编号 | 对应条目 | 明确、可量化的通过标准 |
| --- | --- | --- |
| `AC-CRM-01` | `V2-CRM-01` | 为客户对象新增“年采购预算(金额)”与“部署模式(单选)”两个自定义字段并设为可筛选；创建看板视图按“部署模式”分列且叠加筛选条件“年采购预算 ≥ 50 万”，切换“我的/全部”快切胶囊时原有筛选不丢失且准确命中索引返回结果 |
| `AC-CRM-02` | `V2-CRM-02` | 线索加入 3 步跟进剧本并完成第 1 步发信后，当该线索转化为客户或被标记退订时，第 2、3 步自动变为 `EXITED` 不再生成任务；合并 2 条重复客户后，两条客户的联系人、商机、回款与工单 100% 聚合至主客户，审计日志完整保留合并前快照 |
| `AC-CRM-03` | `V2-CRM-03` | 配置“满 10 套 9 折、满 50 套 8 折”阶梯规则及 1 个含必选+可选配件的套餐；报价选入套餐并改数量为 50 自动套用 8 折；审批通过外发客户后，客户在线勾选可选配件实时重算总价并电子签接受，生成防篡改 PDF 且报价置为 `ACCEPTED` |
| `AC-CRM-04` | `V2-CRM-04` | 客服在工单内发送 1 条公开回复（插入 OA 知识库 FAQ 片段）与 1 条内部私密备注 `@同事`；被提及同事收到站内信，客户门户侧接口仅返回公开回复且 0 字节泄露内部备注；一键执行宏同步改状态+贴标签+暂停 SLA 并写入 1 条完整轨迹 |
| `AC-CRM-05` | `V2-CRM-05` | 技能组内客服 A（当前 5 单/上限 5 单）与客服 B（当前 2 单/上限 5 单）均在线，新工单命中该组自动路由给客服 B；工单解决后客户点击 CSAT 链接提交 2 星差评，技能组长即时收到低分复盘预警消息 |
