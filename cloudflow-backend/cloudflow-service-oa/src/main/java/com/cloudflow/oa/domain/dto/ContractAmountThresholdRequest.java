package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaContractAmountThreshold;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class ContractAmountThresholdRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String businessUnit;
    private BigDecimal thresholdMin;
    private BigDecimal thresholdMax;
    private String amountTier;
    private String approverRole;
    private String status;
    private String remark;
    private Integer version;

    public OaContractAmountThreshold toEntity() {
        OaContractAmountThreshold entity = new OaContractAmountThreshold();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
