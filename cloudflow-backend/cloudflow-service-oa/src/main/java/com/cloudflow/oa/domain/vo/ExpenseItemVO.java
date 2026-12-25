package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.BizExpenseItem;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 报销明细视图对象
 */
@Data
public class ExpenseItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long claimId;
    private String expenseType;
    private BigDecimal amount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expenseDate;
    private String city;
    private String description;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private String receiptUrl;
    private Long vehicleExpenseId;

    public static ExpenseItemVO from(BizExpenseItem entity) {
        if (entity == null) {
            return null;
        }
        ExpenseItemVO vo = new ExpenseItemVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
