package com.cloudflow.crm.domain.dto;

import com.cloudflow.crm.domain.CrmSalesTarget;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class CrmSalesTargetQueryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String targetNo;
    private String targetName;
    private String dimensionType;
    private String periodType;
    private Integer targetYear;
    private Integer targetPeriod;
    private String periodValue;
    private Long deptId;
    private Long ownerId;
    private String calculationBasis;
    private String currency;
    private String status;

    public CrmSalesTarget toEntity() {
        CrmSalesTarget entity = new CrmSalesTarget();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
