> **【发给 Neon 的执行提示词 — 直接复制下方这一句】**
> ```text
> 请完整阅读 D:\CloudFlowPro\docs\prd-refactor\00-全局重构总纲与架构规范-PRD.md 与 D:\CloudFlowPro\docs\prd-refactor\04-人力资源HR重构-PRD.md，严格沿用已定稿的 ui-vault 设计系统与全局架构红线（严禁 Java var、强制一类一文件、严格 DTO/Entity/VO 三层隔离、100% SQL 归位 XML、零兼容兜底、零私有 CSS），全量推倒重做 cloudflow-service-hr 后端与前端人力资源全部页面（物理删除万能反射神类 HrTypedCrudService 并解除 92 个 Entity 对 *Payload 的继承，彻底拆分 40 个多类混装 Controller 文件，补齐 92 个缺失 XML 并清除跨库直插 sys_user 越界 SQL，打通唯一入职管道、异动/考勤申诉/招聘需求工作流、OA 出差同步考勤及统一绩效周期闭环；前端物理删除 pages/hr/salary/* 200KB 死代码、compensation.ts 假算税函数、拉全员百次请求 N+1 及手输数字 parentId 的 HrSubRecordCrudPage 7 个子表页，将平铺 56+ 个菜单收口为 8 大管理工作台 + 1 个员工自助中心），同步更新菜单种子并确保 mvn -DskipTests install 与前端 npm run type-check && npm run build 零错误通过。
> ```

# 人力资源 HR 模块重构 PRD（04-人力资源 HR）

> 对应微服务：`cloudflow-service-hr`（后端最大模块：847 个 Java 文件、116 个 `@RestController` 塞在 40 个文件里、611 个端点、134 个 Mapper 仅 42 个 XML、119 张物理表）
> 对应前端范围：`pages/hr/**`（95+ 个文件）、根目录散落页（`LeaveApplicationPage`、`OvertimeApplicationPage`、`AttendanceSupplementPage`）、`pages/admin/attendance/*`、`services/api/hr.ts` + `services/api/hr/*`（30+ 个文件）
> 重构准则：**彻底废除 1040 行万能反射神类 `HrTypedCrudService`**、彻底拆分 40 个多类混装 Controller 文件、补齐 92 个缺失 XML、消灭 `pages/hr/salary/*` 200KB 死代码、消灭让用户手敲数字 `parentId` 查子表的 7 个孤岛页、将平铺 56 个菜单收口为飞书人事级「8 大专业工作台 + 1 个员工自助中心」

---

## 1. 全量业务功能端到端流程梳理与断点修复

### 1.1 五大 HR 业务子域标准闭环图

```mermaid
flowchart TD
    subgraph H1["1. 组织编制与员工全生命周期 (Core HR)"]
        O1["职位族 / 职级体系 / 标准职位 / 部门年度编制管控"]
        O2["唯一入职管道(Offer转化或直接入职审批 → 自动同步建 sys_user + hr_employee + 扣编制)"]
        O3["员工 360 花名册档案抽屉(基本信息/劳动合同电子签/教育工作经历/银行卡个税/家庭紧急联系人/技能矩阵)"]
        O4["试用期转正审批 / 调岗调薪审批 / 离职申请审批 → 离职面谈 + 跨模块交接 → 离职经济补偿精确结算(BigInteger分数运算+OA打款/收款闭环)"]
    end
    subgraph H2["2. 招聘配置与内部推荐"]
        R1["招聘需求审批 → 职位发布与渠道统计 → 简历解析与候选人阶段推进 → 面试评价 → Offer审批发放"]
        R2["员工内推查重 → 转候选人追踪入职/转正 → 内推奖金核算审批 → 自动写入变动薪资项随批次发薪"]
    end
    subgraph H3["3. 假勤排班与假期台账"]
        A1["13字段精细班次(含跨天夜班/休息段) + 排班指派 + 调班/换班(同伴确认+审批)"]
        A2["原始打卡(GPS围栏+照片，永不覆盖) → 日考勤判定引擎(融合节假日三级日历/请假/加班/OA出差/补卡申诉) → 月度考勤封账"]
        A3["20+字段假期类型 → 假期周期与政策(按司龄/入职日折算+按月累积) → 不可变假期额度台账(冻结/扣减/释放/FIFO结转过期/离职折现)"]
        A4["考勤补卡申诉(走工作流+自动补MANUAL卡重算) | 加班申请(打卡工时核验+转调休台账或加密加班费)"]
    end
    subgraph H4["4. 薪酬核算、中国个税、福利与员工借款"]
        C1["薪资等级/薪资项/薪资方案 → 员工定薪调薪档案 + 社保公积金方案 + 专项附加扣除核验"]
        C2["算薪批次(前置锁定检查 → 出勤折算+变动项+社保+中国7级累计预扣预缴个税+借款自动抵扣 → 提交SHA-256防篡改封存 → 发放工资条确认 → 差错补正批次)"]
        C3["员工借款申请审批 → 联动OA付款单打款入账 → 工资批次自动抵扣/手工还款/核销/离职结算冲抵 | 员工福利与积分商城"]
    end
    subgraph H5["5. 绩效考核、培训人才与员工关系"]
        P1["统一绩效周期(草案→目标制定与确认→过程评分/360评估→校准会议与强制分布→结果发布与绩效申诉→联动调薪/人才九宫格)"]
        P2["培训计划/课程/场次/报名考试/证书自动沉淀技能证据 + 服务期培训费离职追偿"]
        P3["员工申诉通道(利益冲突回避指派→调查解决→满意度确认) → 升级劳动争议案件(调解/仲裁子记录同抽屉闭环) + 工伤全流程案件抽屉"]
    end
```

### 1.2 实测核心业务断裂点与乱象修复清单

| 业务子域 | 现状真实代码断裂、假数据与双轨冲突（实测证据） | 彻底净身与闭环修复方案 |
| --- | --- | --- |
| **入职 4 套入口互相打架** | ① `POST /employees` 直接裸插员工表；② `POST /employees/onboarding-requests` 走 `HR_EMPLOYEE_ONBOARDING` 审批，通过后只插 `hr_employee` **不建登录账号 `sys_user`**；③ `OFFER` 审批回调 `autoCreateEmployeeFromOffer` 跨库直插 `sys_user` + `hr_employee`，绕过待入职流程；④ `POST /recruitment/offers/{id}/convert-to-onboarding` 又建一条不走工作流的 `HrLifecycleApplication(ONBOARDING)`！ | **收口为唯一标准入职状态机**：Offer 接受后自动生成待入职单（或 HR 直接新建入职单）→ 走 `HR_EMPLOYEE_ONBOARDING` 审批与入职报到确认 → 通过 Feign 调用 `POST /inner/auth/users/provision-from-hr` 标准开通登录账号并写入 `hr_employee`、扣减编制 `hr_headcount`（禁止 HR 跨库直插 `sys_user`！仅系统初始化导历史花名册保留批量导入入口） |
| **转正/调岗/离职、考勤申诉、招聘需求全部绕过工作流** | `HrWorkflowCallbackServiceImpl` 明明写了 `case "HR_LIFECYCLE"` 和 `case "HR_ATTENDANCE_APPEAL"`，但 `HrLifecycleService.changeApplicationStatus`（转正/调岗/离职）、`HrAttendanceAppealServiceImpl`（考勤申诉）、`HrRecruitmentService.changeRequisitionStatus`（招聘需求）全都直接调数据库改状态为 `APPROVED`，**完全绕过了工作流引擎**！ | 全部接入第 00 总纲定义的统一 Outbox 工作流协议：提交即发起对应流程（`HR_REGULARIZATION` / `HR_TRANSFER` / `HR_RESIGNATION` / `HR_ATTENDANCE_APPEAL` / `HR_RECRUITMENT_REQUISITION`），删除直接把状态硬改成 `APPROVED` 的后门接口 |
| **补卡与出差两处彻底断链** | 1. 根目录 `AttendanceSupplementPage.tsx`（死页面）调 `/attendance/time-requests` 写 `SUPPLEMENT` 记录，考勤重算引擎 `calculateFromFacts` **完全无视 `SUPPLEMENT` 记录**，补了也白补；<br/>2. 员工在 OA `BusinessTripPage` 提的出差单存在 OA `biz_business_trip` 表，而 HR 考勤引擎去查 HR 自己的 `hr_time_request(BUSINESS_TRIP)` 表，两边从不通信，**员工出差审批通过照样被判旷工**！ | 1. **物理删除 `AttendanceSupplementPage.tsx` 与 `attendanceSupplement.ts`**，补卡统一走「考勤异常申诉」（审批通过自动写入 `MANUAL` 打卡并重算当日与当月考勤）；<br/>2. OA 出差单审批通过/撤销时通过 Outbox 发送标准事件至 HR 写入有效出差时段，考勤引擎精准识别为 `BUSINESS_TRIP` |
| **三代绩效代码叠床架屋 + 无独立绩效结果申诉** | V1 泛型裸表 CRUD（`HrPerformanceObjectiveCrudController`）+ V2 目标树（`HrPerformanceObjectiveController`，硬编码 `createBy="admin"` 且提交不走审批）+ V3 考核周期（`HrAppraisalController`，为防 V1/V2 捣乱还专门写了 `HrAppraisalGuard` 拦截器！）三代并存；而绩效结果申诉竟让员工去通用投诉页手选 `grievanceType="PERFORMANCE"` | **彻底砍掉 V1 裸 CRUD Controller、砍掉 `HrAppraisalGuard` 补丁、合并 V2 目标树与 V3 考核周期为唯一「绩效考核周期体系」**；在员工我的绩效结果抽屉内直接提供「发起结果申诉」闭环按钮 |
| **前端生产服务层写死假算税/假社保函数 + 灾难级百次请求 N+1** | 1. **`services/api/hr/compensation.ts:124-156` 在生产环境硬编码假返回**：`calculateEmployeeInsurance` 恒返回 `0`、`calculateTax` 恒返回 `taxAmount: 0`！<br/>2. **`services/api/hr/employee.ts:80` & `employee-records.ts:29,50` 灾难级 N+1**：为按 ID 查 1 条紧急联系人/合同/档案，前端先分页 `500` 条循环拉取全公司所有员工，再用 `Promise.all(employees.map(e => list(e.id).catch(() => [])))` **连发几百个 HTTP 请求并静默吞掉所有 403/500 报错**！ | 1. **立即删除前端 `compensation.ts` 中所有假计算桩函数**，算薪与个税试算 100% 调用后端真实 `HrPayrollTaxCalculator` 预览接口；<br/>2. **彻底删除前端全表遍历查找逻辑**，员工子记录统一通过员工 360 抽屉聚合接口 `GET /hr/employees/{id}/profile-drawer` 或标准主键接口 `GET /hr/employee-contracts/{id}` 1 次读取！ |
| **在职/收入证明模板假数据 & 劳动争议崩溃 Bug** | 1. `HrCertificateServiceImpl` 开具收入证明 PDF 时未注入员工真实薪资数字，只渲染空泛套话；<br/>2. `HrLaborDisputeServiceImpl` 启动工作流时把 `applicantEmployeeId` 错当成 `startUserId` 传给流程引擎（必错人或报错），且分页查询 `page()` 循环逐行校验权限抛 403，只要列表里有 1 条受限争议就导致整个列表页白屏报错！ | 1. 收入证明按员工近 12 个月已发工资条真实税前均值/总额注入 Freemarker PDF 模板；<br/>2. 修正 `employeeId -> userId` 映射；争议与申诉列表权限下沉到 XML `WHERE` 数据范围过滤，严禁在分页后循环抛 403 炸毁整页 |

---

## 2. 后端头号架构毒瘤清理：废除 `HrTypedCrudService` 与 40 个多类混装文件

### 2.1 为什么必须彻底删除 `HrTypedCrudService`（1040 行万能反射神类）

实测 `com.cloudflow.hr.service.HrTypedCrudService` 是全仓最严重的反模式集中营：
1. **彻底摧毁 DTO / Entity / VO 边界**：该类直接接收 `Map<String, Object>` 或让数据库 `@TableName` 实体继承 DTO（如 `HrShift extends HrShiftPayload`、`HrLeaveType extends HrLeaveTypePayload` 等 **57 组畸形继承**），用 `ObjectMapper.convertValue` 和反射 `Field.setAccessible(true)` 把实体转成 `LinkedHashMap<String, Object>` 返回，再按列名字符串集合 `MASK_COLUMNS`（如包含 `"amount"`、`"phone"`）盲目涂抹字段！
2. **补丁叠补丁失控**：后期批次 D / H2 重写加班、绩效周期、假期规则时不敢删通用 CRUD，就在 `HrTypedCrudService` 内部塞满 `assertHWrite`、`appraisalGuard`、`recruitmentIdentities`、`grievanceAccess` 等硬编码拦截钩子，形成 1040 行不可维护的泥球。
3. **动态拼装无索引 `QueryWrapper`**：将前端传来的任意 Map key 反射匹配数据库列动态拼 `QueryWrapper`，脱离 XML 管控。

**净身重构铁律**：
- **物理删除 `HrTypedCrudService.java` 及 `MapConverters` 调用**；
- **解除全部 92 个 `domain/entity/*.java` 对 `domain/dto/*Payload` 的继承关系**：Entity 仅保留物理表字段；按业务聚合根建立独立的 `*QueryDTO`、`*SaveDTO` 与 `*VO`（已包含关联员工姓名 `employeeName`、工号 `empNo`、部门名 `deptName`、职位名 `positionName`，彻底终结前端打开每个 HR 页面都要并发拉全量员工表和部门树在浏览器里做 `id -> name` 字典翻译的荒唐做法！）。

### 2.2 拆分 40 个多类混装 Controller 文件 & 补齐 92 个 XML Mapper

1. **一类一文件拆分并收口 Controller（从 116 个零碎包级私有类 → 22 个规范领域 Controller）**：
   - 彻底拆解 `HrAttendanceResourceControllers.java`（单文件塞了 14 个 `@RestController`！）、`HrCompensationResourceControllers.java`（10+ 个）、`HrCoreResourceControllers.java`、`HrPerformanceResourceControllers.java`、`HrRecruitmentResourceControllers.java`、`HrTalentResourceControllers.java`、`HrTrainingResourceControllers.java`、`HrBenefitResourceControllers.java`、`HrTrainingCertificateControllers.java`、`HrTrainingWorkflowControllers.java`、`HrBatch2P1Controllers.java`；
   - 按子域合并为单一职责公开类：`HrOrganizationController`、`HrEmployeeController`、`HrLifecycleController`、`HrExitSettlementController`、`HrSkillController`、`HrRecruitmentController`、`HrReferralController`、`HrShiftScheduleController`、`HrAttendanceController`、`HrLeaveController`、`HrOvertimeController`、`HrCompensationConfigController`、`HrPayrollBatchController`、`HrAdvanceController`、`HrBenefitMallController`、`HrAppraisalController`、`HrTrainingController`、`HrTalentController`、`HrEmployeeRelationController`、`HrEssWorkspaceController` 及 `controller/inner/InnerHr*Controller`。
2. **SQL 100% 归位 XML（补齐 `134 - 42 = 92` 个缺失 XML）**：
   - 移除 `HrPayrollCorrectionMapper.java:9` 的 `@Select("""...""")` 多行文本块 SQL、移除 `HrWorkInjuryAccess.java` 与 `HrSeveranceRuleRequests.java` 中的内嵌 SQL 片段，全部迁入 XML；
   - 清除 `HrLookupMapper.xml` 等处跨服务直接 `INSERT INTO sys_user` 或直查异库表的越界 SQL，统一改走 `cloudflow-auth` 内部 Feign 接口。

---

## 3. 前端 HR 页面大收口：砍掉 200KB 死代码、消灭手输 ID 子表页、56 菜单收敛为 8+1 工作台

### 3.1 立即物理删除的前端死代码与垃圾组件

1. **整目录删除 `src/pages/hr/salary/`（5 个文件共 ~200 KB 零引用死代码）**：`SalaryFormDialogs.tsx`、`SalaryFoundationDialogs.tsx`、`SalaryFoundationSections.tsx`、`SalaryPrimarySections.tsx`、`SalaryTaxDialogs.tsx`。
2. **删除孤儿死页面与旧兼容考勤页（~85 KB）**：`src/pages/AttendanceSupplementPage.tsx`、`src/services/api/attendanceSupplement.ts`、`src/pages/admin/attendance/AttendanceCheckIn.tsx`、`src/pages/admin/attendance/AttendanceRule.tsx`、`src/pages/admin/attendance/admin-attendance.css`、`src/services/api/admin.ts`（旧考勤兼容适配层）、`src/pages/hr/benefit/HrMallItemAdminPage.tsx`。
3. **彻底删除反人类通用子表页组件 `src/pages/hr/components/HrSubRecordCrudPage.tsx` 及全部 7 个迫使用户手动输入数字 `parentId` 才能看数据的子菜单页**：
   - 工伤 4 个子页面（`HrWorkInjuryInvestigationPage`、`HrWorkInjuryTreatmentPage`、`HrWorkInjuryCompensationPage`、`HrWorkInjuryRehabilitationPage`）→ 全部收进工伤案件主表的右侧详情抽屉 4 个子 Tab！
   - 劳动争议 2 个子页面（`HrDisputeMediationPage`、`HrDisputeArbitrationPage`）→ 全部收进劳动争议案件主表的右侧详情抽屉「调解记录 / 仲裁记录」子 Tab！
4. **删除 17 个只有 3~9 行代码的 `mine={true}` 空壳包装页**（`OvertimeApplicationPage.tsx`、`LeaveApplicationPage.tsx`、`HrEssGrievancePage.tsx`、`HrEssAdvancePage.tsx`、`HrEssReferralPage.tsx`、`HrEssAppraisalPage.tsx`、`HrEssShiftRequestPage.tsx`、`HrEssShiftInvitationPage.tsx`、`HrEssTaxDeductionPage.tsx` 等）以及 `HrDomainWorkspace.tsx`、`Hr09Shared.tsx`、`RuleWorkspace.tsx`、`SkillShared.tsx`、`AppraisalShared.tsx` 等私造小 UI 框架和全部 11 个 HR 私有 `.css` 文件。

### 3.2 对标飞书人事的「8 大管理工作台 + 1 个员工自助中心」目标页面与聚合接口表

| 目标标准页面（`pages/hr/`，侧栏仅保留这 9 个菜单入口） | 整合收纳的原 56+ 个碎片菜单/页面 | 前端驱动后端的首屏与抽屉单接口契约（消灭 11 并发瀑布流） |
| --- | --- | --- |
| **1. `HrOverviewPage.tsx`（HR 经营工作台）** | 原 `HrDashboardPage` | `GET /hr/dashboard/overview`（一次返回在职编制结构、本月入转调离待办、算薪考勤进度、资质合同到期预警，5 请求 → 1 请求） |
| **2. `HrPeopleOrgPage.tsx`（组织编制与员工花名册）** | `HrEmployeePage`、`HrEmployeeWorkspace`、`HrOrganizationPage`、`HrSkillPage`、`HrSkillGapPage` | 左部门编制树 + 右高密度花名册（`GET /hr/employees` XML 直接带出部门/职位/职级/状态）+ **880px 员工 360 档案抽屉 `GET /hr/employees/{id}/profile-drawer`**（一次聚合基本信息、合同签章、经历、薪酬卡号、家庭联系人、技能差距） |
| **3. `HrLifecycleSettlementPage.tsx`（入转调离与离职结算中心）** | `HrLifecyclePage`、`HrResignationHandoverDialog`、`HrExitInterviewPage`、`HrFinalSettlementPage`、`HrSeveranceRulePage` | 异动看板（待入职/试用期转正/调岗/离职交接与面谈/离职经济补偿结算/补偿规则 Tabs）；点击离职单滑出「交接 → 面谈 → 补偿结算试算与打款」全链路一体抽屉 `GET /hr/settlements/{id}/workspace` |
| **4. `HrRecruitmentPage.tsx`（招聘与内推工作台）** | `HrRecruitmentPage`（原挂载并发 7 请求）、`HrReferralPage` | 招聘需求 / 职位与渠道 / 候选人漏斗看板（拖拽推进面试与发 Offer 抽屉）/ 内部推荐与奖金 Tabs；按激活 Tab 单接口分页取数（7 并发 → 1 请求） |
| **5. `HrAttendanceLeavePage.tsx`（假勤排班与假期工作台）** | `HrAttendancePage`（原 11 并发请求！）、`HrOvertimePage`、`HrShiftRequestPage`、`HrAttendanceAppealPage`、`rules/{HrLeaveType,HrLeavePeriod,HrLeavePolicy,HrLeaveAllocation,HrOvertimeType}Page` | 每日考勤与月度封账 / 排班日历矩阵与班次 / 请假与额度台账 / 加班与调班审核 / 补卡申诉 / 假勤规则配置（抽屉式收纳 20 字段假期规则与 13 字段班次），**挂载 11 并发降为按当前视图 1 个聚合接口** |
| **6. `HrPayrollAdvancePage.tsx`（薪酬个税、借款与福利中心）** | `HrCompensationPage`（原 11 并发请求！）、`HrAdvancePage`、`rules/HrAdvancePolicyPage`、`benefit/{HrBenefitRequest,HrPointAccount,HrMall,HrMallOrder}Page` | 月度算薪批次向导（前置检查→累计预扣个税明细→防篡改封存→发薪确认→差错补正）/ 员工定薪与社保个税专项档案 / 员工借款与抵扣台账 / 薪资方案与福利商城管理 |
| **7. `HrPerformanceTalentPage.tsx`（绩效周期与人才发展中心）** | `HrAppraisalCyclePage`、`HrPerformancePage`、`HrPerformanceResultPage`、`talent/{Dashboard,Review,NineBox,Calibration,Succession,Pool,Development,Archive}`（8 页！）、`HrTraining*`（8 页！） | 收敛为 3 个清晰二级入口或统一中心：① 绩效考核周期工作台（含校准与九宫格联动）；② 培训与证书中心（计划/课程场次/考试证书/服务期追偿 Tabs）；③ 人才盘点与继任梯队（消灭 16 个同质化小表格菜单！） |
| **8. `HrEmployeeRelationPage.tsx`（员工关系、申诉与工伤中心）** | `HrGrievancePage`、`HrLaborDisputePage` + 2 个争议子表页、`HrWorkInjuryPage` + 4 个工伤子表页 | 员工申诉处理 / 劳动争议案件（抽屉内直接维护调解、仲裁与证据链）/ 工伤案件（抽屉内直接维护调查、治疗、赔付与康复记录，**彻底告别手输数字 `parentId`！**） |
| **9. `HrEssCenterPage.tsx`（统一员工自助服务中心 ESS）** | 原 `HrEssPortalPage` + 17 个散落 `HrEss*Page` 菜单（工资条、打卡、请假与额度、加班、调班与换班邀请、个税专项扣除、证明开具 PDF、我的绩效、我的合同签署、我的技能与课程、我的借款、我的内推、员工申诉、福利积分商城） | 对标飞书「假勤 / 薪酬 / 人事自助」一站式个人中心：顶部个人假勤余额、待确认工资条与排班卡片 + 快捷办理区（打卡、请假、加班、调班、开证明、借款、内推、申诉全部滑出标准抽屉就地提交，首屏仅调 `GET /hr/ess/overview` **1 个接口**！） |
