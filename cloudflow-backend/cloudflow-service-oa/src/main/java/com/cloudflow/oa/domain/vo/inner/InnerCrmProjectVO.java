package com.cloudflow.oa.domain.vo.inner;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * OA 供 CRM 内部查询的项目强类型视图对象。
 */
@Data
public class InnerCrmProjectVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long projectId;
    private String projectNo;
    private String projectName;
    private String projectType;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
    private BigDecimal budgetAmount;
    private BigDecimal actualCostAmount;
    private BigDecimal progress;
    private String priority;
    private String status;
    private String riskLevel;
    private String sourceType;
    private Long sourceId;
    private String sourceName;
}
