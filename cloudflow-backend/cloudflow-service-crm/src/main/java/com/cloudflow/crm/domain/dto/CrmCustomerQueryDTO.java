package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmCustomerQueryDTO {
    private String keyword;
    private String customerName;
    private String customerCode;
    private String customerType;
    private String customerTags;
    private String levelCode;
    private String healthLevel;
    private String status;
    private Long territoryId;
    private String marketSegment;
    private String industry;
    private Long campaignId;
    private Long ownerId;
    private String poolFlag;
}
