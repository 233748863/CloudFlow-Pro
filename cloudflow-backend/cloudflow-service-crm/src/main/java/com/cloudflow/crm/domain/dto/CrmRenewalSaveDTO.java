package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmRenewal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CrmRenewalSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long renewalId;
    private String renewalNo;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private String renewalName;
    private BigDecimal renewalAmount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedSignDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate currentExpireDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextExpireDate;
    private Long ownerId;
    private String ownerName;
    private String summary;
    private String remark;
    private String status;
    private Integer version;

    public CrmRenewal toEntity() {
        CrmRenewal entity = new CrmRenewal();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
