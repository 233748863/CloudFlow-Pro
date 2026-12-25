> **【发给 Neon 的执行提示词 — 直接复制下方这一句】**
> ```text
> 请完整阅读 D:\CloudFlowPro\docs\prd-refactor\00-全局重构总纲与架构规范-PRD.md 与 D:\CloudFlowPro\docs\prd-refactor\02-流程引擎与低代码表单重构-PRD.md，严格沿用已定稿的 ui-vault 设计系统与全局架构红线（严禁 Java var、严禁 Controller 暴露 Entity 或 Map/DynamicMapVO、100% SQL 归位 XML、零兼容代码、零私有 CSS），全量推倒重做 cloudflow-service-workflow 后端与前端流程引擎/低代码表单全部页面（物理删除 WorkflowFormResponseAdvice、WorkflowP4ServiceImpl、WorkflowEnhanceController、跨库 JdbcTemplate 监听器及 sys_* 越界 Mapper，统一加减签/转办委派/超时 SLA 逻辑，剥离 WfTask 与 WfProcessInstance 全部非表字段，补齐缺失 XML，落地审批/发起/设计器三大单接口聚合视图，将前端 22 个零散流程表单页收口为 6 大工作台），同步更新 SQL 与菜单种子并确保 mvn -DskipTests install 与前端 npm run type-check && npm run build 零错误通过。
> ```

# 流程引擎与低代码表单重构 PRD（02-流程与表单）

> 对应微服务：`cloudflow-service-workflow`（32 个 Controller、181 个端点、57 个 Mapper 仅 39 个 XML）
> 对应前端范围：`FormDesign`、`WorkflowCreate`、`WorkflowDesign`、`Workplace`（发起中心）、`TaskListPage`、`WorkflowTaskPage`、`CopyListPage`、`WorkflowDraftPage`、`WorkflowAgentPage`、`WorkflowSearchInstancePage`、`WorkflowMonitor`、`AlertList`、`PerformanceStats`、`TemplateLibrary`、`VersionHistory*`、`DeployManagement`、`pages/admin/{ProcessManagement,ProcessCategoryPage,TemplateManagement,WorkflowImport,ArchivedWorkflows}.tsx`、`components/{workflow,workflow-builder,form-builder,form-renderer}/*`
> 重构准则：彻底净身（砍除 `WorkflowFormResponseAdvice` JSON 树运行时篡改、砍除 `WorkflowP4ServiceImpl` 空壳假实现、统一加减签/委派/超时双脑逻辑、剥离 `WfTask` 24 个非表字段、审批详情 9 请求合 1）

---

## 1. 全量业务功能端到端流程梳理与体验重塑

### 1.1 五大核心业务闭环流转图

```mermaid
flowchart LR
    F["1. 低代码表单设计<br/>30种控件(23输入+2展示+4容器+1明细子表)<br/>不可变版本链 + 服务端Schema校验"] --> D["2. 流程画布一体化编排<br/>14类节点(审批/网关/定时/触发/子流程)<br/>画布内直选表单 + 同屏节点字段读写/脱敏权限矩阵<br/>未保存画布直接内存仿真测试"]
    D --> L["3. 统一发起与草稿/代理<br/>单一发起抽屉(自动草稿+自选审批人)<br/>定时个人审批代理/协办"]
    L --> H["4. 沉浸式审批办理工作台<br/>单接口 ApprovalWorkspaceViewVO<br/>同意/多策略退回/转办/委派/统一加减签<br/>发起人撤回/审批人撤回/催办/抄送已读"]
    H --> M["5. 统一流程监控与治理<br/>实例全局检索/流转瀑布图/超时升级与异常重试"]
```

### 1.2 现状流程割裂痛点与体验驱动重塑对照表

| 流程阶段 | 现状真实代码链路与割裂痛点 | 重塑后标准体验闭环 |
| --- | --- | --- |
| **1. 表单设计与流程绑定、字段权限配置** | **5 步断裂绕圈**：① `FormDesign.tsx` 点“绑定流程”只调 `navigate('/workflow')` 根本不传 `formId`；② 画布内竟有**两套竞争的全局设置**——右侧 `GlobalPropertyPanel.tsx`（“关联表单”是个纯手敲字符串输入框 `placeholder="form_leave_01"`！）与弹窗 `WorkflowSettingsModal.tsx`（下拉框）；③ `FieldPermissionDialog.tsx` 放在画布外层 `WorkflowDesign.tsx`，必须先把流程草稿保存进 DB 才能点开，再重新发 3 个请求拉定义/表单/权限；④ 数据库 `wf_form_definition` 同时双写完全相同的两列 `fields_json` 与 `form_schema` | **单屏一体化流程与表单工作台**：① 从表单页点“关联建流程”携带 `formKey` 直开设计器；② 废除双套全局设置，画布右侧唯一「流程属性面板」下拉搜索绑定表单；③ **同屏切换「画布编排 / 字段权限矩阵 / 流程仿真」3 个顶栏 Tab**：字段权限矩阵直接读取当前内存画布节点与表单字段即时勾选「可见/可编辑/必填/脱敏规则」，点一次保存由 `POST /workflow/designer/save` 原子落库；④ `wf_form_definition` 仅保留唯一标准列 `form_schema`（JSON 对象 `{ "version": 1, "fields": [...] }`），删除 `fields_json` 双写与前端正则反斜杠修补代码 |
| **2. 流程分类体系** | **三套分类互不相通**：`ProcessCategoryPage.tsx` 管 `wf_process_category` 表；`TemplateManagement.tsx` 管 `wf_template_category` 表；而真正发流程的 `Workplace.tsx`、`ProcessManagement.tsx`、`WorkflowSettingsModal.tsx` 完全无视数据库表，硬编码读取 `src/utils/workflowCategory.ts` 的 9 个静态字符串（还写了 40+ 条中英文别名兼容映射）！ | **全模块唯一流程分类树（`wf_process_category`）**：流程定义、流程模板、发起大厅、监控统计全部引用同一张 `wf_process_category` 表的主键 `category_id`；物理删除 `wf_template_category` 表与前端 `src/utils/workflowCategory.ts` 硬编码映射 |
| **3. 发起流程与草稿箱** | `WorkflowLaunchDialog.tsx` 按用户是否有 `workflow:draft:*` 权限**精神分裂成两套完全不同的 UI**：有权限走单屏 `WorkflowDraftEditor`（带标题和自动草稿）；无权限降级走 `LegacyWorkflowLaunchDialog`（先弹窗 1 选人 → 再弹窗 2 填表，甚至没有流程标题输入框！） | **砍掉 `LegacyWorkflowLaunchDialog`**，全员统一使用同一套「流程发起抽屉」（草稿箱作为所有登录员工的基础能力，不再按按钮权限阉割发起交互），首屏调 1 次 `GET /workflow/launch-views/{definitionId}?draftId=` |
| **4. 审批待办、已办、抄送、深链与移动端办理** | **分裂在 6 个不同界面且能力残缺不一**：① `TaskListPage.tsx`（1022 行，同时挂在 `/tasks` 和 `/my-apps` 上，还强行混入 OA 协作任务看板 `TaskBoard.tsx`，导致流程卡片在看板里根本拖不动！）；② `WorkflowTaskPage.tsx`（IM 深链独立页）；③ `WorkflowSearchInstancePage.tsx`（空白页上硬弹只读 `TaskHandleModal`）；④ `CopyListPage.tsx`（不用 `FormRenderer`，直接 `JSON.parse(record.formData)` 裸打字段英文字典键，字段脱敏权限失效！）；⑤ `MobileTasks.tsx`（手机端直接硬弹桌面端 66KB 巨石弹窗 `TaskHandleModal`）；⑥ `MobileTaskHandler.tsx`（阉割掉 `FormRenderer`、可编辑字段、退回节点和加减签，直接 `Object.entries(formData)` 裸晒！） | **彻底解耦 OA 工作任务，收口为唯一「审批中心」**（`/workflow/tasks`，含待办/已办/我发起的/抄送我的/我的草稿 5 个分段视图）：① 抄送、已办、IM 深链、实例检索、移动端全部复用同一套响应式 `ApprovalDrawer`（内部统一走 `FormRenderer` + `trace-waterfall` 轨迹）；② **彻底剥离 `TaskHandleModal.tsx` 中硬编码耦合的 HR 借款/离职结算/CRM 退款专属业务 API 调用**，改为后端通过 `ApprovalWorkspaceViewVO.businessSummaryCard` 返回标准化结构卡片！ |
| **5. 版本回滚、热更新与流程监控** | ① 版本回滚在 `VersionHistory.tsx`（调 `/versions/*`）和 `DeployManagement.tsx -> VersionRollbackManagement.tsx`（调 `/deploy/rollback*`，JSON 引擎竟然在界面上渲染一段伪造的 `"BPMN XML"` 代码块！）重复造了两套；② 热更新存在未挂载死组件 `HotUpdateDialog.tsx` 与要求手敲 `processKey` 字符串的 `HotUpdatePanel.tsx`；③ 流程监控分裂为 `WorkflowMonitor.tsx`、`AlertList.tsx`、`PerformanceStats.tsx`、`MobileWorkflowMonitor.tsx`（调无租户过滤的 `/wf/statistics/*`！）4 个页面与后端 3 套统计接口 | 1. 砍掉 `DeployManagement` 中伪造快照与假 BPMN XML 的重复回滚页，版本历史、对比、回滚与运行实例热迁移收口至流程定义详情抽屉的「版本与发布治理」面板（下拉选版本热迁移，严禁手敲 `processKey`），物理删除死组件 `HotUpdateDialog.tsx`；<br/>2. 4 个监控页收口为单一「流程监控与告警中心」（概览大盘 / 实例检索 / 超时与异常告警处置 / 性能分析 Tabs），彻底删除后端无租户隔离的 `AlertController` 与 `WorkflowStatisticsService` |

---

## 2. 后端反模式与架构违规清理详单（`cloudflow-service-workflow`）

### 2.1 双脑分裂服务、假空壳方法与叠加接口彻底净身表

| 病灶模块 | 现状分裂/假代码实测证据 | 彻底净身重构方案 |
| --- | --- | --- |
| **加签/减签双脑分裂** | `WorkflowController` (`/wf/task/add-signature`, `/reduction-signature`) 只管会签 `CS:...` 任务；`WorkflowEnhanceController` (`/enhance/task/addSign`, `/removeSign`) 只管普通任务前后并加签；为让前端知道调哪个，又叠了第 5 个接口 `GET /enhance/task/{taskId}/signatures` | **合并为唯一 `WfTaskSignatureService` 与 2 个标准端点**：`POST /workflow/tasks/{taskId}/add-sign`（统一入参 `AddSignCmdDTO { mode: BEFORE\|AFTER\|PARALLEL, userIds, comment }`）与 `POST /workflow/tasks/{taskId}/remove-sign`；废弃 `WorkflowEnhanceController` |
| **转办/委派 3+1 套实现** | ① `POST /wf/complete` `action=DELEGATE`（删原任务插新任务，不写委派表）；② `POST /enhance/task/delegate` `mode=TRANSFER`（原地改审批人，写委派表不写历史表）；③ 同接口 `mode=DELEGATE`（挂 `DELEGATE_FROM:...` 审完回原人）；④ `WorkflowAgentService` 个人代理 | **明确定义 3 种标准动作并收归 `WfTaskActionController`**：① 转办 `POST /workflow/tasks/{taskId}/transfer`（移交所有权，写历史与委派记录）；② 委派征询 `POST /workflow/tasks/{taskId}/consult`（审完自动归还委托人）；③ 预设规则代理 `WfAgentRuleService`（独立表字段 `agent_user_id` 标识，不再漏算待办统计） |
| **终止 vs 作废双接口** | `POST /wf/instance/terminate`（带分布式锁置 `TERMINATED`）与 `POST /enhance/instance/invalidate`（无锁置 `INVALIDATED`）重叠 | 统一至 `POST /workflow/instances/{instanceId}/terminate`（强制分布式锁 + 状态机校验 + 统一触发业务撤单回调） |
| **超时检测 3+1 套打架管线** | `TimeoutDetectionServiceImpl`（同时注册 `timeoutDetect` 与 `timeoutDetectSecondary` 两个 Job，升级转派时还会误删 Redis ZSet 定时器！）+ `TaskTimeoutJob`（扫 Redis ZSet 自动通过/驳回）+ `TaskReminderJob`（催办）+ `WorkflowP4ServiceImpl.markTimeoutTasks`（死方法） | **砍为唯一 SLA 定时调度管线 `WfTaskSlaService`**：基于任务表 `due_time` + `next_check_time` 索引由单一 `@DistributedJob("wfTaskSlaScan")` 统一驱动「到期前提醒 → 超时告警记录 → 按节点策略自动通过/驳回/升级转派」 |
| **`WorkflowP4ServiceImpl` 假空壳骗验收代码** | `batchMarkRead` 只在循环里 `count++` **根本不更新数据库**！`importDefinition` 什么都不做直接返回 `"导入成功"`！`rollbackFormVersion` 空方法直接返回 `R.ok()`！`notifyProcessPublished` / `getUrgeRecords` 全是空桩，还重复实现了 `getDoneTasks`/`compareVersions`/`exportDefinition` | **整类物理删除 `WorkflowP4ServiceImpl` 与 `WorkflowEnhanceController`（30+ 个补丁接口）**！所有真实能力归位对应领域 Service（抄送已读归 `WfCopyService`、定义导入导出归 `WfDefinitionIoService`、表单回滚归 `WfFormVersionService`） |
| **`WorkflowFormResponseAdvice` 全局 JSON 篡改器** | 拦截所有 Controller 返回值，把 `R.data` 序列化成 `JsonNode` 递归嗅探字段名（`variables`/`formData`/`fieldsJson` 等），在列表接口逐行查 DB 做 N+1 查询，原地往 JSON 塞入 VO 未声明的野生字段！ | **整类物理删除 `WorkflowFormResponseAdvice`**！表单字段裁剪与敏感值掩码必须在 `WfFormViewAssembler`（Service 层）显式计算并装入强类型 `FormRenderViewVO` |
| **字段与 JSON 属性多义复用黑魔法** | ① `WfTask.candidateRoles` 一列混塞 4 种拼接暗号（`"CS:"+id`、`"ADDSIGN_MEMBER:"+id`、`"DELEGATE_FROM:..."`、角色逗号串）；② `WfProcessInstance.variables` 把用户业务表单值与引擎内部控制状态（`_title`, `_wf_waits`, `_failedNodeKey` 等）混在一团；③ 画布 `PARALLEL` 既当会签审批节点又当并行网关；`SCRIPT` 节点偷塞 `TRIGGER` 属性伪装触发器；④ `ManualNodeHandler` 找不到人时竟兜底硬塞给 `assigneeId = 1L`（超级管理员）！`TimerNodeHandler` 解析失败返回 `null` 直接秒过！ | 1. **建表列职责彻底正交化**（见 `02.cloudflow-workflow.sql` 更新）：`wf_task` 显式拆分 `task_kind`(`NORMAL`/`COUNTERSIGN`/`ADD_SIGN`/`CONSULT`)、`parent_task_id`、`countersign_group_id`；`wf_process_instance` 将用户表单数据独立存入 `form_data_json` 列，引擎运行时上下文存入 `engine_context_json` 列；<br/>2. **画布节点类型严格正交**：显式区分 `APPROVAL`（内设 `signMode: SINGLE\|OR\|ALL\|PERCENT\|SEQUENTIAL\|WEIGHT`）、`PARALLEL_GATEWAY`、`EXCLUSIVE_GATEWAY`、`INCLUSIVE_GATEWAY`、`TIMER`、`HTTP_TRIGGER`、`GROOVY_SCRIPT`、`SUB_PROCESS`、`CC`，删除全部 `from/to`、`SCHEDULE/delayMinutes` 旧兼容解析；<br/>3. 审批人为空严格执行节点 `emptyAssigneePolicy`（自动跳过/转流程管理员/阻断报错），**严禁兜底派给 `1L` 管理员**；所有选人策略强制校验 `tenantId` + `status=0` + `deleted=0` |
| **跨库直查 `sys_*` 与跨库裸 `JdbcTemplate` 回写** | ① `workflow.mapper.system.{SysUser,SysRole,SysDept,SysUserRole}Mapper` 直查认证服务表；② `OaWorkflowEventListener`、`HrWorkflowEventListener`、`CrmWorkflowEventListener`、`ProcessBusinessReconcileJob` 用 `JdbcTemplate` 直连改写 OA/HR/CRM 表 | **物理删除 4 个 `workflow.mapper.system.*` 与 4 个 `JdbcTemplate` 跨库监听器**！用户信息走 `RemoteAuthClient` (`/inner/auth/users/resolve`)；业务单据状态同步 100% 走标准回调事件流 |

### 2.2 SQL 归位与 DTO / Entity / VO 严格隔离详单

1. **Mapper 与 XML 100% 配齐**：
   - 删除 `ProcessMonitorMapper.java:86` 中的 `default ProcessMonitor selectByInstanceId` 方法，移入 `ProcessMonitorMapper.xml`；
   - 为缺失 XML 的 **15 个领域 Mapper**（`WfAuditLogMapper`、`WfCallbackDeadLetterMapper`、`WfCountersignVoteMapper`、`WfDeployRecordMapper`、`WfEscalationChainMapper`、`WfEscalationLogMapper`、`WfFormFieldPermissionMapper`、`WfHotUpdateRecordMapper`、`WfNodeRecordMapper`、`WfProcessArchiveMapper`、`WfProcessCategoryMapper`、`WfProcessCopyMapper`、`WfProcessSnapshotMapper`、`WfTaskAttachmentMapper` 等）全量建立标准 XML；
   - 将 `CallbackDlqAdminController`（控制器内拼 Wrapper！）及 `WfInstanceServiceImpl`（25 处）、`ArchiveServiceImpl`（22 处）、`WfTaskServiceImpl`（22 处）、`TaskStatisticsServiceImpl`（16 处）、`CountersignServiceImpl`（14 处）等 **48 个 Java 类中的 `QueryWrapper`/`LambdaQueryWrapper`** 全部迁入 XML。
2. **剥离被污染的巨无霸 Entity**：
   - 现状 `WfTask.java` 挂了 **24 个 `@TableField(exist = false)`**，`WfProcessInstance.java` 挂了 **12 个 `@TableField(exist = false)`**，甚至在查已办任务时把 `WfTaskHistory` 硬转成假 `WfTask` Entity 返回给前端！
   - 重构动作：`WfTask`、`WfTaskHistory`、`WfProcessInstance`、`WfProcessDefinition`、`WfFormDefinition` 全部恢复为 **0 非表字段的纯物理表 Entity**；Controller 出入参 100% 替换为强类型 DTO/VO，消除所有 `@RequestBody String`、`Map<String, Object>`、`DynamicMapVO`、`ResponseEntity<Serializable>`；仅动态表单键值容器定义强边界类型 `Map<String, Object> formData`（嵌在 `WorkflowStartCmdDTO.formData` / `TaskApproveCmdDTO.formData` 字段内，严禁与流程控制参数混在同一 Map）。

---

## 3. 前端驱动后端的三大核心聚合接口契约与页面收口表

### 3.1 三大核心 BFF 聚合视图接口定义

1. **`GET /workflow/approval-views/{instanceId}?taskId=` → `R<ApprovalWorkspaceViewVO>`**（替代原审批详情 7~9 次瀑布流请求）：
   - `instance`: 实例基础信息（标题、单号、状态枚举、发起人、部门、耗时、关联业务类型与单据号）；
   - `currentTask`: 当前任务上下文 + **`allowedActions` 强类型能力布尔集**（`canApprove`, `canReject`, `rejectStrategies`, `rejectableNodes`, `canTransfer`, `canConsult`, `canAddSign`, `canRemoveSign`, `canWithdraw`, `canUrge`）；
   - `formView`: 锁定对应历史版本的 `FormSchemaVO`（已剔除当前节点不可见字段）+ 已按节点脱敏规则掩码的 `formData` + 可编辑/必填字段集合 + 附件元数据列表（含单步签名预览 URL，消除附件 N+1 查询）；
   - `businessCard`: 若绑定 OA/HR/CRM 业务单据，由标准摘要结构返回核心字段列表与跳转路由（前端零业务硬编码）；
   - `traceView`: 完整流转历史时间线、会签/票签权重进度、并行/包含网关轮次状态及高亮画布 JSON。
2. **`GET /workflow/launch-views/{definitionId}?draftId=` → `R<WorkflowLaunchWorkspaceVO>`**（替代原发起弹窗 3~4 次请求）：
   - 一次返回流程定义元数据、`__START__` 节点过滤后的表单 Schema、需发起人自选审批人的节点及候选人列表、当前激活草稿数据与乐观锁版本号。
3. **`GET /workflow/designer-views/{definitionId}` & `POST /workflow/designer-views/save` & `POST /workflow/simulation/preview`**：
   - 一次加载/原子保存「流程图模型 + 绑定表单摘要 + 全节点字段权限矩阵」；仿真接口直接接收前端当前未保存的 `WorkflowGraphDTO` + 模拟表单变量内存试跑，无需先污染数据库。

### 3.2 前端流程与表单页面收口对照表（22 页 → 6 页）

| 原零散/重复页面与组件（现状） | 处置动作 | 重构后标准页面（`pages/workflow/`） |
| --- | --- | --- |
| `TaskListPage.tsx` + `WorkflowTaskPage.tsx` + `CopyListPage.tsx` + `WorkflowDraftPage.tsx` + `WorkflowAgentPage.tsx` + `MobileTasks.tsx` + `MobileTaskHandler.tsx` + `TaskList.tsx` + `TaskBoard.tsx` | **9 合 1**（待我审批/我已审批/我发起的/抄送我的/草稿箱 + 顶栏「代理人设置」弹窗；**彻底移除混入的 OA 工作任务看板 `TaskBoard`**；右侧滑出响应式 `ApprovalDrawer`） | `pages/workflow/ApprovalCenterPage.tsx` |
| `Workplace.tsx`（实际是流程发起大厅）+ `WorkflowLaunchDialog.tsx`（含新旧双套发起弹窗） | 重命名为语义准确的「发起申请大厅」，统一单一发起抽屉 | `pages/workflow/LaunchCatalogPage.tsx` |
| `WorkflowCreate.tsx` + `WorkflowDesign.tsx` + `VersionHistory.tsx` + `VersionHistoryPage.tsx` + `HotUpdateDialog.tsx`（死代码）+ `DeployManagement.tsx` + `admin/{ProcessManagement,ProcessCategoryPage,WorkflowImport,ArchivedWorkflows}.tsx` | **10 合 2**：① 「流程定义与治理页」（左侧流程分类树 + 右侧流程定义列表 + 版本历史/热迁移/导入导出/归档抽屉）；② 「一体化流程画布设计器」（内含画布编排 / 字段权限矩阵 / 实时仿真 3 Tabs） | `pages/workflow/ProcessManagePage.tsx`、`pages/workflow/ProcessDesignerPage.tsx` |
| `FormDesign.tsx` + `FormBuilder.tsx` + `FormVersionHistory.tsx` | 收口为「低代码表单管理与设计器」（列表 + 全屏拖拽设计画布 + 版本对比回滚抽屉） | `pages/workflow/FormManagePage.tsx`（含设计态） |
| `TemplateLibrary.tsx` + `pages/template-library/{Header,Sidebar}.tsx`（2 个死文件）+ `admin/TemplateManagement.tsx` | **删除 2 个死文件**，合并模板市场浏览与管理员模板维护为统一视图（按权限展示管理动作） | `pages/workflow/TemplateMarketPage.tsx` |
| `WorkflowMonitor.tsx` + `WorkflowSearchInstancePage.tsx` + `AlertList.tsx` + `PerformanceStats.tsx` + `MobileWorkflowMonitor.tsx` | **5 合 1**（运行大盘 / 全局实例检索与干预 / 超时与异常告警处置 / 审批效能分析 4 Tabs，点击任意实例滑出只读 `ApprovalDrawer`） | `pages/workflow/WorkflowMonitorPage.tsx` |
