package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class CrmCampaignSaveDTO {
    private CampaignItemDTO campaign;
    private List<TargetListLinkDTO> targetLists;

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
    private BigDecimal budget;
    private BigDecimal budgetAmount;
    private BigDecimal actualCost;
    private BigDecimal revenue;
    private BigDecimal expectedRevenue;
    private Integer version;

    @Data
    public static class CampaignItemDTO {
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
        private BigDecimal budget;
        private BigDecimal budgetAmount;
        private BigDecimal actualCost;
        private BigDecimal revenue;
        private BigDecimal expectedRevenue;
        private Integer version;
    }

    @Data
    public static class TargetListLinkDTO {
        private Long relationId;
        private Long campaignId;
        private Long listId;
        private Integer isExcludingFlag;
    }
}
