package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购订单(PO)-收货单(GRN)-进项发票(Invoice) 三单匹配结果视图
 */
@Data
public class ThreeWayMatchVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long purchaseId;
    private String purchaseNo;
    private String currency;
    private BigDecimal poTotalAmount;
    private BigDecimal receivedAmount;
    private BigDecimal invoicedAmount;
    private Integer poTotalQuantity;
    private Integer receivedQuantity;
    private Integer invoicedCount;
    private Integer verifiedInvoiceCount;
    private BigDecimal qtyVarianceRatio;
    private BigDecimal amountVarianceRatio;
    private BigDecimal invoiceVsReceivedDiff;
    private BigDecimal invoiceVsPoDiff;
    private BigDecimal toleranceRatio;
    /** MATCHED / PARTIAL / MISSING_RECEIPT / MISSING_INVOICE / VARIANCE_BLOCKED */
    private String matchStatus;
    private boolean enforceBlocking;
    private List<String> warnings = new ArrayList<>();
    private List<String> blockingReasons = new ArrayList<>();
}
