package com.cloudflow.crm.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CrmPriceBookEntryDTO {
    private Long entryId;
    private Long priceBookId;
    private Long productId;
    private BigDecimal listPrice;
    private BigDecimal minDiscountRate;
    private String currency;
    private String status;
    private String remark;
}
