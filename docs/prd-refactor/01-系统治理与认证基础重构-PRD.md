> **【发给 Neon 的执行提示词 — 直接复制下方这一句】**
> ```text
> 请完整阅读 D:\CloudFlowPro\docs\prd-refactor\00-全局重构总纲与架构规范-PRD.md 与 D:\CloudFlowPro\docs\prd-refactor\01-系统治理与认证基础重构-PRD.md，严格沿用已定稿的 ui-vault 设计系统与全局架构红线（严禁 Java var、严禁 Controller 暴露 Entity 或 Map/DynamicMapVO/JsonNode、100% SQL 归位 XML、彻底删除旧兼容代码与页面私有 CSS），全量推倒重做 cloudflow-gateway、cloudflow-common、cloudflow-auth 后端及对应系统治理与基础平台前端页面（含合并碎片接口、修复 BI 仪表盘 61 请求风暴、合并双通知系统、封堵令牌与缓存安全漏洞、删除假代码生成 Demo 与 OrgStructure 重复页、补齐 44 个缺失 XML），同步更新菜单种子并确保 mvn -DskipTests install 与前端 npm run type-check && npm run build 零错误通过。
> ```

# 系统治理、认证授权、网关与基础设施重构 PRD（01-系统与基础）

> 对应微服务：`cloudflow-gateway`、`cloudflow-common`、`cloudflow-auth`
> 对应前端范围：`AuthPage/Login/Register`、`ProfilePage`、`OrgStructurePage`、`src/pages/system/**`、`src/pages/admin/DictPage.tsx`、`ReportChartPage`、`ReportDashboardPage`、`CodeGeneration`、`Oauth*`、`ImBinding*`、`AnnouncementPage`、`UnifiedMessageBell`、`src/pages/portal/PortalPage.tsx`
> 重构准则：彻底净身（零兼容分支、零 `DynamicMapVO`、零 Controller 直查 Mapper、100% SQL 归位 XML、基于 `ui-vault` 前端驱动单接口返回）

---

## 1. 全量业务功能端到端流程梳理与体验重塑

本模块承载全平台 **14 个核心基础子域**。经源码实测，梳理现状真实链路、流程割裂痛点及体验驱动重塑后的目标流程如下：

```mermaid
flowchart TD
    subgraph 认证与会话闭环
        A1["打开登录页 GET /auth/bootstrap<br/>一次拿租户选项+生效协议+验证码策略"] --> A2["滑块校验 + 提交登录 POST /auth/session/login<br/>(若开启TOTP则同屏切6位input-otp二次确认)"]
        A2 --> A3["单接口返回 Token + UserVO + Permissions + MenuTree<br/>直达工作台 (由原6~8次串行请求降为2次)"]
    end
    subgraph 租户与组织权限治理
        B1["平台租户套餐定义"] --> B2["租户开通与配额绑定(Redis缓存授权策略)"]
        B2 --> B3["组织部门树 + 岗位 + 用户分页管理<br/>(合一工作台，消灭全表拉用户到前端内存过滤)"]
        B3 --> B4["角色权限树 + 角色互斥规则 + 数据权限范围"]
    end
    subgraph 平台公共支撑能力
        C1["统一消息中心(站内信+系统通知+公告合一)"]
        C2["集中定时任务调度(auth调度 + 异步执行回报)"]
        C3["公共节假日日历(班次→部门→租户三级回退解析)"]
        C4["文件存储(直传+单步签名URL预览/下载) / 异步Excel导入 / Freemarker打印"]
        C5["受限自助BI报表(服务端批量并发执行数据集) / 表结构代码生成器"]
    end
```

### 1.1 十四大子域现状痛点与重塑后目标流程对照表

| 业务子域 | 现状真实代码链路与反人类/性能痛点 | 体验驱动重塑后的目标闭环流程 |
| --- | --- | --- |
| **1. 认证登录、注册、滑块与 TOTP** | `AuthPage.tsx` 每 2 秒轮询 `GET /auth/tenant/options` 持续 30 秒；每次切租户调 `/auth/legal/release/active`；强制用户同时勾选**顶部横幅+表单底部两个重复协议复选框**；登录串行经历 `slider` → `check` → `login` → (`login/totp`) → `info` → `getRouters` 共 **6~8 次 HTTP 请求**；且 `ProfilePage` 密码要求 `>=8位字母数字`，注册与管理员重置密码却要求 `>=6位`，规则自相矛盾 | 1. 打开登录页仅调 **1 次** `GET /auth/bootstrap?tenantCode=`（返回租户列表、生效协议摘要、是否需验证码）；<br/>2. 仅保留 **1 个**协议勾选框；全站密码强度统一由后端策略校验（`>=8位含字母数字`）；<br/>3. `POST /auth/session/login` 成功后直接内嵌返回 `user` + `permissions` + `menus`（开启 TOTP 时返回 `totpChallengeToken`，同屏切换 `kobra/free/input-otp` 验证后返回完整会话包），**总请求数稳定为 2 次** |
| **2. 多租户切换与套餐配额** | `TenantList.tsx` 每次翻页先调 `GET /system/tenant/list`，拿到 ID 后再串行调 `GET /system/tenant/statistics?tenantIds=...`；更严重的是 `TenantPermissionPolicyService.current()` 在**每一次 `@SaCheckPermission` 鉴权时都开 `REQUIRES_NEW` 独立数据库事务查 2 条 SQL**，零 Redis 缓存！ | 1. 租户分页接口 `GET /system/tenants` 在 XML 中一次聚合返回用户数/存储用量/套餐名，砍掉二次 `/statistics` 请求；<br/>2. 租户套餐权限策略写入 Redis 缓存 `tenant:entitlement:{tenantId}`，仅在套餐变更/撤销时失效广播，消除每次接口请求的 DB 独立事务开销 |
| **3. 组织架构、部门、岗位与用户管理** | **双页面严重重叠**：`OrgStructurePage.tsx`（`OrgStructure.tsx` 1715 行，管部门 CRUD + 用户编辑/迁移/删除 + 节假日绑定）与 `system/UserList.tsx`（1090 行，管用户 CRUD + 角色分配 + 重置密码）并存；且 `GET /system/user/list` **不分页返回整租户全部用户**，两个页面都把全量用户拉进浏览器内存做搜索、计数与假分页！ | **二合一收口为唯一「组织与成员工作台」**（`/system/organization`）：左侧高密度部门树（带服务端统计人数与日历标签，支持右键/抽屉维护部门），右侧服务端真实分页成员表（`GET /system/users` XML 分页带出部门名、岗位名、角色标签），点击成员滑出抽屉完成编辑、调岗、角色授权与密码重置；**彻底删除 `OrgStructurePage.tsx` 与 `OrgStructure.tsx`** |
| **4. 角色、互斥规则与菜单权限** | `SysMenuController` 的 `/list` 与 `/treeselect` 代码 **100% 相同**（都返回扁平全表 `List<SysMenu>`，不建树且忽略 `userId`）；`RoleList.tsx` 挂载即并发拉 4 个全表接口并在前端 JS 递归拼菜单树和部门树 | 1. 菜单管理页调 `GET /system/menus/tree` 由后端直接输出结构化树 VO；<br/>2. 角色管理页采用「左角色列表 + 右侧权限矩阵/数据范围/角色互斥 Tab」同屏工作台，点选角色按需调 `GET /system/roles/{roleId}/workspace` 一次返回角色详情与勾选树状态 |
| **5. 数据字典与变更审批** | `SysDictTypeServiceImpl.selectDictTypeAll()` 硬编码 `status = '0'`，导致字典管理页筛选“停用”永远为空，**一旦把某字典停用，该字典立刻从管理后台人间蒸发无法再启用**！`SysDictDataController` 与 `SysDictTypeController` 存在 100% 重复的版本回滚接口；`SysDictHelper` Redis 缓存未隔离 `tenantId`，且滥用 UI 样式列 `list_class`/`css_class` 存个税税率和速算扣除数！ | 1. 修复字典类型 XML 分页查询（支持查全部/正常/停用状态），删除 `SysDictDataController` 上重复的版本接口；<br/>2. 字典缓存键改为 `tenant:{tenantId}:dict:{dictType}`；废除用字典样式列存个税参数的黑魔法（HR 已有独立 `hr_tax_slab` 税率表）；<br/>3. 页面改造为左字典类型表 + 右字典项与版本历史抽屉，审批列表消除 N+1 逐条拉详情 |
| **6. 参数配置与业务规则中心** | `BusinessRuleController` 中 `PUT /system/rules` 静默转发给 `createDraft`，与 `POST /system/rules/draft` 重复；后端为同一张 `sys_business_rule` 表建了 **6 个重复的 `Inner*RuleController` + 6 个 BridgeService**，且管理端存大写模块名 `OA/HR`，`ConsumableRuleBridgeService`/`HrRuleBridgeService` 却查小写 `"oa"/"hr"` 且漏判 `enabled=1`，导致规则形同虚设！ | 1. 统一模块枚举大写 `SYSTEM/WORKFLOW/OA/HR/CRM` 并强制校验 `enabled = 1`；<br/>2. **砍掉 6 个碎片 `Inner*RuleController`**，收口为唯一通用内部接口 `POST /inner/auth/rules/evaluate`（按 `ruleCode` + 上下文计算命中并返回结构化告警/阻断结果） |
| **7. 统一消息中心与通知公告** | **双套通知体系分裂**：顶部铃铛 `UnifiedMessageBell.tsx` 同时发 3 个请求拉 `/oa/announcement/published`、`/auth/system/message/mine/unread-count`（单次轮询跑 6 条 `SELECT COUNT(*)`！）、`/auth/system/message/mine` 并在前端 JS 去重；前端同时存在 `AnnouncementPage.tsx` 与 `system/message/Mine.tsx` 及兼容层 `notice.ts`；后端 `MessageRecordService.statistics()` 把整租户所有历史发送记录全表拉入 JVM 内存流式遍历 7 次（直接 OOM 隐患）！ | 1. 公告发布统一写入消息中心站内投递流，顶部消息抽屉仅调 **1 个** `GET /system/messages/inbox/summary`（SQL 单条分组聚合未读数 + 最新 10 条消息/公告）；<br/>2. **删除兼容层 `src/services/api/notice.ts`**，个人消息与必读公告收口至统一「消息与公告中心」；<br/>3. 消息发送记录页列表与统计合并由 XML `SUM(CASE WHEN ...)` 聚合输出，严禁全表拉入 JVM 内存 |
| **8. 分布式定时任务平台** | `JobIndexPage` 每次提交保存前先发 `POST /system/job/validate-schedule` 预校验，紧接着 `POST/PUT /system/job` 后端又重复跑一遍相同校验；`JobPlatformService` 内散落 33 处 Wrapper 含 `.last("FOR UPDATE")` | 合并任务列表与执行日志为统一「调度中心」（任务列表点击直接滑出执行日志与下次触发时间预览抽屉）；所有悲观锁抢占与状态流转 SQL 100% 移入 `SysJobMapper.xml` |
| **9. 公共节假日日历** | 前端 `holiday.ts` 写 `while` 循环分页（`pageSize=200`）拉全量日历；`HolidayDatePage` 进页面发 3 个请求，还在前端 JS 重新实现了一遍后端的工作日/调休覆盖算法；`SysHolidayController` (`/query/*`) 与 `HolidayInnerController` (`/inner/holiday/*`) 6 个接口重复 | 1. 收口为单一「节假日日历工作台」（左侧日历列表 + 右侧 FullCalendar 年度月历格子，单接口 `GET /system/holidays/calendars/{id}/year-view?year=2026` 一次返回后端算好的全年每日类型与覆盖标记，前端零重复算法）；<br/>2. 删除外部多余的 `/query/*` 重复端点 |
| **10. 文件存储、签名下载预览、通用导入与打印** | 3 个 Controller 共用 `/system/file`；每次预览或下载单个文件都要走 **2 步串行请求**（先 POST 换 60s 票据 → 再 GET 拉流）；`FileList.tsx` 每次操作分调 `/list` + `/storage/summary`；通用导入页 `Import.tsx` 打开下拉框竟向 **`auth/hr/crm/oa` 4 个微服务并发发 4 个请求**拼业务类型，且每 2.5 秒轮询列表 | 1. 文件列表 `GET /system/files` 单接口附带当前租户存储配额摘要；预览/下载整合为 `GET /system/files/{fileId}/signed-url?disposition=inline\|attachment` 直接返回带 HMAC 签名的直链 URL（`<img>`/PDF 预览器直接加载）；<br/>2. 各服务启动或配置统一注册导入类型至字典/配置表，`Import.tsx` 仅调 **1 个** `GET /system/imports/workspace`；<br/>3. 打印模板统一 Freemarker 安全沙箱渲染 |
| **11. 受限自助 BI 报表与仪表盘** | `ReportQueryController` 硬编码 9 个一模一样的 `/dataset/{CODE}/query` 方法 + 1 个必抛 404 的兜底方法；**`ReportDashboardPage.tsx` 存在灾难级 61 请求风暴**：打开仪表盘一片空白不自动加载，点“查询全部”触发 `1 + K×GET /chart/{id} + K×POST /dataset/{code}/query`（30 张图 = **61 个 HTTP 请求**）！ | 1. `ReportQueryController` 收敛为单一动态路由 `POST /system/reports/datasets/{datasetCode}/query`（白名单枚举校验）；<br/>2. **新增仪表盘批量渲染聚合接口 `POST /system/reports/dashboards/{id}/render`**：后端一次性读取仪表盘布局与全部关联图表定义，利用虚拟线程/线程池并行查询各数据集，**单接口 1 次返回所有图表的配置与计算结果数据**，进入页面自动首屏渲染！ |
| **12. 代码生成器** | 存在两个同名混淆功能：根目录 `CodeGeneration.tsx`（`/code` 菜单 604，读取流程图展示硬编码假 Java/SQL 字符串的早期 Demo，含 10KB 死样本 `code-generation-samples.ts`）与 `system/codegen/Index.tsx`（`/codegen` 菜单 1330，真实数据库表生成器，但用 Velocity + JNA 锁目录 + JVM 内存分页 + 字段逐行 N+1 插入） | 1. **彻底删除假 Demo `src/pages/CodeGeneration.tsx`、`src/pages/CodeGeneration/`、`SourceCodeViewer.tsx` 及菜单 604**；<br/>2. 唯一保留并重做表结构代码生成器（`/system/codegen`），模板升级为符合最新 **纯 Entity + 强类型 DTO/VO + 100% XML Mapper + `ui-vault` 标准前端页面** 的 Freemarker 模板，数据库层分页并批量插入列元数据，彻底移除 JNA |
| **13. OAuth2 授权与企业 IM 集成** | `OauthClientPage` 旋转密钥竟然在浏览器前端 JS 用 `crypto.getRandomValues` 生成明文传给后端，创建时却由后端生成！IM 拆成 **11 个细碎 Controller**，打开个人绑定页 `ImBindingMinePage` 串行发 3 个 GET（`/mine` → `/identity` → `/pending`），绑定要跳 4 步 | 1. OAuth2 客户端密钥生成与轮换 100% 收归后端 CSPRNG 生成并仅单次弹窗回显明文；<br/>2. 11 个 IM Controller 收口为 3 个（`ImConfigController`、`ImAccountBindingController`、`ImOrgSyncController`），个人绑定状态合并进个人中心安全 Tab 单接口返回 |
| **14. 安全治理、日志审计与系统监控** | 1. **网关黑名单完全失效**：`BlacklistFilter`(`order=-175`) 在 `AuthFilter`(`order=-100`) 之前执行，去读客户端根本不会传的 `X-User-Id`！`DynamicRateLimitFilter`(`order=-150`) 也在鉴权前读未验签的 `X-Tenant-Id`；<br/>2. **网关死路由**：`application.yml` 中 `/auth/**` 写在 `/auth/login` 等 4 条限流路由前面，导致后 4 条路由和 `RateLimitConfig` 100% 永远不会命中；<br/>3. **高危安全泄露**：`CacheMonitorController` 执行阻塞 `redisTemplate.keys("*")` 且跨租户暴露会话密钥；`SysOnlineUserController` 把在线用户的**明文活跃 `token`** 直接返回给前端！`SysIpAclController` 发布规则时清空全局 Redis Hash 覆盖掉其他租户规则；<br/>4. 日志分裂：`SysLogController` 与 `ObservabilityController` 共抢 `/system/log`；登录日志去 `sys_log` 搜 `uri='/login'` 漏掉 TOTP/IM/门户登录，而专用表 `sys_user_login_history` 闲置；前端 `AuditEventPage`（调 OA）与 `AuditLogPage`（调 Auth）重复 | 1. **修正网关过滤器顺序与非阻塞化**：`TenantWebFilter` → `IpAclFilter`(Reactive) → `AuthFilter`(order `-100`，解析 Token/Cookie 注入可信 `X-User-Id`/`X-Tenant-Id`) → `BlacklistFilter`(order `-90`) → `DynamicRateLimitFilter`(order `-80`)；清理网关 `application.yml` 死路由与 `RateLimitConfig`；<br/>2. **封堵安全漏洞**：在线用户列表仅返回脱敏 `sessionId` 哈希标识（严禁回传明文 `token`）；缓存监控改用非阻塞 `SCAN` 且严格限定当前租户前缀（敏感键掩码）；IP 黑白名单与限流按 `tenantId:ruleId` 增量更新 Redis；<br/>3. 登录日志统一读写 `sys_user_login_history`（覆盖密码/TOTP/IM/Portal 全渠道）；合并审计与可观测工作台，移除返回 `410 GONE` 的废弃删除接口及前端死方法 |

---

## 2. 后端反模式与架构违规清理详单

### 2.1 叠加/重复 Controller 与接口合并清单（`cloudflow-auth` & `common`）

| 现状分散/重复 Controller 与路径 | 违规问题 | 重构后唯一标准 Controller 与接口 |
| --- | --- | --- |
| `AuthController` (`/tenant/options`, `/login`, `/info`, `/getRouters`) + `CaptchaController` + `LegalAgreementController` (`/legal/release/active`) + `TotpController` (`/profile/totp/status`) | 登录首屏与个人中心碎成 8+ 个串行小接口，且大量返回 `DynamicMapVO` | `AuthSessionController`：`GET /auth/bootstrap`、`POST /auth/captcha/slider`、`POST /auth/session/login`、`POST /auth/session/totp-verify`、`POST /auth/session/logout`、`GET /auth/session/me`（含 TOTP 状态） |
| `SysUserController` (`/system/user/list` 全表不分页, `/options`, `/batch`) + `SysDeptController` + `SysPostController` (`/list`, `/optionselect`) | 全表不分页拉用户、控制器内直注入 4 个 Mapper 拼 Wrapper | `SysOrganizationController`（部门树+编制计数 `GET /system/depts/tree`）、`SysUserController`（严格 XML 分页 `GET /system/users` + 轻量选择器 `GET /system/users/options`）、`SysPostController` |
| `SysMenuController` (`/list` 与 `/treeselect` 100% 相同代码) | 假树接口返回扁平全表 Entity | `SysMenuController`：`GET /system/menus/tree`（唯一树结构 `List<SysMenuTreeVO>`）+ CRUD |
| `SysDictTypeController` + `SysDictDataController`（两边重复暴露 `/version/*` 与 `/rollback`） | 版本回滚接口完全重复；`selectDictTypeAll` 硬编码 `status='0'` | 合并版本管理至 `SysDictController`（`/system/dicts/types`、`/system/dicts/items`、`/system/dicts/{dictType}/versions`），删除重复端点 |
| `SysTenantController` (`/list` + `/statistics` + `/{id}/check` + `/storage/refresh`) + `SysFileController` (`/storage/summary` + `/storage/refresh`) | 租户配额统计拆成多个补丁接口，前端翻一页请求两次 | `SysTenantController`：`GET /system/tenants`（分页行直接内含 `SysTenantQuotaSummaryVO`） |
| `BusinessRuleController` (`PUT` 与 `POST /draft` 重复) + **6 个 `Inner*RuleController`**（`ConsumableRuleInner`、`CrmRuleInner`、`HrLeaveRuleInner`、`HrRuleInner`、`ProjectRuleInner`、`HrAdvanceRuleInner`） | 同一张规则表造了 6 套内部 Controller 与 Bridge，大小写不一致导致查不到规则 | 外部保留 `SysBusinessRuleController`（移除未用 `POST /add`、`DELETE` 及重复 `PUT`）；内部 **6 合 1** 为 `InnerBusinessRuleController`（`POST /inner/auth/rules/evaluate`） |
| `SysMessageChannelController` + `SysMessageTemplateController` + `SysMessageRecordController` (`/list` + 内存全表 `/statistics`) + `SysMessageDeliveryController` + `SysMessageMineController` (`/mine` + 6次 count 的 `/unread-count`) + `SysMessageSubscribeController` | 统计拆接口且全表内存流式计算；铃铛连发 3 接口 | 后台管理合并为 `SysMessageAdminController`（记录分页自带 SQL 聚合统计摘要）；个人端合并为 `SysMessageInboxController`（`GET /system/messages/inbox`、`GET /system/messages/inbox/summary`、`PUT /system/messages/inbox/read`） |
| `SysFileController` + `FileDownloadController` + `FilePreviewController`（3 个类共用 `@RequestMapping("/system/file")`）+ `PortalFileController` + `PortalUploadController`（2 个类共用 `/portal/file`）+ 5 个 `Inner*FileController` | 同路径前缀拆 3 个 Controller；两步换票下载啰嗦 | 外部统一为 `SysFileController`（`/system/files`：分页含配额摘要、上传、单步签名 URL `GET /{fileId}/signed-url`、删除）；门户统一为 `PortalFileController`；内部统一为单一 `InnerFileController` |
| `ReportDefinitionController` + `ReportQueryController`（硬编码 9 个 `/dataset/XXX/query` 方法） | 每加一个数据集就要改 Controller 加方法；仪表盘 61 请求风暴 | `SysReportController`：定义 CRUD + 动态白名单 `POST /system/reports/datasets/{code}/query` + **批量并发渲染 `POST /system/reports/dashboards/{id}/render`** |
| **11 个 IM Controller**（`ImBindingController`、`ImBindingManagementController`、`ImConfigController`、`ImLoginController`、`ImSyncController`、`ImSyncExecutionController`、`ImTodoManagementController`、`ImWebhookController` 及 3 个 Inner） | 极度碎片化，且手工读 `HttpServletRequest.getInputStream()` 解析 JSON | 收口为 **4 个标准 Controller**：`ImConfigController`、`ImBindingController`、`ImSyncController`、`InnerImTodoController`，全部采用 `@RequestBody @Valid` 标准 DTO |
| `SysLogController` + `ObservabilityController`（共用 `/system/log`）+ `SysLoginLogController` + `SysAuditLogController` | 路径冲突、返回 `410 GONE` 僵尸删除接口、登录日志查错表 | 拆清路径：`SysOperationLogController` (`/system/logs/operations`)、`SysLoginLogController` (`/system/logs/logins`，读 `sys_user_login_history`)、`SysAuditLogController` (`/system/logs/audits`)、`SysObservabilityController` (`/system/observability/*`)；物理删除所有 `410 GONE` 方法 |

### 2.2 会话存储、SQL 归位与强类型 DTO/Entity/VO 改造清单

1. **消灭 Redis 会话 `Map<String, Object>` 弱类型存储**：
   - 将 `com.cloudflow.common.security.core.TokenService` 中存入 Redis 的 `Map<String, Object>` 替换为强类型不可变会话模型 `LoginSessionPrincipal`（明确定义 `Long userId`, `Long tenantId`, `Long deptId`, `String username`, `String nickName`, `Set<String> roleKeys`, `Integer dataScope`），彻底删除 `AuthFilter`、`UserContextInterceptor`、`OnlineUserServiceImpl` 中 `getOrDefault("userName", get("username"))` 等防御性双键兼容代码！
   - 物理删除 `com.cloudflow.common.core.web.MapConverters` 与 `com.cloudflow.auth.domain.vo.DynamicMapVO`。
2. **补齐 `cloudflow-auth` 缺失的 44 个 XML Mapper 并清空 Controller/Service 层 SQL**：
   - 必须移除 `SysPrintTemplateMapper.java` 的 3 条 `@Select/@Update` 注解 SQL 及 `HolidayResolverMapper.java` 的 `default` 查询方法，全部迁入对应 `.xml`。
   - 严禁以下 12 个 Controller 直接注入 `*Mapper` 查库，全部下沉至 Service + XML：`AuthController`、`RemoteAuthController`、`SysConfigController`、`SysDeptController`、`SysPostController`、`SysTenantController`、`InnerMessageDeliveryController`、`SysAuditLogController`、`SysDictDataController`、`SysLogController`、`SysLoginLogController`、`PortalAuthController`。
   - 为 `SysUser`、`SysRole`、`SysMenu`、`SysDept`、`SysPost`、`SysDictType`、`SysDictData`、`SysConfig`、`SysTenant`、`BusinessRule`、`SysJob`、`HolidayCalendar`、`SysMessageTemplate`、`SysPrintTemplate`、`SysFile`、`SysFileConfig`、`ImportTask`、`SysLogEntity`、`SysAuditLogEntity` 等 **30 个直接裸露在 Controller 的 Entity** 建立严格分离的 `*QueryDTO`、`*CreateDTO`/`*UpdateDTO` 与 `*VO`。

---

## 3. 前端页面去重、合并与单接口驱动映射表

| 原页面路径（现状） | 处置动作 | 重构后标准路径（`ui-vault` 新版） | 绑定的唯一首屏/核心后端接口 |
| --- | --- | --- | --- |
| `pages/AuthPage.tsx` + `Login.tsx` + `Register.tsx` + `auth-page.css` (52KB!) | **重写合并，删私有 CSS 与两个 1 行重导出文件** | `pages/auth/LoginPage.tsx` | `GET /auth/bootstrap` + `POST /auth/session/login` |
| `pages/ProfilePage.tsx` + `ProfileTotpCard.tsx` + `ImBindingMinePage.tsx` + `OauthGrantMinePage.tsx` + 2 个私有 CSS | **4 页合 1**（个人中心：基本资料 / 安全与双因素 TOTP / 企业微信绑定 / 第三方授权 Tabs） | `pages/workplace/ProfilePage.tsx` | `GET /auth/profile/workspace` |
| `pages/OrgStructurePage.tsx` + `components/OrgStructure.tsx` (67KB) + `pages/system/UserList.tsx` + `PostList.tsx` | **3 页合 1**（组织与成员工作台：左部门树 + 右成员分页表 + 岗位管理 Tab），**删除 `OrgStructure*`** | `pages/system/organization/OrganizationUsersPage.tsx` | `GET /system/depts/tree` + `GET /system/users`（服务端分页） |
| `pages/system/RoleList.tsx` + `RoleList.css` | **重做并删 CSS**（左角色列表 + 右权限树/数据范围/互斥规则同屏面板） | `pages/system/access/RolePermissionPage.tsx` | `GET /system/roles` + `GET /system/roles/{id}/workspace` |
| `pages/system/MenuList.tsx` + `MenuList.css` | **重做并删 CSS**（树形折叠表格 `grouped-table` + 抽屉编辑） | `pages/system/access/MenuManagePage.tsx` | `GET /system/menus/tree` |
| `pages/admin/DictPage.tsx` + `ConfigList.tsx` + `BusinessRulePage.tsx` | 归入 `pages/system/config/`，修复停用字典消失 Bug | `DictManagePage.tsx`、`ParamConfigPage.tsx`、`BusinessRulePage.tsx` | `GET /system/dicts/types`、`GET /system/configs`、`GET /system/rules` |
| `pages/system/TenantList.tsx` + `TenantPackagePage.tsx` + `DataSourcePage.tsx` + 3 个 CSS | 收口为「多租户与数据源治理」（列表单接口含配额统计） | `pages/system/tenant/TenantManagePage.tsx`、`TenantPackagePage.tsx`、`DataSourcePage.tsx` | `GET /system/tenants`、`GET /system/tenant-packages` |
| `pages/AnnouncementPage.tsx` + `pages/system/message/{Mine,Subscribe,Channel,Template,Record}.tsx` + `UnifiedMessageBell.tsx` | **砍掉 `notice.ts`**；用户侧合并为「我的消息与公告」（含订阅偏好抽屉）；管理侧合并为「消息平台管理」（渠道/模板/发送记录 3 Tabs） | `pages/workplace/MessageInboxPage.tsx`、`pages/system/message/MessageAdminPage.tsx` | `GET /system/messages/inbox`、`GET /system/messages/records`（含 SQL 统计） |
| `pages/system/job/{Index,Log}.tsx` | **2 页合 1**（任务列表 + 右侧执行日志抽屉） | `pages/system/job/JobSchedulePage.tsx` | `GET /system/jobs` + `GET /system/jobs/{id}/logs` |
| `pages/system/holiday/{Calendar,Date}.tsx` | **2 页合 1**（左日历列表 + 右年度月历视图） | `pages/system/holiday/HolidayCalendarPage.tsx` | `GET /system/holidays/calendars/{id}/year-view` |
| `pages/system/{FileList,FileConfig,Import}.tsx` + `system/print/Template.tsx` | 收口至 `pages/system/storage/`，消除跨 4 服务拉导入下拉框 | `FileManagePage.tsx`、`ImportCenterPage.tsx`、`PrintTemplatePage.tsx` | `GET /system/files`、`GET /system/imports/workspace`、`GET /system/print-templates` |
| `pages/ReportChartPage.tsx` + `ReportDashboardPage.tsx` | 合并至 `pages/system/bi/`，**仪表盘打开即单接口批量并发出图（61 请求→1 请求）** | `BiDashboardPage.tsx`（内嵌图表库管理抽屉/视图） | `POST /system/reports/dashboards/{id}/render` |
| `pages/CodeGeneration.tsx` + `pages/CodeGeneration/*` + `pages/system/codegen/Index.tsx` | **彻底删除假 Demo `CodeGeneration.tsx` 及样本目录**；升级唯一表结构代码生成器 | `pages/system/codegen/CodegenPage.tsx` | `GET /system/codegen/tables` |
| `pages/system/{OauthClientPage,PortalUserPage,ImConfigPage,ImBindingPage,ImSyncPage}.tsx` | 收口为「开放集成中心」（企微集成 3 合 1 Tab 页 / OAuth2 客户端 / 客户门户账号） | `pages/system/integration/{ImIntegrationPage,OauthClientPage,PortalAccountPage}.tsx` | `GET /system/im/workspace`、`GET /system/oauth-clients`、`GET /system/portal-users` |
| `pages/system/{OperationLogPage,LoginLogPage,AuditLogPage,AuditEventPage,Observability,CacheMonitor,OnlineUserPage,IpAclPage,UserBlacklistPage,ApiRateLimitPage}.tsx` | **10 个零散页收口为 3 个高密度中心**：① 日志审计中心（操作/登录/高危审计 Tabs）；② 安全访问控制（在线会话/IP 访问控制/黑名单/动态限流 Tabs）；③ 接口可观测与缓存监控 | `pages/system/security/{LogAuditCenterPage,AccessControlPage,ObservabilityPage}.tsx` | 对应各 Tab 单一标准 `PageResult<VO>` 接口 |
