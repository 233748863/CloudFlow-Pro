package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmOpportunityQueryDTO {
    private Long customerId;
    private String opportunityName;
    private String stage;
    private Long ownerId;
    private String status;
}
