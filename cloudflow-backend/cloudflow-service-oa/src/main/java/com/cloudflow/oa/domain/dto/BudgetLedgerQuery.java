package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaBudgetLedger;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class BudgetLedgerQuery implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long ledgerId;
    private Long budgetId;
    private Long lineId;
    private String targetType;
    private Long targetId;
    private String businessType;
    private Long businessId;
    private String businessNo;
    private String subjectCode;
    private String operationType;
    private String status;

    public OaBudgetLedger toEntity() {
        OaBudgetLedger entity = new OaBudgetLedger();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
