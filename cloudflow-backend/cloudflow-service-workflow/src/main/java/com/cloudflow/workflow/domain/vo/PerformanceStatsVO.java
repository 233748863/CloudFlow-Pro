package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.monitor.PerformanceStats;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDate;
import lombok.Data;

/**
 * 流程性能日统计视图。
 */
@Data
public class PerformanceStatsVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate statDate;
    private String processDefKey;
    private String processDefName;
    private Integer totalCount;
    private Integer completedCount;
    private Integer failedCount;
    private Integer timeoutCount;
    private Integer timeoutInstanceCount;
    private Integer anomalyCount;
    private Integer anomalyInstanceCount;
    private Long avgDuration;
    private Long minDuration;
    private Long maxDuration;

    public static PerformanceStatsVO from(PerformanceStats entity) {
        if (entity == null) {
            return null;
        }
        PerformanceStatsVO vo = new PerformanceStatsVO();
        vo.setId(entity.getId());
        vo.setStatDate(entity.getStatDate());
        vo.setProcessDefKey(entity.getProcessDefKey());
        vo.setProcessDefName(entity.getProcessDefName());
        vo.setTotalCount(entity.getTotalCount());
        vo.setCompletedCount(entity.getCompletedCount());
        vo.setFailedCount(entity.getFailedCount());
        vo.setTimeoutCount(entity.getTimeoutCount());
        vo.setTimeoutInstanceCount(entity.getTimeoutInstanceCount());
        vo.setAnomalyCount(entity.getAnomalyCount());
        vo.setAnomalyInstanceCount(entity.getAnomalyInstanceCount());
        vo.setAvgDuration(entity.getAvgDuration());
        vo.setMinDuration(entity.getMinDuration());
        vo.setMaxDuration(entity.getMaxDuration());
        return vo;
    }
}
