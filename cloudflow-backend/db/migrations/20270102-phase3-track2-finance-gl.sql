-- ============================================================================
-- 2027-01-02 第三阶段方向二：业财一体总账核算域（会计科目表、自动借贷凭证、应付台账、银行流水对账）
-- 说明：幂等增量 DDL，支持重复执行且不破坏存量数据
-- ============================================================================

USE cloud_flow_db;

-- 1. 企业会计科目表（Chart of Accounts）
CREATE TABLE IF NOT EXISTS fin_account (
    account_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '科目主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    account_code VARCHAR(32) NOT NULL COMMENT '科目编码(如1002/2202/660201)',
    account_name VARCHAR(128) NOT NULL COMMENT '科目名称',
    account_type VARCHAR(24) NOT NULL COMMENT '科目大类(ASSET资产/LIABILITY负债/EQUITY权益/REVENUE收入/EXPENSE费用)',
    balance_direction VARCHAR(12) NOT NULL COMMENT '余额方向(DEBIT借/CREDIT贷)',
    parent_code VARCHAR(32) NULL COMMENT '上级科目编码',
    level_no INT NOT NULL DEFAULT 1 COMMENT '科目级次(1/2/3)',
    auxiliary_type VARCHAR(24) NOT NULL DEFAULT 'NONE' COMMENT '辅助核算维度(NONE/CUSTOMER/SUPPLIER/DEPT/PROJECT/EMPLOYEE)',
    is_leaf TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否末级科目(1是 0否)',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/DISABLED)',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id),
    UNIQUE KEY uk_fin_account_code (tenant_id, account_code, deleted),
    KEY idx_fin_account_type (tenant_id, account_type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业财一体会计科目表';

-- 2. 会计记账凭证主表
CREATE TABLE IF NOT EXISTS fin_voucher (
    voucher_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '凭证主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    voucher_no VARCHAR(40) NOT NULL COMMENT '凭证号(如PZ-202701-0001)',
    period_month VARCHAR(7) NOT NULL COMMENT '会计期间(YYYY-MM)',
    voucher_date DATE NOT NULL COMMENT '凭证日期',
    voucher_word VARCHAR(8) NOT NULL DEFAULT '记' COMMENT '凭证字(记/收/付/转)',
    summary VARCHAR(300) NOT NULL COMMENT '凭证摘要',
    source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT '来源单据类型(MANUAL/OA_EXPENSE/OA_PAYMENT/CRM_RECEIVABLE/HR_PAYROLL/BANK_RECON)',
    source_id BIGINT NULL COMMENT '来源业务单据ID',
    source_no VARCHAR(64) NULL COMMENT '来源业务单号',
    total_debit DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '借方合计数',
    total_credit DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '贷方合计数',
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态(DRAFT草稿/POSTED已过账/REVERSED已红字冲销)',
    posted_by VARCHAR(64) NULL COMMENT '过账人',
    posted_time DATETIME NULL COMMENT '过账时间',
    reversed_voucher_id BIGINT NULL COMMENT '关联红字冲销凭证ID',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (voucher_id),
    UNIQUE KEY uk_fin_voucher_no (tenant_id, voucher_no, deleted),
    KEY idx_fin_voucher_source (tenant_id, source_type, source_id, deleted),
    KEY idx_fin_voucher_period (tenant_id, period_month, status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业财一体记账凭证主表';

-- 3. 会计记账凭证分录明细表
CREATE TABLE IF NOT EXISTS fin_voucher_line (
    line_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '分录主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    voucher_id BIGINT NOT NULL COMMENT '凭证ID',
    line_no INT NOT NULL DEFAULT 1 COMMENT '行号',
    account_code VARCHAR(32) NOT NULL COMMENT '会计科目编码',
    account_name VARCHAR(128) NOT NULL COMMENT '会计科目名称快照',
    summary VARCHAR(300) NOT NULL COMMENT '分录摘要',
    debit_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '借方金额',
    credit_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '贷方金额',
    aux_type VARCHAR(24) NULL COMMENT '辅助核算类型',
    aux_id BIGINT NULL COMMENT '辅助核算对象ID',
    aux_name VARCHAR(128) NULL COMMENT '辅助核算对象名称',
    PRIMARY KEY (line_id),
    KEY idx_fin_vline_voucher (tenant_id, voucher_id, line_no),
    KEY idx_fin_vline_account (tenant_id, account_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业财一体记账凭证分录明细表';

-- 4. 统一应付账款台账（AP Ledger）
CREATE TABLE IF NOT EXISTS fin_ap_ledger (
    ap_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '应付台账主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    ap_no VARCHAR(40) NOT NULL COMMENT '应付单号',
    supplier_id BIGINT NULL COMMENT '供应商ID',
    supplier_name VARCHAR(128) NOT NULL COMMENT '供应商/收款方名称',
    source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT '来源类型(PURCHASE/CONTRACT/PAYMENT/MANUAL)',
    source_id BIGINT NULL COMMENT '来源单据ID',
    source_no VARCHAR(64) NULL COMMENT '来源单号',
    invoice_id BIGINT NULL COMMENT '关联进项发票ID',
    bill_date DATE NOT NULL COMMENT '立账日期',
    due_date DATE NOT NULL COMMENT '应付到期日',
    total_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '应付总额',
    paid_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '已付金额',
    unpaid_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '未付余额',
    currency VARCHAR(16) NOT NULL DEFAULT 'CNY' COMMENT '币种',
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT '状态(OPEN待付/PARTIAL部分付/PAID已结清/VOID作废)',
    remark VARCHAR(500) NULL COMMENT '备注',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (ap_id),
    UNIQUE KEY uk_fin_ap_no (tenant_id, ap_no, deleted),
    KEY idx_fin_ap_supplier_status (tenant_id, supplier_id, status, deleted),
    KEY idx_fin_ap_due (tenant_id, due_date, status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业财一体统一应付台账表';

-- 5. 银行流水与智能认领对账表
CREATE TABLE IF NOT EXISTS fin_bank_statement (
    statement_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '流水主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    bank_account_no VARCHAR(64) NOT NULL COMMENT '本方银行账号',
    bank_name VARCHAR(128) NULL COMMENT '本方开户行',
    tx_date DATE NOT NULL COMMENT '交易日期',
    serial_no VARCHAR(80) NOT NULL COMMENT '银行流水号',
    direction VARCHAR(8) NOT NULL COMMENT '收支方向(IN收款/OUT付款)',
    amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '交易金额',
    counterparty_name VARCHAR(160) NULL COMMENT '对方户名',
    counterparty_account VARCHAR(64) NULL COMMENT '对方账号',
    purpose VARCHAR(300) NULL COMMENT '交易附言/用途',
    match_status VARCHAR(16) NOT NULL DEFAULT 'UNMATCHED' COMMENT '对账状态(UNMATCHED未认领/MATCHED已认领/IGNORED已忽略)',
    matched_biz_type VARCHAR(32) NULL COMMENT '认领业务类型(OA_PAYMENT/OA_EXPENSE/CRM_RECEIVABLE/AP_LEDGER/VOUCHER)',
    matched_biz_id BIGINT NULL COMMENT '认领业务单据ID',
    matched_biz_no VARCHAR(64) NULL COMMENT '认领业务单号',
    matched_voucher_id BIGINT NULL COMMENT '关联凭证ID',
    matched_by VARCHAR(64) NULL COMMENT '认领人',
    matched_time DATETIME NULL COMMENT '认领时间',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (statement_id),
    UNIQUE KEY uk_fin_bank_serial (tenant_id, bank_account_no, serial_no, deleted),
    KEY idx_fin_bank_match (tenant_id, match_status, tx_date, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业财一体银行流水与认领对账表';
