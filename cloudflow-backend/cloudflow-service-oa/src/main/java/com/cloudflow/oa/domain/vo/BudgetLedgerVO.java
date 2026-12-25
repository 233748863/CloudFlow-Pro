package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaBudgetLedger;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BudgetLedgerVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long ledgerId;
    private Long tenantId;
    private Long budgetId;
    private Long lineId;
    private String targetType;
    private Long targetId;
    private String businessType;
    private Long businessId;
    private String businessNo;
    private String subjectCode;
    private String subjectName;
    private String operationType;
    private BigDecimal amount;
    private BigDecimal availableAfter;
    private String status;
    private String remark;
    private String createBy;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static BudgetLedgerVO from(OaBudgetLedger entity) {
        if (entity == null) {
            return null;
        }
        BudgetLedgerVO vo = new BudgetLedgerVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
