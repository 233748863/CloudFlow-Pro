package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSupplierQuotation;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 供应商报价单主体请求参数
 */
@Data
public class SupplierQuotationInput {

    private Long quotationId;
    private String quotationNo;
    private Long rfqId;
    private Long supplierId;
    private String supplierName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate quoteDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validUntil;

    private BigDecimal totalAmount;
    private BigDecimal taxAmount;
    private String currency;
    private String paymentTerms;
    private Integer deliveryDays;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate deliveryDate;

    private Integer warrantyMonths;
    private String attachmentUrl;
    private String remark;
    private Integer version;

    public OaSupplierQuotation toEntity() {
        OaSupplierQuotation entity = new OaSupplierQuotation();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
