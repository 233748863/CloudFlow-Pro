package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmCampaignQueryDTO {
    private String campaignName;
    private String status;
    private String campaignType;
}
