package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.vo.TaskStatisticsVO.AssigneeStatItem;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 任务分组统计视图（强类型 VO，替代 弱类型 Map）。
 */
@Data
public class TaskGroupsVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer total = 0;
    private Map<String, Long> byProcessType = new LinkedHashMap<>();
    private Map<String, Long> byStatus = new LinkedHashMap<>();
    private Map<String, Long> byPriority = new LinkedHashMap<>();
    private List<AssigneeStatItem> byAssignee = new ArrayList<>();
}
