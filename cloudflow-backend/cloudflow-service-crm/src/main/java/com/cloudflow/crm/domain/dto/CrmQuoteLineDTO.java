package com.cloudflow.crm.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CrmQuoteLineDTO {
    private Long quoteLineId;
    private Long lineId;
    private Long quoteId;
    private Integer sortNo;
    private Long productId;
    private String productNo;
    private String productCode;
    private String productName;
    private String category;
    private String spec;
    private String unit;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal discountRate;
    private BigDecimal taxRate;
    private BigDecimal lineAmount;
    private BigDecimal taxAmount;
    private String remark;
}
