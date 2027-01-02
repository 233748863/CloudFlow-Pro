-- ============================================================================
-- 2027-01-02 平台总控与业务企业租户彻底解耦（幂等迁移与种子补全脚本）
-- 目标：
--   1. 建立独立平台总控空间 tenant_id = 900000（tenant_code = 'platform'，云流平台总控台）
--   2. 建立专属平台总管理员角色 role_id = 900001（platform_admin）与账号 user_id = 900001（superadmin / 123456）
--   3. 回收普通业务租户（tenant_id != 900000）在 sys_role_menu 中残留的平台级菜单与租户切换授权
--   4. 补充平台标准租户套餐模板（3 套）与演示租户数据字典明细（每类补齐 4 项真实业务枚举）
-- ============================================================================

USE cloud_flow_db;

-- 1. 独立平台管理空间（与 100000..100049 业务企业租户彻底隔离）
INSERT INTO sys_tenant (
  tenant_id, tenant_code, tenant_name, contact_name, contact_phone, contact_email,
  status, expire_time, user_limit, storage_limit, storage_used, deleted, version,
  create_by, create_time, update_by, update_time, remark
) VALUES (
  900000, 'platform', '云流平台总控台', '平台运营总管', '15800000000', 'platform@cloudflow.com',
  '0', DATE_ADD(NOW(), INTERVAL 10 YEAR), 50, 102400, 0, 0, 0,
  'system', NOW(), 'system', NOW(), '独立平台总控空间，专用于租户治理、套餐编排、数据源与开放平台管控'
)
ON DUPLICATE KEY UPDATE
  tenant_code = VALUES(tenant_code),
  tenant_name = VALUES(tenant_name),
  status = '0',
  deleted = 0,
  remark = VALUES(remark),
  update_time = NOW();

-- 2. 平台运营组织部门
INSERT INTO sys_dept (
  dept_id, tenant_id, parent_id, ancestors, dept_name, order_num,
  leader_user_id, phone, email, status, deleted, version,
  create_by, create_time, update_by, update_time
) VALUES (
  900001, 900000, 0, '0', '平台运营中心', 0,
  900001, '15800000000', 'platform@cloudflow.com', '0', 0, 0,
  'system', NOW(), 'system', NOW()
)
ON DUPLICATE KEY UPDATE
  dept_name = VALUES(dept_name),
  status = '0',
  deleted = 0,
  update_time = NOW();

-- 3. 平台总管理员专属角色（仅承载平台治理控制面与跨租户排障切换权）
INSERT INTO sys_role (
  role_id, tenant_id, role_name, role_key, role_sort, ds_type, ds_scope,
  status, deleted, version, create_by, create_time, update_by, update_time, remark
) VALUES (
  900001, 900000, '平台总管理员', 'platform_admin', 1, 0, NULL,
  '0', 0, 0, 'system', NOW(), 'system', NOW(), '平台级上帝管理员：管理全部企业租户、套餐、数据源、开放应用与跨租户排障'
)
ON DUPLICATE KEY UPDATE
  role_name = VALUES(role_name),
  role_key = 'platform_admin',
  ds_type = 0,
  status = '0',
  deleted = 0,
  remark = VALUES(remark),
  update_time = NOW();

-- 4. 平台总管理员专属账号（测试登录账号：platform / superadmin / 123456）
-- 密码哈希采用与种子库一致的 BCrypt(SHA256('123456'))
INSERT INTO sys_user (
  user_id, tenant_id, dept_id, user_name, nick_name, email, phonenumber, sex,
  password, status, deleted, version, pwd_reset_required,
  login_ip, login_date, create_by, create_time, update_by, update_time, remark, avatar
) VALUES (
  900001, 900000, 900001, 'superadmin', '平台总管理员', 'superadmin@cloudflow.com', '15800000000', '0',
  '$2a$10$4xVcDQmj7FaV3k2i1ihyP.2bknxo6Tv4bmRxB6lnilv0aAFOXnwUC', '0', 0, 0, '0',
  '', NULL, 'system', NOW(), 'system', NOW(), '独立平台总控台超级管理员账号', ''
)
ON DUPLICATE KEY UPDATE
  tenant_id = 900000,
  dept_id = 900001,
  nick_name = VALUES(nick_name),
  status = '0',
  deleted = 0,
  update_time = NOW();

-- 5. 绑定平台总管理员用户与角色
INSERT IGNORE INTO sys_user_role (user_id, role_id, tenant_id)
VALUES (900001, 900001, 900000);

-- 6. 为平台总管理员角色分配纯平台控制面菜单与权限（不含单企业 CRM/OA/HR 业务菜单）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id, tenant_id)
SELECT 900001, m.menu_id, 900000
FROM sys_menu m
WHERE m.menu_id IN (
  6,
  600, 601, 618, 619, 620, 621, 602, 603,
  605, 958, 959, 960, 961,
  606, 607, 608, 609, 610, 611, 616, 617, 622,
  630, 631, 632, 633, 634, 635, 640, 641, 642, 643,
  900, 901, 902, 903, 904, 905, 906,
  1310, 1754,
  1970, 1971, 1972,
  1973, 1974, 1975, 1976,
  1987, 1988,
  2421, 2422
);

-- 7. 回收所有普通业务租户角色（含 xinyuan 100000 与 zhongtai 100045 等）中残留的平台级菜单与租户切换权限
DELETE FROM sys_role_menu
WHERE tenant_id <> 900000
  AND menu_id IN (
    605, 903, 958, 959, 960, 961,
    1970, 1971, 1972,
    1973, 1974, 1975, 1976,
    1987, 1988
  );

-- 8. 补充平台管理空间下的 3 套标准租户订阅套餐模板（幂等）
INSERT IGNORE INTO sys_tenant_package (
  package_id, tenant_id, package_code, package_name, menu_ids,
  max_users, max_storage_mb, enabled_modules, price, billing_cycle,
  sort_no, status, remark, deleted, version, create_by, create_time, update_by, update_time
) VALUES
(
  900001, 900000, 'pkg_standard', '标准协同版',
  JSON_ARRAY(6, 600, 601, 603, 606, 608, 609, 611, 900, 901, 902, 904, 905, 906),
  50, 10240, JSON_ARRAY('WORKFLOW', 'OA'), 9800.00, 'YEARLY',
  1, 'ACTIVE', '面向成长型团队的流程审批与协同办公基础套餐', 0, 1, 'superadmin', NOW(), 'superadmin', NOW()
),
(
  900002, 900000, 'pkg_pro', '专业经营版',
  JSON_ARRAY(6, 600, 601, 602, 603, 606, 607, 608, 609, 611, 616, 617, 630, 900, 901, 902, 904, 905, 906),
  200, 51200, JSON_ARRAY('WORKFLOW', 'OA', 'CRM', 'HR'), 29800.00, 'YEARLY',
  2, 'ACTIVE', '面向中大型企业的全链路 CRM、OA、HR 与流程引擎套餐', 0, 1, 'superadmin', NOW(), 'superadmin', NOW()
),
(
  900003, 900000, 'pkg_enterprise', '旗舰集团版',
  JSON_ARRAY(6, 600, 601, 602, 603, 606, 607, 608, 609, 610, 611, 616, 617, 630, 635, 640, 900, 901, 902, 904, 905, 906, 1310, 1754, 1981, 2421),
  1000, 204800, JSON_ARRAY('WORKFLOW', 'OA', 'CRM', 'HR'), 68000.00, 'YEARLY',
  3, 'ACTIVE', '面向多分支集团企业的高配额、高安全审计与自助 BI 旗舰套餐', 0, 1, 'superadmin', NOW(), 'superadmin', NOW()
);

-- 9. 补齐演示租户高频数据字典项（解决演示租户每类字典仅 1 条数据导致页面空旷问题，按 tenant_id+dict_type+dict_value 幂等去重）
INSERT INTO sys_dict_data (
  tenant_id, dict_sort, dict_label, dict_value, dict_type,
  css_class, list_class, is_default, status, risk_level, version,
  remark, create_by, create_time, update_by, update_time
)
SELECT
  dt.tenant_id,
  seed.dict_sort,
  seed.dict_label,
  seed.dict_value,
  dt.dict_type,
  '',
  seed.list_class,
  seed.is_default,
  '0',
  'LOW',
  1,
  seed.remark,
  'seed',
  NOW(),
  'seed',
  NOW()
FROM sys_dict_type dt
JOIN (
  SELECT '客户等级' AS target_name, 10 AS dict_sort, '战略大客户 (KA)' AS dict_label, 'KA' AS dict_value, 'primary' AS list_class, 'N' AS is_default, '年度签约额高、配备专属客户成功经理' AS remark
  UNION ALL SELECT '客户等级', 20, '重点合作客户 (A类)', 'KEY_A', 'success', 'N', '核心复购客户，享有优先响应 SLA'
  UNION ALL SELECT '客户等级', 30, '常规签约客户 (B类)', 'NORMAL_B', 'info', 'Y', '标准履约与常规回访周期客户'
  UNION ALL SELECT '客户等级', 40, '潜在培育客户 (C类)', 'POTENTIAL_C', 'default', 'N', '商机培育阶段，由销售线索持续跟进'
  UNION ALL SELECT '线索来源', 10, '官网表单咨询', 'WEBSITE', 'primary', 'Y', '来自品牌官网与产品落地页预约演示'
  UNION ALL SELECT '线索来源', 20, '渠道伙伴推荐', 'PARTNER', 'success', 'N', '生态渠道商或集成合作伙伴报备'
  UNION ALL SELECT '线索来源', 30, '老客户转介绍', 'REFERRAL', 'info', 'N', '现有签约客户口碑推荐'
  UNION ALL SELECT '线索来源', 40, '行业展会与沙龙', 'EVENT', 'warning', 'N', '线下峰会、研讨会与市场活动获取'
  UNION ALL SELECT '项目阶段', 10, '立项调研', 'INITIATION', 'info', 'Y', '需求访谈、范围界定与立项评审'
  UNION ALL SELECT '项目阶段', 20, '方案与蓝图设计', 'DESIGN', 'primary', 'N', '业务蓝图确认与系统架构评审'
  UNION ALL SELECT '项目阶段', 30, '实施与集成交付', 'DELIVERY', 'warning', 'N', '核心模块开发、数据迁移与联调'
  UNION ALL SELECT '项目阶段', 40, '上线验收与结项', 'ACCEPTANCE', 'success', 'N', '客户 UAT 签署验收并转入运维阶段'
  UNION ALL SELECT '风险等级', 10, '低风险', 'LOW', 'success', 'Y', '常规例行关注，按标准流程闭环'
  UNION ALL SELECT '风险等级', 20, '中风险', 'MEDIUM', 'warning', 'N', '需部门负责人周报跟踪并制定预案'
  UNION ALL SELECT '风险等级', 30, '高风险', 'HIGH', 'danger', 'N', '触发升级预警，需管理层介入处置'
  UNION ALL SELECT '风险等级', 40, '严重阻断', 'CRITICAL', 'danger', 'N', '立即阻断流程并启动应急响应机制'
  UNION ALL SELECT '通知类型', 10, '审批待办', 'TODO', 'primary', 'Y', '需当前账号尽快审批处理的流程节点'
  UNION ALL SELECT '通知类型', 20, '流程抄送', 'CC', 'info', 'N', '仅供知悉查阅的审批抄送单据'
  UNION ALL SELECT '通知类型', 30, '企业公告', 'ANNOUNCEMENT', 'warning', 'N', '面向全员或指定部门发布的正式通知'
  UNION ALL SELECT '通知类型', 40, '业务预警提醒', 'BIZ_REMINDER', 'danger', 'N', '合同到期、回款逾期与 SLA 超时提醒'
  UNION ALL SELECT '员工状态', 10, '试用期', 'PROBATION', 'warning', 'N', '入职试用评估阶段员工'
  UNION ALL SELECT '员工状态', 20, '正式在职', 'ACTIVE', 'success', 'Y', '已转正并正常履职员工'
  UNION ALL SELECT '员工状态', 30, '停薪留职', 'SUSPENDED', 'info', 'N', '阶段性保留编制与人事档案'
  UNION ALL SELECT '员工状态', 40, '已离职', 'OFFBOARDED', 'default', 'N', '已完成离职交接与账号回收'
  UNION ALL SELECT '审批状态', 10, '草稿暂存', 'DRAFT', 'default', 'N', '尚未正式发起的申请草稿'
  UNION ALL SELECT '审批状态', 20, '审批流转中', 'RUNNING', 'primary', 'Y', '正在审批链路节点流转'
  UNION ALL SELECT '审批状态', 30, '已通过', 'APPROVED', 'success', 'N', '全链路终审通过并生效'
  UNION ALL SELECT '审批状态', 40, '已驳回', 'REJECTED', 'danger', 'N', '审批节点退回或终审拒绝'
  UNION ALL SELECT '费用类别', 10, '差旅交通费', 'TRAVEL', 'primary', 'Y', '机票、高铁、市内交通与住宿费用'
  UNION ALL SELECT '费用类别', 20, '客户招待费', 'ENTERTAINMENT', 'warning', 'N', '商务拜访与客户接待合规支出'
  UNION ALL SELECT '费用类别', 30, '办公与耗材费', 'OFFICE', 'info', 'N', '日常办公用品与低值易耗品采购'
  UNION ALL SELECT '费用类别', 40, '云服务与软件订阅', 'CLOUD_SAAS', 'success', 'N', '服务器、网络与企业软件年度订阅'
) seed ON dt.dict_name = seed.target_name
WHERE dt.status = '0'
  AND dt.tenant_id BETWEEN 100000 AND 100049
  AND NOT EXISTS (
    SELECT 1
    FROM sys_dict_data existing
    WHERE existing.tenant_id = dt.tenant_id
      AND existing.dict_type = dt.dict_type
      AND existing.dict_value = seed.dict_value
  );
