package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmServiceTicket;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class CrmServiceTicketQueryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long customerId;
    private String customerName;
    private String ticketNo;
    private String ticketTitle;
    private String severity;
    private String issueType;
    private Long ownerId;
    private String status;
    private Long slaPolicyId;
    private String slaStatus;
    private Boolean portalQueue;

    public CrmServiceTicket toEntity() {
        CrmServiceTicket entity = new CrmServiceTicket();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
