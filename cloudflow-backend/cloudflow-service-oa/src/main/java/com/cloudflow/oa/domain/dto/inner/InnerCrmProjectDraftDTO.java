package com.cloudflow.oa.domain.dto.inner;

import com.cloudflow.oa.domain.OaProject;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CRM 内部调用 OA 创建项目草稿的请求 DTO。
 */
@Data
public class InnerCrmProjectDraftDTO implements Serializable {

    private static final long serialVersionUID = 1L;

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
    private String priority;
    private String status;
    private String riskLevel;
    private String sourceType;
    private Long sourceId;
    private String sourceName;
    private String remark;

    public OaProject toEntity() {
        OaProject entity = new OaProject();
        entity.setProjectName(this.projectName);
        entity.setProjectType(this.projectType);
        entity.setCustomerId(this.customerId);
        entity.setCustomerName(this.customerName);
        entity.setContractId(this.contractId);
        entity.setContractNo(this.contractNo);
        entity.setOwnerId(this.ownerId);
        entity.setOwnerName(this.ownerName);
        entity.setDeptId(this.deptId);
        entity.setDeptName(this.deptName);
        entity.setStartDate(this.startDate);
        entity.setEndDate(this.endDate);
        entity.setBudgetAmount(this.budgetAmount);
        entity.setPriority(this.priority);
        entity.setStatus(this.status);
        entity.setRiskLevel(this.riskLevel);
        entity.setSourceType(this.sourceType);
        entity.setSourceId(this.sourceId);
        entity.setSourceName(this.sourceName);
        entity.setRemark(this.remark);
        return entity;
    }
}
