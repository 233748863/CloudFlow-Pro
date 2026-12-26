package com.cloudflow.crm.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class InnerOaCrmQueryModels {

    private InnerOaCrmQueryModels() {
    }

    @Data
    public static class CustomerSummaryVO {
        private Long customerId;
        private String customerName;
        private String status;
        private Long deptId;
        private Long ownerId;
    }

    @Data
    public static class PortalContactVerifyReq {
        private Long tenantId;
        private Long customerId;
        private Long contactId;
        private Integer contactVersion;
    }

    @Data
    public static class OpportunitySourceVO {
        private Long opportunityId;
        private Long tenantId;
        private Long customerId;
        private String stage;
        private String status;
        private Integer version;
        private Long scopeDeptId;
        private Long scopeOwnerId;
    }

    @Data
    public static class QuoteSourceVO {
        private Long quoteId;
        private Long tenantId;
        private Long customerId;
        private String customerName;
        private Long ownerId;
        private String currency;
        private Integer version;
        private Long scopeDeptId;
        private Long scopeOwnerId;
    }

    @Data
    public static class ReceivableVO {
        private Long receivableId;
        private Long tenantId;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private String receivableNo;
        private Long invoiceId;
        private Long ownerId;
        private BigDecimal plannedAmount;
        private BigDecimal receivedAmount;
        private LocalDate receivedDate;
        private Integer version;
        private String status;
    }

    @Data
    public static class ContractReceivableLinkVO {
        private Long receivableId;
        private Long contractId;
    }

    @Data
    public static class ContractCurrencyLockReq {
        private Long tenantId;
        private List<Long> contractIds;
    }

    @Data
    public static class ContractCurrencyLockVO {
        private List<Long> lockedContractIds;
        private List<ContractReceivableLinkVO> receivables;
    }

    @Data
    public static class DealEventConfirmationVO {
        private Long eventId;
        private BigDecimal amount;
        private String currency;
        private Integer teamVersion;
        private String sourceSnapshot;
    }

    @Data
    public static class EventKeysReq {
        private Long tenantId;
        private List<String> eventKeys;
    }

    @Data
    public static class DealTeamRowVO {
        private Long teamId;
        private Long tenantId;
        private String bizType;
        private Long bizId;
        private Integer teamVersion;
        private Integer currentFlag;
        private Long salesUserId;
        private String salesUserName;
        private Long deptId;
        private String roleType;
        private BigDecimal allocatedPercentage;
        private BigDecimal allocatedAmount;
        private BigDecimal commissionRate;
        private BigDecimal commissionAmount;
        private String remark;
        private String createBy;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;
    }

    @Data
    public static class DealTeamRetireReq {
        private Long tenantId;
        private String bizType;
        private Long bizId;
        private Integer version;
        private String actor;
        private LocalDateTime now;
    }
}
