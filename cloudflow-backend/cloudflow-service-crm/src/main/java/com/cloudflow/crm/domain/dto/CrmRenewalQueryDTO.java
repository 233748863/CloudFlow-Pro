package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmRenewal;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class CrmRenewalQueryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String renewalNo;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private String renewalName;
    private Long ownerId;
    private String status;

    public CrmRenewal toEntity() {
        CrmRenewal entity = new CrmRenewal();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
