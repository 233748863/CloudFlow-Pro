package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmQuoteQueryDTO {
    private Long customerId;
    private Long opportunityId;
    private String quoteName;
    private String status;
}
