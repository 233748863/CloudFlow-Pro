package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 任务多维统计视图（强类型 VO，替代 弱类型 Map）。
 */
@Data
public class TaskStatisticsVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private TimePeriodStats timePeriod = new TimePeriodStats();
    private StatusStats status = new StatusStats();
    private Map<String, Long> processType = new LinkedHashMap<>();
    private List<AssigneeStatItem> assignees = new ArrayList<>();
    private Long avgDurationSeconds = 0L;
    private Long avgDurationMinutes = 0L;
    private String completionRate = "0.00%";
    private Long myInstanceCount = 0L;

    @Data
    public static class TimePeriodStats implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long todayTodo = 0L;
        private Long weekTodo = 0L;
        private Long monthTodo = 0L;
    }

    @Data
    public static class StatusStats implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long todo = 0L;
        private Long done = 0L;
        private Long timeout = 0L;
    }

    @Data
    public static class AssigneeStatItem implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private Long taskCount;
    }
}
