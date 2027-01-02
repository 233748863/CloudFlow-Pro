# 移动端全面适配与多端交付 V2 演进 PRD

> 文档编号：`PRD-V2-07` ｜ 版本：`v2.0`（2027-01-02 已评审定稿）  
> 覆盖条目：`V2-MOB-01` ~ `V2-MOB-06`  
> 文档替代关系：正式替代写于 2026-08-31 的旧版 [G1-INT-03-移动端适配-PRD.md](../prd/G1-INT-03-移动端适配-PRD.md)（该旧版基于重构前 153 页旧组件体系，已不适用于当前架构）  
> 归属范围：前端 `cloudflow-frontend`（`ui-vault` 移动适配、PWA、`src-tauri/` 移动打包壳）+ `cloudflow-service-hr`（打卡围栏风控策略与打卡方式收口）+ `cloudflow-auth`（企业 IM 深链与独立 App 推送设备登记）  
> 交付定位：**私有化多租户企业办公全场景移动化** —— 一套 React 19 + `ui-vault` 移动代码同源双形态交付：第一阶段交付免下载的手机网页端（H5 / PWA，兼容微信、企业微信、钉钉、飞书与手机浏览器），第二阶段基于同一套移动页面代码通过 Tauri 2.0 封装独立 Android / iOS App。

---

## 1. 现状实测基线与已拍板业务边界

### 1.1 现版仓库真实基线（2027-01-02 实测）

2026-12 下旬全站已完成 `ui-vault`（`kobra` + `affectui`）架构重构、流程审批推倒重做及 V2 Wave 1 落地，真实基线与旧版 PRD 存在显著差异：

| 维度 | 现版真实状态 | 对新版移动端设计的影响 |
| --- | --- | --- |
| 前端页面规模 | `src/pages/**` 共 **98 个 TSX 文件**（含 5 个外部客户门户页与组件切片），统一由 `src/app/router.tsx` 挂载在 `AppShell` 下 | 全部路由与权限守卫已收口，移动端沿用同一套路由与 `RouteGuard`，不维护第二套路由表 |
| 组件体系 | 旧版 `side-nav` / `table` / `BaseDialog` / `SelectorShell` / `Mobile*` 已在 12 月重构中整体下线，现由 `AppShell.tsx`、`DataTablePro.tsx`、`crm-table.tsx`、`DetailDrawer.tsx`、`UnifiedOrgPicker.tsx`、`BusinessEntityPicker.tsx`、`ApprovalDrawer.tsx`、`FormSchemaRenderer.tsx`、`SignaturePadModal.tsx`、`StandardChart.tsx` 统一承载 | 移动端必须直接增强新版 `patterns/` 与 `ui/` 公共组件，严禁再引入旧组件名或第三套独立移动组件库 |
| 留存移动基建 | 仍保留 `hooks/useBreakpoint.ts`、`usePullToRefresh.ts`、`useGestures.ts`、`useKeyboardHeight.ts`、`useOffline.ts`、`utils/device.ts`、`utils/attendanceCheckin.ts`、`utils/mobileSnapshots.ts`、`mobile/pages/MobileOfflineWorkspace.tsx`、`vite-plugin-pwa` 1.2.0 | 上述基建多数处于“代码存在但业务页未接入”状态（仅 `MobileOfflineWorkspace` 被 `AuthContext` 引用、`AppShell` 仅保留左上角汉堡抽屉按钮），本期直接盘活并贯通 |
| 考勤打卡现状 | 后端 `hr_attendance_rule.config_json.geofence` 已实现球面距离围栏计算，`hr_attendance_checkin` 已有 `latitude`/`longitude`/`location_valid_flag`/`photo_file_id`；前端 `HrEssCenterPage.tsx` 自助打卡仅手填地点与传图，且传 `checkMethod: 'WEB'` 与后端合法白名单 `APP/FACE/CARD/WIFI/GPS/MANUAL` 冲突 | 本期同步修复 `checkMethod` 协议对齐，接入真实定位获取、围栏校验展示及**租户可配围栏风控开关** |
| 桌面与 App 壳 | `src-tauri/` 已采用 Tauri 2.0（`@tauri-apps/api ^2.0.0`），已含 `icons/android`、`icons/ios` 图标资产及 `src/services/desktopConfig.ts` 动态接口地址加载机制 | 第二阶段独立 App 无需另写原生界面，直接扩展 `src-tauri/` 移动构建与扫码配置私有服务器地址能力 |

### 1.2 用户已拍板的核心业务边界

1. **业务覆盖范围**：覆盖全部 **4 大内部员工与管理层业务域**（员工日常高频、外勤与客服协同、行政与员工自助、管理层与重度场景），精确映射至第 3 节清单。
2. **打卡定位与防作弊风控**：采用**客户（租户）后台可配策略开关**——默认宽松模式（超围栏或定位被拒时允许打卡，但标记异常供人事复核）；严格客户可在考勤规则中切换为“要求外勤说明+拍照”或“强制禁止围栏外打卡”。
3. **离线能力与未适配页面策略**：
   - 离线维持**只读摘要**模式：断网可查看 24 小时内缓存的工作台与待办只读快照（断网不恢复登录身份，联网重新校验）；
   - 未适配的电脑端复杂配置页展示引导提示页，**不硬拦截**，提供“仍要继续”按钮允许应急横向滚动浏览。
4. **载体与交付节奏**：**手机网页端（H5 / PWA，兼容微信/企业微信/钉钉/飞书/浏览器）与独立 App（Tauri 2.0）同期纳入本 PRD，分阶段交付**（Phase 1 先交付全场景手机网页端 + 企业 IM 联动；Phase 2 复用同一套移动页面交付独立 Android / iOS App）。

### 1.3 明确不做清单（Non-Goals）

| 排除项 | 原因与边界说明 |
| --- | --- |
| 外部客户门户移动版（`/portal/:tenantCode/**`） | 本期聚焦企业内部员工与管理层移动办公，客户门户暂不纳入本轮验收范围 |
| 微信小程序 | 私有化部署下受微信单主体 200 个已备案加密公网域名上限、本地缓存 10 MB 上限、企业办公类无长期订阅强推送限制，不作为交付载体 |
| 全部 98 页强制移动化改造 | 系统配置、权限菜单、流程/表单画布设计器、代码生成、自动化编排、算薪批处理等管理页按未适配引导处理 |
| 离线写库与断网补传 | 审批流、考勤判定、费用预算均依赖服务端强一致与乐观锁，本期不做断网填报队列补传 |
| 浏览器自研语音转文字按钮 | 手机系统原生输入法均内置高准确率语音输入，不引入兼容性差的 `SpeechRecognition` 浏览器接口 |

### 1.4 核心术语操作级定义

- **H5** = 通过手机浏览器、微信或企业微信/钉钉/飞书内置浏览器直接打开的移动网页形态，员工免下载安装。
- **PWA（Progressive Web App）** = 通过浏览器“添加到主屏幕”生成桌面图标、具备全屏体验与本地离线资源缓存的网页应用形态。
- **企业 IM** = 企业微信、钉钉、飞书等企业即时通讯协作平台，用于私有化环境下的免登工作台入口与审批/工单即时消息卡片推送。
- **Tauri 移动壳** = 基于仓库既有 Tauri 2.0 工程，将同一套前端移动页面封装为 Android 安装包（APK）与 iOS 应用，并桥接原生定位、相机、本地通知与私有服务器地址配置的运行容器。
- **围栏风控策略（`outsidePolicy`）** = 租户在考勤规则中配置的围栏外/无定位处理模式，包含异常放行、外勤说明放行与强制禁止三种行为。

---

## 2. 同源多端架构与分阶段交付路线

```mermaid
flowchart TB
    CODE["单一 React 19 + ui-vault 移动代码底座<br/>(共享路由 / 权限守卫 / BFF 接口 / 亮暗主题)"]

    subgraph P1["Phase 1：免下载移动网页与企业 IM 交付"]
        H5["手机浏览器 / PWA 主屏安装<br/>(内网与公网私有服务器直连)"]
        IM["企业微信 / 钉钉 / 飞书工作台内嵌<br/>(免登入口 + 聊天窗即时强推送卡片 + 深链直达)"]
    end

    subgraph P2["Phase 2：独立手机 App 交付"]
        TAURI["Tauri 2.0 Android / iOS 通用壳<br/>(首次扫码配置私有服务器地址 + 原生权限 + 强推送)"]
    end

    BACKEND["客户私有化 CloudFlow Pro 网关与微服务<br/>(Gateway / Auth / Workflow / OA / CRM / HR)"]

    CODE --> H5
    CODE --> IM
    CODE --> TAURI
    H5 --> BACKEND
    IM --> BACKEND
    TAURI --> BACKEND
```

### 2.1 双形态复用的三条硬约束

1. **一套业务代码**：所有业务页面、状态管理、表单渲染、图表和审批交互 100% 维护在 `cloudflow-frontend/src/`，禁止为独立 App 复制业务页面目录。
2. **两套判断严格分离**（沿用已定架构边界并设为 Code Review 阻断项）：
   - **视口宽度**（`useBreakpoint()`：`mobile < 640px`、`tablet 640~1023px`、`desktop >= 1024px`）仅用于布局形态切换（底部导航、表格转卡片、全屏抽屉、单列表单）；
   - **运行环境检测**（`utils/device.ts` 的 `isMobileDevice()` 与 `services/desktopConfig.ts` 的 `isTauriRuntime()` / 移动原生运行时标识）仅用于设备能力与引导策略（启用原生定位/相机、展示未适配引导页、切出服务器配置页）。
3. **桌面端零回归**：所有移动端样式均通过视口断点或条件容器施加，不得破坏 `>= 1024px` 桌面工作台与现有 Tauri Windows 桌面端布局。

---

## 3. 全站 98 页移动覆盖边界矩阵

### 3.1 本期必须适配的 4 大业务域（20 个核心页面入口）

| 业务域 | 场景 | 对应现版页面组件 | 主要路由（`router.tsx`） | 移动端交互重点 |
| --- | --- | --- | --- | --- |
| **一、员工日常高频** | 1. 工作台首页 | `WorkplacePage` | `/`、`/dashboard` | 关键指标 2 列卡片、待办/日程快捷卡片、一键打卡与发起审批入口 |
| | 2. 待办审批与发起 | `ApprovalCenterPage`、`LaunchCatalogPage` | `/workflow/tasks`、`/tasks`、`/my-apps`、`/workflow/drafts`、`/workflow/launch`、`/workflow/task/:taskId` | 卡片流 + 筛选抽屉、全屏审批抽屉、`FormSchemaRenderer` 单列化、`SignaturePadModal` 横竖屏触控签批、底部吸顶审批动作条 |
| | 3. 手机定位打卡 | 独立移动打卡页（新建 `HrMobileCheckinPage`）+ 增强 `HrEssCenterPage` | `/hr/mobile-checkin`（新增）、`/hr/ess` | 实时定位、围栏距离/状态展示、租户策略判定、相机拍照压缩上传、当日班次与打卡流水 |
| | 4. 请假/加班/调班/申诉 | `HrAttendanceLeavePage` | `/leave/apply`、`/hr/my/leave`、`/hr/my/overtime`、`/hr/my/shift-requests`、`/hr/attendance-appeals` | 假期余额顶部摘要卡、单列申请表单、附件拍照上传、历史记录卡片列表 |
| | 5. 消息中心与公告 | `MessageInboxPage` | `/message/mine`、`/announcement`、`/message/subscribe` | 分类横向滚动页签、未读红点与一键已读、公告全文自适应排版、点击消息深链直达单据 |
| | 6. 日程与会议 | `ScheduleCalendarPage`、`MeetingCenterPage` | `/schedule`、`/meeting-room`、`/office/my-meetings`、`/office/meeting-minutes` | 日程切为“周条 + 当日时间轴列表”、会议室按时段预约与签到、纪要移动阅读 |
| **二、外勤与客服协同** | 7. CRM 客户与公海 | `CrmCustomerWorkspacePage` | `/crm/customers`、`/crm/customers/:customerId`、`/office/crm/pool` | 客户卡片流（一键拨号/查地址）、全屏 360 详情抽屉、动态自定义字段单列呈现 |
| | 8. 客户跟进与售后工单 | `CrmActivityTicketPage` | `/crm/service`、`/office/crm/activities`、`/office/crm/tickets` | 外勤快速写跟进（拍照+定位备注）、工单会话流回复、状态流转底部操作面板 |
| | 9. 商机与报价跟进 | `CrmOpportunityQuotePage` | `/crm/opportunities`、`/office/crm/quotes` | 商机阶段横向切换列表（替代表格/宽看板）、快速推进阶段、报价单移动查阅 |
| | 10. 企业通讯录 | `EmployeeDirectoryPage` | `/office/contact` | 顶部搜索、部门抽屉筛选、点击手机号/邮箱直接唤起拨号或邮件 |
| **三、行政与员工自助** | 11. 费用报销/付款/出差 | `ExpensePaymentCenterPage` | `/expense/claim`、`/payment/request`、`/office/business-trip` | 拍照传票据、明细子表手风琴式录入、关联审批轨迹查看 |
| | 12. 员工自助中心 | `HrEssCenterPage`、`ProfilePage` | `/hr/ess`、`/profile`、`/workspace/im-bindings` | 工资条密文/明文切换与确认签收、在职/收入证明申请、个人资料与企业 IM 绑定 |
| | 13. 协作知识库查阅 | `KnowledgeBasePage`、`KnowledgeSpaceWorkspace` | `/office/knowledge` | 空间与目录树改为左侧滑出抽屉、正文专注移动阅读（支持表格横向滚动与图片点击放大）、必读确认与评论；块级复杂排版编辑提示桌面端体验更佳 |
| | 14. 行政预约与申领 | `VehicleCenterPage`、`AssetWorkspacePage` | `/admin/vehicle/booking`、`/admin/vehicle/usage`、`/admin/asset` | 用车申请与还车登记、个人名下资产查看与领用/报修发起 |
| **四、管理层与重度场景** | 15. 经营分析 BI 看板 | `BiDashboardPage`、`CrmDashboardPage`、`HrOverviewPage` | `/system/bi`、`/report/dashboard`、`/crm/dashboard`、`/hr/overview` | 多列网格自动降为单列卡片、全局筛选收进顶部筛选抽屉、图例底部折叠、交叉透视表锁定首列并支持横向滑动、点击钻取用全屏抽屉承载 |
| | 16. 合同审阅与电子签 | `ContractCenterPage` | `/office/contracts` | 合同关键条款与履约计划卡片、PDF 预览双指缩放与翻页、移动触控手写签章与盖章确认、审批动作吸底 |
| | 17. 项目进度与工时 | `ProjectWorkspacePage`、`TimesheetCenterPage` | `/office/project`、`/admin/project-wbs`、`/office/project/timesheets` | 项目概览与我的任务列表、状态快切、按日/周快速填报工时（复杂甘特图拖拽提示转电脑端） |

### 3.2 明确不适配页面清单（集中配置维护）

以下页面在 `src/config/mobileUnsupportedRoutes.ts` 集中注册，移动端进入时展示引导页（“该配置功能建议在电脑端使用”），同时保留“返回工作台”和“仍要继续”双按钮：

- **系统治理与安全**：`/system/users`、`/system/dept`、`/system/post`、`/system/roles`、`/system/menus`、`/system/dict`、`/system/config`、`/system/business-rules`、`/system/tenant*`、`/system/data-sources`、`/system/message`（管理后台）、`/system/job*`、`/system/holiday*`、`/system/file*`、`/system/import`、`/system/print/template`、`/system/codegen`、`/system/im*`（管理员配置）、`/system/oauth2-clients`、`/system/portal-users`、`/system/automation`、`/system/webhooks`、`/system/logs*`、`/system/security*`、`/system/observability*`；
- **流程与表单设计器**：`/workflow/designer`、`/workflow/design`、`/workflow/create`、`/workflow/forms`、`/workflow/definitions`、`/workflow/templates`、`/workflow/monitor`；
- **重度后台台账**：HR 组织架构编排（`/hr/people`、`/hr/lifecycle`、`/hr/recruitment`、`/hr/payroll*` 批量算薪、`/hr/performance` 周期配置、`/hr/relations`）、OA 后台管理（`/admin/supplier`、`/office/rfqs`、`/admin/consumable*`、`/admin/seal`、`/admin/license`、`/admin/visitor`、`/admin/duty-schedule`、`/admin/risk-alerts`、`/office/budget`、`/office/invoice`）、CRM 后台（`/crm/leads` 批量派单规则、`/crm/products`、`/crm/receivables`）。

---

## 4. 详细功能需求规范

### 4.1 `V2-MOB-01` 断点策略、新版移动壳与 `ui-vault` 公共组件响应式增强

1. **统一视口断点与布局壳改造（`AppShell.tsx`）**：
   - 接入已有 `useBreakpoint()`，按 `< 640px`（`mobile`）、`640~1023px`（`tablet`）、`>= 1024px`（`desktop`）驱动布局切换；
   - **移动端底部导航栏（`MobileTabBar`）**：固定吸底，适配 iOS 底部安全区 `env(safe-area-inset-bottom)`，设 4 个主入口：
     1. **工作台**（`/`）
     2. **待办**（`/workflow/tasks`，实时绑定待办未读角标）
     3. **消息**（`/message/mine`，实时绑定未读消息角标，权限不足时自动隐藏）
     4. **我的**（`/hr/ess` 或无 ESS 权限时降级为 `/profile`）
   - **移动端精简顶栏（`MobileHeader`）**：二级页面展示「返回按钮 + 居中标题 + 右侧主操作/更多」，一级 Tab 页展示「抽屉菜单按钮 + 当前标题 + 全局搜索按钮」，自动隐藏桌面端面包屑、快捷键提示 `<Kbd>` 与冗长租户切换文字；
   - **侧栏抽屉增强**：复用 `AppShell` 现有左侧 `Sheet` 抽屉承接全部有权限的一级/二级菜单分组、租户切换、亮暗主题切换与退出登录；
   - **平板形态（`640~1023px`）**：保留抽屉式侧栏、不展示底部导航，卡片网格采用 2 列自适应布局，表格允许横向滚动或自动卡片化。
2. **新版移动专用原子组件（全部遵循 `ui-vault` 与 `tokens.css` 语义令牌，零业务私有 CSS）**：
   - `MobileTabBar`：底部 4 Tab 导航，单按钮触控热区 ≥ 44×44px；
   - `MobileHeader`：安全区顶部导航栏；
   - `MobileFilterDrawer`：基于 `ui/sheet`（`side="bottom"`）的底部筛选抽屉，支持重置与确定；
   - `MobileActionSheet`：基于 `ui/sheet`（`side="bottom"`）的底部操作菜单，替代窄屏下的多行行内操作按钮；
   - `MobileListCard`：统一列表行卡片模板（主标题 + 状态徽标 + 最多 4 组键值摘要 + 底部快捷动作）。
   - 下拉刷新、手势滑动、软键盘避让直接接入现有 `usePullToRefresh`、`useGestures`、`useKeyboardHeight`，不重复造轮子。
3. **新版 `patterns/` 与 `ui/` 公共组件响应式增强**：
   - `DataTablePro.tsx` 与 `ui/crm-table.tsx`：新增 `mobileCardRender` 与 `mobileMode?: 'card' | 'scroll'`（默认 `'card'`）；`mobile` 断点下自动渲染为 `MobileListCard` 卡片流，保留多选复选框、行点击与分页简化态（“上一页 / 页码 / 下一页”）；财务明细与透视表显式声明 `mobileMode="scroll"` 并固定首列；
   - `DetailDrawer.tsx` 与 `ui/dialog.tsx`：`mobile` 断点下宽度自动 `w-full max-w-none`，顶部/底部安全区留白，操作栏吸底防软键盘遮挡；
   - `UnifiedOrgPicker.tsx`、`BusinessEntityPicker.tsx`、`ui/multi-select.tsx`：`mobile` 下以全屏弹层展示，内置吸顶搜索框与已选人数底部确认条；
   - `ui/date-time-picker.tsx`：`mobile` 下日期区间改为分步选择（先选开始再选结束），单月视图全宽展示；
   - `ui/tabs.tsx`：`mobile` 下支持横向惯性滑动与当前激活项自动居中滚动；
   - `FormSchemaRenderer.tsx` 与 `FieldControlSwitch.tsx`：`mobile` 下多列 `GRID` 布局自动降为 1 列，动态明细子表自动切为“逐条折叠卡片 + 新增一行”交互，审批流 `ApprovalDrawer.tsx` + `ApprovalActionBar.tsx` 底部吸顶固定主操作按钮（同意/驳回/更多转办加签进 `MobileActionSheet`）。
4. **未适配页面引导门禁（`MobileDesktopGuide.tsx`）**：
   - 仅在 `isMobileDevice() && breakpoint === 'mobile'` 且命中 `mobileUnsupportedRoutes.ts` 时触发；
   - 展示原因说明、“返回工作台”主按钮与“仍要继续”次按钮；用户选择“仍要继续”后按会话维度记住该路由放行（`sessionStorage`），不反复打断。

### 4.2 `V2-MOB-02` 考勤定位打卡与租户可配防作弊风控

1. **后端规则模型与协议对齐（0 新表，兼容存量）**：
   - 扩展 `hr_attendance_rule.config_json.geofence` 结构，新增可选字段（全部向后兼容）：
     ```json
     {
       "geofence": {
         "latitude": 31.230416,
         "longitude": 121.473701,
         "radiusMeters": 300,
         "outsidePolicy": "ALLOW_WITH_FLAG",
         "requirePhotoWhenOutside": false,
         "requirePhotoAlways": false
       }
     }
     ```
   - `outsidePolicy` 三态枚举（租户在「考勤规则配置」页面可视化切换，缺省默认 `ALLOW_WITH_FLAG`）：
     - `ALLOW_WITH_FLAG`（默认宽松）：超出围栏或无法获取定位时允许打卡，服务端写 `location_valid_flag = 0` 并记录原因供人事核查；
     - `REQUIRE_OUTSIDE_REMARK`（外勤受控）：超出围栏或无法获取定位时，须填写外勤原因备注（≥ 4 字）；若 `requirePhotoWhenOutside = true` 须同时附现场照片，满足后放行并标 `location_valid_flag = 0`；不满足则返回明确错误码 `OUTSIDE_REMARK_REQUIRED` / `OUTSIDE_PHOTO_REQUIRED`；
     - `BLOCK`（严格管控）：未获取有效经纬度或距离超过 `radiusMeters` 时直接拒绝打卡，返回明确错误码 `GEOFENCE_BLOCKED`（含实测距离与允许半径），前端引导跳转请假/外勤或考勤申诉页。
   - **存量缺陷修复**：
     - 统一对齐 `HrAttendanceBusinessService` 与 `HrEssCenterPage` 的 `checkMethod` 协议：有 GPS 定位传 `GPS`，Tauri App 传 `APP`，无定位网页端统一映射为 `APP`（或将 `WEB` 纳入合法枚举并在规则 `check_methods` 白名单中受控放行）；
     - 扩展 `GET /hr/ess/attendance/today` 返回当前生效班次的围栏摘要 VO（是否开启围栏、允许半径、当前 `outsidePolicy`、是否要求拍照，不泄露敏感内部规则配置），供打卡页提前给出精准引导。
2. **手机定位打卡交互（`HrMobileCheckinPage` + 增强 `HrEssCenterPage`）**：
   - 新增独立高聚合路由 `/hr/mobile-checkin`（同时在工作台顶部和员工自助页提供一键进入卡片）；
   - 页面展示：当前服务端同步时钟、今日所属班次（含跨夜班次标识）、实时定位状态胶囊（接入 `utils/attendanceCheckin.ts` 的 `locateForAttendance()`）、与围栏中心距离及合规状态（绿标“已在考勤范围内” / 橙标“超出考勤范围 X 米” / 灰标“未获取定位”）；
   - 圆形大尺寸主打卡按钮（上班卡 / 下班卡，≥ 120×120px），防连点幂等（配合后端 `@RepeatSubmit`）；
   - 现场拍照：支持调用手机相机（`<input type="file" accept="image/*" capture="environment" />`，App 端桥接原生相机），前端先校验格式（JPG/PNG/WebP）与大小（≤ 5 MiB，大图自动前端 Canvas 压缩至 ≤ 2 MiB），经 `hrEssApi.uploadAttendancePhoto` 存私有 `sys_file`（仅本人与授权 HR 可看）；
   - 定位被拒/超时降级：绝不白屏或崩溃，清晰提示原因并按 `outsidePolicy` 决定是否允许继续提交。

### 4.3 `V2-MOB-03` 4 大业务域移动页面专项体验规范

1. **审批流与手写签名（`ApprovalCenterPage`、`ApprovalDrawer`、`SignaturePadModal`）**：
   - 审批中心支持“待我处理 / 我发起的 / 抄送我的 / 已处理 / 草稿”横向页签，支持下拉刷新；
   - `SignaturePadModal` 在移动端全屏横/竖屏自适应画布，支持触控防误滚（`touch-action: none`）、清屏重签与矢量 PNG 高清上传；
   - 所有跨模块嵌入式审批单据（报销、请假、合同、采购、报价）在移动详情抽屉内共用同一套 `EmbeddedApprovalTimeline` 与底部吸顶操作栏。
2. **外勤与客服协同（CRM + 通讯录）**：
   - 客户列表与详情展示一键拨号（`tel:`）和快捷写跟进悬浮按钮；
   - 跟进录入支持当前位置文字一键填入、现场多图拍照上传与自定义字段单列渲染；
   - 工单处理在移动端以聊天式会话流展示客户消息与内部私密备注（显著视觉区分防发错），底部固定快捷回复输入框与状态流转按钮。
3. **行政与员工自助（报销 + 工资条 + 知识库）**：
   - 报销申请支持手机直接拍照上传发票/凭证，明细条目折叠卡片展示与实时汇总金额；
   - 员工自助工资条默认金额脱敏掩码（`****`），点眼睛图标切换明文，支持底部“确认签收”；
   - 知识库阅读正文采用单列舒适字号（`15px`、`line-height: 1.7`），目录树收纳于顶部左侧按钮唤出的全高抽屉，支持代码块与宽表格局部横向滚动。
4. **管理层与重度场景（BI 看板 + 合同电子签 + 项目工时）**：
   - BI 看板 `StandardChart` 在 `mobile` 下自动简化图例位置（放底部或折叠）、加大触控提示响应区；全局筛选栏收进吸顶条 + `MobileFilterDrawer`，点击图表下钻或穿透底层明细由全屏 `DetailDrawer` 承接；
   - 合同中心提供 PDF 合同移动预览（复用 `pdfjs-dist`，支持双指/按钮缩放与页码跳转）、待签署坐标锚点高亮定位与触控手写签章；
   - 项目管理在移动端以任务列表与阶段筛选为主（不渲染横向宽甘特拖拽画布，仅在需要排期时提示转电脑端），周工时表按日切换卡片快速录入工时。

### 4.4 `V2-MOB-04` 24 小时只读离线工作台与 PWA 增强

1. **快照写入与严格安全隔离**：
   - 联网打开工作台（`WorkplacePage`）与待办页（`ApprovalCenterPage`）并拉取成功后，自动将脱敏后的只读摘要写入 `mobileSnapshots.ts`（含 `tenantId`、`userId`、`savedAt`）；
   - 严格沿用现版安全边界：离线态仅通过 `AuthContext` 渲染 `MobileOfflineWorkspace`，**不恢复任何登录态或令牌**，禁止任何离线写操作；
   - 快照超过 **24 小时** 自动失效清除；用户主动退出登录、切换租户或换账号登录时强制清空全部快照，杜绝共享设备串号。
2. **PWA 完善（`vite.config.ts` + `PwaUpdatePrompt.tsx`）**：
   - 校验并补齐 Web Manifest（应用名、图标全尺寸、`display: standalone`、主题色适配亮暗模式）；
   - 静态资源与字体启用合理缓存策略，动态业务接口严禁缓存敏感响应到 Service Worker 公共缓存；
   - 新版部署发布后通过 `PwaUpdatePrompt` 提示用户一键刷新更新，避免老缓存白屏。

### 4.5 `V2-MOB-05` 私有化消息强提醒与企业 IM 深链联动

1. **企业 IM 免登与工作台入口（复用 [G4-INT-02-企业IM集成-PRD.md](../prd/G4-INT-02-企业IM集成-PRD.md)）**：
   - 私有化客户在企业微信 / 钉钉 / 飞书配置自建应用主页指向本公司服务器移动地址后，员工点开自动完成 OAuth 免登换取 Sa-Token 会话，免输账号密码；
   - 统一消息中心（`sys_message_*`）推送审批待办、催办、工单指派与风险告警卡片至企业 IM 聊天窗口，卡片附带深链 URL（如 `/workflow/task/{taskId}`、`/office/crm/tickets?id={id}`）；
   - 点击消息卡片免登后直达对应业务单据详情/审批抽屉，处理完毕实时回写未读角标与已办状态。

### 4.6 `V2-MOB-06` 独立手机 App 交付规范（Phase 2 · Tauri 2.0）

1. **私有化服务器动态配置（核心交付能力）**：
   - 扩展现有 `src/services/desktopConfig.ts` 与登录页：独立 App 首次打开无预设服务器时，展示「连接企业服务器」引导页；
   - 支持两种接入方式：① **扫码一键配置**（扫描企业管理员在电脑端「系统参数/移动端接入」生成的标准配置二维码，自动填入 `apiBaseUrl`、`wsBaseUrl` 与默认 `tenantCode`）；② **手动输入服务器地址**（支持 `https://` 与客户内网 `http://` 地址，并提供实时连通性探测与 TLS 证书提示）；
   - 支持保存最近连接过的多套企业环境（如测试服/正式服）并随时切换；切换服务器时强制清理前序会话令牌与离线快照。
2. **原生设备能力桥接**：
   - 通过 Tauri 2.0 官方插件桥接 Android / iOS 原生能力：高精度定位（解决移动浏览器后台切回定位超时）、原生相机拍照与相册选图、二维码扫描（用于扫码连服务器与资产盘点扫码）、生物识别快捷解锁（可选开关）；
   - App 壳内自动屏蔽电脑端 `CustomTitleBar`，启用原生沉浸式状态栏与物理返回键拦截（依次关闭弹层 → 返回上一路由 → 首页二次确认退出）。
3. **独立 App 即时强推送（面向无企业 IM 客户）**：
   - 后端在 `cloudflow-auth` 新增移动设备推送令牌登记表（见 §5.1）与统一消息中心新增 `MOBILE_PUSH` 渠道适配器；
   - App 在线时通过现有 WebSocket（`useWebSocket.ts`）触发原生系统本地通知；退至后台或离线时由服务端按租户所配推送网关（支持对接 APNs + 国内厂商推送/聚合通道）下发系统级强推送，点击通知栏直达对应审批或工单深链；
   - 若私有化客户处于纯物理隔绝内网且无法连外网推送网关，自动降级为“App 前台/保活 WebSocket 通知 + 企业内网 IM 通知”，绝不因外网不可达阻断主业务。
4. **私有化构建与分发规范**：
   - 提供标准 CI / 本地打包脚本，一键产出签名后的 Android APK 与 iOS 安装包；
   - Android 支持客户内网扫码直装 APK 并对接服务端版本检查接口（可选/强制升级提示）；iOS 支持以通用多企业外壳上架 App Store 或通过客户自有苹果企业/自定义分发机制部署。

---

## 5. 数据模型、接口与安全红线

### 5.1 数据模型变化（最小增量原则）

- **Phase 1（手机网页端 + 企业 IM）**：**0 张新建表**。
  - 复用 `hr_attendance_rule.config_json` 扩展 `geofence.outsidePolicy`、`requirePhotoWhenOutside`、`requirePhotoAlways` 字段；
  - 复用现有 `hr_attendance_checkin`（含 `latitude`/`longitude`/`location_valid_flag`/`photo_file_id`）、`sys_file`、`sys_message_*`、`sys_im_*`。
- **Phase 2（独立 App 推送与版本管理）**：在 `01.cloudflow-common.sql` 新增 2 张轻量平台表（严格配备 `tenant_id`、`deleted`、`version` 与 4 项审计列）：
  1. `sys_mobile_device`：登记当前租户下员工的 App 设备标识、平台（`ANDROID`/`IOS`）、推送令牌密文（`push_token_cipher`，加密落库不回显）、App 版本号、最后活跃时间与停用状态；
  2. `sys_mobile_app_release`：维护私有化服务器托管的 App 版本号、强制更新标志、更新日志与安装包 `file_id`（复用 `sys_file` 权限下载）。

### 5.2 关键接口改动清单

| 阶段 | 服务 | 接口 | 说明 |
| --- | --- | --- | --- |
| Phase 1 | `cloudflow-service-hr` | `GET /hr/ess/attendance/today` | 响应 VO 补充 `geofenceSummary`（启用状态、半径、策略枚举、拍照要求），不返回多余规则内部 JSON |
| Phase 1 | `cloudflow-service-hr` | `POST /hr/ess/attendance/checkins` | 校验 `outsidePolicy`（`ALLOW_WITH_FLAG` / `REQUIRE_OUTSIDE_REMARK` / `BLOCK`），修复 `checkMethod` 协议对齐，返回完整打卡结果 VO（含 `locationValidFlag` 与实测距离） |
| Phase 1 | `cloudflow-service-hr` | `PUT /hr/attendance/rules/{id}` | 规则保存校验 `outsidePolicy` 枚举合法性，禁止非法值入库 |
| Phase 2 | `cloudflow-auth` | `POST /auth/mobile/devices/register`、`DELETE /auth/mobile/devices/{deviceId}` | 登录态绑定/解绑 App 设备推送令牌，退出登录强制解绑防止错推他人消息 |
| Phase 2 | `cloudflow-auth` | `GET /auth/mobile/release/latest` | 匿名受限接口，按平台返回当前服务器最新 App 版本信息与更新策略 |

### 5.3 必须遵守的架构与安全红线

1. **Java 后端铁律**：全部 Java 变量显式声明完整泛型真实类型，严禁使用 `var`；`Controller` 出入参严格 `DTO / VO` 隔离，零 `Map<String, Object>` / `R<Object>`；SQL 100% 归位 MyBatis XML；所有写接口强制 `@RepeatSubmit` 与 `@SysLog`，全部外部接口显式 `@SaCheckPermission` 或显式白名单注解。
2. **前端与设计系统铁律**：100% 复用 `ui-vault` 组件与 `tokens.css` 语义变量，TypeScript 零 `any`、零业务私有 `.css` 文件、`npm run check:charts` 零硬编码色值。
3. **定位、照片与离线隐私红线**：
   - 定位仅在用户进入打卡页或点击打卡/外勤定位按钮时获取，严禁后台静默追踪；
   - 打卡照片存私有 `sys_file`，经 `FileAccessChecker` 校验仅本人与授权 HR 可访问；
   - 离线快照严格按 `tenantId + userId` 隔离、24 小时过期，退出/切租户/切换服务器即刻清除；
   - App 推送令牌与服务器凭据须使用系统安全存储/密文落库，日志零明文；推送内容对敏感字段（如薪资金额、合同底价）只推事件摘要不推敏感原文。

---

## 6. 非功能指标与分级验收标准

### 6.1 非功能指标

| 指标项 | 量化要求 |
| --- | --- |
| 触控热区 | 全部移动端可点击按钮、复选框、Tab、行操作热区 ≥ `44 × 44px`，相邻热区间距 ≥ `8px` |
| 性能基线 | 模拟 4G 网络下手机工作台首屏渲染 < `3s`；长列表滚动稳定 `60fps`；移动专用模块按需拆包，桌面主包增量 < `5%` |
| 屏幕与安全区 | 覆盖 `360px`、`390px`、`430px` 手机竖屏与 `768px` 平板竖屏，零横向意外溢出；iOS 刘海屏与底部手势条零遮挡 |
| 主题与可读性 | 浅色/暗黑双主题及全部内置强调色在移动端对比度均符合 WCAG AA（文本 ≥ `4.5:1`） |
| 桌面端零影响 | `>= 1024px` 桌面浏览器及 Tauri Windows 桌面端全站现有布局与交互 100% 无回退 |

### 6.2 验收标准清单（AC）

| 编号 | 所属阶段 | 验收标准 |
| --- | --- | --- |
| AC-1 | Phase 1 | `360px`/`390px`/`768px`/`1280px` 四个视口断点下布局切换正确；窄桌面窗按视口降单列但不弹出手机专属设备提示 |
| AC-2 | Phase 1 | 移动端底部 4 Tab 导航工作台/待办/消息/我的可用，待办与消息未读徽标准确，iOS 安全区无遮挡 |
| AC-3 | Phase 1 | `AppShell` 抽屉菜单可完整展开当前用户有权限菜单、支持租户切换与亮暗主题切换 |
| AC-4 | Phase 1 | `DataTablePro` 与 `crm-table` 在手机端自动转为卡片列表，复选、行操作与简化分页可用；指定 `scroll` 模式的透视/明细表可横向滑动且首列固定 |
| AC-5 | Phase 1 | `DetailDrawer`、弹窗、`UnifiedOrgPicker`、`BusinessEntityPicker`、`date-time-picker` 在手机端均全屏/分步流畅操作，软键盘不遮挡底部提交栏 |
| AC-6 | Phase 1 | 审批中心待办、发起申请、动态表单单列与子表折叠录入、`SignaturePadModal` 触控手写签批完整闭环 |
| AC-7 | Phase 1 | 考勤打卡接入真实 GPS 定位、距离计算与照片压缩上传（≤ 5 MiB），修复 `checkMethod` 协议对齐 |
| AC-8 | Phase 1 | 租户围栏风控 3 种开关（`ALLOW_WITH_FLAG` / `REQUIRE_OUTSIDE_REMARK` / `BLOCK`）均经过真实联调验证，定位被拒降级提示清晰无报错 |
| AC-9 | Phase 1 | 请假/加班/调班/考勤申诉、消息公告、日程与会议室预约在手机端完整可用 |
| AC-10 | Phase 1 | CRM 客户、跟进录入（含拍照）、商机、工单会话回复及企业通讯录拨号在手机端完整可用 |
| AC-11 | Phase 1 | 报销/付款/出差、员工自助工资条脱敏签收、知识库抽屉阅读、用车与资产申请在手机端完整可用 |
| AC-12 | Phase 1 | BI 经营看板单列渲染、筛选抽屉与下钻穿透抽屉、合同 PDF 预览与触控签章、项目任务与工时填报在手机端完整可用 |
| AC-13 | Phase 1 | 访问不适配清单中任一后台配置页展示引导页，且点击“仍要继续”可在当前会话应急浏览 |
| AC-14 | Phase 1 | 联网浏览工作台与待办后断网可进入 24 小时只读离线工作台；超时、退出或切租户后快照彻底清除，离线不恢复会话 |
| AC-15 | Phase 1 | PWA 可安装至主屏幕独立运行，新版本发布弹出更新提示 |
| AC-16 | Phase 1 | 企业微信/钉钉/飞书推送审批与工单卡片后，点击深链可免登直达对应详情抽屉并完成审批 |
| AC-17 | Phase 1 | 桌面端（`>= 1024px`）与现有 Tauri Windows 桌面端回归零破坏，`npm run type-check`、`npm run build`、`npm run check:charts` 全过 |
| AC-18 | Phase 2 | Tauri 2.0 成功打包 Android APK 与 iOS 应用，复用同一套移动前端页面代码，零复制业务页面 |
| AC-19 | Phase 2 | 独立 App 支持扫码与手动配置私有化服务器地址、连通性校验、多环境切换，切换时清空前序会话与快照 |
| AC-20 | Phase 2 | 独立 App 原生定位、拍照、二维码扫码及物理返回键行为正常，屏蔽桌面 `CustomTitleBar` |
| AC-21 | Phase 2 | 独立 App 设备令牌登记与解绑闭环，前台 WebSocket 与后台系统推送（配推送网关时）点击通知直达目标审批/工单页，纯内网环境无外网依赖报错 |
| AC-22 | Phase 2 | 独立 App 版本检测、提示升级与内网 APK 下载安装链路通过 |

---

## 7. 分阶段实施里程碑

| 阶段 | 里程碑 | 核心交付物 | 覆盖验收项 |
| --- | --- | --- | --- |
| **Phase 1：手机网页与企业 IM 交付** | M1：移动底座与公共组件 | `AppShell` 移动壳 + 5 个移动组件 + `DataTablePro`/`DetailDrawer`/选择器/日期/表单/审批抽屉响应式 + `MobileDesktopGuide` | AC-1 ~ AC-5、AC-13 |
| | M2：打卡风控与日常高频域 | `hr_attendance_rule` 围栏策略三态后端 + `HrMobileCheckinPage` + 工作台/审批手写签/请假加班/消息公告/日程会议 | AC-6 ~ AC-9 |
| | M3：外勤客服与行政自助域 | CRM（客户/跟进/商机/工单）+ 通讯录 + 报销付款 + ESS 工资条 + 知识库阅读 + 用车资产 | AC-10 ~ AC-11 |
| | M4：管理重度域、离线与企业 IM | BI 看板 + 合同电子签 + 项目工时 + 24 小时离线快照贯通 + PWA 增强 + 企业 IM 深链验证 + 桌面端回归 | AC-12、AC-14 ~ AC-17 |
| **Phase 2：独立手机 App 交付** | M5：Tauri 2.0 移动工程与私有连服 | Android / iOS 工程初始化 + 扫码/手动配置私有服务器地址 + 原生定位/相机/扫码插件 + 返回键处理 | AC-18 ~ AC-20 |
| | M6：强推送与私有分发闭环 | `sys_mobile_device` / `sys_mobile_app_release` 建表与接口 + `MOBILE_PUSH` 渠道 + 版本升级 + 打包分发脚本 | AC-21 ~ AC-22 |

---

## 8. 已确认业务口径（2027-01-02 定稿）

| 序号 | 事项 | 已定口径 |
| --- | --- | --- |
| 1 | 平板设备（宽 `640px ~ 1023px`）显示规则 | 竖屏采用抽屉式侧栏 + 2 列卡片网格（不显示底部 4 Tab）；横屏（`>= 1024px`）自动走电脑端布局 |
| 2 | 底部 4 个主导航槽位 | 固定为「工作台 / 待办 / 消息 / 我的」，其余全部有权限功能由左上角抽屉菜单或工作台快捷磁贴进入 |
| 3 | 独立 App 强推送与纯内网兼容 | 联网私有客户支持对接外部推送网关实现离线弹窗强推；纯物理隔离内网客户自动降级为 App 在线 WebSocket 通知或企业内网 IM 提醒 |
| 4 | 语音输入 | 直接依赖手机系统输入法原生语音转文字，不在页面另做浏览器录音转写按钮 |
