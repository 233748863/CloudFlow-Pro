package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaInvoice;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发票视图对象
 */
@Data
public class InvoiceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long invoiceId;
    private Long tenantId;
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
    private BigDecimal netAmount;
    private BigDecimal taxAmount;
    private BigDecimal taxRate;
    private Integer verifiedFlag;
    private String verifyCode;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;
    private String sellerName;
    private String buyerName;
    private String imageUrl;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private Long expenseClaimId;
    private Long paymentRequestId;
    private Long purchaseId;
    private Long receivableId;
    private String status;
    private BigDecimal receivedAmount;
    private BigDecimal outstandingAmount;
    private BigDecimal pendingReceivedAmount;
    private String currency;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static InvoiceVO from(OaInvoice entity) {
        if (entity == null) {
            return null;
        }
        InvoiceVO vo = new InvoiceVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
