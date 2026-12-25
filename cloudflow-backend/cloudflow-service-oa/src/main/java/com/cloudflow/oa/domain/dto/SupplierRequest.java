package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.SysSupplier;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 供应商请求/查询参数
 */
@Data
public class SupplierRequest {

    private Long supplierId;
    private String supplierName;
    private String contactName;
    private String contactPhone;
    private String bankName;
    private String bankAccount;
    private String status;
    private Integer version;
    private String supplierCode;
    private String supplierType;
    private Long categoryId;
    private String shortName;
    private String creditCode;
    private String legalPerson;
    private BigDecimal registerCapital;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate registerDate;

    private String businessScope;
    private String address;
    private String province;
    private String city;
    private String contactEmail;
    private String taxNo;
    private BigDecimal taxRate;
    private String paymentTerms;
    private String currency;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate cooperationStartDate;

    private String levelCode;
    private String standing;
    private Integer blacklistFlag;
    private Integer preventPurchaseFlag;
    private Integer preventRfqFlag;

    public SysSupplier toEntity() {
        SysSupplier entity = new SysSupplier();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
