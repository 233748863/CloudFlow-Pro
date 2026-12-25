package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmOpportunityVO {
    private Long opportunityId;
    private Long customerId;
    private String customerName;
    private String opportunityName;
    private String stage;
    private String source;
    private BigDecimal expectedAmount;
    private BigDecimal winRate;
    private String lastStage;
    private BigDecimal weightedAmount;
    private Integer stageDurationDays;
    private Integer teamVersion;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedSignDate;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private Long contactId;
    private String contactName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime latestFollowUpTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime stageChangedTime;
    private String lostReason;
    private String remark;
    private String status;
    private Long campaignId;
    private Long competitorId;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
