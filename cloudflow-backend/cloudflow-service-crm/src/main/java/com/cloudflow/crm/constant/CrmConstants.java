package com.cloudflow.crm.constant;

/**
 * CRM 模块业务常量集中地。
 * 按域归类，替换原来散落在各 Service 的魔法字符串。
 */
public final class CrmConstants {

    private CrmConstants() {
    }

    /** 共用：逻辑删除标记。 */
    public static final class DelFlag {
        private DelFlag() {}
        public static final Integer NORMAL = 0;
        public static final Integer DELETED = 1;
    }

    /** 客户健康等级。 */
    public static final class HealthLevel {
        private HealthLevel() {}
        public static final String GREEN = "GREEN";
        public static final String YELLOW = "YELLOW";
        public static final String RED = "RED";
    }

    /** 客户状态。 */
    public static final class CustomerStatus {
        private CustomerStatus() {}
        public static final String ACTIVE = "ACTIVE";
    }

    /** 客户是否在公海（对应 crm_customer.pool_flag）。 */
    public static final class CustomerPoolFlag {
        private CustomerPoolFlag() {}
        public static final String OUT_OF_POOL = "0";
        public static final String IN_POOL = "1";
    }

    /** 客户公海操作日志动作类型。 */
    public static final class PoolAction {
        private PoolAction() {}
        public static final String RELEASE = "RELEASE";
        public static final String CLAIM = "CLAIM";
        public static final String ASSIGN = "ASSIGN";
        public static final String AUTO_RELEASE = "AUTO_RELEASE";
    }

    /** 客户分配规则类型。 */
    public static final class AssignmentRuleType {
        private AssignmentRuleType() {}
        public static final String AUTO_RELEASE = "AUTO_RELEASE";
        public static final String CLAIM_LIMIT = "CLAIM_LIMIT";
        public static final String ASSIGN = "ASSIGN";
    }

    /** 客户分配规则状态。 */
    public static final class AssignmentRuleStatus {
        private AssignmentRuleStatus() {}
        public static final String ACTIVE = "ACTIVE";
        public static final String INACTIVE = "INACTIVE";
    }

    /** 线索统一生命周期状态。 */
    public static final class LeadStatus {
        private LeadStatus() {}
        public static final String NEW = "NEW";
        public static final String CONTACTED = "CONTACTED";
        public static final String QUALIFYING = "QUALIFYING";
        public static final String QUALIFIED = "QUALIFIED";
        public static final String DISQUALIFIED = "DISQUALIFIED";
        public static final String CONVERTED = "CONVERTED";
    }

    /** 产品状态。 */
    public static final class ProductStatus {
        private ProductStatus() {}
        public static final String ACTIVE = "ACTIVE";
        public static final String INACTIVE = "INACTIVE";
    }

    /** 价目表状态。 */
    public static final class PriceBookStatus {
        private PriceBookStatus() {}
        public static final String ACTIVE = "ACTIVE";
        public static final String INACTIVE = "INACTIVE";
    }

    /** 销售目标维度。 */
    public static final class SalesTargetDimension {
        private SalesTargetDimension() {}
        public static final String OWNER = "OWNER";
        public static final String DEPT = "DEPT";
    }

    /** 销售目标周期。 */
    public static final class SalesTargetPeriod {
        private SalesTargetPeriod() {}
        public static final String MONTH = "MONTH";
        public static final String QUARTER = "QUARTER";
        public static final String YEAR = "YEAR";
    }

    /** 销售目标状态。 */
    public static final class SalesTargetStatus {
        private SalesTargetStatus() {}
        public static final String ACTIVE = "ACTIVE";
        public static final String INACTIVE = "INACTIVE";
    }

    /** 商机阶段。 */
    public static final class OpportunityStage {
        private OpportunityStage() {}
        public static final String LEAD = "LEAD";
        public static final String QUALIFIED = "QUALIFIED";
        public static final String PROPOSAL = "PROPOSAL";
        public static final String NEGOTIATION = "NEGOTIATION";
        public static final String WON = "WON";
        public static final String LOST = "LOST";
    }

    /** 商机状态。 */
    public static final class OpportunityStatus {
        private OpportunityStatus() {}
        public static final String OPEN = "OPEN";
        public static final String CLOSED = "CLOSED";
    }

    /** 报价状态。 */
    public static final class QuoteStatus {
        private QuoteStatus() {}
        public static final String DRAFT = "DRAFT";
        public static final String PENDING = "PENDING";
        public static final String APPROVED = "APPROVED";
        public static final String REJECTED = "REJECTED";
        public static final String SENT = "SENT";
        public static final String ACCEPTED = "ACCEPTED";
        public static final String EXPIRED = "EXPIRED";
    }

    /** 续约状态。 */
    public static final class RenewalStatus {
        private RenewalStatus() {}
        public static final String PLANNED = "PLANNED";
        public static final String NEGOTIATING = "NEGOTIATING";
        public static final String PENDING = "PENDING";
        public static final String WON = "WON";
        public static final String LOST = "LOST";
        public static final String CLOSED = "CLOSED";
    }

    /** 回款状态。 */
    public static final class ReceivableStatus {
        private ReceivableStatus() {}
        public static final String PLANNED = "PLANNED";
        public static final String PARTIAL_RECEIVED = "PARTIAL_RECEIVED";
        public static final String RECEIVED = "RECEIVED";
    }

    /** 发票状态（CRM 侧同步 OA 写回的值）。 */
    public static final class InvoiceStatus {
        private InvoiceStatus() {}
        public static final String NONE = "NONE";
        public static final String BOUND = "BOUND";
        public static final String WRITEOFF_PARTIAL = "WRITEOFF_PARTIAL";
        public static final String WRITEOFF_FULL = "WRITEOFF_FULL";
        public static final String VOID = "VOID";
    }

    /** 服务工单严重度。 */
    public static final class TicketSeverity {
        private TicketSeverity() {}
        public static final String P4 = "P4";
        public static final String P3 = "P3";
        public static final String P2 = "P2";
        public static final String P1 = "P1";
    }

    /** 服务工单状态。 */
    public static final class TicketStatus {
        private TicketStatus() {}
        public static final String OPEN = "OPEN";
        public static final String IN_PROGRESS = "IN_PROGRESS";
        public static final String WAITING_CUSTOMER = "WAITING_CUSTOMER";
        public static final String RESOLVED = "RESOLVED";
        public static final String CLOSED = "CLOSED";
    }

    /** 合同 / 项目 / 预算统一风险等级。 */
    public static final class RiskLevel {
        private RiskLevel() {}
        public static final String LOW = "LOW";
        public static final String MEDIUM = "MEDIUM";
        public static final String HIGH = "HIGH";
        public static final String RED = "RED";
    }

    /** 预算阈值状态（OA 回传）。 */
    public static final class BudgetThreshold {
        private BudgetThreshold() {}
        public static final String WARN = "WARN";
        public static final String ALERT = "ALERT";
        public static final String BLOCK = "BLOCK";
    }

    /** 本服务标识，用于调 OA 时的 X-From-Service。 */
    public static final String SERVICE_NAME = "cloudflow-service-crm";

    /** 单据编号前缀。 */
    public static final class NoPrefix {
        private NoPrefix() {}
        public static final String LEAD = "XS";
        public static final String CUSTOMER = "KH";
        public static final String OPPORTUNITY = "SJ";
        public static final String PRODUCT = "CP";
        public static final String PRICE_BOOK = "JM";
        public static final String SALES_TARGET = "MB";
        public static final String QUOTE = "BJ";
        public static final String RENEWAL = "XY";
        public static final String RECEIVABLE = "SK";
        public static final String TICKET = "GD";
    }
}
