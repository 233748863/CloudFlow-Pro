# Windows 桌面客户端（Tauri 2.0）V2 深度演进 PRD

> 文档编号：`PRD-V2-08` ｜ 版本：`v2.0`（2027-01-02）  
> 覆盖条目：`V2-DESK-01` ~ `V2-DESK-04`  
> 目标操作系统：**仅支持 Windows 10（1809+）/ Windows 11（x64，WebView2 运行时）**  
> 归属范围：前端与 Rust 壳 `cloudflow-frontend`（`src-tauri/` + `src/components/layout/CustomTitleBar.tsx` + `src/services/desktopConfig.ts` + 桌面设置/升级组件）+ 后端 `cloudflow-auth`（私有化版本发布、更新清单下发与管理员发布台）+ `cloudflow-gateway`（匿名更新检测白名单）  
> 演进定位：**把 v1.0.0 基础窗口托盘壳升级为企业级私有化 Windows 桌面工作台** —— 聚焦「系统级原生强提醒」「桌面基础体验闭环」「私有化在线自动更新（提示/强制双模式）」三大核心能力，100% 复用现有 React 19 + `ui-vault` 前端业务代码与客户自有服务器，零公网强依赖。

---

## 1. 现状实测基线与用户已拍板业务边界

### 1.1 v1.0.0 现状实测基线（2027-01-02）

| 维度 | v1.0.0 已落地真实基线 | v2.0 真实缺口与突破重点 |
| --- | --- | --- |
| 原生壳与窗口 | Tauri 2.11.2（Rust 1.96），无边框自定义标题栏（后退/前进/刷新/服务器切换/最小化/最大化/关闭）、已启用 `windows_subsystem = "windows"` 隐藏控制台黑框、窗口居中启动（`1360×860`，最小 `1024×640`） | 无单实例防多开（双击图标会开出多个重复进程）；无窗口位置/尺寸记忆与副屏断开保护；无开机自启与全局热键唤起；不支持浏览器 `cloudflow://` 深链直唤 |
| 系统托盘与提醒 | 已实现基础 Windows 系统托盘（左键唤出主窗口、右键显示/切服/退出、点关闭按钮缩入托盘保持 WebSocket 在线） | 审批/工单/催办到达时仅在网页内弹 Toast，窗口缩入托盘或切到其他软件时员工看不到；无 Windows 10/11 原生系统弹窗通知；任务栏无未读数字红点角标、托盘无未读态提示与免打扰设置 |
| 私有化连服 | 已支持 `load_desktop_config` / `save_desktop_config` 读写 `%APPDATA%\CloudFlow Pro\desktop-config.json`，支持标题栏与登录页一键切换私有服务器、扫码串解析与连通性探测 | 仅支持手动粘贴或输入，不支持通过浏览器或企业消息点击 `cloudflow://connect?...` 直接拉起客户端并安全确认切服 |
| 打包与升级 | 已实测产出无黑框 `cloudflow-pro-desktop.exe`（12.16 MiB）与简体中文 `CloudFlow Pro_1.0.0_x64_zh-CN.msi`（6.42 MiB），`package.json` 含 `tauri:build:msi` | 无私有化版本发布管理后台；客户端无启动/定时版本检测；无签名校验与后台自动下载一键重启升级；无法区分“提示更新”与“强制更新”管控旧版 |

### 1.2 已拍板业务边界与明确不做清单（Non-Goals）

**已拍板范围（Must-Have）**：
1. 仅面向 **Windows 10 / Windows 11（x64）** 深度打磨与交付，不分散精力做跨平台兼容。
2. 聚焦 3 大核心模块：**系统级原生强提醒**、**客户端基础体验闭环**、**私有化在线自动更新（管理员后台上传安装包 + 提示/强制双模式）**。

**明确不做清单（Non-Goals）**：

| 排除项 | 原因与边界说明 |
| --- | --- |
| macOS 与国产信创 Linux（麒麟/统信）打包 | 本期明确限定仅支持 Windows 10/11，不引入 macOS 公证签名或 Linux AppImage/Deb 分支 |
| 多开独立业务窗口（如独立拖拽出报表/审批双窗） | 保持单主窗口低内存占用与状态一致性，不做多窗口同步状态管理 |
| 本机 Office 附件直开回写与静默打印 | 沿用现有在线预览、PDF 预览与打印预览弹窗，不引入本地文件监听回写链路 |
| 桌面端离开自动锁屏与独立离线写库 | 锁屏依赖 Windows 系统自身（`Win+L`），桌面离线仅延续既有的只读摘要边界 |
| 依赖 GitHub / 第三方公有云托管更新源 | 私有化客户常处纯内网或受限出口，所有更新清单与安装包必须 100% 托管在客户自有服务器 |

### 1.3 核心术语操作级定义

- **单实例防多开（Single Instance）** = 通过系统级互斥锁确保同一台 Windows 电脑上同一时间仅运行 1 个 CloudFlow Pro 桌面进程；用户再次双击图标或点击深链时，新进程立即把参数转发给已运行主实例并退出，主实例自动从托盘还原置顶。
- **自定义协议深链（Custom URL Protocol，`cloudflow://`）** = 在 Windows 注册表注册的自定义链接协议；员工在浏览器、邮件、企业微信或钉钉中点击 `cloudflow://...` 链接时，系统自动唤起桌面客户端并直达目标审批或工单页。
- **Windows 原生 Toast 通知** = 操作系统通知中心弹出的原生消息卡片，即使客户端已最小化或隐藏至托盘也能在屏幕右下角弹出提醒，点击后将窗口激活前置。
- **任务栏未读叠加角标（Taskbar Overlay Badge）** = 在 Windows 任务栏图标右下角动态绘制的未读待办/消息数字圆点（`1`~`99+`），归零时自动清除。
- **Minisign 更新签名** = Tauri 2.0 官方采用的轻量级非对称数字签名方案；私钥由发布管理员/构建机离线保管用于给安装包签名，公钥编译进桌面客户端，确保下载的安装包 100% 未被篡改。

---

## 2. 端到端桌面运行时与私有化更新架构

```mermaid
flowchart TB
    subgraph WIN["Windows 10 / 11 客户端 (Tauri 2.0 + WebView2)"]
        SINGLE["单实例守卫 + cloudflow:// 深链入口"]
        TRAY["系统托盘 + 任务栏未读角标 + 全局热键"]
        NOTIFY["Windows 原生 Toast 通知桥接"]
        UPDATER["私有化自动更新引擎<br/>(动态 Endpoint + Minisign 验签 + SHA-256)"]
        UI["React 19 + ui-vault 业务工作台<br/>(复用 CustomTitleBar + useWebSocket)"]
    end

    subgraph SRV["客户私有化 CloudFlow Pro 服务端"]
        GW["Gateway (9000)<br/>匿名更新检测白名单 + WebSocket"]
        AUTH["Auth 服务 (9001)<br/>sys_desktop_release 发布治理 + 签名清单下发"]
        FILE["sys_file 私有存储<br/>托管 .msi / .exe 安装包"]
        MSG["统一消息与审批流事件<br/>(WebSocket 实时推送)"]
    end

    SINGLE --> UI
    UI <--> TRAY
    UI <--> NOTIFY
    UI <--> UPDATER
    MSG -- "实时待办/工单/催办" --> GW --> UI
    UI -- "点击通知/深链直达单据" --> UI
    UPDATER -- "GET /auth/desktop/release/latest" --> GW --> AUTH
    UPDATER -- "下载安装包 + 验签" --> FILE
```

---

## 3. 详细功能需求规范（`V2-DESK-01` ~ `V2-DESK-04`）

### 3.1 `V2-DESK-01` 系统级原生强提醒与任务栏/托盘未读感知

1. **Windows 原生 Toast 弹窗提醒**：
   - 接入 `tauri-plugin-notification`；当客户端通过 `useWebSocket.ts` 收到以下高优实时消息时触发系统级通知：
     - 审批待办到达、超时催办、被退回/驳回、审批终结；
     - CRM 售后工单新指派或 SLA 临近超时；
     - 系统/OA 风险告警与强制必读公告；
   - **触发条件防骚扰**：当主窗口处于**最小化、隐藏至系统托盘或失去焦点（用户正在操作其他软件）**时强制弹出系统原生通知；主窗口当前处于聚焦前台时仅走应用内轻 Toast，避免双弹窗重影；
   - **隐私防泄漏红线**：通知正文仅显示业务标题、发起人/节点名等事件摘要，严禁在桌面锁屏或弹窗中明文暴露薪资金额、合同底价、客户手机号等敏感字段；
   - **点击直达**：点击通知卡片立即唤醒并聚焦主窗口，若消息携带站内路由（如 `/workflow/task/{taskId}`、`/office/crm/tickets?id={id}`），前端自动导航至该路由并打开对应详情抽屉。
2. **任务栏未读数字红点角标与托盘未读态**：
   - 在 Rust 侧新增 `set_unread_badge(count: u32)` Command：
     - `count > 0` 时，在 Windows 任务栏图标右下角动态渲染带数字（`1`~`99`，超过显示 `99+`）的红色叠加角标（Overlay Icon），同时更新托盘悬停文案为 `CloudFlow Pro（X 项待办/未读）`；
     - `count == 0` 时，立即清除任务栏角标并恢复默认托盘悬停文案；
   - 前端在 `AppShell.tsx` 监听 `pendingApprovalsCount + unreadTotal` 变化，防抖（300ms）同步调用 `set_unread_badge`，退出登录时强制归零；
   - 托盘未读提醒支持在桌面设置中开关「收到紧急提醒时闪烁任务栏图标」（调用 Windows `request_user_attention` 温和提示，不抢占用户当前键盘焦点）。
3. **桌面提醒偏好设置（持久化至本地配置）**：
   - 在「个人中心 → 桌面客户端设置」分区（仅 Tauri 桌面运行时展示）提供：
     - 原生系统通知总开关（默认开启）；
     - 提醒分类勾选（审批待办与催办 / 工单与风险告警 / 公告与普通消息）；
     - 临时免打扰模式（立即静音 / 静音 1 小时 / 今日静音），托盘右键菜单同步显示「免打扰」勾选快捷项。

### 3.2 `V2-DESK-02` Windows 客户端基础体验闭环

1. **单实例防多开（`tauri-plugin-single-instance`）**：
   - 客户端启动时加系统级单实例锁；当用户重复双击桌面图标、开始菜单或触发深链时，第二实例不创建新窗口，而是将命令行参数（含 `cloudflow://` URL）转发给主实例后秒退；
   - 主实例收到回调后立即执行 `unminimize() + show() + set_focus()`，若附带有效深链则同步触发深链路由分发。
2. **开机自启开关（`tauri-plugin-autostart`）**：
   - 采用 Windows 当前用户级启动项（`HKCU\...\Run`），无需管理员 UAC 弹窗提权；
   - 支持在客户端「桌面设置」一键开启/关闭「开机自动启动」与子选项「开机自启时静默隐藏至系统托盘」（通过 `--minimized` 启动参数实现，开机不弹窗打断办公，直接静默常驻托盘接收提醒）。
3. **全局快捷键唤起与隐藏（`tauri-plugin-global-shortcut`）**：
   - 默认注册全局热键 `Alt+Shift+C`（避免与系统或常用软件的 `Ctrl+Shift+C` 冲突），支持用户在「桌面设置」中自定义组合键或关闭；
   - 按下热键时：若窗口隐藏/最小化/未聚焦 → 立即唤醒置顶；若当前已聚焦在前台 → 一键隐藏至系统托盘；
   - 若热键被本机其他软件占用，捕获注册失败并向前端返回清晰提示，绝不崩溃或阻塞启动。
4. **浏览器一键唤起客户端（自定义协议 `cloudflow://`）**：
   - 安装包自动向 Windows 注册 `cloudflow://` 协议处理器，支持两类标准指令：
     - **业务单据深链**：`cloudflow://open?path=/workflow/task/12345` → 唤起客户端，已登录则直达对应路由，未登录则记录目标路径并在登录成功后自动回跳；
     - **企业服务器配置深链**：`cloudflow://connect?api=https://oa.company.com&tenant=xinyuan&name=生产服` → 唤起客户端并打开切服确认弹窗（预填地址与企业编码）；
   - **深链安全门禁（强制校验）**：
     - `open` 指令的 `path` 必须严格以单个 `/` 开头且命中站内白名单前缀（`/dashboard`、`/workflow/`、`/tasks`、`/message/`、`/hr/`、`/oa/`、`/office/`、`/crm/`、`/schedule`、`/system/bi`），拒绝 `//`、`http:`、`javascript:`、`..` 路径穿越；
     - `connect` 指令**严禁静默覆盖服务器地址**，必须弹出可见确认框展示目标服务器域名并由员工手动点击「确认切换」，防止钓鱼链接劫持账号凭据。
5. **窗口几何状态记忆与多屏容错**：
   - 主窗口移动、缩放或切换最大化后防抖（500ms）将 `{ x, y, width, height, maximized }` 持久化至 `%APPDATA%\CloudFlow Pro\window-state.json`；
   - 下次启动恢复几何状态前，逐一比对当前可用显示器工作区（`available_monitors()`）；若记录坐标落在已拔出的副屏区域之外或尺寸小于最小窗口 `1024×640`，自动重置为当前主屏居中显示，杜绝“窗口打开在屏幕外看不见”的经典桌面故障。

### 3.3 `V2-DESK-03` 私有化在线自动更新（提示 / 强制双模式）

1. **私有化托管与零公网依赖原则**：
   - 桌面端启动后（延迟 5 秒防阻塞首屏渲染）及每隔 **6 小时**自动向当前连接的私有化服务器请求：`GET {apiBaseUrl}/auth/desktop/release/latest?arch=x64&currentVersion={ver}&currentCode={code}`；
   - 客户端标题栏菜单及「关于与更新」设置区提供「立即检查更新」手动触发按钮。
2. **双模式升级交互**：
   - **提示更新模式（`forceUpdate = false`）**：
     - 检测到更高 `versionCode` 且未命中强制门槛时，在右下角/顶栏弹出非阻断更新通知卡，展示新版本号、更新日志与安装包大小；
     - 提供「立即下载更新」「本次忽略」「跳过此版本」三选项；点击下载后后台流式下载并显示实时百分比进度条，不打断当前办公；下载并校验通过后提示「重启并安装更新」。
   - **强制更新模式（`forceUpdate = true` 或 `currentVersionCode < minSupportedVersionCode`）**：
     - 立即弹出不可关闭的全屏/模态强制升级对话框，展示版本号、强制升级原因与更新日志，屏蔽后台业务操作（仅保留顶栏「切换企业服务器」入口，防止连错服务器被锁死）；
     - 点击「立即升级」自动下载安装包、核验 SHA-256 哈希与数字签名，校验通过后自动拉起安装程序并优雅退出旧进程完成替换。
3. **双通道安装与强验签安全红线**：
   - 支持两种 Windows 安装包形态统一托管：① **MSI 安装包（`.msi`）**；② **NSIS 安装包（`-setup.exe`）**（含 Tauri Updater 签名包）；
   - **下载后强制校验**：客户端 Rust 层下载安装包至独立临时更新目录后，**必须先计算文件 SHA-256 并与服务端下发的 `packageSha256` 逐字节一致**（若配置了 Minisign 签名则同步执行公钥验签）；校验失败立即删除损坏文件并报错，严禁运行未校验通过的可执行文件；
   - 若服务端下发新版本存在缺陷，管理员在后台点「停用/撤回该版本」后，所有尚未升级的客户端立即停止推送该版本，已受影响的强制门槛自动回退至上一可用发布记录。

### 3.4 `V2-DESK-04` 私有化管理员桌面客户端发布台

1. **后台管理页（复用「系统治理」菜单体系，新增 `/system/client-releases`）**：
   - 管理员可在电脑端后台一站式管理私有化桌面客户端（以及已规划的移动端 App）发布版本：
     - **上传发布新版本**：上传 `.msi` 或 `.exe` 安装包至私有 `sys_file`（服务端自动计算并锁定 `package_sha256` 与文件字节数 `file_size_bytes`，防止手工填错哈希），填写 `versionName`（如 `2.0.0`）、递增整数 `versionCode`（如 `200`）、架构（`x64`）、升级策略（`OPTIONAL` 提示更新 / `FORCE` 强制更新）、最低兼容版本号 `minSupportedVersionCode`、可选 `updaterSignature`（Minisign 签名串）与 Markdown 更新说明；
     - **一键下发服务器接入配置**：自动生成「Windows 客户端一键连接链接（`cloudflow://connect?...`）」复制按钮与「独立 App 扫码二维码」，IT 运维发进企业群即可完成全员入网配置；
     - **版本治理操作**：支持启用、停用/紧急撤回版本（高危操作强制二次确认与 `@Audit(highRisk = true)` 审计留痕）、查看已发布历史与下载统计。

---

## 4. 数据模型、接口契约与权限/安全红线

### 4.1 数据库建表增量（`01.cloudflow-common.sql` 新增 1 张表）

新增表 `sys_desktop_release`（严格配备 `tenant_id`、`deleted`、`version` 与 4 项审计列，SQL 100% 归位 MyBatis XML）：

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| `release_id` | `BIGINT AUTO_INCREMENT` | 主键 ID |
| `tenant_id` | `BIGINT NOT NULL DEFAULT 0` | 租户 ID（`0` 表示平台全局版本，租户专属优先） |
| `os_type` | `VARCHAR(16) NOT NULL DEFAULT 'WINDOWS'` | 操作系统（本期固定 `WINDOWS`） |
| `arch` | `VARCHAR(16) NOT NULL DEFAULT 'x64'` | CPU 架构（本期默认 `x64`） |
| `installer_type` | `VARCHAR(16) NOT NULL DEFAULT 'MSI'` | 安装包形态（`MSI` / `NSIS`） |
| `version_code` | `INT NOT NULL` | 严格递增整数版本号（如 `100`、`200`） |
| `version_name` | `VARCHAR(32) NOT NULL` | 语义化展示版本号（如 `2.0.0`） |
| `force_update_flag` | `TINYINT(1) NOT NULL DEFAULT 0` | 是否强制更新（`1=强制`，`0=提示`） |
| `min_supported_version_code` | `INT NOT NULL DEFAULT 1` | 最低允许继续运行的客户端整数版本号（低于此值自动升级为强制更新） |
| `download_file_id` | `BIGINT DEFAULT NULL` | 关联 `sys_file.file_id` 托管的安装包文件 ID |
| `download_url` | `VARCHAR(500) DEFAULT ''` | 可选外链/内网静态镜像下载地址（无 `download_file_id` 时使用） |
| `file_size_bytes` | `BIGINT NOT NULL DEFAULT 0` | 安装包精确字节大小（用于客户端展示进度） |
| `package_sha256` | `VARCHAR(64) NOT NULL DEFAULT ''` | 安装包 SHA-256 十六进制校验摘要（服务端上传时自动计算） |
| `updater_signature` | `TEXT DEFAULT NULL` | 可选 Minisign 公私钥签名文本 |
| `release_notes` | `VARCHAR(2000) DEFAULT ''` | 版本更新说明 |
| `status` | `VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED'` | 状态（`DRAFT` / `PUBLISHED` / `DISABLED`） |
| `deleted` / `version` / 审计 4 列 | 标准平台列 | 逻辑删除、乐观锁、`create_by`/`create_time`/`update_by`/`update_time` |

### 4.2 后端接口清单（归属 `cloudflow-auth` + 网关白名单）

| 接口 | 权限/白名单 | 说明 |
| --- | --- | --- |
| `GET /auth/desktop/release/latest` | 网关匿名白名单（限流保护） | 入参 `arch`、`currentVersionCode`、`tenantCode`（可选）；返回 `DesktopReleaseCheckVO`（含 `hasUpdate`、`forceUpdate`、`latest` 版本信息、签名下载入口与 `packageSha256`） |
| `GET /auth/desktop/release/{releaseId}/download` | 网关匿名受限接口（仅允许下载状态为 `PUBLISHED` 且绑定的安装包文件，严禁任意 `fileId` 越权遍历） | 流式输出客户端安装包，附 `Content-Length` 与 `X-Package-Sha256` 头 |
| `GET /auth/system/desktop/releases` | `@SaCheckPermission("system:desktop-release:list")` | 管理员分页/列表查询本租户及平台桌面端发布版本 |
| `POST /auth/system/desktop/releases/upload` | `@SaCheckPermission("system:desktop-release:manage")` + `@RepeatSubmit` + `@SysLog` | 上传 `.msi`/`.exe` 安装包（上限 `200 MiB`，校验文件头魔数防伪造），自动落库 `sys_file` 并返回 `fileId`、`fileSizeBytes`、`packageSha256` |
| `POST /auth/system/desktop/releases` | `@SaCheckPermission("system:desktop-release:manage")` + `@RepeatSubmit` + `@SysLog` + `@Audit(highRisk = true)` | 创建或发布桌面端版本记录，校验 `versionCode` 必须大于当前最大已发布版本号或显式指定草稿 |
| `PUT /auth/system/desktop/releases/{releaseId}/status` | `@SaCheckPermission("system:desktop-release:manage")` + `@RepeatSubmit` + `@SysLog` + `@Audit(highRisk = true)` | 启用、停用或紧急撤回已发布版本（乐观锁并发控制） |

### 4.3 架构、代码与安全红线

1. **Java 后端铁律**：所有 Java 变量显式声明完整泛型真实类型，严禁使用 `var`；严格 1 类 1 文件与 `DTO / Entity / VO` 三层物理隔离；SQL 100% 位于 `resources/mapper/desktop/SysDesktopReleaseMapper.xml`；严禁 `Map<String, Object>` 与 `R<Object>`。
2. **安装包上传与下载安全**：
   - 上传仅放行 `.msi`（OLE2 魔数 `D0 CF 11 E0`）与 `.exe`（PE 魔数 `4D 5A`），拒绝脚本/压缩炸弹等非法文件，单文件上限 `200 MiB`；
   - 公开下载接口只能按已发布的 `releaseId` 反查绑定 `download_file_id`，绝不接受客户端传入任意 `fileId`；
   - Rust 客户端下载后强制核验 `SHA-256`（及已配置时的 Minisign 签名），仅在校验 100% 通过后方可执行安装程序。
3. **前端与桌面安全**：
   - 100% 遵循 `ui-vault` 与 `tokens.css`，TypeScript 零 `any`、零私有 `.css` 文件；
   - `cloudflow://` 深链严格白名单校验路由，切服链接强制用户弹窗二次确认；
   - 客户端本地配置文件（`desktop-config.json`、`window-state.json`、`desktop-prefs.json`）仅存服务器 URL、窗口坐标与提醒偏好，**严禁明文保存登录密码或高敏会话令牌**。

---

## 5. 非功能指标与分级验收标准

### 5.1 量化非功能指标

| 指标项 | 量化要求 |
| --- | --- |
| 启动与唤醒耗时 | 冷启动至登录/首页首屏 < `2.5s`；托盘热唤醒与全局热键还原 < `200ms` |
| 后台驻留开销 | 隐藏至托盘空载 CPU 占用 < `1%`，常驻内存稳定无持续泄漏 |
| 通知延迟 | WebSocket 推送到达至 Windows 原生 Toast 弹出延迟 < `1s` |
| 安装包上传上限 | 后端托管单个桌面安装包最大支持 `200 MiB`（`209,715,200` 字节），流式上传/下载不溢出 JVM 堆内存 |
| 兼容范围 | Windows 10（1809+）与 Windows 11 x64，支持 `100%`/`125%`/`150%`/`200%` 系统高分屏 DPI 缩放不模糊、不裁切 |

### 5.2 验收标准清单（AC-1 ~ AC-16）

| 编号 | 所属能力 | 验收标准 |
| --- | --- | --- |
| AC-1 | `V2-DESK-01` | 主窗口最小化或隐藏至托盘时，审批/工单/催办 WebSocket 推送触发 Windows 原生 Toast 通知；前台聚焦时不重复弹系统通知 |
| AC-2 | `V2-DESK-01` | 点击系统通知卡片立即唤醒置顶主窗口并跳转至对应审批或工单详情抽屉；通知正文无薪资/底价/手机号等敏感原文 |
| AC-3 | `V2-DESK-01` | 待办与未读消息总数 > 0 时任务栏图标右下角显示数字角标（`1`~`99+`）并更新托盘提示；归零或退出登录立即清除 |
| AC-4 | `V2-DESK-01` | 桌面通知总开关、分类型开关与临时免打扰（含托盘右键快捷开关）实时生效并持久化 |
| AC-5 | `V2-DESK-02` | 重复双击启动不会开出第二个进程，自动还原并置顶既有主窗口 |
| AC-6 | `V2-DESK-02` | 开启开机自启成功写入当前用户级启动项（无 UAC 弹窗），关闭后清除；勾选静默启动后开机直接缩入托盘 |
| AC-7 | `V2-DESK-02` | 全局快捷键在任意其他软件前台按下可唤起/隐藏主窗口；自定义冲突热键给出清晰提示不崩溃 |
| AC-8 | `V2-DESK-02` | 点击 `cloudflow://open?path=/workflow/task/...` 可唤起客户端并直达目标页（未登录则登录后自动回跳）；非法路径与外链被拦截 |
| AC-9 | `V2-DESK-02` | 点击 `cloudflow://connect?api=...` 必须弹出确认框由用户手动确认切服，严禁静默覆盖服务器地址 |
| AC-10 | `V2-DESK-02` | 窗口位置/尺寸/最大化状态重启后准确恢复；外接副屏断开后自动回落至主屏居中，不出现屏幕外不可见窗口 |
| AC-11 | `V2-DESK-03` | 客户端在纯内网私有化环境下启动及手动检查可正确拉取新版本信息，零外部公网依赖 |
| AC-12 | `V2-DESK-03` | 「提示更新」模式可后台下载、展示进度、点击忽略/跳过版本并一键重启安装 |
| AC-13 | `V2-DESK-03` | 「强制更新」模式（或低于 `minSupportedVersionCode`）锁定业务界面仅允许升级或切换服务器，无法绕过 |
| AC-14 | `V2-DESK-03` | 篡改安装包导致 SHA-256 或签名不匹配时，Rust 层自动拒绝执行、删除损坏临时文件并报错 |
| AC-15 | `V2-DESK-04` | 管理员后台可上传 `.msi`/`.exe`（自动计算 SHA-256、拦截伪造扩展名）、发布提示/强制版本、一键停用撤回，高危操作写入审计日志 |
| AC-16 | 全链路回归 | Windows 10/11 打包出无黑框 `.msi`（与可选 NSIS `.exe`），网页端浏览器与移动端零回归 |

---

## 6. 分阶段实施里程碑

| 里程碑 | 核心交付物 | 覆盖验收项 |
| --- | --- | --- |
| **M1：基础体验闭环（单实例 + 自启 + 热键 + 深链 + 窗口记忆）** | `src-tauri` 接入 `single-instance`、`autostart`、`global-shortcut`、`deep-link` 与多屏安全窗口记忆；前端深链安全守卫与「桌面客户端设置」分区 | AC-5 ~ AC-10 |
| **M2：原生强提醒与任务栏/托盘角标** | 接入 `tauri-plugin-notification` + Windows 任务栏数字叠加角标绘制 + 托盘免打扰开关 + `useWebSocket.ts` / `AppShell.tsx` 桥接与点击直达 | AC-1 ~ AC-4 |
| **M3：私有化发布后端与管理员发布台** | `01.cloudflow-common.sql` 新增 `sys_desktop_release` + `cloudflow-auth` 发布/校验/流式下载接口与 1:1 XML + 网关白名单 + 后台管理页 `/system/client-releases` | AC-15 |
| **M4：客户端自动更新引擎与打包验收** | Rust 层私有化下载器 + SHA-256/Minisign 验签 + 提示/强制双模式升级弹窗 + 完整单元测试 + Windows Release `.msi` 打包验证 | AC-11 ~ AC-14、AC-16 |

---

## 7. 已确认定稿口径（2027-01-02 用户确认）

| 序号 | 事项 | 定稿口径 |
| --- | --- | --- |
| 1 | 默认全局唤起热键 | `Alt+Shift+C`（避开浏览器与代码工具常用 `Ctrl+Shift+C`，设置页支持自定义或关闭） |
| 2 | 自动更新检测频率 | 启动延迟 `5` 秒检测一次，之后后台每 `6` 小时轮询一次，支持随时手动点「检查更新」 |
| 3 | 开机自启默认状态 | 安装完成后默认**不自动勾选**开机自启，由员工在「桌面设置」中自主开启（并可选开机静默缩入托盘），符合企业合规规范 |
| 4 | 后台发布台整合形态 | 在「系统治理」下新建统一「客户端发布治理」页（`/system/client-releases`），第一期完整支持 Windows 桌面端版本上传与双模式发布，预留切换页签承接移动 App 版本 |

---

## 8. 实施落地与分级验证结论（2027-01-02）

### 8.1 编译构建记录（全部通过）
- **Rust 桌面壳（Tauri 2.13.1）**：`cargo test` 与 `npm run tauri:build:msi`（含 `vite build --mode tauri` 与 WiX 3.14 打包）均退出码 `0`（已含 `TenantPackagePage` 列表字段修复重打包）。
  - 产物 1：`cloudflow-frontend/src-tauri/target/release/cloudflow-pro-desktop.exe`（`15,916,544` 字节 / `15.18 MiB`，PE Subsystem = `2` = `WINDOWS_GUI` 无黑框，已嵌入新版炭黑云流图标、受控同服 HTTP 代理及用户态 AUMID 自动注册）。
  - 产物 2：`cloudflow-frontend/src-tauri/target/release/bundle/msi/CloudFlow Pro_2.0.0_x64_zh-CN.msi`（`7,856,128` 字节 / `7.49 MiB`，SHA-256 = `1843f551b0d21921be11d53cd1340fc65938fc8921b1a31669dfb73b3dc1257f`）。
- **前端工程**：`npm run type-check`（`tsc --noEmit`）0 错误、`npm run check:charts`（`files=5; hardcoded_hex=0; direct_echarts_bypass=0`）、`npm run check-imports`（437 文件全通过）、零新增私有 `.css` 文件、新增 TS 文件零 `any`。
- **后端微服务**：`mvn -pl cloudflow-gateway,cloudflow-auth -am test`（25 模块全成功），新增 Java 文件 `var` 违规 `0` 处，`scripts/security-audit.mjs` 检查 `unprotectedEndpoints = 0`（公开受限更新/下载接口均显式标注 `@SaIgnore` + `@RateLimiter`）。

### 8.2 基本功能单元测试记录（全部通过）
- **Rust 单元单测（7/7 通过）**：多屏断开窗口几何回落、免打扰有效期过期、32×32 未读数字角标 RGBA 渲染、深链控制字符与协议拦截、SHA-256 格式校验、伪造 MSI 魔数拦截、受控同服 HTTP 代理防 SSRF 校验。
- **Java 后端单测（4/4 通过）**：`DesktopReleaseServiceTest`（2/2：伪造 `.msi` 拦截、OLE2 魔数校验与 SHA-256 计算、草稿禁止下载、发布后流式下载与头核验、提示/强制双模式、低于 `minSupportedVersionCode` 自动强更、租户专属优先、乐观锁并发冲突、紧急停用撤回自动回退）+ `MobileAppServiceTest`（2/2 回归通过）。
- **前端逻辑断言（30/30 通过）**：`scripts/check-desktop-v2.ts`（8/8：深链白名单/防穿越拦截、`cloudflow://connect` 校验、通知正文 PII/薪资/底价脱敏、通知分类与紧急度、免打扰窗、私有化下载链接拼接）+ `scripts/check-mobile-foundation.ts`（22/22 回归通过）。

### 8.3 测试服（`192.168.1.173`）联调部署与分级回归记录（2027-01-02）
- **数据库迁移已执行**：已在 `192.168.1.173` MySQL `cloud_flow_db`（`--default-character-set=utf8mb4`）执行 `20270102-v2-mobile-desktop-release.sql` 与 `20270102-platform-superadmin-decouple.sql`，已核实 `sys_desktop_release`、`sys_mobile_app_release`、`sys_mobile_device` 三张表与菜单 `2420`/`2421`/`2422` 入库生效。
- **服务端与真实 `.msi` 发布全链路回归通过**：
  - `/data/cloudflow/native.env` 的 `CLOUDFLOW_CORS_ALLOWED_ORIGINS` 已追加 `http://tauri.localhost`；`/data/cloudflow/native/nginx/nginx.conf` 已设置 `client_max_body_size 256m`、修正 `client_body_temp` 属主为 `cloudflow` 并新增 `/ws/` 代理；直连网关 `OPTIONS`/`GET http://192.168.1.173:19000/auth/bootstrap` 实测返回 HTTP `200` 且 `Access-Control-Allow-Origin: http://tauri.localhost`。
  - 使用平台总管登录态在 `/system/client-releases` 完成真实 `.msi`（`7,856,128` 字节）端到端闭环：上传校验魔数与 SHA-256 一致（HTTP `200`）→ 创建 `DRAFT` 草稿对外不可见（`hasUpdate=false`）→ 发布 `PUBLISHED` 后 `currentVersionCode=199` 命中更新、`currentVersionCode=200` 无需更新 → 直连 `19000` 网关流式下载 `7,856,128` 字节且 SHA-256 一致 → 紧急停用 `DISABLED` 后更新回落且下载被拒 → 验收完毕已清除测试版本记录及托管文件。
  - 三套账号真实登录态交互回归（`platform/superadmin`、`xinyuan/admin`、`zhongtai/admin`）全部通过，详见证 [底层XML迁移全仓部署与回归验证记录-20261230.md](../design/底层XML迁移全仓部署与回归验证记录-20261230.md)。

### 8.4 未执行检查与后续待办（未记为通过）
- 以下依赖物理外设或本机安装覆盖的桌面真机项尚未执行，未记为通过：
  - 真实多显示器物理拔插后的窗口自动回落主屏验证。
  - 真实 Windows 通知中心点击弹窗唤醒并深链跳转业务页验证。
  - 在目标 Windows 机器上将旧版 `.msi` 通过安装包覆盖升级至新版 `.msi` 的静默安装覆盖验收。
