package com.cloudflow.oa.domain.dto.inner;

import com.cloudflow.oa.domain.OaInvoice;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CRM 内部调用 OA 创建发票草稿的请求 DTO。
 */
@Data
public class InnerCrmInvoiceDraftDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String invoiceDirection;
    private String thirdPartySystem;
    private String externalBillNo;
    private String externalLinkUrl;
    private String invoiceCode;
    private String invoiceNo;
    private String invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    private BigDecimal grossAmount;
    private BigDecimal taxAmount;
    private String sellerName;
    private String buyerName;
    private String imageUrl;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private Long receivableId;
    private String remark;

    public OaInvoice toEntity() {
        OaInvoice entity = new OaInvoice();
        entity.setInvoiceDirection(this.invoiceDirection);
        entity.setThirdPartySystem(this.thirdPartySystem);
        entity.setExternalBillNo(this.externalBillNo);
        entity.setExternalLinkUrl(this.externalLinkUrl);
        entity.setInvoiceCode(this.invoiceCode);
        entity.setInvoiceNo(this.invoiceNo);
        entity.setInvoiceType(this.invoiceType);
        entity.setInvoiceDate(this.invoiceDate);
        entity.setGrossAmount(this.grossAmount);
        entity.setTaxAmount(this.taxAmount);
        entity.setSellerName(this.sellerName);
        entity.setBuyerName(this.buyerName);
        entity.setImageUrl(this.imageUrl);
        entity.setCustomerId(this.customerId);
        entity.setCustomerName(this.customerName);
        entity.setContractId(this.contractId);
        entity.setContractNo(this.contractNo);
        entity.setReceivableId(this.receivableId);
        entity.setRemark(this.remark);
        return entity;
    }
}
