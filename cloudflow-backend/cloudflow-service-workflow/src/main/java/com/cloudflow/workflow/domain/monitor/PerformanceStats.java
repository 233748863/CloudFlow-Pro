package com.cloudflow.workflow.domain.monitor;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 性能统计纯物理表实体（严格 1:1 映射 wf_performance_stats 表，零非表字段）。
 */
@Data
@TableName("wf_performance_stats")
public class PerformanceStats implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    @TableField("stat_date")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate statDate;

    @TableField("process_def_key")
    private String processDefKey;

    @TableField("process_def_name")
    private String processDefName;

    @TableField("total_count")
    private Integer totalCount;

    @TableField("completed_count")
    private Integer completedCount;

    @TableField("failed_count")
    private Integer failedCount;

    @TableField("timeout_count")
    private Integer timeoutCount;

    @TableField("timeout_instance_count")
    private Integer timeoutInstanceCount;

    @TableField("anomaly_count")
    private Integer anomalyCount;

    @TableField("anomaly_instance_count")
    private Integer anomalyInstanceCount;

    @TableField("avg_duration")
    private Long avgDuration;

    @TableField("min_duration")
    private Long minDuration;

    @TableField("max_duration")
    private Long maxDuration;

    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
