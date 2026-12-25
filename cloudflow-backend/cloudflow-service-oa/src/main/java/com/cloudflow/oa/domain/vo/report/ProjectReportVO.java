package com.cloudflow.oa.domain.vo.report;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 项目经营核算报表视图对象。
 */
@Data
public class ProjectReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<CostRow> costs;
    private List<ProjectEffortReportVO.LaborRow> labor;
    private List<ProjectEffortReportVO.FilingRow> filing;
    private List<ProjectEffortReportVO.GanttRow> gantt;

    @Data
    public static class CostRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long projectId;
        private String projectName;
        private String status;
        private String ownerName;
        private BigDecimal budgetAmount;
        private BigDecimal actualCostAmount;
        private BigDecimal laborCostAmount;
        private BigDecimal purchaseCostAmount;
        private BigDecimal otherCostAmount;
        private BigDecimal billableAmount;
        private BigDecimal billedAmount;
        private BigDecimal grossMargin;
        private BigDecimal grossMarginRate;
        private BigDecimal actualHours;
    }
}
