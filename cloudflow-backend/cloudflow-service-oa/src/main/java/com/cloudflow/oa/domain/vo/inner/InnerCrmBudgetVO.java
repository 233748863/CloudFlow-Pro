package com.cloudflow.oa.domain.vo.inner;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * OA 供 CRM 内部批量查询的项目预算强类型视图对象。
 */
@Data
public class InnerCrmBudgetVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long budgetId;
    private String budgetNo;
    private String budgetName;
    private Integer fiscalYear;
    private String periodType;
    private String targetType;
    private Long targetId;
    private String targetName;
    private Long deptId;
    private String deptName;
    private Long projectId;
    private String projectName;
    private Long ownerId;
    private String ownerName;
    private BigDecimal totalAmount;
    private BigDecimal reservedAmount;
    private BigDecimal actualAmount;
    private BigDecimal availableAmount;
    private String status;
    private String thresholdStatus;
}
