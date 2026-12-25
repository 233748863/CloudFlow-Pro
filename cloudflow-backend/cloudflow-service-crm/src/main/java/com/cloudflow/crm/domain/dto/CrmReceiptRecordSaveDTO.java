package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmReceiptRecord;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CrmReceiptRecordSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @JsonAlias("receiptAmount")
    private BigDecimal amount;
    private String currency;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receiptDate;
    private String paymentMethod;
    private String bankAccount;
    private String voucherNo;
    private Long invoiceId;
    private String remark;
    private Integer version;

    public CrmReceiptRecord toEntity() {
        CrmReceiptRecord entity = new CrmReceiptRecord();
        entity.setAmount(amount);
        entity.setCurrency(currency);
        entity.setReceiptDate(receiptDate);
        entity.setPaymentMethod(paymentMethod);
        entity.setVoucherNo(voucherNo);
        entity.setInvoiceId(invoiceId);
        entity.setRemark(remark);
        return entity;
    }
}
