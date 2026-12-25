package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmProductQueryDTO {
    private String productName;
    private String productNo;
    private String productCode;
    private String category;
    private String status;
}
