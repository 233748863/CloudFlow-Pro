package com.cloudflow.oa.domain.dto.inner;

import com.cloudflow.oa.domain.OaBudgetLine;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * CRM 内部调用 OA 创建预算草稿的明细行 DTO。
 */
@Data
public class InnerCrmBudgetLineDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private String subjectCode;
    private String subjectName;
    private BigDecimal amount;
    private BigDecimal warningRatio;
    private BigDecimal alertRatio;
    private BigDecimal blockRatio;
    private Integer sortOrder;
    private String remark;

    public OaBudgetLine toEntity() {
        OaBudgetLine entity = new OaBudgetLine();
        entity.setSubjectId(this.subjectId);
        entity.setSubjectCode(this.subjectCode);
        entity.setSubjectName(this.subjectName);
        entity.setAmount(this.amount);
        entity.setWarningRatio(this.warningRatio);
        entity.setAlertRatio(this.alertRatio);
        entity.setBlockRatio(this.blockRatio);
        entity.setSortOrder(this.sortOrder);
        entity.setRemark(this.remark);
        return entity;
    }
}
