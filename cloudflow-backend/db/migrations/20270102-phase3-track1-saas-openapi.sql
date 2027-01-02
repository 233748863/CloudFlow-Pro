-- ============================================================================
-- 2027-01-02 第三阶段方向一：SaaS 商业化（开户初始化/灰度开关/6维计量/到期只读）与开放平台计量
-- 说明：幂等增量 DDL，支持重复执行且不破坏存量数据
-- ============================================================================

USE cloud_flow_db;

DELIMITER $$

DROP PROCEDURE IF EXISTS sp_cf_p3t1_add_column $$
CREATE PROCEDURE sp_cf_p3t1_add_column(
    IN p_table VARCHAR(128),
    IN p_column VARCHAR(128),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END $$

DELIMITER ;

-- 1. 租户到期只读宽限天数 & 套餐 6 维配额配置
CALL sp_cf_p3t1_add_column('sys_tenant', 'grace_readonly_days', "INT NOT NULL DEFAULT 7 COMMENT '到期后只读宽限天数(0立即停服，>0宽限期内只读放行GET/拦写)'");
CALL sp_cf_p3t1_add_column('sys_tenant_package', 'quota_config_json', "TEXT NULL COMMENT '6维月度资源配额与超额策略JSON(WARN_ONLY/THROTTLE/HARD_BLOCK)'");

-- 2. 功能灰度开关主表（平台级目录）
CREATE TABLE IF NOT EXISTS sys_feature_flag (
    flag_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '开关ID',
    flag_key VARCHAR(64) NOT NULL COMMENT '开关唯一标识(如v2.crm.cpq)',
    flag_name VARCHAR(128) NOT NULL COMMENT '开关名称',
    module VARCHAR(32) NOT NULL COMMENT '归属模块(OA/CRM/HR/WORKFLOW/SYSTEM/OPENAPI)',
    description VARCHAR(500) NULL COMMENT '说明',
    default_enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '全局默认开关(0关 1开)',
    rollout_pct INT NOT NULL DEFAULT 0 COMMENT '百分比灰度放量(0..100)',
    enabled_packages_json VARCHAR(1000) NULL COMMENT '放行套餐编码JSON数组',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/ARCHIVED)',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (flag_id),
    UNIQUE KEY uk_feature_flag_key (flag_key, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台功能灰度开关定义表';

-- 3. 功能灰度开关租户显式覆写表（最高优先级 ALLOW/DENY）
CREATE TABLE IF NOT EXISTS sys_feature_flag_override (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    flag_key VARCHAR(64) NOT NULL COMMENT '开关唯一标识',
    target_tenant_id BIGINT NOT NULL COMMENT '目标租户ID',
    override_mode VARCHAR(16) NOT NULL COMMENT '覆写模式(ALLOW/DENY)',
    remark VARCHAR(300) NULL COMMENT '覆写说明',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_feature_flag_override (flag_key, target_tenant_id, deleted),
    KEY idx_ff_override_tenant (target_tenant_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='功能灰度开关租户覆写表';

-- 4. 租户 6 维资源日用量计量表
CREATE TABLE IF NOT EXISTS sys_usage_metric_daily (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    stat_date DATE NOT NULL COMMENT '统计日期',
    metric_code VARCHAR(40) NOT NULL COMMENT '指标编码(ACTIVE_USERS/STORAGE_MB/OPEN_API_CALLS/AUTOMATION_RUNS/WEBHOOK_DELIVERIES/ESIGN_ENVELOPES)',
    usage_value BIGINT NOT NULL DEFAULT 0 COMMENT '当日/当前用量值',
    quota_limit BIGINT NOT NULL DEFAULT 0 COMMENT '当月配额上限(0表示不限)',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usage_metric_daily (tenant_id, stat_date, metric_code),
    KEY idx_usage_tenant_date (tenant_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户六维资源日用量计量表';

-- 5. 租户配额超限预警去重日志表（80%/95%/100%）
CREATE TABLE IF NOT EXISTS sys_quota_alert_log (
    alert_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    period_month VARCHAR(7) NOT NULL COMMENT '月份(YYYY-MM)',
    metric_code VARCHAR(40) NOT NULL COMMENT '指标编码',
    threshold_level INT NOT NULL COMMENT '阈值档位(80/95/100)',
    usage_value BIGINT NOT NULL DEFAULT 0 COMMENT '触发时累计用量',
    quota_limit BIGINT NOT NULL DEFAULT 0 COMMENT '月度配额上限',
    action_taken VARCHAR(24) NOT NULL DEFAULT 'WARN_ONLY' COMMENT '触发动作(WARN_ONLY/THROTTLE/HARD_BLOCK)',
    notified_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '告警记录时间',
    PRIMARY KEY (alert_id),
    UNIQUE KEY uk_quota_alert_dedup (tenant_id, period_month, metric_code, threshold_level),
    KEY idx_quota_alert_tenant (tenant_id, period_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户配额阈值告警去重记录表';

-- 6. 开放平台 OAuth2 客户端级接口调用日计量表
CREATE TABLE IF NOT EXISTS sys_oauth2_client_usage_daily (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    client_id BIGINT NOT NULL COMMENT 'OAuth2客户端ID',
    stat_date DATE NOT NULL COMMENT '统计日期',
    scope_code VARCHAR(64) NOT NULL COMMENT '授权范围编码',
    http_method VARCHAR(12) NOT NULL COMMENT 'HTTP方法(GET/POST)',
    call_count BIGINT NOT NULL DEFAULT 0 COMMENT '总调用次数',
    error_count BIGINT NOT NULL DEFAULT 0 COMMENT '失败次数',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_oauth_client_usage (tenant_id, client_id, stat_date, scope_code, http_method),
    KEY idx_oauth_usage_client_date (client_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='OAuth2开放平台客户端级调用日计量表';

-- 7. 预置 8 个核心 V2 功能灰度开关（幂等插入，默认全开启确保存量功能平滑运行）
INSERT INTO sys_feature_flag (flag_key, flag_name, module, description, default_enabled, rollout_pct, enabled_packages_json, status, deleted, version, create_by, update_by)
SELECT v.flag_key, v.flag_name, v.module, v.description, v.default_enabled, v.rollout_pct, v.enabled_packages_json, 'ACTIVE', 0, 0, 'system', 'system'
FROM (
    SELECT 'v2.oa.three_way_match' AS flag_key, 'OA 采供三单匹配与进项控票' AS flag_name, 'OA' AS module, '采购订单、收货单与进项发票三单容差匹配与打款回单留痕' AS description, 1 AS default_enabled, 100 AS rollout_pct, '["ENTERPRISE","PRO","DEFAULT"]' AS enabled_packages_json
    UNION ALL SELECT 'v2.oa.kb_space', 'OA 团队知识空间', 'OA', '多空间文档树、阅读统计与协作成员权限', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
    UNION ALL SELECT 'v2.crm.cpq', 'CRM 报价版本与 CPQ 签收', 'CRM', '报价单版本修订、差异对比、阶梯量价折扣与 PDF 客户签收', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
    UNION ALL SELECT 'v2.hr.compliance_alerts', 'HR 用工合规红线预警', 'HR', '入职未签合同双倍工资红线、试用期与无固定期合同扫描预警', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
    UNION ALL SELECT 'v2.esign.native', '原生 PDF 电子签章与 OTP 核验', 'SYSTEM', 'OA 业务合同与 HR 劳动合同 PDF 坐标盖章、SHA-256 防篡改与 OTP 意愿核验', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
    UNION ALL SELECT 'v2.sys.automation', '跨模块无代码自动化引擎', 'SYSTEM', '领域事件触发器、条件分支、定时调度与跨模块动作执行', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
    UNION ALL SELECT 'v2.sys.webhook', '企业出站 Webhook 开放平台', 'SYSTEM', 'HMAC-SHA256 双密钥轮换、8 阶指数退避重试与故障窗口重放', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
    UNION ALL SELECT 'v2.openapi.write', '开放平台跨模块写入接口', 'OPENAPI', 'OAuth2 第三方应用写入 CRM 客户/线索与 OA 报销草稿能力', 1, 100, '["ENTERPRISE","PRO","DEFAULT"]'
) v
WHERE NOT EXISTS (
    SELECT 1 FROM sys_feature_flag f WHERE f.flag_key = v.flag_key AND f.deleted = 0
);

DROP PROCEDURE IF EXISTS sp_cf_p3t1_add_column;
