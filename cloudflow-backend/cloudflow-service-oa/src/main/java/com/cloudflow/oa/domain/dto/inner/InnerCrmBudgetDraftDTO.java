package com.cloudflow.oa.domain.dto.inner;

import com.cloudflow.oa.domain.OaBudgetLine;
import com.cloudflow.oa.domain.OaBudgetPlan;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 内部调用 OA 创建预算草稿的请求 DTO。
 */
@Data
public class InnerCrmBudgetDraftDTO implements Serializable {

    private static final long serialVersionUID = 1L;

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
    private String remark;
    private List<InnerCrmBudgetLineDTO> lines;

    public OaBudgetPlan toEntity() {
        OaBudgetPlan entity = new OaBudgetPlan();
        entity.setBudgetName(this.budgetName);
        entity.setFiscalYear(this.fiscalYear);
        entity.setPeriodType(this.periodType);
        entity.setTargetType(this.targetType);
        entity.setTargetId(this.targetId);
        entity.setTargetName(this.targetName);
        entity.setDeptId(this.deptId);
        entity.setDeptName(this.deptName);
        entity.setProjectId(this.projectId);
        entity.setProjectName(this.projectName);
        entity.setOwnerId(this.ownerId);
        entity.setOwnerName(this.ownerName);
        entity.setTotalAmount(this.totalAmount);
        entity.setRemark(this.remark);
        return entity;
    }

    public List<OaBudgetLine> toLineEntities() {
        if (this.lines == null) {
            return null;
        }
        List<OaBudgetLine> budgetLines = new ArrayList<>(this.lines.size());
        for (InnerCrmBudgetLineDTO line : this.lines) {
            if (line != null) {
                budgetLines.add(line.toEntity());
            }
        }
        return budgetLines;
    }
}
