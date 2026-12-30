# CloudFlow Pro 全栈推倒重做与架构净身总纲 PRD（00-总纲）

> 文档版本：v1.1（原 2026-12-21 全仓源码实测审阅版；2026-12-30 脱敏并同步最新状态）
> **2026-12-30 执行状态更新**：原阶段 0~6 全栈重构、[06-全站业务闭环与耦合治理收口-PRD.md](06-全站业务闭环与耦合治理收口-PRD.md)、2026-12-30 PRD 缺口与预留能力补齐（含短信通道、钉钉/飞书 IM、工作流多入边自由汇聚、4 套默认业务套打模板）及全仓底层架构尾项清零均已完成落地并完成全仓重启部署与线上回归。当前全仓实测基线：后端主源码 `4,029` 个 Java 文件、`234` 个 `@RestController`、`439` 个 MyBatis XML 映射文件、`377` 张核心建表 SQL（`cloudflow-backend/db/01..05*.sql`）；前端 `182` 个 `.tsx` 文件（含 `76` 个 `*Page.tsx`）。底层架构尾项清零复核结果：后端主源码 MyBatis-Plus `Wrapper`（除 `StaticRuleScanner.java` 规则定义外）`0` 处、`@TableField(exist=false)` `0` 处、Java 局部变量 `var` `0` 处、Controller 与 ExceptionHandler 中 `Map<String, Object>`/`R<Object>`/`DynamicMapVO` `0` 处、HR 控制器 Entity 引用 `0` 处、Mapper↔XML 缺失方法 `0` 处；前端 `src` 中 TypeScript `any` `0` 处、`src/pages/**` 原生 `<table>` `0` 处；另核实 HR 两份 XML 引用的 `wf_callback_side_effect` 为 HR 独立本地事务幂等表（`cloudflow-service-workflow` 零引用），不属跨库直连。本轮全仓 31 模块 `mvn -T 1C test` / `package`、前端构建及 `192.168.1.173:18080` 全部 7 个服务重启部署、最新 `01..07*.sql` 全库重导（379 张表、938,581 行、1,342/1,342 完整性审计 0 失败、379/379 表统一 `utf8mb4_0900_ai_ci`）与重导后全量线上回归（417 个 GET 接口扫描、4/4 默认打印模板、13/13 定向参数接口、69 条重构路由 + 141 个 Tab 浏览器 E2E、5/5 微服务增删改回滚及 4 项现场暴露缺陷闭环修复）均已通过，详见 [底层XML迁移全仓部署与回归验证记录-20261230.md](../design/底层XML迁移全仓部署与回归验证记录-20261230.md)（此前历史验收见 [PRD缺口补齐迭代测试PRD与验收记录-20261230.md](../design/PRD缺口补齐迭代测试PRD与验收记录-20261230.md) 与 [重构后测试服部署与回归验证记录-20261224.md](../design/重构后测试服部署与回归验证记录-20261224.md)）。下文第 1~6 节保留重构前诊断基线与全站长期架构红线供对照。
> 适用范围：`cloudflow-frontend`、`cloudflow-backend`（`gateway` / `common` / `auth` / `workflow` / `oa` / `hr` / `crm`）、全仓目录与依赖体系
> 核心策略：**放开历史约束 → UI/UX 基于 `ui-vault` 推倒重做 → 4 类样板页先行本地预览拍板 → 前端驱动后端彻底净身（零兼容代码、零叠加接口、零越界 SQL、零弱类型 `Object/Map`）**

---

## 1. 术语定义与全仓问题诊断基线

### 1.1 核心技术术语操作级定义

- **BFF 聚合视图接口（Backend For Frontend Aggregated Endpoint）** = 以后端单个 HTTP 接口按前端页面或抽屉一次渲染所需完整数据结构组装并返回强类型视图对象（VO），消除前端并发请求 3~15 个碎片接口在浏览器端拼装数据的交互契约模式。
- **三层对象隔离（DTO / Entity / VO Isolation）** = `DTO（Data Transfer Object，数据传输对象）` 仅承载前端请求入参校验、`Entity（数据库持久化实体）` 仅一对一映射数据库表物理列且不含任何非表字段、`VO（View Object，视图展示对象）` 仅承载接口响应输出，三者严禁混用或跨层穿透。
- **Outbox 事务发件箱（Transactional Outbox）** = 业务写库与待投递事件记录在同一个本地数据库事务内原子落库，由独立异步消费者幂等投递跨服务动作（如发起工作流、发送通知），严禁在业务事务中吞掉事件落库异常。
- **设计令牌（Design Token）** = 将颜色、字号、行高、圆角、间距、阴影定义为全局唯一 CSS 变量（`@theme` 变量），所有原子组件与业务页面统一引用变量而非硬编码像素或十六进制色值。

### 1.2 全仓实测病灶量化基线（审阅实测值）

| 审计维度 | 实测现状数值 | 核心病灶根因 | 重构目标精确值 |
| --- | --- | --- | --- |
| 后端物理表与实体类 | SQL 建表 `375` 张 / `@TableName` 实体类 `454` 个 | 多代批次叠床架屋、单文件塞入多个内部实体、废弃快照实体未删 | 1 表 1 独立文件纯 Entity（`0` 个 `@TableField(exist=false)`） |
| 后端控制器与接口端点 | `362` 个 `@RestController`（挤在 `283` 个文件中），`1,999` 个 HTTP 端点 | HR 将 `116` 个 Controller 塞进 `40` 个文件；OA 将 `4` 个 Controller 塞进 `OaBatch2P1Controllers.java`；阶段 1 接口不敢改，阶段 2/H 叠 `/detail`、`/enrichment`、`/v2`、`/enhance/*` | 1 控制器 1 独立文件；砍除约 `35%+` 重复/叠加/废弃接口 |
| Controller 直出/直收数据库 Entity | `144` 个 Controller 文件引用并暴露 Entity | 直接以 `@RequestBody Entity` 入参、`R<Entity>` 或 `Page<Entity>` 出参；HR 甚至让 `Entity extends *Payload` | **`0` 个** Controller 直接在出入参签名中暴露 `@TableName` Entity |
| Controller 使用 `Object`/`Map`/`JsonNode`/`DynamicMapVO` | `51` 个 Controller 文件（外加 `HrTypedCrudService` 全表 `Map<String, Object>`） | 为绕过静态扫描专门造出包装 `Map` 的伪类 `DynamicMapVO`；大量统计、详情、配置直接吐 `Map<String, Object>` 或 `JsonNode` | **`0` 个** `DynamicMapVO`，业务元数据 **`0` 处** `Map<String, Object>` / `R<Object>` |
| SQL 位置违规与 XML 缺失 | `440` 个 `*Mapper.java` 仅配 `253` 个 `.xml`（缺 `187` 个）；`6` 个 Mapper Java 写 `@Select/@Update/default`；`356` 个 Java 文件拼 `QueryWrapper`；`9` 个类裸写 `JdbcTemplate`；CRM `22` 个 XML 跨库锁改 `oa_*/hr_*/sys_*` 表 | 复杂关联、分组聚合、悲观锁 `FOR UPDATE` 直接写在 Service/Controller 甚至跨微服务直连异库表 | Mapper 与 XML `1:1` 配齐；Java 层 **`0` 条** SQL 字符串与复杂 Wrapper；跨服务直连异库表 **`0` 处** |
| 分页响应结构分裂 | **4 套并存**：`PageResult(rows,total,pageNum,pageSize)`、MP `IPage(records,total,current,size)`、`AnnouncementPageResult(list,total,page,size)`、`SwitchTenantPage` | 后端各模块返回值随意混用，迫使前端写出 `47+` 处 `res.records \|\| res.rows \|\| res.list` 与 `15+` 个本地 `normalizeRows` 函数 | 全站唯一 **`PageResult<T>(items, total, pageNum, pageSize)`** |
| 前端页面、死代码与巨石页 | `src/pages/` 共 `300` 个 `.tsx`（根目录散落 `70+` 个，`1,000~1,858` 行巨石页 `12+` 个，确认零引用死代码超 `270 KB`） | `DynamicMenuRoute.tsx` 用 `import.meta.glob('../pages/**/*.tsx')` 把内部弹窗和死文件全打包为路由；HR 平铺 `56+` 菜单、CRM 平铺 `27` 菜单 | 砍掉全部死文件与 `3~11` 行空壳包装页；菜单与视图收敛为高密度工作台 + 详情抽屉 |
| 前端重复造轮子与私有 CSS | `266` 个组件文件（**10 套平行迷你 UI 框架**）、`162` 个文件手写 `232` 处原生 `<table>`、`81` 个散落 `.css` 文件（`index.css` 单文件 `290 KB`）、`370` 处 `any` | 无统一组件库基座，每个批次各自手搓弹窗/表格/下拉框/空状态/徽标与页面私有 CSS，甚至在 `vite.config.ts` 劫持 `sonner` 包别名 | 全站唯一基于 **`ui-vault`（`kobra` + `affectui`）** 的设计系统；业务页私有 `.css` 清零（**`0` 个**） |
| 前端多接口瀑布流与灾难级 N+1 | `74` 个页面/组件共 `96` 处 `Promise.all` 拼数据；CRM 单页挂载连发 **`15` 个**请求；BI 看板单次点击连发 **`61` 个**请求；HR 查单条紧急联系人拉全量员工循环发 **`N` 百个**请求 | 后端按物理单表吐裸数据，前端被迫拉全量列表到浏览器内存做 `JOIN`、计数、过滤和假分页 | 核心列表/工作台/详情抽屉均由前端视图契约驱动后端 **1 个聚合接口** 一次返回 |

---

## 2. 旧约束废止与新架构红线声明（推倒重做前置授权）

本项目尚未正式投产上线，遵循「彻底净身、推倒重做、不留任何历史兼容包袱」原则，显式废止或改写以下旧约束：

| 旧约束来源 | 原约束内容 | 新规处置决定（立即生效） |
| --- | --- | --- |
| `docs/prd/00-PRD索引.md` 决策 #15 | 移动端保留 `useBreakpoint()` 与模块加载期静态 `isMobileDevice()` 两套判断并存 | **彻底废止**。删除 `src/router.tsx` 按 `isMobileDevice()` 分裂的 `desktopRoutes/mobileRoutes` 双路由树，统一为单一响应式路由树 + CSS/视口断点自适应 |
| `cloudflow-frontend/src/styles/unity2-refresh.css` 及 81 个页面 `.css` | 旧版青色 `#0d95b5` 主题刷新补丁、巨型 `admin-source-header` 横幅与各批次私有样式覆盖 | **彻底废止并删除**。全站视觉完全重做，统一收敛至 `ui-vault` 组件体系与飞书/钉钉级高密度 SaaS 设计令牌 |
| `cloudflow-frontend/scripts/check-imports.ts` | 强制绑定校验旧 `src/components/common/index.ts` 手写组件导出完整性 | **解除旧绑定并重写**。改为校验 `src/components/ui/`（`ui-vault` 基座）与 `src/components/patterns/` 导入边界，禁止业务页越级手写原生 `<table>`、`<select>`、`fixed inset-0` 遮罩 |
| `cloudflow-frontend/scripts/check-charts.mjs` | 仅绑定旧 `src/components/charts/Chart.tsx` 路径 | **保留禁硬编码色值精神，更新组件路径**至新设计系统图表封装组件 `src/components/patterns/chart/` |
| `cloudflow-frontend/src/utils/menuRouteFixes.ts` | 在前端硬编码拦截修补 `sys_menu` 中 `menuId=400/404/502/503/504` 的错误路由 | **彻底删除前端补丁文件**，直接修正 `DB/06.cloudflow-business-seed.sql` 菜单种子数据 |
| `cloudflow-backend/.../static-rules-whitelist.txt` | 按物理行号精确豁免 `AuthController.java:46`、`CaptchaController.java:33/44` 等 14 处违规 | **清空行号白名单**。重构对应类使其原生满足安全规则；同时升级 `StaticRuleScanner` 新增 3 条编译阻断规则：① 禁止 `DynamicMapVO` 与业务 Controller 返回 `Map<String,Object>`/`R<Object>`；② 禁止 Controller 方法出入参出现 `@TableName` Entity；③ 禁止 Service/Controller 出现 `QueryWrapper`/`LambdaQueryWrapper` 多条件拼接（一律进 XML） |
| `docs/design/04-编码任务通用约束.md`（已于 2026-12-30 删除归档于 Git 历史）§3.4 | 允许复用 `HrTypedCrudService` 泛型反射 Map CRUD | **彻底废止并删除 `HrTypedCrudService`**。HR 所有模块必须遵循标准 `Controller -> Service -> Mapper + XML` 与严格 `DTO / Entity / VO` 三层架构 |

> **保留并继续严守的安全与代码底线**：
> 1. Java 变量必须显式声明真实类型（严禁 `var`，保留完整泛型）；
> 2. 权限码固定 `{module}:{resource}:{action}`（前缀仅限 `system` / `oa` / `crm` / `hr` / `workflow`），外部接口必带 `@SaCheckPermission`（或显式匿名 `@SaIgnore`），内部 Feign 接口统一 `/inner/{module}/**` + `@Inner`；
> 3. 写接口幂等防重 `@RepeatSubmit`、增删改操作日志 `@SysLog`、高危动作审计 `@Audit(highRisk = true)`、密钥列 `_cipher` 加密存储与脱敏回显保持有效。

---

## 3. 两阶段推进节奏与阶段 0 样板页检视门禁（最高优先级）

严禁在 UI/UX 未经用户检视定稿前一次性铺开修改全站 300 个页面！全流程分为 **「阶段 0：样板页打造与本地预览定稿」** 与 **「阶段 1~6：全仓目录/依赖净身与分模块全量重做」**：

```mermaid
flowchart LR
    P0["阶段 0：放开旧约束 + 接入 192.168.1.173 ui-vault<br/>重做 4 类核心样板页 + 配套聚合接口<br/>启动本地服务 http://localhost:3000"] --> GATE{"用户本地检视 UI/UX<br/>拍板定稿？"}
    GATE -- "需调整视觉/密度/交互" --> P0
    GATE -- "检视通过、正式定稿" --> P1["阶段 1：全仓目录命名重构<br/>Maven 28 份 POM 与 npm 依赖净身<br/>公共契约与网关响应式改造"]
    P1 --> P2["阶段 2：系统治理与认证基础<br/>(01-PRD 全量重做)"]
    P2 --> P3["阶段 3：流程引擎与低代码表单<br/>(02-PRD 全量重做)"]
    P3 --> P4["阶段 4：协同办公 OA<br/>(03-PRD 全量重做)"]
    P4 --> P5["阶段 5：人力资源 HR<br/>(04-PRD 全量重做)"]
    P5 --> P6["阶段 6：客户经营 CRM 与门户<br/>(05-PRD 全量重做 + 全站收口)"]
```

### 3.1 开发服务器与 `ui-vault` 组件源码获取规约

- **开发服务器环境信息**（已部署基础设施与 `/opt/ui-vault` 源码仓库；所有口令统一由运维凭据库或本地环境变量提供，文档严禁留存明文密码）：
  - SSH：`192.168.1.173`（账号：`root` / 口令：`<由运维凭据库提供>`）
  - Nacos：`192.168.1.173:8848`（账号：`nacos` / 口令：`<由运维凭据库提供>`）
  - MySQL：`192.168.1.173:3306`（账号：`root` / 口令：`<由运维凭据库提供>`）
  - Redis：`192.168.1.173:6379`（口令：`<由运维凭据库提供>`）
  - `ui-vault` 部署绝对路径：**`/opt/ui-vault`**（内含 `/opt/ui-vault/affectui` 与 `/opt/ui-vault/kobra`）
- **`affectui`（339 个组件）标准启用方式**：
  - 注意 `/opt/ui-vault/affectui/serve.mjs` 默认监听 `HOST = process.env.HOST || "127.0.0.1"`、端口 `8787`。
  - 在开发机启动服务并映射到本地 `127.0.0.1:8787`（任选其一）：
    - 方式 A（远端启动 + SSH 本地端口转发）：在 `192.168.1.173` 执行 `cd /opt/ui-vault/affectui && npm run update && nohup npm run serve >/tmp/affectui.log 2>&1 &`，本机建立隧道 `ssh -f -N -L 8787:127.0.0.1:8787 root@192.168.1.173`；
    - 方式 B（拉取快照至本机忽略目录 `.ui-vault-cache/` 启动）：`scp -r root@192.168.1.173:/opt/ui-vault .ui-vault-cache`（写入 `.gitignore`），本机 `cd .ui-vault-cache/affectui && npm run serve` 监听 `http://127.0.0.1:8787`。
  - 在 `cloudflow-frontend/components.json` 中配置：
    ```json
    {
      "$schema": "https://ui.shadcn.com/schema.json",
      "style": "new-york",
      "rsc": false,
      "tsx": true,
      "tailwind": {
        "config": "",
        "css": "src/styles/globals.css",
        "baseColor": "slate",
        "cssVariables": true
      },
      "aliases": {
        "components": "@/components",
        "utils": "@/lib/utils",
        "ui": "@/components/ui"
      },
      "registries": {
        "@affectui": "http://127.0.0.1:8787/r/{name}.json"
      }
    }
    ```
- **`kobra`（11 个免费源码组件 + 67 个已校验 chunk 组件）标准启用方式**：
  - 安装公开运行时依赖：`@base-ui/react`、`@tabler/icons-react`、`motion`、`clsx`、`tailwind-merge`、`class-variance-authority`。
  - **11 个免费原件**（`ai-editor`、`carousel`、`command-menu`、`conversation`、`halftone-dots`、`input-otp`、`morphing-icons`、`navigation-menu`、`sound`、`toast`、`video`）：直接从 `/opt/ui-vault/kobra/free/<slug>/<slug>.tsx` 拷入 `src/components/ui/`。
  - **其余核心组件**（`sidebar`、`crm-table`、`grouped-table`、`table`、`filter-chips`、`sheet`、`drawer`、`dialog`、`alert`、`dropdown-menu`、`popover`、`combobox`、`select`、`checkbox`、`radio-group`、`switch`、`pagination`、`breadcrumb`、`empty`、`skeleton`、`spinner`、`tooltip`、`hover-card`、`scroll-area`、`resizable`、`calendar`、`attachment`、`trace-waterfall`、`kbd`、`avatar`、`button`、`card`）：严格对照 `/opt/ui-vault/kobra/COVERAGE.md`（所在 `allchunks/<chunk>.js`）与 `/opt/ui-vault/kobra/INDEX.md`（`components.bundle.js` 精确起止行号与 `data-slot` 标记），提取完整状态机、aria 属性与 Tailwind 类名，反混淆单字母局部变量后还原为具名强类型 `.tsx` 放入 `src/components/ui/`。
  - **`kobra` 未覆盖的 12 个通用基础件互补规则**（`badge`、`tabs`、`multi-select`、`form`、`code-block` 等）：统一从 `@affectui` 拉取对应的 `*-clean` 版本（如 `badge-clean`、`segmented-control-clean`、`form-field-clean`、`tag-input-clean`、`code-block-clean`、`date-picker-clean`、`date-range-picker`、`tree-view-clean`），**剥离其硬编码独立内联色值，统一接入项目 `@theme` CSS 变量**，确保与 `kobra` 视觉 100% 浑然一体。

### 3.2 飞书/钉钉级高密度现代办公 SaaS 视觉与交互规范

| 设计维度 | 旧版 GPT 混乱现状 | 新版统一标准（精确规格） |
| --- | --- | --- |
| 应用外框壳层（AppShell） | 顶栏+冗余页面大横幅（kicker+大标题+4 张大统计卡占掉首屏 `260px+` 垂直高度），侧栏平铺 56 个菜单项 | 左侧二级折叠侧边栏（展开 `220px` / 折叠 `56px`，按业务工作台分组收敛至每模块 `5~8` 个顶级入口）+ 顶部 `48px` 极简工具栏（面包屑、`⌘K` 全局命令唤醒 `command-menu`、租户切换、消息中心抽屉、用户菜单） |
| 页面头部与操作区（PageHeader） | 有的放左、有的放右、有的嵌在卡片头、有的悬浮底部 | 单行紧凑 `44px` 页头：左侧「页面标题（`16px/600`）+ 总数/核心状态胶囊」，右侧「次要动作（导入/导出/列设置）+ 唯一主按钮（`+ 新建`）」；紧接单行 `36px` 筛选工具栏（搜索框 + `filter-chips` 状态快筛 + 高级筛选 Popover） |
| 色彩体系（Color Tokens） | 青色 `#0d95b5`、翠绿、硬编码 `#1890ff`、深灰混杂 | 品牌主色：`#2563EB`（Hover `#1D4ED8`，浅底 `#EFF6FF`）；背景底色：画布 `#F8FAFC`、容器 `#FFFFFF`、悬浮行 `#F1F5F9`；边框：`1px solid #E2E8F0`；文字：主文本 `#0F172A`、次文本 `#475569`、弱文本 `#94A3B8`；语义色：成功 `#16A34A`、警告 `#D97706`、危险 `#DC2626` |
| 尺寸、圆角与密度（Density） | `min-h-11`（`44px` 移动端粗大输入框）与 `h-8`/`h-9`/`h-10` 混排；圆角 `6px/8px/12px/16px` 随意混用 | 桌面端标准控件高度统一 **`32px`**（大号表单/登录页 `36px`）；圆角：按钮/输入框/标签 `6px`、卡片/表格外框 `8px`、弹窗/抽屉 `12px`；表格表头高 **`34px`**（`12px` 字号 `#64748B` 吸顶），数据行高 **`38px`**（`13px` 字号），单屏 `1080p` 可展示 **`18~20` 行**真实业务数据 |
| 详情与子表交互范式 | 弹窗套弹窗，甚至拆成独立菜单让用户手输数字 `parentId` 查子记录 | **主从同屏滑出抽屉（Right Sheet/Drawer）**：点击表格任意行右侧滑出 `680px`（标准详情）或 `880px`（360 工作台/审批办理）抽屉，抽屉内通过紧凑 Tabs 就地承载基础信息、明细子表、关联单据与时间线；新建/编辑短表单用 `480px~560px` Dialog，复杂主子表编辑用抽屉或独立沉浸页 |
| 图标与反馈 | `lucide-react` 杂乱混用，山寨 `sonner` 别名 | 图标统一采用 `@tabler/icons-react`（线条宽度 `1.75`，常规尺寸 `16px`）；全局 Toast 采用 `kobra/free/toast`；加载态统一骨架屏 `skeleton`，彻底禁用页面跳闪的文字“加载中...”占满整表 |

### 3.3 阶段 0 先行重做的 4 类核心样板页清单（定稿前仅做这 4 组）

1. **样板页 1：统一认证登录页（`/login`）**
   - 前端：重写 `AuthPage`，采用高质感分栏或居中卡片布局（集成 `kobra/free/halftone-dots` 微动效背景、`input`、`input-otp` TOTP 六位验证码、单次法律协议勾选、简洁租户识别选择器、滑块验证码浮层）。
   - 前端驱动后端同步改造：新增 `GET /auth/bootstrap`（一次返回公开租户选项 + 当前激活协议摘要 + 登录配置，砍掉前端每 2 秒轮询租户接口和重复协议请求）与 `POST /auth/session/login`（登录成功后一次返回 Token + 用户信息 + 权限码集合 + 路由菜单树，把进工作台的串行 `6~8` 次 HTTP 请求压缩为 **`2` 次**）。
2. **样板页 2：全局导航壳层（`AppShell`）+ 综合办公工作台首页（`/dashboard`）**
   - 前端：基于 `kobra` `sidebar`、`breadcrumb`、`command-menu`（`⌘K` 搜菜单/搜单据）、`toast` 与 `affectui` `kpi-board`/`decision-inbox-clean` 重建 `AppShell` 与首页工作台（待我审批快办区、今日日程与会议、关键业务预警指标、最近常用功能、未读消息与公告聚合卡片）。
   - 前端驱动后端同步改造：收口 `WorkplaceController` 的碎片接口，提供唯一 `GET /oa/workplace/overview`（一次聚合待办计数与前 5 条快办、今日日程会议、未读站内信与最新公告，彻底消灭旧 `Dashboard.tsx` 挂载即发 8 个请求且重复拉取公告/日程的瀑布流）。
3. **样板页 3：高密度列表 + 筛选胶囊 + 客户 360 详情抽屉页（`/crm/customers`）**
   - 前端：基于 `kobra` `crm-table`（可调列宽、固定列、密度紧凑）、`filter-chips`（全部/我负责的/重点客户/即将掉入公海/信用预警一键快筛）、`pagination`、`sheet`（`860px` 右侧客户 360 抽屉，内含概览、联系人、跟进活动时间线、商机与报价、合同与回款、信用额度 6 个紧凑 Tab）。
   - 前端驱动后端同步改造：提供标准分页 `GET /crm/customers`（SQL `LEFT JOIN` 一次性带出负责人名、区域名、分层标签、联系人数量、最近跟进时间、信用状态，严禁前端拉全表自己在 JS 里 `.filter().length` 算数量！）与 `GET /crm/customers/{id}/drawer`（纯只读聚合查询，**严禁在 GET 里 `UPDATE crm_customer` 刷健康度**）。
4. **样板页 4：流程审批中心 + 沉浸式审批办理抽屉（`/workflow/tasks`）**
   - 前端：统一“待我审批 / 我已审批 / 我发起的 / 抄送我的”四合一视图（顶栏 `segmented-control-clean` 带实时角标），点击任意任务右侧滑出 `880px` 审批办理抽屉（左侧：经后端权限裁剪后的动态表单渲染器 + 业务单据结构化摘要卡；右侧：`kobra` `trace-waterfall` / 垂直审批流转时间线；底部吸底动作栏：同意、驳回至节点、转办、加减签）。
   - 前端驱动后端同步改造：新增 `GET /workflow/approval-views/{instanceId}?taskId=...`（1 次请求返回 `ApprovalWorkspaceViewVO`，消灭旧 `TaskHandleModal` 点开一次连发 `7~9` 个接口以及 `WorkflowFormResponseAdvice` 拦截器逐行篡改 JSON 的反模式）。

---

## 4. 全仓目录结构与命名规范重构方案

### 4.1 仓库根目录清理与标准拓扑

**立即物理删除的根目录垃圾与空壳**：
- `D:\CloudFlowPro\cloudflow-auth\`（根目录 0 文件空壳文件夹，真实模块在 `cloudflow-backend/cloudflow-auth`）
- `D:\CloudFlowPro\cloudflow-common\`（根目录 0 文件空壳文件夹，真实模块在 `cloudflow-backend/cloudflow-common`）
- `D:\CloudFlowPro\package-lock.json`（根目录 92 字节残片）、`D:\CloudFlowPro\vite-3014.log`
- `D:\CloudFlowPro\.codex-temp\`、`D:\CloudFlowPro\.codex-recovery\`、`D:\CloudFlowPro\.cloudflow-runtime\codegen-*`（`13,554` 个历史代码生成测试垃圾文件）
- `D:\CloudFlowPro\cloudflow-backend\docs\`、`cloudflow-backend\logs\`、`cloudflow-backend\.cloudflow-runtime\`（空目录）

**重构后仓库根目录标准结构**：
```text
CloudFlowPro/
├── cloudflow-backend/                 # 后端 Maven 多模块工程根目录
│   ├── db/                            # 统一小写命名（原 DB/）：01~07 初始化与种子 SQL
│   ├── cloudflow-common/              # 公共能力聚合父模块（精简收敛后的子模块）
│   ├── cloudflow-gateway/             # Spring Cloud Gateway 响应式网关
│   ├── cloudflow-auth/                # 认证授权、系统治理与平台基础服务
│   ├── cloudflow-service-workflow/    # 工作流引擎与低代码表单服务
│   ├── cloudflow-service-oa/          # 协同办公与费控资产服务
│   ├── cloudflow-service-hr/          # 人力资源与薪酬假勤服务
│   └── cloudflow-service-crm/         # 客户经营与客户门户服务
├── cloudflow-frontend/                # 前端 React 19 + Vite 6 + Tailwind v4 + ui-vault 工程
├── config/                            # Nacos 标准配置文件模板
├── deploy/                            # 生产部署编排配置（合并原 docker/ 与 deploy/）
├── docs/
│   ├── prd-refactor/                  # 【本次权威基线】全栈推倒重做 PRD 套装（00~06）
│   ├── prd/                           # 历史功能需求归档（仅供参考业务规则细节）
│   └── design/                        # 历史设计文档归档
└── scripts/                           # 保留必要的种子生成与架构静态门禁脚本（清理一次性验收脚本）
```

### 4.2 后端 Java 包结构与文件命名铁律

1. **一类一文件铁律（One Top-Level Class Per File）**：
   - 严禁在一个 `.java` 文件内塞入多个包级私有 `@RestController`、Entity、DTO 或 VO！
   - 必须彻底拆分 `cloudflow-service-hr` 中 `HrAttendanceResourceControllers.java`、`HrCompensationResourceControllers.java`、`HrCoreResourceControllers.java`、`HrPerformanceResourceControllers.java`、`HrRecruitmentResourceControllers.java`、`HrTalentResourceControllers.java`、`HrTrainingResourceControllers.java`、`HrBenefitResourceControllers.java`、`HrBatch2P1Controllers.java` 等多类大杂烩文件，以及 `cloudflow-service-oa` 的 `OaBatch2P1Controllers.java`。
2. **各微服务统一标准包层级**（以 `com.cloudflow.{service}` 为根，`auth` 服务内部按子域 `auth` / `system` / `message` / `job` / `report` / `codegen` / `im` / `oauth2` / `portal` 建一级子包，消灭 `util` 与 `utils` 并存及 25 个杂乱平铺包）：
   ```text
   com.cloudflow.{service}/
   ├── controller/
   │   ├── {Domain}Controller.java          # 外部前端接口，路径前缀规范一致，出入参仅限 DTO / VO
   │   └── inner/
   │       └── Inner{Domain}Controller.java # 跨服务内部接口，路径强制 /inner/{service}/{domain}/** + @Inner
   ├── service/
   │   ├── {Domain}Service.java             # 接口命名去掉陈旧的 I 前缀（统一为 XxxService + XxxServiceImpl）
   │   └── impl/
   │       └── {Domain}ServiceImpl.java
   ├── mapper/
   │   └── {Domain}Mapper.java              # 仅声明方法签名与 @Param，严禁 @Select/@Update/default Wrapper
   ├── domain/
   │   ├── entity/
   │   │   └── {TableEntity}.java           # 严格对应物理表列，严禁 @TableField(exist=false)，严禁继承 DTO
   │   ├── dto/
   │   │   ├── {Domain}QueryDTO.java        # 分页/列表筛选参数
   │   │   ├── {Domain}CreateDTO.java       # 创建入参（带 jakarta.validation 注解）
   │   │   └── {Domain}UpdateDTO.java       # 更新入参（含乐观锁 version）
   │   └── vo/
   │       ├── {Domain}ListVO.java          # 表格行视图对象（已拼好关联名称与状态文案）
   │       ├── {Domain}DetailVO.java        # 详情抽屉聚合视图对象
   │       └── {Domain}OptionVO.java        # 下拉选择器轻量选项对象（id, label, code, extra）
   ├── converter/
   │   └── {Domain}Converter.java           # 显式静态类型转换方法（彻底删除反射 MapConverters）
   ├── client/                              # OpenFeign 远程客户端（仅限调用 /inner/** 接口）
   ├── event/                               # Outbox 事件定义与消费者
   ├── job/                                 # @DistributedJob 定时任务处理器
   ├── enums/                               # 强类型业务状态枚举（统一英文大写，消灭 "0"/"1"/"2" 魔法数字）
   ├── config/
   └── exception/
   ```
3. **XML Mapper 放置与命名规范**：
   - 统一存放于 `src/main/resources/mapper/{subpackage}/{Domain}Mapper.xml`，与 `mapper/{Domain}Mapper.java` **100% 一一配对**。

### 4.3 前端目录结构与文件命名铁律

彻底终结 `src/pages/` 根目录堆放 70+ 个页面、10 套迷你 UI 框架各搞一套、以及 `import.meta.glob('../pages/**/*.tsx')` 把子组件打包成路由的乱象：

```text
cloudflow-frontend/src/
├── app/                                    # 应用入口、全局 Provider、唯一响应式路由配置
│   ├── App.tsx
│   ├── router.tsx                          # 单一响应式路由树（废除 desktop/mobile 双路由分裂）
│   └── DynamicMenuRoute.tsx                # 严格限定仅匹配 ../pages/**/*Page.tsx！
├── components/
│   ├── ui/                                 # 【唯一原子组件层】全部源自 ui-vault (kobra + affectui-clean)，kebab-case 命名
│   │   ├── button.tsx
│   │   ├── crm-table.tsx
│   │   ├── dialog.tsx
│   │   ├── drawer.tsx
│   │   ├── sheet.tsx
│   │   ├── sidebar.tsx
│   │   ├── command-menu.tsx
│   │   ├── filter-chips.tsx
│   │   ├── combobox.tsx
│   │   ├── select.tsx
│   │   ├── tabs.tsx
│   │   ├── badge.tsx
│   │   ├── toast.tsx
│   │   ├── trace-waterfall.tsx
│   │   └── ...
│   └── patterns/                           # 【唯一业务复合骨架层】全站跨模块强制复用，PascalCase 命名
│       ├── app-shell/                      # AppShell（左侧高密度侧栏 + 顶栏 + ⌘K 搜索 + 消息抽屉）
│       ├── page-header/                    # PageHeader + FilterToolbar 标准页头与筛选栏
│       ├── data-table/                     # DataTablePro（封装表格、吸顶表头、固定操作列、骨架屏、空状态、标准分页器）
│       ├── detail-drawer/                  # DetailDrawer（标准右侧详情抽屉容器，含头部状态、动作区与紧凑 Tabs）
│       ├── org-picker/                     # UnifiedOrgPicker（统一选员工/用户/部门/岗位/角色，废除 9 套重复选择器）
│       ├── file-uploader/                  # UnifiedFileUploader + FilePreviewModal（统一公私有上传与单步签名流预览）
│       ├── import-export/                  # ImportTaskModal（统一异步导入弹窗）
│       ├── print-preview/                  # PrintPreviewModal（统一打印预览）
│       └── chart/                          # ECharts 受控主题图表组件
├── pages/                                  # 【路由页面层】根目录严禁放散落业务页！一律归入 8 大领域目录
│   ├── auth/                               # LoginPage.tsx（内部私有子组件放同级 _components/，不以 Page.tsx 结尾）
│   ├── workplace/                          # WorkplacePage.tsx, ProfilePage.tsx
│   ├── system/                             # 组织用户、角色权限、菜单字典、租户套餐、消息、任务、节假日、报表、代码生成、安全监控
│   ├── workflow/                           # 审批中心、发起中心、流程设计器、表单设计器、流程监控
│   ├── oa/                                 # 会议日程、行政综合(证章/车辆/访客/耗材/公告/知识库)、固定资产、采购询价、项目工时、合同、费控财务
│   ├── hr/                                 # HR工作台、组织员工档案、招聘内推、假勤管理、薪酬个税与借款、绩效与员工关系、员工自助中心(ESS)
│   ├── crm/                                # 销售工作台、营销与线索、客户与公海池、商机与报价、回款与目标提成、售后工单与SLA
│   └── portal/                             # 外部客户门户（PortalHomePage, PortalContractPage, PortalFinancePage, PortalTicketPage）
├── services/                               # 【API 客户端层】严格与后端微服务 1:1 分组，零兼容兜底代码
│   ├── http.ts                             # 唯一 Axios 实例（统一解包 R<T> / PageResult<T>、TraceId 注入、401 刷新）
│   ├── auth/
│   ├── system/
│   ├── workflow/
│   ├── oa/
│   ├── hr/
│   ├── crm/
│   └── portal/
├── stores/                                 # Zustand 全局轻量状态（会话用户、菜单权限、UI 侧栏折叠/主题）
├── hooks/                                  # 通用业务无关 Hooks（仅保留 usePermission, useDebounce, useBreakpoint 等核心项）
├── lib/                                    # 纯函数工具（cn.ts, format.ts［唯一日期/金额格式化］, decimal.ts）
├── types/                                  # 全局公共契约类型（api.ts: R<T>, PageResult<T>, PageQuery, OptionVO）
└── styles/
    ├── tokens.css                          # 全局唯一设计令牌（色彩、间距、字号、圆角、阴影）
    └── globals.css                         # Tailwind v4 入口（全仓除此外 0 个业务 .css 文件！）
```

---

## 5. 前后端依赖全面去重与瘦身清单

### 5.1 后端 Maven（28 份 `pom.xml`）实测违规与精准裁剪表

| 问题分类 | 定位文件（精确模块） | 现状违规详情（实测证据） | 重构整改动作 |
| --- | --- | --- | --- |
| **高危架构污染：响应式网关混入阻塞依赖** | `cloudflow-gateway/pom.xml` | 网关基于 Spring Cloud Gateway（WebFlux Netty），却引入了 `cloudflow-common-security` 与 `cloudflow-common-redis`，间接拖入 Servlet 版 Redisson、阻塞 `StringRedisTemplate`，导致 `BlacklistFilter` 与 `DynamicRateLimitFilter` 在 Netty EventLoop 线程上执行同步阻塞 Redis IO！且重复声明了 `spring-data-redis`、`reactor-core`、`reactive-streams`、`junit-jupiter-engine` | 1. 抽出纯无状态/响应式会话解析模块（或网关仅引 `cloudflow-common-core` 常量 + `spring-boot-starter-data-redis-reactive` + `sa-token-reactor-spring-boot3-starter`）；<br/>2. **从 `cloudflow-gateway/pom.xml` 删除** `cloudflow-common-redis`、`cloudflow-common-security`、`spring-data-redis`、`reactor-core`、`reactive-streams`；<br/>3. 网关过滤器全部改为 `ReactiveStringRedisTemplate` 非阻塞调用 |
| **0 引用幽灵重型依赖** | `cloudflow-service-hr/pom.xml` | 声明了 **`spring-boot-starter-quartz`**（全模块 Java/YAML **0 处引用**！）、声明了 **`cloudflow-common-oss`**（**0 处引用**，白白打包整套 AWS S3 SDK + Netty NIO Client！） | **直接删除** `spring-boot-starter-quartz` 与 `cloudflow-common-oss` |
| **0 引用幽灵重型依赖** | `cloudflow-service-crm/pom.xml` | 声明了 **`cloudflow-common-oss`**（全模块 **0 处引用**！） | **直接删除** `cloudflow-common-oss` |
| **版本覆盖漂移与硬编码版本号** | `cloudflow-auth/pom.xml`、`cloudflow-common-audit/pom.xml`、`cloudflow-service-hr/pom.xml` | 1. 父 POM 定义 `gson.version=2.11.0`，`cloudflow-auth` 私自设 `<dependencyManagement>` 覆盖为 `gson:2.13.1`；<br/>2. `cloudflow-auth` 硬编码 `jna-platform:5.15.0`、`weixin-java-cp:4.8.6.B`、`weixin-java-common:4.8.6.B`、`freemarker:2.3.32`、`ip2region:2.7.0`；<br/>3. `common-audit` 硬编码 `zjsonpatch:0.4.16`；<br/>4. `service-hr` 单独声明 `sa-token-jackson:${sa-token.version}`（与 `common-security` 已含的 `sa-token-redis-jackson` 冲突冗余） | 1. **删除子模块全部私自 `<version>` 与子 `<dependencyManagement>`**，所有版本统一收归根 `cloudflow-backend/pom.xml`；<br/>2. 删除 `service-hr` 中多余的 `sa-token-jackson`；<br/>3. `weixin-java-cp` 已传递包含 `weixin-java-common`，删除重复声明 |
| **宿主机平台耦合依赖（JNA）** | `cloudflow-auth/pom.xml` | 为代码生成器在 Windows 写本地源码盘锁目录引入 `net.java.dev.jna:jna` + `jna-platform`（8 处调用） | 代码生成器改为纯内存/标准 `ZipOutputStream` 下载产物或标准 `java.nio.file` 写临时目录，**彻底删除 `jna` 与 `jna-platform` 依赖** |
| **同类多轮子并存：双 Excel 库** | `cloudflow-common-excel`、`cloudflow-auth`、`cloudflow-service-oa`、`cloudflow-service-hr` | 同时引入重达 15MB+ 的 Apache POI（`poi` + `poi-ooxml`）与 `fastexcel-core`；且 `oa`、`hr` 在已引 `cloudflow-common-excel` 的情况下又在自身 `pom.xml` 重复声明 `fastexcel-core` | 全仓 Excel 读写统一收敛至 `cloudflow-common-excel`（基于 `fastexcel`）；**删除 `auth`、`oa`、`hr` 子 POM 中重复直引的 `poi`、`poi-ooxml`、`fastexcel-core`** |
| **同类多轮子并存：双模板引擎 & 双 PDF 渲染** | `cloudflow-auth`、`cloudflow-service-hr` | `auth` 同时引入 `velocity-engine-core`（仅代码生成器 3 处使用）和 `freemarker`（打印模板 17 处使用）；`auth` 与 `hr` 各自重复引入 `openhtmltopdf-core` + `openhtmltopdf-pdfbox` + `jsoup`（`oa` 也引了 `jsoup`） | 1. 代码生成器 Velocity `.vm` 模板统一迁为 Freemarker `.ftl`，**全仓删除 `velocity-engine-core`**；<br/>2. HTML 安全清洗与 PDF 渲染抽入公共模块 `cloudflow-common-pdf`（仅 `auth` 与 `hr` 按需引用该单模块，业务 POM 削除零散 `openhtmltopdf-*`） |
| **传递依赖重复粘贴泛滥** | `auth`、`workflow`、`oa`、`hr`、`crm` 5 个微服务 `pom.xml` | 1. `spring-cloud-starter-openfeign` 已含 `feign-core`，5 个服务全部重复写 `feign-core`；<br/>2. `cloudflow-common-redis` 已传递 `spring-data-redis`、`redisson`、`jackson-datatype-jsr310`，5 个服务全部重复粘贴这 3~4 项；<br/>3. `spring-boot-starter-mail` 已含 `jakarta.mail`，`auth` 重复声明 `org.eclipse.angus:jakarta.mail`；<br/>4. 5 个服务每次粘贴 16~18 个相同的 `cloudflow-common-*` | 1. 在 `cloudflow-common` 下建立聚合 Starter **`cloudflow-common-web-starter`**（整合 `core`、`security`、`data`、`datasource`、`redis`、`log`、`audit`、`idempotent`、`ratelimiter`、`sensitive`、`config-secret`、`event`、`message`），5 个微服务一键引入该 Starter，再按需加 `holiday` / `excel` / `oss` / `job` / `workflow-callback`；<br/>2. **清理全部重复传递依赖**（`feign-core`、`spring-data-redis`、`redisson`、`jackson-datatype-jsr310`、`angus jakarta.mail`），单服务 `pom.xml` 依赖项从 `35~50` 项精简至 **`10~15` 项** |
| **`hutool-all` 巨无霸全量包** | 父 POM 及 `common-*`、`auth`、`oa` | 引入 `cn.hutool:hutool-all`（打包全部图形/邮件/脚本/Socket 等数十个无用子包） | 禁止使用 `hutool-all`；优先使用 JDK 17 标准库与 Spring `StringUtils`/`CollectionUtils`，确需加解密或树工具仅在 `common-core` 按需引入最小单包 `hutool-core` + `hutool-crypto` |

### 5.2 前端 `cloudflow-frontend/package.json` 依赖治理清单

| 动作 | 包名 | 原因与治理要求 |
| --- | --- | --- |
| **新增（`dependencies`）** | `@base-ui/react`、`@tabler/icons-react`、`motion`、`clsx`、`tailwind-merge`、`class-variance-authority` | `ui-vault`（`kobra` + `affectui`）官方指定运行基座与原子样式变体合成工具 |
| **移至 `devDependencies`** | `vite`、`@vitejs/plugin-react` | 构建期工具误放入生产 `dependencies`，必须归位 `devDependencies` |
| **解除别名劫持 / 替换** | `sonner` | 立即删除 `vite.config.ts` 与 `tsconfig.json` 中指向手写 `src/lib/sonner.tsx` 的路径劫持！统一使用 `kobra/free/toast`（或真实 `sonner` 包，二选一，不留双套，优先 `kobra/free/toast` 并移除 `sonner` 包） |
| **替换下线** | `lucide-react`、`react-window` | 全站重做后图标统一收敛为 `@tabler/icons-react`（阶段 0 起新页面一律用 `@tabler/icons-react`，阶段 6 收口完毕后彻底卸载 `lucide-react`）；`react-window`（仅 2 处旧虚拟列表引用）由新版高密度表格分页/原生虚拟滚动替代后移除 |
| **保留核心业务依赖** | `react`、`react-dom`、`react-router-dom`、`@tanstack/react-query`、`zustand`、`axios`、`decimal.js`、`date-fns`、`echarts`、`@xyflow/react`、`@dnd-kit/*`、`@fullcalendar/*`、`dompurify`、`marked`、`pdfjs-dist`、`pinyin-match`、`qrcode`、`@tauri-apps/api` | 全部属于真实业务刚需（精度金额计算、流程图画布、表单拖拽、日程日历、PDF 预览、桌面壳等），升级统一封装层后保留，其中数据请求全面统一到 `@tanstack/react-query`（删除手写的 `useAsyncData.ts`、`useApiCache.ts`、`useRemote` 等 7 套重复请求 Hook！） |

---

## 6. 全站跨模块通用架构改造契约（5 大模块共同遵守）

### 6.1 统一 HTTP 响应与唯一分页结构契约

```java
// 1. 唯一通用响应包装（禁止无泛型裸 R，禁止 R<Object>，禁止 R<Map<String, Object>>）
public class R<T> implements Serializable {
    private int code;       // 200 成功，4xx/5xx 明确业务错误码
    private String msg;     // 人类可读提示（严禁再用 ResponseBodyAdvice 往 msg 里拼接规则警告字符串！）
    private T data;
    private String traceId; // 全链路追踪 ID
    private List<RuleWarningVO> warnings; // 业务规则软提醒结构化承载（替代 OaRuleWarningAdvice / CrmRuleWarningAdvice 篡改 msg！）
}

// 2. 全站唯一分页入参（禁止 Map<String, Object> params 接分页）
public class PageQuery {
    @Min(1) private Integer pageNum = 1;
    @Min(1) @Max(100) private Integer pageSize = 20; // 默认 20 条适配高密度表格，硬上限 100（彻底禁止前端传 pageSize=500 拉全表！）
    private String orderBy;
    private String orderDirection; // ASC | DESC
}

// 3. 全站唯一分页出参（废除 MP IPage 直出、废除 AnnouncementPageResult、废除 SwitchTenantPage）
public class PageResult<T> implements Serializable {
    private List<T> items;  // 唯一列表字段名（前端不再写 records || rows || list）
    private long total;
    private int pageNum;
    private int pageSize;
}
```

### 6.2 微服务数据库隔离与 SQL XML 100% 归位铁律

1. **严禁跨服务直查/直锁/直改异库逻辑表**：
   - `cloudflow-service-workflow` 必须删除 `com.cloudflow.workflow.mapper.system.{SysUserMapper,SysRoleMapper,SysDeptMapper,SysUserRoleMapper}`，审批人解析统一走 `cloudflow-auth` 的 `/inner/auth/users/resolve` 批量内部接口（配合 Redis 短时缓存）。
   - `cloudflow-service-crm` 必须清除 22 个 XML 中对 `oa_contract`、`oa_invoice`、`oa_invoice_writeoff`、`hr_employee`、`hr_comp_change`、`hr_payroll_period`、`sys_file`、`sys_user`、`wf_process_*` 的直接 `SELECT ... FOR UPDATE`、`UPDATE` 与跨服 `JOIN`！跨服关联展示走内存批量 ID 翻译（Feign `/inner/**` 批量查询 DTO）或本地冗余快照列（如 `owner_name`、`dept_name`、`contract_no`），跨服状态变更严格走 **Feign 命令接口或 Outbox 领域事件**。
   - `cloudflow-service-workflow` 必须彻底删除 `OaWorkflowEventListener`、`HrWorkflowEventListener`、`CrmWorkflowEventListener`、`ProcessBusinessReconcileJob` 中使用 `JdbcTemplate` 直接跨表 `UPDATE biz_* / oa_* / hr_*` 的旧兜底监听器！
2. **SQL 100% 归位 XML**：
   - `Mapper.java` 继承 `BaseMapper<Entity>` 仅允许单主键 `selectById` / `insert` / `updateById` / `deleteById`；凡涉及任何 `WHERE` 条件筛选、多表关联、列表分页、统计聚合、批量写入、乐观/悲观锁条件更新，**100% 编写在 `resources/mapper/**/*.xml` 中**，并使用 `<sql id="Base_Column_List">` 明确列出字段（严禁 `SELECT *`）。
3. **严禁 GET 查询接口产生数据库写副作用**：
   - 必须整改 `OaProjectServiceImpl.getProjectDetail`（GET 里跑成本重算写库）、`OaBudgetServiceImpl.queryBudgetPage`（GET 分页循环每行 `UPDATE` 预算表）、`CrmCustomerWorkspaceServiceImpl.buildWorkspace`（GET 里 `UPDATE` 客户健康度）、`WorkflowStatisticsService`（GET 里写 Redis 健康探针）。所有衍生汇总值一律在**写操作发生时或异步事件消费时**更新落库，GET 接口 100% 纯只读！

### 6.3 全站唯一工作流集成协议（终结 OA 4 轨、HR 双轨、CRM 绕过乱象）

所有需要审批的业务单据（OA / HR / CRM）统一遵循唯一标准状态机与集成链路：
1. **统一单据审批状态枚举**：`DRAFT`（草稿）→ `APPROVING`（审批中，绑定唯一 `workflowInstanceId`）→ `APPROVED`（已通过）/ `REJECTED`（已驳回，可修改重提或作废）/ `CANCELLED`（已撤回/已作废）。彻底废除 `VehicleUsage` 的 `"0"~"5"` 数字状态码、访客的 `APPROVAL_FAILED`、工时的 `SUBMITTED`+`APPROVING` 双态、以及绕过工作流直接改库的后门接口（如 `PUT /vehicle/usage/{id}/approve`、HR 转正离职直接 `changeStatus("approve")`、CRM 报价单 `DRAFT` 直接 `send/accept/contract-draft`）！
2. **统一提交与回调闭环**：
   - 业务 `submit()` 在本地事务内更新状态为 `APPROVING` 并调用 `outboxPublisher.publish(...)`（**严禁 try-catch 吞掉 Outbox 异常**）；
   - Outbox 消费者调用 `/inner/workflow/instances/start` 启动流程并幂等回写 `workflow_instance_id`（失败进入指数退避重试队列，超过最大重试进死信告警台，绝不静默丢弃）；
   - 审批通过/驳回/撤回/终止统一由 `workflow` 发布标准 Redis Stream / Outbox 回调事件，各业务服务通过唯一 `WorkflowCallbackHandler` 幂等推进业务单据状态并触发后续领域动作（如释放/核销预算、扣减假期台账、生成合同草稿）；
   - 业务侧发起撤回或员工离职批量撤单时，**必须同步调用 `/inner/workflow/instances/cancel` 终止对应流程实例**，严禁留下孤儿待办任务。

---

## 7. 重构 PRD 套装文档索引

| 文档编号与路径 | 覆盖微服务与前端范围 | 核心重构看点 |
| --- | --- | --- |
| **[00-全局重构总纲与架构规范-PRD.md](00-全局重构总纲与架构规范-PRD.md)**（本文） | 全仓架构、目录规范、28 份 POM + npm 依赖、`ui-vault` 设计系统、阶段 0 四大样板页 | 推倒重做总纲、放开旧约束、样板页先行拍板机制 |
| **[01-系统治理与认证基础重构-PRD.md](01-系统治理与认证基础重构-PRD.md)** | `cloudflow-gateway`、`cloudflow-common`、`cloudflow-auth`；前端认证、系统管理、消息、任务、报表、代码生成、IM、安全监控 | 修复网关阻塞与黑名单失效、每次鉴权查库无缓存、登录 8 请求串行、BI 看板 61 请求风暴、双通知系统合并、补齐 44 个 XML |
| **[02-流程引擎与低代码表单重构-PRD.md](02-流程引擎与低代码表单重构-PRD.md)** | `cloudflow-service-workflow`；前端流程设计、表单设计、审批中心、发起与草稿、流程监控 | 砍掉 `WorkflowFormResponseAdvice` JSON 篡改与 `WorkflowP4` 假空壳、统一加减签/委派/超时双脑逻辑、审批详情 9 接口合 1、20+ 页收口为 5 大工作台 |
| **[03-协同办公OA重构-PRD.md](03-协同办公OA重构-PRD.md)** | `cloudflow-service-oa`；前端会议日程、行政证章车访耗材、固定资产、采购询价、项目工时、合同、预算报销付款发票 | 统一 OA 4 套工作流轨道、修复 GET 写库与预算假回滚、补齐固定资产盘点、合并两代会议与四页耗材、合同详情 9 请求合 1 抽屉 |
| **[04-人力资源HR重构-PRD.md](04-人力资源HR重构-PRD.md)** | `cloudflow-service-hr`；前端组织花名册、入转调离结算、招聘内推、假勤排班休假、薪酬个税借款、绩效申诉争议、员工自助 | **彻底废除 `HrTypedCrudService`** 与 40 个多类混装 Controller 文件、补齐 92 个 XML、砍掉 200KB 死代码与手输 `parentId` 的 7 个子表页、56 菜单收口为 8+1 工作台 |
| **[05-客户关系CRM重构-PRD.md](05-客户关系CRM重构-PRD.md)** | `cloudflow-service-crm`；前端营销线索、客户公海区域信用、商机阶段分成报价、回款续约目标、活动邮件工单 SLA、客户门户 | 修复公海池审批漏改 `pool_flag` 与报价单绕过审批漏洞、补齐自动派单与价目表明细、解耦 22 个跨库锁表 XML、消灭 15 并发请求风暴与空壳孤岛页 |
| **[06-全站业务闭环与耦合治理收口-PRD.md](06-全站业务闭环与耦合治理收口-PRD.md)** | 全站工作台页面、`auth` / `workflow` / `oa` / `hr` / `crm` 及 `db/06.cloudflow-business-seed.sql` | 路径-页签双向同步、员工自助与管理台隔离、消除手填数字主键 ID、补齐 5 类公共组件与业务写闭环 |
