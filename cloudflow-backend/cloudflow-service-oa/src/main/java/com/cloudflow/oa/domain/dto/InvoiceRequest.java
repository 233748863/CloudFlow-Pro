package com.cloudflow.oa.domain.dto;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.oa.domain.OaInvoice;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票请求对象（保留门户公开字段写入拒绝校验）
 */
@Data
public class InvoiceRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonSetter("portalPublicVersion")
    @JsonAlias("portal_public_version")
    public void rejectPortalPublicVersion(Object value) {
        rejectPublication();
    }

    @JsonSetter("portalPublishedBy")
    @JsonAlias("portal_published_by")
    public void rejectPortalPublishedBy(Object value) {
        rejectPublication();
    }

    @JsonSetter("portalPublishedTime")
    @JsonAlias("portal_published_time")
    public void rejectPortalPublishedTime(Object value) {
        rejectPublication();
    }

    @JsonSetter("portalFileIds")
    @JsonAlias("portal_file_ids")
    public void rejectPortalFileIds(Object value) {
        rejectPublication();
    }

    private static void rejectPublication() {
        throw new ServiceException("请在财务公开确认入口办理公开或撤回", 400);
    }

    private Long invoiceId;
    private String invoiceDirection;
    private String thirdPartySystem;
    private String externalBillNo;
    private String externalLinkUrl;
    private String invoiceCode;
    private String invoiceNo;
    @JsonIgnore
    private String keyword;
    private String invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    private BigDecimal grossAmount;
    private BigDecimal netAmount;
    private BigDecimal taxAmount;
    private BigDecimal taxRate;
    private String verifyCode;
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
    private String remark;
    private Integer version;

    public OaInvoice toEntity() {
        OaInvoice entity = new OaInvoice();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
