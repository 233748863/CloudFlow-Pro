package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizExpenseItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 报销申请请求对象
 */
@Data
public class ExpenseClaimRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long userId;
    private String userName;
    private String claimNo;
    private String category;
    private BigDecimal totalAmount;
    private String description;
    private String status;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long customerId;
    private String customerName;
    private String budgetSubjectCode;
    private String budgetSubjectName;
    private String invoiceStatus;
    private Integer version;
    private List<ExpenseItemRequest> items;

    public BizExpenseClaim toEntity() {
        BizExpenseClaim entity = new BizExpenseClaim();
        BeanUtils.copyProperties(this, entity, "items");
        return entity;
    }

    public List<BizExpenseItem> toItemEntities() {
        return items == null ? List.of() : items.stream().map(ExpenseItemRequest::toEntity).toList();
    }
}
