package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmContactQueryDTO {
    private Long customerId;
    private String contactName;
    private String status;
}
