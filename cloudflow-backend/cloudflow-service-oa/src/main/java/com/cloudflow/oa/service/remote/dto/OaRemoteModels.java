package com.cloudflow.oa.service.remote.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class OaRemoteModels {

    private OaRemoteModels() {
    }

    @Data
    public static class DictDataVO {
        private Long dictCode;
        private String dictType;
        private String dictValue;
        private String dictLabel;
        private Integer dictSort;
    }

    @Data
    public static class UserOptionVO {
        private Long userId;
        private String userName;
        private String nickName;
        private Long deptId;
        private String deptName;
        private String email;
        private String phonenumber;
        private String avatar;
        private String status;
        private Integer deleted;
    }

    @Data
    public static class DeptDetailVO {
        private Long deptId;
        private Long parentId;
        private String deptName;
        private String ancestors;
        private Integer orderNum;
        private Long leaderUserId;
        private Long activeLeaderUserId;
        private String leaderName;
        private String phone;
        private String email;
        private Long holidayCalendarId;
        private String status;
        private Integer deleted;
    }

    @Data
    public static class HolidayCalendarFactVO {
        private Long calendarId;
        private Integer calendarVersion;
        private String status;
        private String weeklyRestDays;
        private Integer defaultFlag;
        private Long dateId;
        private Integer dateVersion;
        private String dateType;
        private String holidayName;
        private Integer triplePayFlag;
        private Integer yearNo;
    }

    @Data
    public static class HolidayCalendarSummaryVO {
        private Long calendarId;
        private String calendarName;
        private String status;
        private Integer defaultFlag;
        private String weeklyRestDays;
        private Integer version;
    }

    @Data
    public static class MessageRecordVO {
        private Long recordId;
        private Long tenantId;
        private Long receiverId;
        private String channelType;
        private String title;
        private String content;
        private String messageCategory;
        private String bizType;
        private String bizId;
        private String linkUrl;
        private String sendStatus;
        private Integer readFlag;
        private LocalDateTime sendTime;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;
        private LocalDateTime readTime;
    }

    @Data
    public static class DailyCountVO {
        private String statDate;
        private Long countValue;
    }

    @Data
    public static class RuleVersionVO {
        private Long revisionId;
        private Long ruleId;
        private String ruleCode;
        private Integer versionNo;
        private BigDecimal thresholdValue;
        private String effect;
        private Integer enabled;
        private Integer priority;
        private String snapshotJson;
        private String status;
    }

    @Data
    public static class PortalIdentityVO {
        private Long portalUserId;
        private Long tenantId;
        private Long customerId;
        private Long contactId;
        private String userType;
        private String refBizType;
        private Long sessionVersion;
        private String loginAccount;
        private String status;
        private String tenantStatus;
        private LocalDateTime tenantExpireTime;
    }

    @Data
    public static class ContactRowVO {
        private Long userId;
        private String userName;
        private String nickName;
        private String email;
        private String phonenumber;
        private String avatar;
        private String sex;
        private String remark;
        private Long deptId;
        private String deptName;
        private String postNames;
        private String status;
    }

    @Data
    public static class ContactPageVO {
        private Long total;
        private List<ContactRowVO> records;
    }

    @Data
    public static class FileDetailVO {
        private Long fileId;
        private Long tenantId;
        private String fileName;
        private String filePath;
        private String url;
        private String storageType;
        private Long fileSize;
        private String fileType;
        private String fileHash;
        private String accessType;
        private String bizType;
        private String bizId;
        private Long portalOwnerId;
        private String createBy;
        private LocalDateTime createTime;
    }

    @Data
    public static class UserIdsReq {
        private Long tenantId;
        private List<Long> userIds;
        private List<Long> deptIds;
        private boolean includeInactive;
    }

    @Data
    public static class RoleUsersReq {
        private Long tenantId;
        private List<String> roleKeys;
        private Long deptId;
        private Long userId;
    }

    @Data
    public static class DeptQueryReq {
        private Long tenantId;
        private boolean onlyActive;
        private Long deptId;
        private List<Long> deptIds;
    }

    @Data
    public static class PermissionUsersReq {
        private Long tenantId;
        private String permission;
        private Long deptId;
        private Long userId;
        private boolean includeAdmin = true;
        private boolean requireActiveDept;
    }

    @Data
    public static class ContactSearchReq {
        private Long tenantId;
        private Long deptId;
        private List<Long> deptIds;
        private String keyword;
        private int offset;
        private int limit;
    }

    @Data
    public static class MarkMessageReadReq {
        private Long tenantId;
        private Long receiverId;
        private Long recordId;
    }

    @Data
    public static class FileInsertReq {
        private Long tenantId;
        private String fileName;
        private String filePath;
        private String url;
        private Long fileSize;
        private String fileType;
        private String fileHash;
        private String createBy;
        private String remark;
    }

    @Data
    public static class FileBizQueryReq {
        private Long tenantId;
        private String fileType;
        private String bizType;
        private String bizId;
        private List<String> bizIds;
        private List<Long> fileIds;
        private String fileHash;
        private String createBy;
        private boolean requireEmptyUrl;
        private boolean requirePrivate;
        private boolean requireNoPortalOwner;
    }

    @Data
    public static class WfInstanceVO {
        private String instanceId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String status;
        private Long startUserId;
        private String variables;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;
        private LocalDateTime endTime;
    }

    @Data
    public static class WfInstanceCheckReq {
        private Long tenantId;
        private String instanceId;
        private Long startUserId;
        private String definitionId;
        private String processDefKey;
        private String businessKey;
        private String businessType;
        private String businessId;
        private Long settlementId;
        private Integer settlementRevision;
        private boolean forUpdate;
    }

    @Data
    public static class WfDecisionCheckReq {
        private Long tenantId;
        private String instanceId;
        private String status;
        private Long actor;
        private Long excludedActor;
        private String businessKey;
        private String businessType;
        private String businessId;
        private String nodeId;
        private String mode;
    }

    @Data
    public static class EmployeeRefVO {
        private Long id;
        private Long tenantId;
        private String employeeNo;
        private String name;
        private Long userId;
        private Long deptId;
        private Long jobLevelId;
        private String employeeStatus;
    }

    @Data
    public static class JobLevelRefVO {
        private Long id;
        private Long tenantId;
        private String name;
    }

    @Data
    public static class AdvancePaymentSourceVO {
        private Long advanceId;
        private Long employeeId;
        private Long userId;
        private String employeeName;
        private Long deptId;
        private String advanceNo;
        private BigDecimal amount;
        private String purpose;
        private String status;
        private String approvalStatus;
        private String instanceId;
        private Long paymentRequestId;
    }

    @Data
    public static class SettlementPaymentSourceVO {
        private Long settlementId;
        private Long employeeId;
        private Long userId;
        private String employeeName;
        private Long deptId;
        private String settlementNo;
        private BigDecimal amount;
        private String status;
        private String approvalStatus;
        private String instanceId;
        private Long paymentRequestId;
        private Long submitterUserId;
        private Integer workflowRevision;
        private String workflowDecision;
        private String financeNodeId;
        private Long decisionActor;
        private Long settlementEmployeeUserId;
        private boolean callbackEffectExists;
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
