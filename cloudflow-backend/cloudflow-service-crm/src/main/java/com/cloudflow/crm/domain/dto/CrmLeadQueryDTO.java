package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmLeadQueryDTO {
    private String leadName;
    private String companyName;
    private String contactName;
    private String mobile;
    private String status;
    private Long ownerId;
    private Long territoryId;
    private String marketSegment;
    private String industry;
    private String source;
    private Long campaignId;
    private Integer scoreMin;
    private Integer scoreMax;
    private String scoreOrder;
}
