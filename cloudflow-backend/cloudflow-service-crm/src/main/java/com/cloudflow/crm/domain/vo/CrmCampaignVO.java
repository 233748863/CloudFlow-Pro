package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmCampaignVO {
    private Long campaignId;
    private String campaignCode;
    private String campaignNo;
    private String campaignName;
    private String campaignType;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String description;
    private String remark;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal budget;
    private BigDecimal budgetAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal actualCost;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal revenue;
    private BigDecimal expectedRevenue;
    private Integer sentCount;
    private Integer deliveredCount;
    private Integer openedCount;
    private Integer clickedCount;
    private Integer bouncedCount;
    private Integer unsubscribedCount;
    private Integer leadCreatedCount;
    private Integer opportunityCreatedCount;
    private Integer wonOpportunityCount;
    private BigDecimal openRate;
    private BigDecimal clickRate;
    private BigDecimal bounceRate;
    private BigDecimal unsubscribeRate;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal roi;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
