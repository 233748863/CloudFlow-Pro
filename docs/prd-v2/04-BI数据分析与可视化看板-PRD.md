# 数据分析 BI 与可视化看板 V2 深度演进 PRD

> 文档编号：`PRD-V2-04` ｜ 覆盖条目：`V2-BI-01` ~ `V2-BI-04`  
> 归属微服务：`cloudflow-auth`（报表控制面与聚合编排）+ OA / HR / CRM / Workflow 各域数据集执行端  
> 对应前端范围：`src/pages/system/bi/BiDashboardPage.tsx` 及拆分后的 `src/pages/system/bi/_components/*`、`src/components/patterns/chart/`  
> 演进原则：**纯业务深度打磨（无 AI 自然语言查数）** + **严守零自由 SQL 安全红线**，借鉴 Apache Superset 与 Metabase 的语义层、跨图交互联动、下钻穿透与订阅告警机制，把第一版“静态预置图表展示页”升级为企业经营分析决策中心。

---

## 1. 模块现状实测基线与深化边界

### 1.1 第一版现状实测（2026-12-31）

| 维度 | 第一版真实基线（`sys_report_*` 4 表 + `BiDashboardPage.tsx` 695 行） | 第一版深度短板（V2 突破重点） |
| --- | --- | --- |
| **数据集与指标** | `sys_report_dataset` 通过白名单 `mapper_method` 映射预置 XML 查询，仅暴露原始字段列表 `field_meta` | 无法配置可复用的业务计算指标（如回款率、成单率、人均毛利）；无时间粒度动态切换与业务口径字典；无维度层级下钻定义 |
| **看板交互** | 单次 `POST /system/reports/dashboards/{id}/render` 批量并发渲染全部卡片，解决 N+1 请求风暴 | 看板无全局筛选栏；各图表卡片彼此完全孤立，无法点选图表联动过滤同屏其他卡片；无法下钻下一级维度，也无法点击聚合数字穿透查看底层明细行 |
| **图表与布局** | 仅支持 6 种基础类型（柱状、折线、饼图、漏斗、指标卡、明细表），单一画布无页签 | 缺经营分析刚需的交叉透视表（Pivot Table）、双轴组合图、堆叠占比图、目标达成靶心图与日历热力图；复杂专题无法分多页签组织，无全屏汇报态 |
| **推送与预警** | 必须用户手动登录打开页面查看，零主动触达能力 | 无法按周/月定时向管理层推送经营看板汇总；无法针对核心业务指标异常波动自动触发告警 |

### 1.2 明确不做清单与不可逾越的安全红线

1. **绝对禁止开放自由 SQL 输入框**：继续严守项目前期确立的安全红线——物理数据查询一律走各微服务预注册的白名单 MyBatis XML 数据集，强制注入 `tenant_id` 与当前用户 `DataScope` 数据权限。
2. 不引入重量级独立 OLAP 数据库集群（如 ClickHouse/Doris）；通过精细索引、预聚合汇总视图与服务端并发查询+短期带权限键 Redis 缓存（默认 60s）满足中大型企业实时经营分析需求。

---

## 2. GitHub 标杆项目拆解与移植边界

| 能力编号 | 对标开源项目 | 实测许可证 | 合规使用边界 | 移植核心机制 | 舍弃冗余部分 |
| --- | --- | --- | --- | --- | --- |
| `V2-BI-01` | `apache/superset` + `metabase/metabase` | Apache-2.0 / AGPL-3.0 | Superset 可借鉴语义层与 Native Filter 架构；Metabase 仅借鉴交互模型 | 数据集字段语义类型与格式化、受控 AST 计算指标（Virtual Metrics）、业务口径字典、维度层级下钻树 | 舍弃 Superset SQL Lab 自由 SQL 编辑器与外部 dbt 仓库耦合 |
| `V2-BI-02` | `apache/superset` + `metabase/metabase` | Apache-2.0 / AGPL-3.0 | Superset 可借鉴跨图筛选架构；Metabase 仅借鉴 Click Behavior 模型 | 看板原生全局筛选栏（跨数据集字段映射）、图表跨图交叉联动（Cross-Filtering）、卡片点击行为配置（下钻 / 穿透底层明细 / 带参跨看板跳转） | 舍弃无权限约束的公开匿名大屏外链（仅限登录态租户内权限共享） |
| `V2-BI-03` | `apache/superset` + `echarts` | Apache-2.0 | 完全兼容，复用本项目已校验的 `StandardChart` 与 `dataviz` 色板令牌 | 交叉透视表（行列小计+条件色阶）、双轴组合图、堆叠柱/面积图、靶心进度图、日历热力图、多页签汇报大屏模式 | 舍弃重型地理 3D WebGL（deck.gl）地图渲染 |
| `V2-BI-04` | `apache/superset`（Alerts & Reports） | Apache-2.0 | 可借鉴调度告警协议，底层 100% 复用本项目 `sys_job` + `sys_message_*` | 定时报表订阅（结构化汇总卡+Excel 附件经邮件/IM 群推送）、指标阈值告警（带冷却静默窗防轰炸与历史日志） | 舍弃引入独立 Celery + Headless 浏览器集群截屏（改用纯服务端数据表格摘要+Excel 生成，轻量高稳） |

---

## 3. 端到端核心分析与交互流程

```mermaid
flowchart LR
    DS["预置白名单数据集<br/>(OA/HR/CRM/WF XML)"] --> SEM["受控语义层 V2-BI-01<br/>(字段语义 + 安全计算指标 + 下钻层级)"]
    SEM --> CHART["图表与透视表建模 V2-BI-03<br/>(11 类可视化 + 遵循 dataviz 色板)"]
    CHART --> DASH["多页签经营看板 + 全局筛选栏"]
    DASH --> INTER{"用户点击图表交互 V2-BI-02"}
    INTER -- "Cross-Filter" --> LINK["生成联动筛选胶囊 → 重算同屏关联卡片"]
    INTER -- "Drill-Down" --> LEVEL["沿层级树下钻 (区域→省→市) + 面包屑回退"]
    INTER -- "Drill-Through" --> DETAIL["滑出受权限与脱敏裁剪的底层业务明细表"]
    INTER -- "Navigate" --> JUMP["带筛选参数跳转至专题看板或业务单据页"]
    SEM --> PUSH["定时订阅推送 & 指标阈值预警 V2-BI-04<br/>(复用 sys_job + sys_message 邮件/企微/钉钉/飞书)"]
```

---

## 4. 详细功能需求规范

### 4.1 `V2-BI-01` 受控语义指标层与业务口径字典

1. **数据集字段语义治理（`sys_report_semantic_field`）**：
   - 管理员在「语义数据集管理」抽屉中为每个预置白名单数据集字段补充元数据：
     - `semantic_type`：`DIMENSION`（常规维度）、`TIME`（日期时间，支持动态按 `YEAR/QUARTER/MONTH/WEEK/DAY` 聚合）、`MEASURE_RAW`（原始数值度量）、`ORG_DEPT`（组织部门 ID，自动翻译为部门名并接入部门树筛选）、`ORG_USER`（员工/用户 ID，自动翻译为姓名）、`DICT`（绑定 `sys_dict_type` 自动翻译中文枚举）；
     - `format_pattern`：`CURRENCY_CNY`（¥千分位两位小数）、`PERCENT_2`（百分比两位小数）、`INTEGER`、`HOURS`；
     - `business_definition`（业务口径说明文本，如“含税已确认签约金额，剔除已作废合同”），在图表标题 `?` 图标悬停卡片中实时展示。
2. **受控计算指标（`sys_report_metric`，零 SQL 注入）**：
   - 支持基于同一数据集的白名单基础度量字段，使用严格受限的安全公式构造器定义复用指标（例如：回款率 = `SAFE_DIV(SUM(received_amount), SUM(planned_amount))`、毛利率 = `SAFE_DIV(SUM(revenue) - SUM(cost), SUM(revenue))`、客单价 = `SAFE_DIV(SUM(amount), COUNT_DISTINCT(customer_id))`）；
   - **安全编译门禁**：后端 `SafeMetricAstParser` 仅允许白名单聚合函数（`SUM`、`AVG`、`COUNT`、`COUNT_DISTINCT`、`MAX`、`MIN`）、安全除零 `SAFE_DIV(a, b)`（自动转为 `CASE WHEN b = 0 THEN 0 ELSE a / b END`）与四则运算括号，严格校验每个标识符必须存在于当前数据集的 `field_meta` 白名单中，严禁出现任何 SQL 关键字、子查询、字符串字面量或分号；
   - 支持「同比（YoY）」「环比（MoM）」一键派生计算开关（后端按同一过滤条件自动查询上一对比时间窗口并计算增长率）。
3. **维度下钻层级定义（`sys_report_drill_hierarchy`）**：
   - 为数据集配置有序钻取链（如 CRM 数据集：`territory_name -> province -> city -> customer_name`；OA 费控数据集：`dept_name -> project_name -> subject_name`；通用时间维：`year -> quarter -> month -> day`）。

### 4.2 `V2-BI-02` 看板全局筛选、跨图交叉联动与下钻/明细穿透

1. **看板原生全局筛选栏（`sys_report_dashboard_filter`）**：
   - 看板顶部吸顶放置可折叠全局筛选栏，支持 4 种筛选器组件（全部使用 `ui-vault` 组件）：① 相对/绝对日期区间（支持“今天/本周/本月/本季/本年/近30天/自定义”）、② 部门树多选、③ 成员多选、④ 数据集维度下拉多选（支持级联）；
   - **跨数据集字段映射**：每个全局筛选器在配置时建立「目标数据集 → 对应白名单字段名」映射表（如一个“部门”筛选器可同时映射到 OA 报销数据集的 `dept_id`、CRM 商机数据集的 `dept_id` 和 HR 考勤数据集的 `dept_id`），并允许勾选排除特定不受影响的卡片。
2. **跨图交叉联动（Cross-Filtering）**：
   - 看板编辑态可开启全局联动或针对单张图表配置「发射联动信号」开关；
   - 查看态下，用户单击某张图表的数据柱/扇区/行（如点击“研发部”柱子），前端立即在全局筛选栏生成一个可一键移除的「联动胶囊（研发部 ×）」，同时向 `POST /system/reports/dashboards/{id}/render` 传递增量 `crossFilters` 仅重算同屏受联动影响的其余卡片（未受影响卡片保持缓存零闪烁）。
3. **卡片点击行为配置（Click Behavior）**：
   - 每个图表卡片支持配置左键主行为及右键快捷菜单（`kobra/context-menu`），涵盖 4 种动作：
     - **下钻下一级（`DRILL_DOWN`）**：命中 `sys_report_drill_hierarchy` 路径自动按当前点击值切入下一层级重新聚合，卡片左上角显示可点击回退的面包屑路径（如 `全部区域 / 华东 / 上海`）；
     - **穿透查明细（`DRILL_THROUGH`）**：右侧滑出 `880px` 抽屉展示构成当前聚合点的底层原始业务记录（复用 `crm-table` 真分页，强制经过该数据集的 `tenant_id`、`DataScope` 及字段脱敏裁剪，支持按权限导出 Excel，单次上限 10,000 行）；
     - **联动同屏图表（`CROSS_FILTER`）**；
     - **带参跳页（`NAVIGATE`）**：携带当前点击的维度参数跳转至另一专题看板（自动预填目标看板全局筛选器）或直达对应业务列表页。

### 4.3 `V2-BI-03` 专业分析图表矩阵与多页签汇报模式

1. **图表类型由 6 类扩充至 11 类（严守 `dataviz` 色板红线）**：
   - 保留既有 6 类：`BAR`、`LINE`、`PIE`、`FUNNEL`、`METRIC`、`TABLE`；
   - 新增 5 类企业经营标配图表（全部封装进 `StandardChart` 与 `PivotTableCard`，执行 `npm run check:charts` 0 硬编码十六进制色值）：
     - **`PIVOT_TABLE`（交叉透视表）**：支持最多 3 级行维度 × 2 级列维度 × 5 个度量，内置行/列小计与总计、点击单元格直接穿透明细、按度量值区间自动渲染条件色阶底色（使用语义 Token 色阶）；
     - **`COMBO_DUAL_AXIS`（双轴组合图）**：左 Y 轴柱状（如签约金额）、右 Y 轴折线（如同比增速 %），自动对齐刻度；
     - **`STACKED_BAR` / `STACKED_AREA`（堆叠柱/面积图）**：支持数值堆叠与 100% 结构占比堆叠一键切换；
     - **`GAUGE_BULLET`（目标达成靶心图）**：配置目标值与红/黄/绿三段阈值，用于展示年度业绩达成、预算执行进度与 SLA 达标率；
     - **`CALENDAR_HEATMAP`（日历热力图）**：按年/月日历矩阵展示每日业务密度分布。
2. **多页签组织与全屏经营汇报模式**：
   - 单个经营看板支持通过 `sys_report_dashboard_tab` 拆分多个页签（如“月度经营总览 / 销售转化 / 费用与预算 / 组织人效”），每个页签独立网格布局并共享顶栏全局筛选器；
   - 顶栏新增「全屏汇报模式」按钮：收起平台侧栏与一切编辑按钮、放大排版字号适应会议室投影大屏、支持开启 30s/60s 自动轮播页签与一键打印/导出汇报 PDF。

### 4.4 `V2-BI-04` 定时报表订阅推送与指标阈值异常主动预警

1. **定时报表订阅（`sys_report_subscription`）**：
   - 看板管理员可配置定时推送计划：选择目标看板（或指定页签）、推送频率（每日/每周一/每月 1 日等标准 Cron，底层自动同步注册至 `sys_job` 调度任务）、接收渠道（邮件 / 企业微信群 / 钉钉群 / 飞书群）、接收人范围与是否附带 Excel 明细汇总包；
   - **数据权限边界校验（防越权外泄）**：定时订阅以「执行视图身份（指定角色权限快照或受限汇总视图）」执行，配置时明确展示受控权限范围并仅限具备 `system:report:subscribe` 权限的管理员创建与修改；推送日志写入 `sys_message_record` 可全程追踪。
2. **业务指标阈值异常预警（`sys_report_alert_rule`）**：
   - 选定任意语义数据集的 1 个计算指标（如“本月应收逾期率”“当日审批超时单数”“部门预算执行率”），配置检测时间窗、统计过滤条件、触发比较规则（`>` / `>=` / `<` / `<=` / 较上期变化幅度超 `±X%`）、检测周期（每小时 / 每日）、**冷却静默窗口（`cooldown_minutes`，默认 1440 分钟防止重复刷屏告警）**与接收人/通知渠道；
   - 定时检查命中阈值后：记录实际值、阈值与明细链接至 `sys_report_alert_log`，通过统一消息中心推送结构化告警卡片（点击卡片直达对应看板并自动定位异常筛选条件）。

---

## 5. 数据模型与表结构演进设计（`01.cloudflow-common.sql` 增量）

所有新增表均带 `tenant_id`、`deleted`、`version` 及审计列。

| 新增/扩展表名 | 归属条目 | 核心字段设计（省略通用审计列） | 关键约束与索引 |
| --- | --- | --- | --- |
| `sys_report_semantic_field` | `V2-BI-01` | `field_id(PK)`, `dataset_id`, `column_code`, `display_name`, `semantic_type`, `dict_type`, `format_pattern`, `time_grains_json`, `business_definition`, `filterable_flag`, `drillable_flag`, `sort_no` | `UK(tenant_id, dataset_id, column_code, deleted)` |
| `sys_report_metric` | `V2-BI-01` | `metric_id(PK)`, `dataset_id`, `metric_code`, `metric_name`, `expr_ast_json`, `expr_display`, `format_pattern`, `support_yoy_mom_flag`, `business_definition`, `status` | `UK(tenant_id, dataset_id, metric_code, deleted)` |
| `sys_report_drill_hierarchy` | `V2-BI-01` | `hierarchy_id(PK)`, `dataset_id`, `hierarchy_name`, `level_columns_json(有序数组)`, `status` | `IDX(tenant_id, dataset_id)` |
| `sys_report_dashboard_tab` | `V2-BI-03` | `tab_id(PK)`, `dashboard_id`, `tab_name`, `sort_no` | `IDX(tenant_id, dashboard_id, sort_no)` |
| `sys_report_dashboard_filter` | `V2-BI-02` | `filter_id(PK)`, `dashboard_id`, `filter_name`, `filter_type(DATE_RANGE/DEPT_TREE/USER/SELECT)`, `default_value_json`, `dataset_mappings_json`, `excluded_item_ids_json`, `sort_no` | `IDX(tenant_id, dashboard_id, sort_no)` |
| `sys_report_dashboard_item`（扩展） | `V2-BI-02` / `03` | 新增列：`tab_id`, `cross_filter_emit_flag`, `cross_filter_accept_flag`, `click_behavior_json` | `IDX(tenant_id, dashboard_id, tab_id)` |
| `sys_report_chart`（扩展） | `V2-BI-03` | 新增列：`metric_ids_json`, `pivot_config_json`, `target_threshold_json`, `compare_mode(NONE/YOY/MOM)` | 兼容既有 6 类图表配置 |
| `sys_report_subscription` | `V2-BI-04` | `sub_id(PK)`, `dashboard_id`, `tab_id`, `sub_name`, `cron_expression`, `job_id`, `channels_json`, `receiver_user_ids_json`, `bot_secret_alias`, `attach_excel_flag`, `filter_preset_json`, `owner_id`, `status`, `last_run_time`, `last_run_status` | `IDX(tenant_id, dashboard_id, status)` |
| `sys_report_alert_rule` | `V2-BI-04` | `alert_rule_id(PK)`, `rule_name`, `dataset_id`, `metric_id`, `filter_preset_json`, `operator(GT/GTE/LT/LTE/PCT_CHANGE)`, `threshold_value`, `cron_expression`, `job_id`, `cooldown_minutes`, `channels_json`, `receiver_user_ids_json`, `last_triggered_time`, `status` | `IDX(tenant_id, status)` |
| `sys_report_alert_log` | `V2-BI-04` | `log_id(PK)`, `alert_rule_id`, `triggered_value`, `threshold_value`, `snapshot_json`, `notify_status`, `triggered_time` | `IDX(tenant_id, alert_rule_id, triggered_time)` |

---

## 6. 核心接口契约与权限码设计

### 6.1 权限码规划（严守 `system:report:*`）

- `system:report:semantic`（维护语义字段、计算指标与下钻层级）
- `system:report:drill-detail`（穿透查看底层明细行）
- `system:report:drill-export`（导出穿透明细 Excel）
- `system:report:subscribe`（配置定时订阅推送）
- `system:report:alert`（配置指标异常预警规则）

### 6.2 代表性 BFF 聚合接口清单

| 接口路径 | 方法 | 权限码 | 核心契约说明 |
| --- | --- | --- | --- |
| `/system/reports/datasets/{datasetId}/semantic` | GET / PUT | `system:report:semantic` | 读取或保存数据集字段语义、安全计算指标（服务端 AST 校验）与下钻层级 |
| `/system/reports/dashboards/{id}/render` | POST | `system:report:view` | **增强既有批量渲染接口**：接收 `tabId`、`globalFilters`、`crossFilters`、`drillStates`，并行计算返回全页签卡片数据 |
| `/system/reports/charts/{chartId}/drill-through` | POST | `system:report:drill-detail` | 按当前点击维度与看板筛选上下文，分页返回受权限和脱敏裁剪的底层原始明细 |
| `/system/reports/subscriptions` | GET / POST / PUT | `system:report:subscribe` | 管理定时报表订阅并联动同步 `sys_job`，提供 `POST /{id}/trigger-now` 立即试发 |
| `/system/reports/alert-rules` | GET / POST / PUT | `system:report:alert` | 管理指标阈值预警规则、立即试算与查询触发历史日志 |

---

## 7. 非功能需求与安全红线

1. **零 SQL 注入铁律**：`SafeMetricAstParser` 仅接受受控 JSON AST 结构（禁止直接拼接用户输入的原始公式字符串进 SQL），所有字段名与数据集表名通过枚举白名单二次核对，所有筛选值 100% 走 MyBatis `#{}` 参数绑定。
2. **穿透权限一致性**：Drill-Through 明细查询必须复用源数据集的 `tenant_isolated_flag`、`data_scope_flag` 及敏感列脱敏配置，且单页上限 100 行、导出上限 10,000 行，严禁通过 BI 穿透绕过业务模块数据权限看到他人私密薪资或客户号码。
3. **查询保护与缓存隔离**：单次图表数据集执行设置服务端查询超时 `10s` 与最大扫描聚合行数保护；短期缓存键强制包含 `tenantId + userId(或dataScopeHash) + queryHash`，严禁跨租户或跨权限复用缓存。

---

## 8. 可测试验收标准矩阵

| 验收编号 | 对应条目 | 明确、可量化的通过标准 |
| --- | --- | --- |
| `AC-BI-01` | `V2-BI-01` | 在 CRM 应收数据集新增计算指标 `回款率 = SAFE_DIV(SUM(received_amount), SUM(planned_amount))` 成功保存并在图表中正确输出百分比（分母为 0 时安全输出 `0.00%`）；提交包含分号或子查询的恶意表达式被 `SafeMetricAstParser` 拦截返回 400 |
| `AC-BI-02` | `V2-BI-02` | 看板配置跨 OA/CRM 两数据集的“部门”全局筛选器并启用交叉联动；点击柱状图“销售一部”后，同屏其余 3 张卡片同步仅按“销售一部”重算刷新；点击“华东区”逐级下钻至“上海市”再点面包屑一键返回；点击某数据点穿透查看底层明细，受限角色仅可见权限范围内数据且手机号保持脱敏 |
| `AC-BI-03` | `V2-BI-03` | 创建交叉透视表（行：部门×科目，列：季度，度量：实际金额）准确计算行列小计与总计；双轴组合图、堆叠图、靶心图、日历热力图全部通过 `npm run check:charts`（0 硬编码十六进制色值），深浅双模与全屏汇报态显示正常 |
| `AC-BI-04` | `V2-BI-04` | 创建每日定时订阅并点击“立即试发”，目标收件人通过统一消息中心收到结构化汇总邮件与 Excel；配置指标告警阈值并设置冷却窗 60 分钟，连续 2 次触发条件仅在第 1 次发送告警，第 2 次命中冷却窗不重复轰炸 |
