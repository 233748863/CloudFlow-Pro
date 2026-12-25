package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSupplierQuotation;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商报价单视图对象
 */
@Data
public class SupplierQuotationVO {

    private Long quotationId;
    private Long tenantId;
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
    private String status;
    private Long entryBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime entryTime;

    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SupplierQuotationVO from(OaSupplierQuotation entity) {
        if (entity == null) {
            return null;
        }
        SupplierQuotationVO vo = new SupplierQuotationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
