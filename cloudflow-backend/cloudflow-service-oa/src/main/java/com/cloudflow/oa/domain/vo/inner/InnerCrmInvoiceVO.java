package com.cloudflow.oa.domain.vo.inner;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * OA 供 CRM 内部查询的发票强类型视图对象。
 */
@Data
public class InnerCrmInvoiceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long invoiceId;
    private String invoiceDirection;
    private String invoiceCode;
    private String invoiceNo;
    private BigDecimal grossAmount;
    private BigDecimal taxAmount;
    private String buyerName;
    private String sellerName;
    private String invoiceType;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private Long receivableId;
    private String status;
    private String externalLinkUrl;
    private Integer version;
}
