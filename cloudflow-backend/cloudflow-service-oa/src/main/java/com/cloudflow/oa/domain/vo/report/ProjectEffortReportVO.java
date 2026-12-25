package com.cloudflow.oa.domain.vo.report;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 项目工时与甘特投入报表视图对象。
 */
@Data
public class ProjectEffortReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<LaborRow> labor;
    private List<FilingRow> filing;
    private List<GanttRow> gantt;

    @Data
    public static class LaborRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long projectId;
        private String projectName;
        private Long employeeId;
        private String employeeName;
        private Long activityTypeId;
        private String activityName;
        private BigDecimal hours;
        private BigDecimal billableHours;
    }

    @Data
    public static class FilingRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long projectId;
        private String projectName;
        private Long userId;
        private String userName;
        private Integer submittedFlag;
    }

    @Data
    public static class GanttRow implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long taskId;
        private Long projectId;
        private String projectName;
        private Long parentTaskId;
        private String subject;
        private String status;
        private Integer isGroupFlag;
        private Integer isMilestoneFlag;
        private Integer progress;
        private LocalDate plannedStart;
        private LocalDate plannedEnd;
        private LocalDate baselineStart;
        private LocalDate baselineEnd;
        private String assigneeName;
    }
}
