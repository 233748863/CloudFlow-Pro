package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaBudgetPlan;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class BudgetPlanVO implements Serializable {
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
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private List<BudgetLineVO> lines;
    private String thresholdStatus;

    public static BudgetPlanVO from(OaBudgetPlan entity) {
        if (entity == null) {
            return null;
        }
        BudgetPlanVO vo = new BudgetPlanVO();
        BeanUtils.copyProperties(entity, vo, "lines");
        if (entity.getLines() != null) {
            vo.setLines(entity.getLines().stream().map(BudgetLineVO::from).toList());
        }
        return vo;
    }
}
