package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaBudgetAdjustment;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class BudgetAdjustmentRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long adjustmentId;
    private Long tenantId;
    private String instanceId;
    private String adjustmentNo;
    private Long budgetId;
    private String budgetNo;
    private String adjustmentType;
    private String subjectCode;
    private String subjectName;
    private BigDecimal changeAmount;
    private String reason;
    private String status;
    private Integer version;

    public OaBudgetAdjustment toEntity() {
        OaBudgetAdjustment entity = new OaBudgetAdjustment();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
