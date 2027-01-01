# 流程与审批引擎 V2 高阶能力增强 PRD

> 文档编号：`PRD-V2-06` ｜ 覆盖条目：`V2-WF-01` ~ `V2-WF-05`  
> 归属微服务：`cloudflow-service-workflow`（联动 `cloudflow-common-workflow-callback`、`cloudflow-auth` 灰度开关）  
> 对应前端范围：`src/pages/workflow/ProcessDesignerPage.tsx`、`ApprovalCenterPage.tsx`、`ProcessManagePage.tsx`、`WorkflowMonitorPage.tsx`  
> 承接基线：严格承接 2026-12-30 已完成全栈推倒重做的 [07-流程与审批全栈推倒重做-PRD.md](../prd-refactor/07-流程与审批全栈推倒重做-PRD.md)（27 张正交核心表、双模式动态画布、13 类正交节点、42 类表单、50 类跨模块全终态回调），**零推倒、零重复建设**，面向大型多分支集团场景补齐国际一线 BPM 引擎（Flowable / Temporal）的核心高阶编排与治理能力。

---

## 1. 模块现状实测基线与深化边界

### 1.1 第一版刚重做完成的强健基线（严禁重复建设）

经实测 `02.cloudflow-workflow.sql`（27 张核心表）与 `07-PRD` 交付物，第一版尾声的流程与审批模块已具备：
- 双模式无损互通画布（极简竖向流 + `@xyflow/react` 专业自由画布，共享 `WorkflowGraphDSL v2`）；
- 13 类正交节点（含经办 `HANDLING`、10 类选人策略、6 种签批含职级权重票签、5 种驳回策略、手写签名与二次核验、DMN 决策表、通知群推送、定时等待、HTTP 触发器、脚本、基础 `SUB_PROCESS` 节点）；
- 42 类低代码表单（含嵌套容器、子表 Excel 粘贴导入、自动流水号、关联防重审批单、工作日历时长计算、字段数据联动、跨字段校验与纯表单独立数据台账）；
- 全站 50 类业务单据全终态 Outbox 回调闭环、热迁移、DLQ 死信重放与真实 P50/P95 分位监控。

### 1.2 面向大型集团企业的 5 大高阶深度缺口（V2 突破重点）

| 高阶缺口领域 | 第一版现有能力边界 | 大型企业真实复杂场景痛点（V2 突破目标） |
| --- | --- | --- |
| **子流程与动态多实例** | `SUB_PROCESS` 仅支持单一固定静态触发子流程，不支持按子表数据行动态派生多份子实例 | 一张多部门费用分摊报销单或跨区域采购单包含 N 行成本中心，需要按子表行动态并行派生 N 个子审批实例，并支持「全部通过 / 任一驳回即中断其余 / 按比例汇聚」与父子穿透追踪 |
| **节点边界事件与异常补偿** | HTTP 触发器/脚本报错仅能进 DLQ 或挂起流程；下游终审驳回时无法自动撤销上游已调用的外部系统副作用 | 需要在单个节点上挂载「非中断定时边界催办（不影响原任务继续）」「错误捕获边界（自动转人工兜底经办节点）」以及「Saga 逆序补偿处理器（下游驳回自动调用已通过上游节点的逆向撤销动作）」 |
| **非固定路径复杂案例** | 流程必须预先在画布上画死全部确定节点和分支 | 面对大额非标合同谈判、复杂客户投诉升级、重大立项评审等知识密集型场景，流程路径无法穷举，需要轻量 CMMN 案例模式（阶段 + 里程碑 + 运行态经办人按需激活可选专家会审/尽调自由任务） |
| **流程效能挖掘与返工诊断** | 监控看板仅提供统计指标、漏斗与节点耗时对比，无法还原实际流转路径网络 | 管理层无法直观看到“真实审批流向图哪条边流量最大/最堵”“哪些节点退回返工环路最频繁”“占 80% 业务量的主流路径变体耗在何处” |
| **复杂变更发布风控** | 新版本发布只有单次仿真试跑与一刀切全量切换，缺少自动化回归保障与小范围试点 | 关键核心财务/人事流程修改分支条件极易误伤老场景，需要持久化自动化回归用例套件与按试点部门/流量比例的金丝雀灰度发布路由 |

### 1.3 明确不做清单

1. 不引入完整重型 BPMN 2.0 XML 规范解析器或外部独立 Flowable 引擎进程（坚持自研干净的 27+ 表领域引擎，避免引入第二套流程数据库与双状态机分裂）。
2. 不引入 AI 流程自动生成或自然语言写条件表达式（严格遵守本轮纯业务深度打磨方向）。

---

## 2. GitHub 标杆项目拆解与移植边界

| 能力编号 | 对标开源项目 | 实测许可证 | 合规使用边界 | 移植核心机制 | 舍弃冗余部分 |
| --- | --- | --- | --- | --- | --- |
| `V2-WF-01` | `flowable/flowable-engine` + `temporalio/temporal` | Apache-2.0 / MIT | 可直接借鉴状态机、子工作流与集合编排模式 | BPMN Call Activity 父子入出参映射、Multi-Instance 集合并行/串行动态派生、完成条件表达式与父子级联终止/穿透树 | 舍弃 BPMN 2.0 冗长 XML Schema 与重量级 JVM 字节码插桩 |
| `V2-WF-02` | `flowable/flowable-engine` | Apache-2.0 | 可借鉴边界事件与补偿处理器执行语义 | 非中断定时边界事件（周期多级阶梯提醒）、错误边界事件（捕获异常路由人工兜底）、Saga 逆序补偿事件（Compensation Handler） | 舍弃跨分布式 XA 两阶段锁（坚持最终一致 Saga + 幂等补偿） |
| `V2-WF-03` | `flowable/flowable-engine`（CMMN） | Apache-2.0 | 可借鉴 CMMN 阶段/里程碑/自由任务领域模型 | 轻量案例模式：Stage 阶段 + Milestone 达成条件 + 必选/可选自由任务（Discretionary Task）运行态按权限动态激活与挂载子审批流 | 舍弃复杂 CMMN 全部 Sentry 多重事件连接器全集（保留最实用 80% 语义） |
| `V2-WF-04` | Process Mining（DFG / Rework 标准算法）+ `flowable` 事件日志模型 | 通用算法 + Apache-2.0 | 100% 自主编写 SQL 聚合与前端拓扑渲染 | 基于真实 `wf_node_execution` + `wf_task_action_log` 构建 DFG 实际路径热力图、返工环路率识别、主流路径变体（Variant Explorer）拆解 | 舍弃重型独立 Python/Spark 挖掘集群（通过 MySQL 定时汇总表直接秒级渲染） |
| `V2-WF-05` | `temporal` Replay 测试理念 + 金丝雀发布规范 | MIT | 100% 自主编写 | 流程仿真用例集固化与版本发布前一键批量回归断言、按试点部门/白名单/百分比金丝雀灰度路由新版本 | 舍弃多集群跨机房蓝绿基础设施编排 |

---

## 3. 端到端核心机制与状态流转图

### 3.1 动态多实例调用子流程与 Saga 异常补偿闭环（`V2-WF-01` & `02`）

```mermaid
flowchart TD
    P_START["主流程发起<br/>(含 3 行分摊明细子表)"] --> MI["动态多实例子流程节点<br/>(按子表行并行派生 3 个子实例)"]
    MI --> C1["子实例 #1 (研发部)<br/>通过 + 执行外部预算冻结"]
    MI --> C2["子实例 #2 (市场部)<br/>通过 + 执行外部预算冻结"]
    MI --> C3["子实例 #3 (法务部)<br/>驳回 / 触发错误边界"]
    C3 --> POLICY{"完成策略判定<br/>(ALL_PASS / FAIL_FAST)"}
    POLICY -- "触发快速失败 FAIL_FAST" --> CANCEL["自动级联取消未完成子实例"]
    CANCEL --> SAGA["激活 Saga 逆序补偿引擎<br/>(依次回调子实例 #2、#1 注册的补偿处理器释放外部资源)"]
    SAGA --> END_ERR["主流程标记补偿终结并写入完整审计链"]
```

### 3.2 轻量 CMMN 动态案例协作模型（`V2-WF-03`）

```mermaid
flowchart LR
    subgraph CASE["复杂案例实例 (如：战略级非标大额合同签约案例)"]
        subgraph ST1["阶段 1：合规与商务评估 (ACTIVE)"]
            T1["必选任务：法务主体资质审查 (已完成)"]
            T2["必选任务：财务信用评估 (进行中)"]
            D1["可选自由任务：发起技术架构专项会审 (经办人按需激活 → 派生子流程)"]
            D2["可选自由任务：补充法务外聘律所意见 (未激活)"]
        end
        M1(("里程碑：评估全达标<br/>自动解锁阶段 2"))
        subgraph ST2["阶段 2：商务谈判与签约 (AVAILABLE)"]
            T3["必选任务：最终红线确认"]
            T4["必选任务：发起电子签审批"]
        end
        ST1 --> M1 --> ST2
    end
```

---

## 4. 详细功能需求规范

### 4.1 `V2-WF-01` 全功能调用子流程（Call Activity）与多实例动态集合派生

1. **主子流程双向数据映射（增强 `SUB_PROCESS` 节点）**：
   - 在设计器 `SUB_PROCESS` 节点检查器中配置目标已发布子流程定义（支持锁定特定版本或始终使用最新激活版本 `LATEST_ACTIVE`）、执行模式（`SYNC_WAIT` 同步等待子流程终结 / `ASYNC_FIRE` 异步触发不阻塞主流程）；
   - **入参映射（`inputMappings`）**：将主流程表单字段、发起人上下文或当前遍历子表行字段映射到子流程启动表单字段；
   - **出参回写（`outputMappings`）**：子流程审批通过后，将其表单字段或审批结论回写至主流程对应字段（或回写至对应明细子表行的状态/核准金额列）。
2. **动态多实例集合编排（Multi-Instance Loop）**：
   - `APPROVAL`、`HANDLING` 与 `SUB_PROCESS` 三类节点均支持开启「多实例集合模式」：
     - **集合来源**：绑定表单明细子表（如 `form.allocations`）或人员多选字段（如 `form.deptReviewers`），单次动态派生实例上限配置为 `50`（防炸库）；
     - **执行顺序**：`PARALLEL`（并行一次全部派生）或 `SEQUENTIAL`（按子表行序逐个串行派生）；
     - **完成汇聚策略**：`ALL_COMPLETE`（全部通过才汇聚继续）、`FAIL_FAST`（任一子实例驳回立即自动取消其余在途兄弟子实例并使主节点失败）、`COMPLETION_PERCENT`（达到设定百分比即满足继续条件并自动结束剩余项）；
   - **父子穿透追踪与级联治理**：
     - 审批抽屉「流转轨迹」Tab 中遇到子流程/多实例节点时，支持内联展开全部子实例卡片列表（展示子单号、对应子表行标签、当前审批人与实时状态），点击一键下钻查看子实例详情并可返回主实例；
     - 主流程被发起人撤回或管理员强制终止时，引擎按 `parent_instance_id` 递归级联取消全部在途子实例，并向各子实例关联业务发送标准 `CANCELLED` 终态回调。

### 4.2 `V2-WF-02` 节点边界事件与 Saga 逆序异常补偿机制

1. **三类标准边界事件（专业画布模式挂载于节点边框）**：
   - **非中断定时边界事件（`BOUNDARY_TIMER_NON_INT`）**：挂载于 `APPROVAL` 或 `HANDLING` 节点，按周期（如每 4 个工作小时，最多 3 次）触发支路执行催办通知或群播报，**不打断、不结束原审批任务**，彻底满足复杂阶梯提醒需求；
   - **错误捕获边界事件（`BOUNDARY_ERROR`）**：挂载于 `HTTP_TRIGGER`、`SCRIPT`、`SUB_PROCESS` 节点；当外部接口返回非 2xx、超时、脚本执行异常或子流程异常终止时，不再僵硬卡死实例，而是捕获指定错误码并沿边界出边自动流转至预设兜底分支（如转交给 IT 运维经办人手工核实处理后继续主流程）；
   - **补偿边界事件（`BOUNDARY_COMPENSATION`）**：挂载于具有外部副作用的 `HTTP_TRIGGER` 或 `SUB_PROCESS` 节点，绑定对应的「补偿动作定义」（逆向 HTTP 撤销接口或逆向补偿子流程，要求幂等）。
2. **Saga 逆序补偿执行引擎**：
   - 每当挂载了补偿边界的节点成功完成时，引擎向 `wf_compensation_log` 登记一条待命补偿记录（记录执行序号 `exec_seq`、补偿目标配置、当时入出参快照，状态 `REGISTERED`）；
   - 当下游任一节点发生「终审驳回终结」「管理员强制终止」或显式命中「触发补偿结束事件」时，引擎按 **`exec_seq` 严格逆序**依次异步调度全部 `REGISTERED` 补偿动作（复用 Outbox + 幂等键 + 重试），全部补偿成功记为 `COMPENSATED`，任一补偿达最大重试次数自动落入既有 `wf_dead_letter` 死信队列供运维排查重放。

### 4.3 `V2-WF-03` 半结构化动态案例协作（轻量 CMMN 案例模式）

1. **案例模型定义（扩展流程定义 `model_type = STRUCTURED_FLOW / DYNAMIC_CASE`）**：
   - 流程设计器新建定义时可选择「动态案例模式」，面向非标复杂审批场景（如大额非标合同谈判、重大投资立项、复杂工伤/劳资争议专案）编排结构：
     - **阶段（Stage）**：顺序或并行推进的宏观阶段（如评估阶段 → 谈判阶段 → 签约阶段）；
     - **必选任务（Required Task）**：进入该阶段自动创建的审批/经办任务；
     - **可选自由任务（Discretionary Task）**：预置在阶段工具箱中但默认不激活（如“邀请财务尽调”“发起法务特批子流程”“申请 CEO 特例豁免”），配置允许激活的角色权限与重复激活上限；
     - **里程碑（Milestone）**：定义阶段达成条件（如“本阶段全部必选任务及已激活自由任务均已完成”），达成后自动点亮里程碑并解锁下一阶段。
2. **运行态动态案例工作台**：
   - 打开案例型实例抽屉时，自动切换为「案例阶段看板」布局：顶部展示阶段里程碑进度轴，主体分组显示当前阶段进行中任务与已完成任务；
   - 案例负责人（Case Owner）或有权限的经办人可点击右侧「动态添加任务」面板，一键激活阶段内预置的自由任务（自动派生审批任务或启动绑定的标准审批子流程），所有动态激活操作均写入 `wf_task_action_log` 完整审计，兼顾业务灵活性与合规可控性。

### 4.4 `V2-WF-04` 真实事件日志流程挖掘与返工环路分析

1. **零造假数据基础**：
   - 严禁前端拍脑袋估算任何指标；每日定时聚合任务（接入 `sys_job`）扫描已落库的真实 `wf_node_execution` 与 `wf_task_action_log`，按租户 + 流程定义 + 统计周期物化至 `wf_mining_edge_stat` 与 `wf_mining_variant_stat`。
2. **三大流程挖掘可视化诊断视角（嵌入 `WorkflowMonitorPage.tsx` 新增「流程挖掘」Tab）**：
   - **DFG 真实流转热力图（Directly-Follows Graph，基于 `@xyflow/react` 只读渲染）**：以真实发生过的节点间流转频次决定连线粗细，以节点平均停留时长与 P95 耗时决定节点底色热力（绿→琥珀→红），直观暴露“设计图上看似通畅但实际 70% 单据都卡在财务复核”的真实瓶颈；
   - **返工环路诊断（Rework Loop Detector）**：自动标红所有逆向回退边（如 `财务复核 → 发起人重填` 占总发起量 `28.5%`、平均额外拖慢 `18.4 小时`），点击环路边展开高频驳回理由聚类统计，直接指导业务优化表单必填校验与前端提示；
   - **路径变体分析（Variant Explorer）**：将同一流程的全部历史实例按实际经过的节点序列分组归类为 Top N 路径变体（如 Variant #1 占 `54%` 流量平均耗时 `1.2 天`，Variant #3 占 `12%` 流量平均耗时 `6.8 天`），点选任意变体即在左侧画布高亮该条真实路径。

### 4.5 `V2-WF-05` 自动化回归测试套件与版本金丝雀灰度路由

1. **流程自动化回归测试套件（`wf_regression_case`）**：
   - 在流程设计器「试跑仿真控制台」中，完成一次满意的内存试跑后，流程管理员可点击「保存为回归用例」，持久化输入表单 JSON、模拟发起人/部门以及**预期断言**（预期必经节点序列、各节点预期命中的审批人集合、预期命中网关分支 ID、预期是否拦截防重）；
   - 当流程日后修改分支条件或选人规则、点击「发布新版本」前，点击「运行全部回归测试（N 条）」，服务端纯内存并发回放全部用例并输出逐条 PASS/FAIL 对比差异报告（如“用例 #4 报销 5 万元原预期走 CFO 审批，改版后误走部门总监”），可配置“存在未通过回归用例时强警示/阻断发布”。
2. **版本发布金丝雀灰度路由（Canary Routing）**：
   - 解决大型集团“一刀切发布新版审批流、出错影响全公司几千人”的风险；
   - 在流程治理发布弹窗中新增「发布模式」选择：`FULL`（全量切换，默认）或 `CANARY`（金丝雀灰度发布，写入 `wf_canary_rule`）；
   - 灰度规则支持按**指定试点部门列表**、**指定试点发起人白名单**或**按 `starterId` 哈希百分比（如 10%）**将新发起实例路由至新版本 `canary_version_id`，其余发起人继续稳定运行在基线版本 `stable_version_id`；
   - 流程治理页实时并排对比「灰度版 vs 基线版」的发起量、驳回率、异常率与平均审批耗时，确认无异常后点击「一键全量转正」或发现问题点击「一键停止灰度回切基线」。

---

## 5. 数据模型与表结构演进设计（`02.cloudflow-workflow.sql` 增量）

在 27 张核心表基础上精准增量 9 张高阶正交表 + 2 处既有表最小化字段扩展（均强制含 `tenant_id`、`deleted`、`version` 及审计列）。

| 新增/扩展表名 | 归属条目 | 核心字段设计（省略通用审计列） | 关键约束与索引 |
| --- | --- | --- | --- |
| `wf_instance`（扩展） | `V2-WF-01` / `03` | 新增列：`parent_instance_id`, `parent_node_exec_id`, `multi_instance_batch_id`, `multi_instance_index`, `model_type(STRUCTURED_FLOW/DYNAMIC_CASE)` | `IDX(tenant_id, parent_instance_id)`；`IDX(tenant_id, multi_instance_batch_id)` |
| `wf_multi_instance_batch` | `V2-WF-01` | `batch_id(PK)`, `parent_instance_id`, `parent_node_id`, `exec_mode(PARALLEL/SEQUENTIAL)`, `completion_policy(ALL_COMPLETE/FAIL_FAST/COMPLETION_PERCENT)`, `target_percent`, `total_count`, `completed_count`, `passed_count`, `rejected_count`, `status(RUNNING/PASSED/FAILED/CANCELLED)` | `IDX(tenant_id, parent_instance_id, parent_node_id)` |
| `wf_compensation_log` | `V2-WF-02` | `comp_id(PK)`, `instance_id`, `node_id`, `node_exec_id`, `exec_seq`, `handler_type(HTTP/SUB_PROCESS)`, `handler_config_json`, `context_snapshot_json`, `status(REGISTERED/COMPENSATING/COMPENSATED/FAILED/SKIPPED)`, `retry_count`, `error_message`, `compensated_time` | `IDX(tenant_id, instance_id, exec_seq)` |
| `wf_case_stage_exec` | `V2-WF-03` | `stage_exec_id(PK)`, `instance_id`, `stage_key`, `stage_name`, `sort_no`, `milestone_name`, `milestone_reached_flag`, `milestone_reached_time`, `status(AVAILABLE/ACTIVE/COMPLETED/TERMINATED)` | `UK(tenant_id, instance_id, stage_key)` |
| `wf_case_plan_item` | `V2-WF-03` | `plan_item_id(PK)`, `instance_id`, `stage_exec_id`, `item_key`, `item_name`, `item_type(REQUIRED_TASK/DISCRETIONARY_TASK/SUB_PROCESS)`, `max_activations`, `activation_count`, `allowed_roles_json`, `bound_task_id`, `bound_sub_instance_id`, `activated_by`, `activated_time`, `status(AVAILABLE/ACTIVE/COMPLETED/TERMINATED)` | `IDX(tenant_id, instance_id, stage_exec_id)` |
| `wf_mining_edge_stat` | `V2-WF-04` | `stat_id(PK)`, `definition_id`, `stat_period(YYYY-MM)`, `source_node_id`, `source_node_name`, `target_node_id`, `target_node_name`, `is_rework_edge_flag`, `transition_count`, `avg_wait_seconds`, `p95_wait_seconds` | `UK(tenant_id, definition_id, stat_period, source_node_id, target_node_id)` |
| `wf_mining_variant_stat` | `V2-WF-04` | `variant_id(PK)`, `definition_id`, `stat_period`, `path_signature_hash`, `node_sequence_json`, `instance_count`, `traffic_ratio_pct`, `avg_duration_seconds`, `p95_duration_seconds`, `rework_instance_count` | `UK(tenant_id, definition_id, stat_period, path_signature_hash)` |
| `wf_regression_case` | `V2-WF-05` | `case_id(PK)`, `definition_id`, `case_name`, `description`, `starter_user_id`, `starter_dept_id`, `input_form_json`, `expected_nodes_json`, `expected_assignees_json`, `expected_blocked_flag`, `last_run_status(PASS/FAIL/NEVER)`, `last_run_diff_json`, `last_run_time` | `IDX(tenant_id, definition_id)` |
| `wf_canary_rule` | `V2-WF-05` | `canary_id(PK)`, `definition_id`, `stable_version_id`, `canary_version_id`, `match_dept_ids_json`, `match_user_ids_json`, `rollout_pct(0..100)`, `status(ACTIVE/PROMOTED/ROLLED_BACK)`, `started_time`, `ended_time` | `IDX(tenant_id, definition_id, status)` |

---

## 6. 核心接口契约与权限码设计

### 6.1 权限码规划（严守 `workflow:{resource}:{action}`）

- 子流程与补偿：`workflow:subprocess:view`、`workflow:compensation:replay`
- 动态案例协作：`workflow:case:activate-item`、`workflow:case:manage`
- 流程挖掘与治理：`workflow:mining:view`、`workflow:regression:manage`、`workflow:canary:manage`

### 6.2 代表性 BFF 聚合接口清单

| 接口路径 | 方法 | 权限码 | 核心契约说明 |
| --- | --- | --- | --- |
| `/workflow/v2/instances/{instanceId}/hierarchy` | GET | `workflow:task:list` | 返回主子流程父子树形结构与多实例批次进度汇总 |
| `/workflow/v2/instances/{instanceId}/compensations` | GET / POST | `workflow:compensation:replay` | 查询实例 Saga 补偿执行链；支持运维手动重放失败补偿步骤 |
| `/workflow/v2/cases/{instanceId}/board` | GET | `workflow:task:list` | 获取动态案例全部阶段、里程碑达成态、进行中任务与可激活自由任务清单 |
| `/workflow/v2/cases/{instanceId}/items/{itemKey}/activate` | POST | `workflow:case:activate-item` | 校验角色权限与激活上限后动态派生自由任务或子流程 |
| `/workflow/v2/monitor/mining/{definitionId}` | GET | `workflow:mining:view` | 按统计周期单接口返回 DFG 真实流转热力节点/边、返工环路排行与 Top 路径变体 |
| `/workflow/v2/definitions/{definitionId}/regression-cases/run` | POST | `workflow:regression:manage` | 纯内存并发执行全部回归用例并返回逐条断言通过率与差异明细 |
| `/workflow/v2/definitions/{definitionId}/canary` | GET / POST / DELETE | `workflow:canary:manage` | 配置金丝雀灰度路由、对比新旧版本运行指标、一键全量转正或回切基线 |

---

## 7. 非功能需求与安全红线

1. **子流程嵌套深度与多实例防爆保护**：子流程最大递归调用深度硬限制为 `5` 层（设计器静态预检即拦截直接/间接互相调用闭环）；单次多实例动态派生上限 `50` 个子实例，超出在发起或执行阶段明确报错拦截。
2. **Saga 补偿幂等与安全防护**：补偿 HTTP 请求强制携带唯一 `X-Idempotency-Key: comp_{compId}` 且强制经过统一 `SafeOutboundHttpClient` SSRF 防护；补偿链路异步执行严禁占住原实例数据库长事务锁。
3. **动态案例越权拦截**：激活自由任务前，服务端严格校验当前用户既属于该实例合法参与者/案例负责人，又命中该自由任务定义的 `allowed_roles_json`，同时校验 `activation_count < max_activations`（悲观锁防并发超额激活）。
4. **回归测试纯内存零污染**：批量运行回归测试复用仿真沙箱，全程在只读事务或纯内存对象图执行，绝对禁止向 `wf_instance`、`wf_task`、`outbox_event` 或外部消息/HTTP 通道写入任何真实数据。

---

## 8. 可测试验收标准矩阵

| 验收编号 | 对应条目 | 明确、可量化的通过标准 |
| --- | --- | --- |
| `AC-WF-01` | `V2-WF-01` | 发起含 3 行分摊明细的主流程，自动并行派生 3 个部门子审批实例并正确映射入参；配置 `FAIL_FAST` 策略下第 1 个子实例驳回时，其余 2 个在途子实例自动级联取消并触发标准 `CANCELLED` 回调；全部通过时出参正确回写主单对应明细行 |
| `AC-WF-02` | `V2-WF-02` | 节点挂载非中断定时边界提醒，超时触发群播报同时原待办任务仍正常保持待审批；HTTP 触发器模拟返回 500 时成功由错误边界捕获并流转至运维人工兜底节点；上游 2 个带补偿节点成功后下游终审驳回，Saga 引擎严格按逆序 `2 -> 1` 执行补偿处理器并落库 `COMPENSATED` |
| `AC-WF-03` | `V2-WF-03` | 创建含 2 个阶段的动态案例并进入阶段 1，有权限经办人动态激活预置的“法务专项会审”自由任务派生子审批，无权限用户调用激活接口返回 403；全部必选及已激活任务完成后自动点亮里程碑 1 并激活阶段 2 |
| `AC-WF-04` | `V2-WF-04` | 构造 20 条真实流转实例（其中 6 条在节点 B 退回节点 A 后重提），运行挖掘聚合任务后，DFG 视图准确展示每条边真实频次与平均耗时、高亮标出 `B -> A` 返工率 `30%` 及对应 Top 变体路径 |
| `AC-WF-05` | `V2-WF-05` | 保存 5 条仿真回归用例，修改流程金额分支条件后一键运行回归测试，精准标出受影响的 2 条 `FAIL` 用例及节点差异；开启金丝雀灰度路由指向“研发部”，研发部成员发起命中新版、财务部成员发起仍走基线版，点击“全量转正”后全公司无缝切换新版 |
