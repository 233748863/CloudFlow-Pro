package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmReceivable;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class CrmReceivableQueryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private String receivableNo;
    private String receivableName;
    private String invoiceStatus;
    private Long ownerId;
    private String status;

    public CrmReceivable toEntity() {
        CrmReceivable entity = new CrmReceivable();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
