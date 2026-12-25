package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class CrmOpportunityItemsViewVO {
    private Long opportunityId;
    private Integer version;
    private List<CrmOpportunityItemVO> items = new ArrayList<>();
    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private BigDecimal expectedAmount;
    private BigDecimal weightedAmount;
}
