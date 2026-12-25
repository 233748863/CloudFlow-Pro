package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CrmCreditViewVO {
    private CrmCustomerCreditVO credit;
    private BigDecimal occupied;
    private BigDecimal overdue;
    private BigDecimal available;
    private Boolean effective;
    private Boolean bypassActive;
    private CrmApprovalVO pendingApproval;
}
