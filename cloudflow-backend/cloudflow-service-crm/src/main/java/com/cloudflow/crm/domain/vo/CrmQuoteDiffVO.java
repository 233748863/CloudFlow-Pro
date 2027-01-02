package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 报价单版本对比结果视图
 */
@Data
public class CrmQuoteDiffVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long baseQuoteId;
    private String baseQuoteNo;
    private Integer baseRevisionNo;
    private BigDecimal baseTotalAmount;
    private Long targetQuoteId;
    private String targetQuoteNo;
    private Integer targetRevisionNo;
    private BigDecimal targetTotalAmount;
    private BigDecimal amountDelta;
    private BigDecimal taxDelta;
    private List<LineDiff> lineDiffs = new ArrayList<>();

    @Data
    public static class LineDiff implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long productId;
        private String productName;
        /** ADDED / REMOVED / MODIFIED / UNCHANGED */
        private String changeType;
        private BigDecimal oldQuantity;
        private BigDecimal newQuantity;
        private BigDecimal oldUnitPrice;
        private BigDecimal newUnitPrice;
        private BigDecimal oldDiscountRate;
        private BigDecimal newDiscountRate;
        private BigDecimal oldLineAmount;
        private BigDecimal newLineAmount;
    }
}
