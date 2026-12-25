package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaBudgetLine;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class BudgetLineRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long lineId;
    private Long tenantId;
    private Long budgetId;
    private Long subjectId;
    private String subjectCode;
    private String subjectName;
    private BigDecimal amount;
    private BigDecimal reservedAmount;
    private BigDecimal actualAmount;
    private BigDecimal availableAmount;
    private BigDecimal warningRatio;
    private BigDecimal alertRatio;
    private BigDecimal blockRatio;
    private Integer sortOrder;
    private String remark;

    public OaBudgetLine toEntity() {
        OaBudgetLine entity = new OaBudgetLine();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
