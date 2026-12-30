package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaBudgetPlan;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
public class BudgetPlanRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long budgetId;
    private Long tenantId;
    private String instanceId;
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
    private Integer versionNo;
    private String status;
    private String remark;
    private Integer version;
    private List<BudgetLineRequest> lines;
    private String thresholdStatus;

    public OaBudgetPlan toEntity() {
        OaBudgetPlan entity = new OaBudgetPlan();
        BeanUtils.copyProperties(this, entity, "lines");
        return entity;
    }

    public List<com.cloudflow.oa.domain.OaBudgetLine> toLineEntities() {
        return this.lines == null ? null : this.lines.stream().map(BudgetLineRequest::toEntity).toList();
    }
}
