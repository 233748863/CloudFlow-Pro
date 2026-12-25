package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaBudgetLine;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class BudgetLineVO implements Serializable {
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

    public static BudgetLineVO from(OaBudgetLine entity) {
        if (entity == null) {
            return null;
        }
        BudgetLineVO vo = new BudgetLineVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
