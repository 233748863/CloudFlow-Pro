package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CrmOpportunitySaveDTO {
    private Long opportunityId;
    private Long customerId;
    private String customerName;
    private String opportunityName;
    private String stage;
    private String source;
    private BigDecimal expectedAmount;
    private BigDecimal winRate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedSignDate;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private Long contactId;
    private String contactName;
    private String lostReason;
    private String remark;
    private String status;
    private Long campaignId;
    private Long competitorId;
    private Integer version;
}
