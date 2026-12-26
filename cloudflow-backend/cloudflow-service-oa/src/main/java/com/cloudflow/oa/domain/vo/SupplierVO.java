package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.SysSupplier;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商视图对象
 */
@Data
public class SupplierVO {

    private Long supplierId;
    private Long tenantId;
    private String supplierName;
    private String contactName;
    private String contactPhone;
    private String bankName;
    private String bankAccount;
    private String status;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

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
    private BigDecimal score;
    private String standing;
    private String indicatorColor;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastScoreTime;

    private Integer blacklistFlag;
    private String blacklistReason;
    private Long blacklistBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime blacklistTime;

    private Integer preventPurchaseFlag;
    private Integer preventRfqFlag;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate qualificationExpireDate;

    private String instanceId;
    private Integer bypassFlag;
    private String bypassReason;
    private Long bypassBy;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate bypassExpireDate;

    private Boolean canViewPlaintext;

    public static SupplierVO from(SysSupplier entity) {
        if (entity == null) {
            return null;
        }
        SupplierVO vo = new SupplierVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
