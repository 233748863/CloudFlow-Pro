package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_metric_hourly")
public class WfMetricHourly implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private LocalDateTime bucketHour;
    private String processKey;
    private String businessModule;
    private Integer startedCount;
    private Integer completedCount;
    private Integer rejectedCount;
    private Integer withdrawnCount;
    private Integer timeoutCount;
    private Integer anomalyCount;
    private Long avgDurationMs;
    private Long p50DurationMs;
    private Long p95DurationMs;
    private Long maxDurationMs;
    private String nodeMetricsJson;
    private LocalDateTime updateTime;
}
