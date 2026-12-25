package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 合同逾期风险项视图对象。
 */
@Data
public class ContractOverdueRiskVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String description;
    private String level;
    private String businessType;
    private Long businessId;
    private String ownerName;
}
