package com.cloudflow.crm.domain.vo.customer;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * CRM 客户 360 详情抽屉纯只读聚合视图 VO（GET /crm/customers/{id}/drawer，严禁写库）
 */
@Data
public class CrmCustomerDrawerVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Overview overview;
    private SummaryMetrics metrics;
    private List<ContactItem> contacts;
    private List<ActivityItem> activities;
    private List<OpportunityItem> opportunities;
    private List<QuoteItem> quotes;
    private List<ContractItem> contracts;
    private List<ReceivableItem> receivables;
    private CreditInfo credit;
    private List<String> degradedModules;

    @Data
    public static class Overview implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long customerId;
        private String customerCode;
        private String customerName;
        private String customerType;
        private String industry;
        private String levelCode;
        private String source;
        private String customerTags;
        private Long ownerId;
        private String ownerName;
        private String deptName;
        private Long territoryId;
        private String territoryName;
        private String phone;
        @Sensitive(type = SensitiveType.EMAIL)
        private String email;
        private String website;
        private String province;
        private String city;
        @Sensitive(type = SensitiveType.ADDRESS)
        private String address;
        @Sensitive(type = SensitiveType.DEFAULT)
        private String creditCode;
        private Boolean canViewPlaintext;
        private Boolean canViewContactPlaintext;
        private String marketSegment;
        private String employeeScale;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal annualRevenue;
        private String healthLevel;
        private String healthReason;
        private String status;
        private String poolFlag;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime lastFollowUpTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime nextFollowUpTime;
        private String remark;
        private Integer version;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class SummaryMetrics implements Serializable {
        private static final long serialVersionUID = 1L;

        private int contactCount;
        private int activityCount;
        private int openOpportunityCount;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal openOpportunityAmount;
        private int quoteCount;
        private int contractCount;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal totalReceivablePlanned;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal totalReceivableReceived;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal totalReceivableOutstanding;
    }

    @Data
    public static class ContactItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long contactId;
        private String contactName;
        private String position;
        private String department;
        private String mobile;
        private String phone;
        private String email;
        private Integer primaryFlag;
        private String status;
        private Integer version;
    }

    @Data
    public static class ActivityItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long activityId;
        private String activityNo;
        private String activityType;
        private String subject;
        private String description;
        private String status;
        private String priority;
        private String ownerName;
        private String location;
        private String resultSummary;
        private String nextAction;
        private Integer overdueFlag;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime completeTime;
    }

    @Data
    public static class OpportunityItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long opportunityId;
        private String opportunityName;
        private String stage;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal expectedAmount;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal winRate;
        private LocalDate expectedSignDate;
        private String ownerName;
        private String status;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class QuoteItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long quoteId;
        private String quoteNo;
        private String quoteName;
        private String opportunityName;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal totalAmount;
        private String currency;
        private LocalDate validUntil;
        private String ownerName;
        private String contractNo;
        private String status;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class ContractItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long contractId;
        private String contractNo;
        private String contractName;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal amount;
        private String currency;
        private String status;
        private String ownerName;
        private LocalDate signDate;
    }

    @Data
    public static class ReceivableItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long receivableId;
        private String receivableNo;
        private String receivableName;
        private String contractNo;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal plannedAmount;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal receivedAmount;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal outstandingAmount;
        private LocalDate dueDate;
        private LocalDate receivedDate;
        private String invoiceStatus;
        private String status;
    }

    @Data
    public static class CreditInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long creditId;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal creditLimit;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal overdueThreshold;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal usedAmount;
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        private BigDecimal availableAmount;
        private String currency;
        private String status;
        private Integer bypassFlag;
        private LocalDate effectiveStart;
        private LocalDate effectiveEnd;
        private String remark;
    }
}
