package com.cloudflow.crm.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CrmProductSaveDTO {
    private Long productId;
    private String productNo;
    private String productCode;
    private String productName;
    private String category;
    private String spec;
    private String unit;
    private BigDecimal standardPrice;
    private String currency;
    private String status;
    private Long ownerId;
    private String ownerName;
    private String remark;
    private String description;
    private Integer version;
}
