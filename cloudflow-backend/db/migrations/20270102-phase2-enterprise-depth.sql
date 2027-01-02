-- ============================================================================
-- 2027-01-02 第二阶段：高频企业交易与合规闭环（幂等增量 DDL 迁移脚本）
-- 覆盖范围：
--   1. OA：非耗材采购类目、三单匹配状态、进项发票价税分离/验真/软删唯一键令牌、打款回单流水
--   2. CRM / HR / 电子签增量结构（随阶段按节追加）
-- 说明：采用 INFORMATION_SCHEMA 条件执行，支持重复执行且不破坏存量数据
-- ============================================================================

USE cloud_flow_db;

DELIMITER $$

DROP PROCEDURE IF EXISTS sp_cf_phase2_add_column $$
CREATE PROCEDURE sp_cf_phase2_add_column(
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

DROP PROCEDURE IF EXISTS sp_cf_phase2_add_index $$
CREATE PROCEDURE sp_cf_phase2_add_index(
    IN p_table VARCHAR(128),
    IN p_index VARCHAR(128),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND INDEX_NAME = p_index
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END $$

DELIMITER ;

-- ============================================================================
-- 第一节：OA 采供非耗材品类、三单匹配、进项发票验真与打款回单
-- ============================================================================

ALTER TABLE biz_purchase_item
    MODIFY COLUMN consumable_id BIGINT NULL COMMENT '耗材ID（非耗材类目可空）';

CALL sp_cf_phase2_add_column('biz_purchase_item', 'item_type', "VARCHAR(20) NOT NULL DEFAULT 'CONSUMABLE' COMMENT '采购类目: CONSUMABLE耗材/ASSET固定资产/SERVICE服务/GOODS物资'");
CALL sp_cf_phase2_add_column('biz_purchase_item', 'spec', "VARCHAR(200) NULL COMMENT '规格型号说明'");

ALTER TABLE biz_purchase_receipt
    MODIFY COLUMN consumable_id BIGINT NULL COMMENT '耗材ID（非耗材类目可空）';

CALL sp_cf_phase2_add_column('biz_purchase_request', 'currency', "VARCHAR(16) NOT NULL DEFAULT 'CNY' COMMENT '采购币种'");
CALL sp_cf_phase2_add_column('biz_purchase_request', 'three_way_match_status', "VARCHAR(24) NOT NULL DEFAULT 'UNMATCHED' COMMENT 'PO-GRN-Invoice三单匹配状态'");

CALL sp_cf_phase2_add_column('oa_invoice', 'net_amount', "DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '不含税金额'");
CALL sp_cf_phase2_add_column('oa_invoice', 'tax_rate', "DECIMAL(6,4) NOT NULL DEFAULT 0.0000 COMMENT '税率(如0.1300)'");
CALL sp_cf_phase2_add_column('oa_invoice', 'verified_flag', "TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已验真(0否 1是)'");
CALL sp_cf_phase2_add_column('oa_invoice', 'verify_code', "VARCHAR(32) NULL COMMENT '发票校验码'");
CALL sp_cf_phase2_add_column('oa_invoice', 'verify_time', "DATETIME NULL COMMENT '验真时间'");
CALL sp_cf_phase2_add_column('oa_invoice', 'purchase_id', "BIGINT NULL COMMENT '关联采购申请ID'");
CALL sp_cf_phase2_add_column('oa_invoice', 'delete_token', "BIGINT NOT NULL DEFAULT 0 COMMENT '软删唯一键令牌(0有效，删除置invoice_id)'");

-- 回填存量发票不含税金额与软删令牌
UPDATE oa_invoice
SET net_amount = GREATEST(IFNULL(gross_amount, 0.00) - IFNULL(tax_amount, 0.00), 0.00)
WHERE net_amount = 0.00 AND IFNULL(gross_amount, 0.00) > 0.00;

UPDATE oa_invoice
SET tax_rate = ROUND(tax_amount / net_amount, 4)
WHERE tax_rate = 0.0000 AND IFNULL(tax_amount, 0.00) > 0.00 AND IFNULL(net_amount, 0.00) > 0.00;

UPDATE oa_invoice
SET delete_token = invoice_id
WHERE deleted = 1 AND delete_token = 0;

-- 仅当旧 uk_invoice_unique 缺少 delete_token 列时重建为四列唯一索引，消除软删重录冲突
SET @has_old_uk = (
    SELECT CASE
        WHEN EXISTS (
            SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'oa_invoice'
              AND INDEX_NAME = 'uk_invoice_unique'
        ) AND NOT EXISTS (
            SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = 'oa_invoice'
              AND INDEX_NAME = 'uk_invoice_unique'
              AND COLUMN_NAME = 'delete_token'
        ) THEN 1 ELSE 0 END
);
SET @sql_drop_uk = IF(@has_old_uk = 1, 'ALTER TABLE oa_invoice DROP INDEX uk_invoice_unique', 'SELECT 1');
PREPARE stmt_drop_uk FROM @sql_drop_uk;
EXECUTE stmt_drop_uk;
DEALLOCATE PREPARE stmt_drop_uk;

CALL sp_cf_phase2_add_index('oa_invoice', 'uk_invoice_unique', 'UNIQUE KEY `uk_invoice_unique` (`tenant_id`, `invoice_code`, `invoice_no`, `delete_token`)');
CALL sp_cf_phase2_add_index('oa_invoice', 'idx_oa_invoice_purchase', 'KEY `idx_oa_invoice_purchase` (`tenant_id`, `purchase_id`, `deleted`)');

CALL sp_cf_phase2_add_column('biz_payment_request', 'bank_serial_no', "VARCHAR(64) NULL COMMENT '银行打款回单流水号'");
CALL sp_cf_phase2_add_column('biz_payment_request', 'receipt_voucher_url', "VARCHAR(1000) NULL COMMENT '打款回单凭证URL'");
CALL sp_cf_phase2_add_column('biz_payment_request', 'paid_time', "DATETIME NULL COMMENT '确认打款时间'");

-- ============================================================================
-- 第二节：CRM 报价版本签收、会话工单内部备注与满意度评价(CSAT)
-- ============================================================================

CALL sp_cf_phase2_add_column('crm_quote', 'parent_quote_id', "BIGINT NULL COMMENT '父版本报价ID'");
CALL sp_cf_phase2_add_column('crm_quote', 'revision_no', "INT NOT NULL DEFAULT 1 COMMENT '报价修订版本号(V1/V2...)'");
CALL sp_cf_phase2_add_column('crm_quote', 'customer_signed_flag', "TINYINT(1) NOT NULL DEFAULT 0 COMMENT '客户是否已线上签收确认(0否 1是)'");
CALL sp_cf_phase2_add_column('crm_quote', 'customer_signed_by', "VARCHAR(64) NULL COMMENT '客户签收人'");
CALL sp_cf_phase2_add_column('crm_quote', 'customer_signed_time', "DATETIME NULL COMMENT '客户签收时间'");
CALL sp_cf_phase2_add_index('crm_quote', 'idx_crm_quote_parent', 'KEY `idx_crm_quote_parent` (`tenant_id`, `parent_quote_id`, `deleted`)');

CALL sp_cf_phase2_add_column('crm_service_ticket', 'csat_score', "TINYINT NULL COMMENT '客户满意度评分(1-5)'");
CALL sp_cf_phase2_add_column('crm_service_ticket', 'csat_comment', "VARCHAR(500) NULL COMMENT '客户满意度评价'");
CALL sp_cf_phase2_add_column('crm_service_ticket', 'csat_time', "DATETIME NULL COMMENT '客户评价时间'");

CALL sp_cf_phase2_add_column('crm_activity', 'internal_only', "TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否仅内部可见备注(1不向客户门户暴露)'");

-- ============================================================================
-- 第三节：通用电子签防篡改哈希与验证码留痕（OA 合同 & HR 劳动合同）
-- ============================================================================

CALL sp_cf_phase2_add_column('oa_contract', 'esign_doc_hash', "VARCHAR(128) NULL COMMENT '电子签PDF防篡改SHA-256摘要'");

CALL sp_cf_phase2_add_column('hr_contract_signature', 'esign_doc_hash', "VARCHAR(128) NULL COMMENT '电子签PDF防篡改SHA-256摘要'");
CALL sp_cf_phase2_add_column('hr_contract_signature', 'esign_transaction_id', "VARCHAR(100) NULL COMMENT '电子签流水号'");
CALL sp_cf_phase2_add_column('hr_contract_signature', 'otp_verified_flag', "TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否完成OTP验证码意愿核验(0否 1是)'");

DROP PROCEDURE IF EXISTS sp_cf_phase2_add_column;
DROP PROCEDURE IF EXISTS sp_cf_phase2_add_index;
