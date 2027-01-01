# 人力资源 HR 模块 V2 深度演进 PRD

> 文档编号：`PRD-V2-03` ｜ 覆盖条目：`V2-HR-01` ~ `V2-HR-05`  
> 归属微服务：`cloudflow-service-hr`（联动 `cloudflow-common-esign`、`cloudflow-service-oa`、`cloudflow-service-workflow`、`cloudflow-auth`）  
> 对应前端范围：`src/pages/hr/HrRecruitmentPage.tsx`、`HrPerformanceTalentPage.tsx`、`HrAttendanceLeavePage.tsx`、`HrPayrollAdvancePage.tsx`、`HrEssCenterPage.tsx` 及外部公开招聘门户页 `src/pages/public/CareersPortalPage.tsx`  
> 演进原则：**纯业务深度打磨（无 AI）**，在稳固第一版 120 张核心人事/假期台账/中国累计预扣个税/离职结算基础之上，攻克招聘体验、过程 OKR 协同、数字化在线学习、复杂排班弹性工时与发薪风控审计 5 大业务深度短板。

---

## 1. 模块现状实测基线与深化边界

### 1.1 第一版现状实测（2026-12-31）

| 子模块 | 现有核心物理表与页面 | 第一版已实现能力（保留复用） | 第一版深度短板（V2 突破重点） |
| --- | --- | --- | --- |
| **招聘配置** | `hr_recruitment_requisition`、`hr_candidate`、`hr_interview`、`hr_offer`、`hr_recruitment_identity`；`HrRecruitmentPage.tsx` | 招聘需求审批、候选人列表登记、面试记录（单段评语+总分）、Offer 审批转待入职、内推查重与奖金 | 无自定义阶段招聘漏斗看板；无对外公开企业招聘门户页供求职者自主投递；面试评价非结构化且多人面试互可见易跟风；Offer 无外部电子签收；录用到报到之间缺少入职前 Pre-boarding 资料自助预填包 |
| **绩效与目标** | `hr_appraisal_cycle`、`hr_appraisal_kra`、`hr_appraisal_result`、`hr_performance_objective`、`hr_talent_review`；`HrPerformanceTalentPage.tsx` | 期末考核周期、KRA 权重公式打分、强制分布校准、绩效申诉、人才九宫格 | 仅管期末算账，缺乏过程目标管理——无公司→部门→个人三层 OKR 目标对齐树、无周/双周 KR 进展 Check-in 信心追踪、无持续反馈表扬与主管 1-on-1 面谈行动闭环 |
| **培训与考试** | `hr_training_plan`、`hr_training_course`、`hr_training_session`、`hr_training_enrollment`、`hr_exam_paper`、`hr_employee_skill` | 线下培训班次报名签到、基础附件课件、题库与考卷、培训证书与服务期追偿 | 缺乏在线学习管理系统（LMS）结构——课程无章节/课时层次、无岗位/入职必修学习路径自动指派、无在线视频/图文断点续学与有效学时校验、考试缺乱序防作弊与完课自动沉淀技能矩阵 |
| **考勤与排班** | `hr_shift`（26 列）、`hr_schedule_assignment`、`hr_attendance_checkin`、`hr_attendance_record`、`hr_leave_ledger`；`HrAttendanceLeavePage.tsx` | 13 判定字段精细班次、原始打卡不可覆盖、节假日三级日历、不可变假期台账、加班与调班审批 | 排班只能逐人逐日指派，面对工厂/客服/运维“四班三运转”等周期规律轮班操作极其繁琐；缺乏弹性工时带宽与工时银行（Time Bank）跨日盈亏自动冲抵机制 |
| **薪酬核算** | `hr_payroll_batch`（30 列）、`hr_payroll_batch_employee`、`hr_salary_slip`、`hr_tax_slab`；`HrPayrollAdvancePage.tsx` | 薪资批次运算、中国 7 级累计预扣个税、借款自动抵扣、SHA-256 防篡改工资条、差错补正 | 批次算完直接提交审批，缺少“发薪前自动环比差异审计门禁”：无法自动预警实发暴涨暴跌、无法自动拆解差额原因（调薪/缺勤/跳档/提成），人工肉眼核对极易发生发错薪重大事故 |

### 1.2 明确不做清单

1. 不自建第三方招聘网站（BOSS/智联/猎聘）非官方爬虫抓取；外部渠道继续通过标准公开门户直投、简历上传与渠道追踪码统计转化率。
2. 不重构已经深度落地的不可变假期台账引擎、中国累计预扣个税算法与离职经济补偿结算引擎。

---

## 2. GitHub 标杆项目拆解与移植边界

| 能力编号 | 对标开源项目 | 实测许可证 | 合规使用边界 | 移植核心机制 | 舍弃冗余部分 |
| --- | --- | --- | --- | --- | --- |
| `V2-HR-01` | `horilla-opensource/horilla` + `documenso` | LGPL-2.1 / AGPL-3.0 | 仅借鉴领域模型与交互范式，100% 自主编写代码 | 招聘阶段看板与门禁、公开招聘门户、结构化背靠背面试评分卡（Scorecard）、电子签 Offer 与入职前 Pre-boarding 任务包 | 舍弃第三方视频面试 SDK 内嵌与商业付费招聘广告聚合 |
| `V2-HR-02` | `operately/operately` + `open-okr` | Apache-2.0 / AGPL-3.0 | Operately 可借鉴 Check-in 架构；OpenOKR 仅借鉴语义 | 公司-部门-个人 OKR 目标对齐树、周/双周 KR Check-in（信心红黄绿灯+趋势曲线）、1-on-1 面谈纪要与行动项续接 | 舍弃独立团队聊天室功能（复用现有消息中心与 IM） |
| `V2-HR-03` | `frappe/lms` | AGPL-3.0 | 仅借鉴课程层级与学习追踪模型，100% 自主编写代码 | 课程→章节→课时分层编排、学习路径（Learning Path）按岗位自动指派、断点续学心跳校验、乱序防作弊考试与自动颁证写技能 | 舍弃面向 C 端收费卖课支付购物车与讨论社区论坛 |
| `V2-HR-04` / `05` | `horilla` + `frappe/hrms` | LGPL-2.1 / GPL-3.0 | 仅借鉴规则模型，100% 自主编写代码 | N 天循环轮班模板多班组错峰批量生成、弹性核心时段与不可变工时银行台账、发薪前环比异常波动自动审计与确定性财务归因拆解 | 舍弃多国非中国税制（印度 PF/ESI 等）本地化规则 |

---

## 3. 端到端核心业务流程与状态机

### 3.1 招聘门户到入职前 Pre-boarding 无缝闭环（`V2-HR-01`）

```mermaid
flowchart LR
    REQ["已批招聘需求"] --> POST["一键发布至企业招聘门户<br/>/careers/{tenantCode}"]
    POST --> APPLY["外部求职者自助投递<br/>(手机号/邮箱90天防重查重)"]
    APPLY --> BOARD["招聘自定义漏斗看板<br/>(拖拽流转 + 阶段门禁校验)"]
    BOARD --> INT["面试排期(联动OA日程防冲突)<br/>→ 多面试官背靠背结构化评分卡"]
    INT --> OFFER["Offer 审批 → 电子签外发<br/>(复用 cloudflow-common-esign)"]
    OFFER -- "候选人 OTP 验签接受" --> PRE["自动触发入职前 Pre-boarding 包<br/>(候选人提前填花名册/传证件/看入职指南)"]
    PRE --> ONB["HR 审核通过 → 报到日一键建档开通账号<br/>+ 自动指派新员工 LMS 学习路径"]
```

### 3.2 算薪批次前置差异审计风控门禁（`V2-HR-05`）

```mermaid
flowchart LR
    CALC["算薪批次核算完成 CALCULATED"] --> AUDIT["自动生成环比差异审计报告<br/>(逐人对比上期实发/应发/社保/个税/借款)"]
    AUDIT --> CHECK{"异常分级判定"}
    CHECK -- "存在红线阻断项<br/>(负实发 / 重复算薪 / 缺银行卡)" --> BLOCK["强制阻断提交<br/>(须修正源数据并重算)"]
    CHECK -- "存在高波动预警项<br/>(环比变动≥15%或≥2000元)" --> REVIEW["展示逐项确定性归因拆解<br/>(调薪/缺勤/提成/个税跳档)"]
    REVIEW --> CONFIRM["薪酬专员逐条核验签注确认"]
    CHECK -- "无异常项" --> SUBMIT["解锁提交算薪审批流<br/>(审计报告作为不可篡改审批附件归档)"]
    CONFIRM --> SUBMIT
```

---

## 4. 详细功能需求规范

### 4.1 `V2-HR-01` 招聘 ATS 深度升级（漏斗看板、招聘门户、评分卡与 Pre-boarding）

1. **可配置招聘阶段漏斗看板**：
   - 支持按租户维护默认招聘阶段（`hr_recruitment_stage`，并允许单个招聘需求覆盖）：如 `APPLIED`（新投递）→ `SCREENING`（简历初筛）→ `INTERVIEW_1`（初试）→ `INTERVIEW_2`（复试）→ `FINAL_REVIEW`（终面谈薪）→ `OFFER` → `PREBOARDING` → `HIRED` / `REJECTED`；
   - 每个阶段可配置门禁规则：`require_scorecard_flag`（必须所有本轮面试官提交评分卡方可拖入下一阶段）、`stay_warn_days`（阶段停留超期天数预警，超期在看板卡片标红）、`auto_notify_candidate_flag`（流转时是否向候选人发送进度邮件）；
   - `HrRecruitmentPage.tsx` 提供「表格 / 漏斗看板」双视图一键切换，拖拽候选人入淘汰列强制选择标准淘汰归因（薪资不匹配/技能不符/候选人放弃等）并可一键沉淀至人才库（`TALENT_POOL`）供后续激活。
2. **公开企业招聘门户（Career Site）**：
   - 从已通过审批的 `hr_recruitment_requisition` 创建对外岗位发布单（`hr_job_posting`：展示职位名称、城市、岗位职责、任职要求、是否公开薪资区间、自定义补充提问字段、截止日期与上下架开关）；
   - 开放独立匿名门户路径 `/careers/{tenantCode}`（仅展示已上架且 `tenant` 启用招聘门户的岗位），候选人可按城市/部门/关键词检索职位、上传 PDF/Word 简历与填写基本信息自助投递，提交后生成脱敏进度查询码并邮件发送确认回执；
   - 服务端执行防刷限流 + 90 天同岗位防重复投递校验（复用 `hr_recruitment_identity` 哈希指纹），避免垃圾投递污染候选人池。
3. **结构化背靠背面试评分卡（Scorecard）与日程防冲突**：
   - 按岗位族或具体职位配置评分卡模板（`hr_interview_scorecard_template` + `hr_interview_scorecard_item`），每项设定考察维度（如技术深度、业务理解、团队协作）、权重百分比（之和必须等于 `100%`）及 1~5 星评分说明；
   - 安排面试时，服务端调用 OA 内部接口检查所选面试官及会议室在目标时间段的日程冲突并即时标出空闲时段；
   - **背靠背评价防跟风（Blind Review）**：同一轮次多位面试官各自在个人待办打开评分卡独立提交分数、优缺点与录用建议（`STRONG_YES / YES / NEUTRAL / NO / STRONG_NO`）；**在本人未提交评分前，接口物理屏蔽同场其他面试官的评价内容**，仅 HR 招聘负责人与已提交评分者可见汇总加权总分。
4. **电子签 Offer 与入职前 Pre-boarding 任务包**：
   - `hr_offer` 审批通过后，调用 `cloudflow-common-esign` 内部接口生成带坐标签字域的电子 Offer 信封并向候选人发邮件/短信；候选人通过 OTP 验证查阅并签署接受（或拒绝并填原因），超 `expire_date` 未签自动置为 `EXPIRED` 释放需求名额；
   - 候选人接受 Offer 后自动实例化 `hr_preboarding_package`（按模板生成任务清单：填写个人档案信息、上传身份证/毕业证/离职证明/体检报告、填报发薪银行卡与紧急联系人、在线签收员工手册）；候选人通过受控短期免密页完成填报，HR 逐项审核通过后，报到日点击「确认入职」自动将数据写入 `hr_employee` 及关联子表、触发开通 `sys_user` 账号并自动向新员工指派 LMS 新人必修学习路径。

### 4.2 `V2-HR-02` 现代 OKR 目标对齐树、周 Check-in 与 1-on-1 持续反馈

1. **三层 OKR 目标对齐树**：
   - `HrPerformanceTalentPage.tsx` 新增「OKR 目标」与「1-on-1 面谈」两大核心 Tab，明确与「期末考核周期」分工协同；
   - 支持按季度/半年度/年度建 OKR 周期（`hr_okr_cycle`），目标分三级：`COMPANY`（公司级）→ `DEPT`（部门级）→ `PERSONAL`（个人级）；每个目标可显式对齐 1 个上级目标或上级具体 KR（`parent_objective_id` / `align_kr_id`），最多支持 4 级嵌套防成环；
   - 每个 Objective 下挂 1~5 个可量化 Key Result（支持数值型如“新签合同额 0→500 万”、百分比型、里程碑达成型，各自带权重），Objective 总进度由各 KR 达成率加权自动汇总；
   - 前端提供「列表视图」与「可视化对齐树视图（支持展开/折叠公司→部门→个人父子支撑连线，按红黄绿信心灯色编码展示）」。
2. **周期化 Check-in 信心追踪与风险预警**：
   - 员工按周期（默认每周五，接入 `sys_job` 提醒）提交 `hr_okr_checkin`：更新各 KR 最新实绩数值、评定信心指数（`ON_TRACK` 正常绿 / `AT_RISK` 有风险黄 / `OFF_TRACK` 偏离红）、填写进展摘要与需协助阻塞项；
   - 系统自动保存每次 Check-in 历史快照并绘制目标进度曲线；同一 KR 连续 2 次标记 `AT_RISK` 或 `OFF_TRACK` 自动向直属主管发送关注提醒；
   - **与期末考核单向引用**：员工在期末 `hr_appraisal_cycle` 进行自评或主管评分时，右侧抽屉一键拉出该员工本周期全部 OKR 最终进度与历史 Check-in 曲线作为事实依据（不强制直接折算为绩效分，保持管理弹性）。
3. **1-on-1 定期面谈与即时持续反馈**：
   - 主管与下属建立周期 1-on-1 关系，每次面谈前双方共同往「议题清单（Agenda）」添加讨论点（支持一键导入当前处于 `AT_RISK` 的 KR），面谈中记录共识纪要与下一步行动项（`action_item` + 负责人 + 截止日），下一次面谈自动把上次未完结行动项结转置顶；
   - 员工之间支持发送「持续反馈」（`PRAISE` 公开表扬附带企业价值观标签 / `CONSTRUCTIVE` 私密改进建议仅双方可见），沉淀于员工 360 成长档案。

### 4.3 `V2-HR-03` 在线学习 LMS 体系

1. **课程章节课时结构化编排**：
   - 扩展既有 `hr_training_course`，支持构建两级大纲：`hr_lms_chapter`（章节）→ `hr_lms_lesson`（课时，支持 4 种内容形态：`VIDEO` 视频［接入签名流防盗链］、`ARTICLE` 富文本图文、`PDF` 课件阅读、`QUIZ` 随堂测验绑定 `hr_exam_paper`）；
   - 课程支持配置「顺序解锁（必须完成上一课时才解锁下一课时）」、「必修最短学习时长（秒）」与「禁止视频未观看区拖拽快进」。
2. **岗位与入职学习路径（Learning Path）自动指派**：
   - 管理员可将多门课程按阶段组合为 `hr_lms_learning_path`（如“研发入职 30 天通关路径”“信息安全年度全员必修”），配置受众规则（全员 / 指定部门 / 指定岗位 / 指定职级 / 新员工入职自动触发）与完成时限（如指派后 30 天内）；
   - 系统通过事件触发或定时扫描自动为匹配员工生成 `hr_lms_assignment`，临近到期前 7 天/3 天自动催学，逾期标红并同步抄送直属主管。
3. **员工学习中心、断点续学与防作弊颁证闭环**：
   - 在 `HrEssCenterPage.tsx` 新增「我的学习」工作区，集中展示待学必修路径、选修课程库与已获电子证书；
   - 播放器/阅读器每 30 秒携带签名学习会话 Token 上报当前播放秒数与有效增量时长，服务端校验两次心跳间隔与最大合法增量（杜绝接口直接传 `progress=100` 刷课作弊），下次打开自动定位上次断点继续学习；
   - **考试防作弊强化**：`hr_exam_paper` 增量支持从题库按题型与难度随机抽题、打乱题目与选项顺序、启用切屏监测（切屏超配置上限如 3 次自动强制交卷并记录切屏日志）、限时倒计时服务端强制收卷；
   - **技能矩阵自动沉淀**：全部必修课时完成且结业考试达标后，系统自动签发 `hr_training_certificate` 电子证书，并当课程绑定了 `skill_id` 与 `target_level` 时自动写入 `hr_employee_skill`（标记 `evidence_type = LMS_CERT`），形成“学-练-考-证-能”全闭环。

### 4.4 `V2-HR-04` 周期轮班批量自动排班与弹性工时银行（Time Bank）

1. **周期规律轮班模板批量排班**：
   - 支持配置循环轮班模板（`hr_shift_rotation_pattern`，如“8 天周期：早-早-中-中-夜-夜-休-休”或“做五休二大小周”），每个位置指定 `shift_id` 或 `REST`（休息日）；
   - 支持将模板分配给多个班组并设置各班组的周期起始偏移日（如甲组偏移 0 天、乙组偏移 2 天、丙组偏移 4 天、丁组偏移 6 天），选定排班起止月份点击「预演排班」：服务端生成矩阵预览并清晰高亮与已有请假/离职/法定节假日的冲突格，支持人工微调个别单元格后一键批量提交落库 `hr_schedule_assignment`。
2. **弹性工时与工时银行（Time Bank）**：
   - 在 `hr_shift` 新增弹性模式开关（`flex_mode_flag`）、核心必须在岗时段（`core_start_time ~ core_end_time`）、允许弹性上下班最早/最晚边界及工时银行结算周期（按周/按月）、正结余封顶小时数、负结余允许最大赤字小时数；
   - 每日考勤判定引擎在弹性模式下执行双判定：① 检查员工在核心时段是否在岗（缺核心时段计迟到/早退）；② 计算 `delta_minutes = 实际有效工时 - 班次标准应出勤工时`，写入不可变台账 `hr_time_bank_ledger` 并原子更新 `hr_time_bank_account.balance_minutes`；
   - 周期结算日定时任务核对余额：正结余在允许范围内自动结转下期或经审批转为 `hr_leave_ledger` 调休小时（超出封顶按规则清零或提示）；负结余若超过允许最大赤字则自动生成缺勤扣款事实传入当月算薪批次。

### 4.5 `V2-HR-05` 算薪发薪前环比异常波动自动审计与归因穿透

1. **自动差异审计引擎（强制前置门禁）**：
   - 算薪批次 `hr_payroll_batch` 核算完成后，状态置为 `CALCULATED`，服务端自动运行差异对比审计任务生成 `hr_payroll_variance_audit` 与逐人明细 `hr_payroll_variance_item`（对比基准为上一已封存发薪周期的同员工工资单）：
   - **三类风险分级规则（租户可配置阈值）**：
     - **红线阻断（`BLOCKER`）**：实发工资 `≤ 0`、存在未解决的考勤异常未封账、同周期同员工重复入批、缺失有效发薪银行卡 —— **存在任一红线绝对禁止提交审批**；
     - **高波动预警（`WARNING`）**：应发或实发环比变动绝对比例 `≥ 15%` 或绝对金额差 `≥ 2,000` 元、个税变动 `≥ 50%`、本周期新入职或离职员工 —— **须由薪酬专员逐条核实勾选确认并填写说明后方可提交审批**；
     - **常规信息（`INFO`）**：小额正常波动（如累计预扣跳档引起的小幅个税变化）。
2. **确定性财务变动归因穿透**：
   - 点击任意波动预警员工滑出对比抽屉，左右并排展示「上期金额 / 本期金额 / 差额 / 变动率」，并由后端按实际薪资构成项自动完成 100% 平衡的差额瀑布归因：
     - `实发总差额 = 固定薪资调薪差 + 考勤无薪假扣款差 + 加班与津贴差 + 提成奖金变动差 + 社保公积金个人承担差 + 累计预扣个税差 + 员工借款抵扣差 + 其他杂项差`；
   - 归因项支持一键穿透查看原始依据（调薪单、月度考勤表、CRM 提成核定单、借款还款计划），彻底消灭人工翻表核对。

---

## 5. 数据模型与表结构演进设计（`03.cloudflow-hr.sql` 增量）

所有新增表强制包含 `tenant_id`、`deleted`、`version` 与标准审计列，零跨库直连表。

| 新增/扩展表名 | 归属条目 | 核心字段设计（省略通用审计列） | 关键约束与索引 |
| --- | --- | --- | --- |
| `hr_recruitment_stage` | `V2-HR-01` | `stage_id(PK)`, `requisition_id(NULL表全局默认)`, `stage_code`, `stage_name`, `stage_type(NORMAL/HIRED/REJECTED)`, `sort_no`, `require_scorecard_flag`, `stay_warn_days`, `auto_notify_candidate_flag`, `status` | `IDX(tenant_id, requisition_id, sort_no)` |
| `hr_job_posting` | `V2-HR-01` | `posting_id(PK)`, `requisition_id`, `posting_slug`, `public_title`, `city`, `employment_type`, `show_salary_flag`, `salary_display`, `responsibilities_html`, `requirements_html`, `custom_questions_json`, `publish_status(DRAFT/PUBLISHED/CLOSED)`, `expire_date`, `view_count`, `apply_count` | `UK(tenant_id, posting_slug)`；`IDX(tenant_id, publish_status)` |
| `hr_interview_scorecard_template` | `V2-HR-01` | `template_id(PK)`, `template_name`, `position_family_id`, `position_id`, `blind_review_flag`, `status` | `IDX(tenant_id, position_id)` |
| `hr_interview_scorecard_item` | `V2-HR-01` | `item_id(PK)`, `template_id`, `dimension_name`, `weight_pct`, `rating_guide_json`, `sort_no` | `IDX(tenant_id, template_id)` |
| `hr_interview_feedback` | `V2-HR-01` | `feedback_id(PK)`, `interview_id`, `candidate_id`, `interviewer_id`, `interviewer_name`, `template_id`, `scores_json`, `weighted_score`, `recommendation(STRONG_YES/YES/NEUTRAL/NO/STRONG_NO)`, `strengths`, `concerns`, `submitted_flag`, `submitted_time` | `UK(tenant_id, interview_id, interviewer_id)` |
| `hr_preboarding_package` | `V2-HR-01` | `package_id(PK)`, `offer_id`, `candidate_id`, `access_token_hash`, `token_expire_time`, `expected_onboard_date`, `submitted_profile_json`, `completion_pct`, `status(INVITED/IN_PROGRESS/SUBMITTED/VERIFIED/CONVERTED)`, `verified_by`, `verified_time` | `UK(tenant_id, offer_id)`；`UK(access_token_hash)` |
| `hr_preboarding_task` | `V2-HR-01` | `task_id(PK)`, `package_id`, `task_owner_type(CANDIDATE/HR/IT/ADMIN)`, `assignee_id`, `task_title`, `task_type(FORM/UPLOAD/SIGN/PROVISION)`, `required_flag`, `file_ids`, `status(PENDING/DONE/REJECTED)`, `reject_reason`, `completed_time` | `IDX(tenant_id, package_id, task_owner_type)` |
| `hr_candidate` / `hr_offer`（扩展） | `V2-HR-01` | `hr_candidate` 新增：`stage_id`, `stage_entered_time`, `posting_id`, `query_code_hash`, `talent_pool_flag`；`hr_offer` 新增：`esign_envelope_id`, `signed_time`, `decline_reason` | `IDX(tenant_id, requisition_id, stage_id)` |
| `hr_okr_cycle` | `V2-HR-02` | `okr_cycle_id(PK)`, `cycle_name`, `cycle_type(QUARTER/HALF_YEAR/YEAR)`, `start_date`, `end_date`, `checkin_frequency(WEEKLY/BIWEEKLY)`, `status(DRAFT/ACTIVE/CLOSED)` | `IDX(tenant_id, status)` |
| `hr_okr_objective` | `V2-HR-02` | `objective_id(PK)`, `okr_cycle_id`, `level(COMPANY/DEPT/PERSONAL)`, `dept_id`, `owner_employee_id`, `parent_objective_id`, `align_kr_id`, `title`, `description`, `visibility(PUBLIC/DEPT/PRIVATE)`, `progress_pct`, `confidence(ON_TRACK/AT_RISK/OFF_TRACK)`, `status` | `IDX(tenant_id, okr_cycle_id, owner_employee_id)`；`IDX(tenant_id, parent_objective_id)` |
| `hr_okr_key_result` | `V2-HR-02` | `kr_id(PK)`, `objective_id`, `title`, `metric_type(NUMBER/PERCENT/MILESTONE)`, `unit`, `start_val`, `target_val`, `current_val`, `weight_pct`, `progress_pct`, `confidence`, `consecutive_risk_count`, `owner_employee_id`, `sort_no` | `IDX(tenant_id, objective_id)` |
| `hr_okr_checkin` | `V2-HR-02` | `checkin_id(PK)`, `objective_id`, `checkin_date`, `overall_confidence`, `kr_snapshots_json`, `progress_summary`, `blockers`, `next_plan`, `author_employee_id` | `IDX(tenant_id, objective_id, checkin_date)` |
| `hr_one_on_one_meeting` | `V2-HR-02` | `meeting_id(PK)`, `manager_employee_id`, `member_employee_id`, `meeting_date`, `linked_objective_ids`, `summary_notes`, `status(SCHEDULED/COMPLETED/CANCELLED)` | `IDX(tenant_id, manager_employee_id, member_employee_id)` |
| `hr_one_on_one_item` | `V2-HR-02` | `item_id(PK)`, `meeting_id`, `item_type(AGENDA/ACTION)`, `content`, `owner_employee_id`, `due_date`, `done_flag`, `carried_from_item_id` | `IDX(tenant_id, meeting_id, item_type)` |
| `hr_continuous_feedback` | `V2-HR-02` | `feedback_id(PK)`, `from_employee_id`, `to_employee_id`, `feedback_type(PRAISE/CONSTRUCTIVE)`, `value_tag`, `content`, `visibility(PUBLIC/PRIVATE)`, `linked_objective_id` | `IDX(tenant_id, to_employee_id, create_time)` |
| `hr_lms_chapter` | `V2-HR-03` | `chapter_id(PK)`, `course_id`, `chapter_title`, `sort_no`, `description` | `IDX(tenant_id, course_id, sort_no)` |
| `hr_lms_lesson` | `V2-HR-03` | `lesson_id(PK)`, `course_id`, `chapter_id`, `lesson_title`, `lesson_type(VIDEO/ARTICLE/PDF/QUIZ)`, `content_html`, `media_file_id`, `exam_paper_id`, `min_duration_sec`, `prevent_seek_flag`, `sort_no` | `IDX(tenant_id, course_id, chapter_id, sort_no)` |
| `hr_lms_learning_path` | `V2-HR-03` | `path_id(PK)`, `path_code`, `path_name`, `description`, `assign_rule_json`, `auto_onboard_flag`, `due_days`, `sequential_flag`, `status` | `UK(tenant_id, path_code)` |
| `hr_lms_learning_path_item` | `V2-HR-03` | `id(PK)`, `path_id`, `course_id`, `required_flag`, `sort_no` | `UK(tenant_id, path_id, course_id)` |
| `hr_lms_assignment` | `V2-HR-03` | `assignment_id(PK)`, `path_id`, `course_id`, `employee_id`, `assign_source(AUTO_RULE/ONBOARD/MANUAL)`, `due_date`, `progress_pct`, `status(NOT_STARTED/IN_PROGRESS/COMPLETED/OVERDUE)`, `completed_time`, `cert_id` | `IDX(tenant_id, employee_id, status)` |
| `hr_lms_lesson_progress` | `V2-HR-03` | `progress_id(PK)`, `assignment_id`, `lesson_id`, `employee_id`, `last_position_sec`, `accumulated_sec`, `last_heartbeat_time`, `completed_flag`, `completed_time` | `UK(tenant_id, employee_id, lesson_id)` |
| `hr_shift_rotation_pattern` | `V2-HR-04` | `pattern_id(PK)`, `pattern_name`, `cycle_days`, `sequence_json`, `skip_holiday_flag`, `status` | `IDX(tenant_id, status)` |
| `hr_time_bank_account` | `V2-HR-04` | `account_id(PK)`, `employee_id`, `settlement_cycle(WEEKLY/MONTHLY)`, `balance_minutes`, `max_surplus_minutes`, `max_deficit_minutes`, `last_settled_date` | `UK(tenant_id, employee_id)` |
| `hr_time_bank_ledger` | `V2-HR-04` | `ledger_id(PK)`, `account_id`, `employee_id`, `biz_date`, `event_type(DAILY_DELTA/SETTLE_CARRYOVER/CONVERT_COMP_OFF/DEDUCT_PAYROLL/MANUAL_ADJUST)`, `delta_minutes`, `balance_after_minutes`, `ref_biz_id`, `remark` | `IDX(tenant_id, employee_id, biz_date)`（不可变流水） |
| `hr_payroll_variance_audit` | `V2-HR-05` | `audit_id(PK)`, `batch_id`, `baseline_batch_id`, `warn_pct_threshold`, `warn_abs_threshold`, `blocker_count`, `warning_count`, `confirmed_warning_count`, `total_gross_delta`, `total_net_delta`, `audit_status(BLOCKED/PENDING_CONFIRM/PASSED)` | `UK(tenant_id, batch_id)` |
| `hr_payroll_variance_item` | `V2-HR-05` | `item_id(PK)`, `audit_id`, `batch_id`, `employee_id`, `employee_name`, `change_category(NEW_HIRE/OFFBOARD/SPIKE/DROP/BLOCKER/NORMAL)`, `severity(BLOCKER/WARNING/INFO)`, `prev_gross`, `curr_gross`, `prev_net`, `curr_net`, `net_delta`, `net_delta_pct`, `attribution_json`, `confirmed_flag`, `confirm_remark`, `confirmed_by`, `confirmed_time` | `IDX(tenant_id, audit_id, severity, confirmed_flag)` |

---

## 6. 核心接口契约与权限码设计

### 6.1 权限码规划（严守 `hr:{resource}:{action}`）

- 招聘 ATS 深化：`hr:recruitment-stage:manage`、`hr:job-posting:manage`、`hr:scorecard:submit`、`hr:preboarding:manage`
- OKR 与持续反馈：`hr:okr-cycle:manage`、`hr:okr:edit`、`hr:okr:checkin`、`hr:one-on-one:manage`、`hr:feedback:send`
- 在线学习 LMS：`hr:lms-course:manage`、`hr:lms-path:manage`、`hr:lms:learn`
- 轮班与工时银行：`hr:shift-rotation:manage`、`hr:time-bank:view`、`hr:time-bank:adjust`
- 算薪审计：`hr:payroll-audit:view`、`hr:payroll-audit:confirm`

### 6.2 代表性 BFF 聚合接口清单

| 接口路径 | 方法 | 权限码 / 访问域 | 核心契约说明 |
| --- | --- | --- | --- |
| `/public/careers/{tenantCode}/jobs` | GET / POST | 匿名限流域 | 外部公开招聘门户职位列表、岗位详情与自助简历投递（带防重与限流） |
| `/hr/recruitment/board/{requisitionId}` | GET | `hr:recruitment:list` | 返回职位全部阶段列、候选人卡片、停留超期标记与评分汇总 |
| `/hr/interviews/{interviewId}/scorecards` | GET / POST | `hr:scorecard:submit` | 提交评分卡；读取时服务端严格执行背靠背 Blind Review 屏蔽逻辑 |
| `/public/preboarding/{token}` | GET / POST | 匿名限流域（Token 哈希） | 候选人入职前自助填报资料与上传证照 |
| `/hr/okr/cycles/{cycleId}/alignment-tree` | GET | `hr:okr:edit` | 单接口返回过滤可见性后的公司→部门→个人三层 OKR 对齐树与信心状态 |
| `/hr/okr/objectives/{id}/checkins` | POST | `hr:okr:checkin` | 提交周期 Check-in 快照，自动更新 KR/Objective 进度与风险计数 |
| `/hr/ess/lms/workspace` | GET | `hr:lms:learn` | 员工个人学习中心（待学必修路径、到期提醒、最近断点课程与证书） |
| `/hr/ess/lms/lessons/{lessonId}/heartbeat` | POST | `hr:lms:learn` | 上报带会话令牌的合法播放/阅读进度增量（服务端防快进与防瞬完校验） |
| `/hr/schedules/rotation/preview` | POST | `hr:shift-rotation:manage` | 预演 N 天循环多班组排班表并标注请假/节假日冲突 |
| `/hr/payroll/batches/{batchId}/variance-audit` | GET | `hr:payroll-audit:view` | 获取发薪前环比异常审计总览与逐人确定性差额归因拆解 |
| `/hr/payroll/batches/{batchId}/variance-items/{itemId}/confirm` | POST | `hr:payroll-audit:confirm` | 薪酬专员对高波动项签注核实确认，全部确认且 0 阻断后自动置审计为 `PASSED` |

---

## 7. 非功能需求与安全红线

1. **匿名外部暴露面防线**：公开招聘门户与 Pre-boarding 资料上传全部走独立网关限流、文件扩展名与魔数校验（仅允许 PDF/DOCX/JPG/PNG，单文件 `≤ 10MB`）、私有存储桶落库禁止生成公开直链，候选人身份证号与银行卡号落库强制 `_cipher` 加密。
2. **面试评分卡背靠背硬隔离**：Blind Review 隔离必须在 Service 查询层物理过滤未提交者视角下的他人评语和分数，禁止仅靠前端隐藏。
3. **在线学习防刷课与防作弊**：心跳上报接口校验 `delta_sec <= (now - last_heartbeat_time) + 5s`，单次上报上限 60 秒；考试交卷严格以服务端 `attempt_start_time + duration_minutes` 为准，超时提交自动拒收或按截止快照判分。
4. **薪资审计防绕过**：`HrPayrollBatchService.submitForApproval()` 必须在事务内强制校验 `hr_payroll_variance_audit.audit_status == 'PASSED'`（0 阻断且全部高波动项已签注确认），严禁任何接口绕过审计门禁直接提交发薪。

---

## 8. 可测试验收标准矩阵

| 验收编号 | 对应条目 | 明确、可量化的通过标准 |
| --- | --- | --- |
| `AC-HR-01` | `V2-HR-01` | 上架对外职位后，匿名访客在 `/careers/{tenantCode}` 成功投递简历并入库初筛列；90 天内同手机号重复投递同一岗位被拦截；两名面试官同场面试，面试官 A 未提交评分卡前接口返回 B 的评分详情为脱敏隐藏态，A 提交后自动可见并解锁拖入下一阶段门禁 |
| `AC-HR-02` | `V2-HR-01` | 候选人通过 OTP 签署电子 Offer 后自动生成 Pre-boarding 包；候选人上传证照填报银行卡经 HR 审核后点击确认入职，一键写入 `hr_employee`、加密保存证件银行卡并自动为其指派新员工 LMS 学习路径 |
| `AC-HR-03` | `V2-HR-02` | 创建公司→部门→个人三层对齐 OKR，个人连续两周 Check-in 把 KR1 标为 `AT_RISK`，直属主管自动收到风险提醒；发起 1-on-1 面谈一键带入该阻塞 KR 并创建行动项，下次面谈自动结转未完成行动项 |
| `AC-HR-04` | `V2-HR-03` | 员工学习必修视频课时，尝试伪造请求一次上报 600 秒被服务端校验拒绝；按正常节奏学完并完成乱序防作弊考试及格后，自动签发电子证书并向 `hr_employee_skill` 写入对应技能等级记录 |
| `AC-HR-05` | `V2-HR-04` | 配置“早早中中夜夜休休”8 天模板给甲乙两班组（偏移 0/2 天）批量生成 30 天排班且自动避让已批请假；弹性工时员工周一多上 1.5h、周二早走 1h（均在核心时段外），工时银行台账准确净结余 `+30 分钟` 零考勤扣款 |
| `AC-HR-06` | `V2-HR-05` | 算薪批次中构造 1 名实发为负员工（阻断）与 1 名因调薪+加班致实发上涨 `25%` 员工（预警）；系统阻断提交并精确输出差额归因（归因分项之和 100% 等于总差额）；修正负薪员工重算并对高波动员工签注确认后，成功解锁提交发薪审批 |
