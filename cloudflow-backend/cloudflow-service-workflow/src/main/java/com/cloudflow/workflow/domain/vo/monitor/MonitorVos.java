package com.cloudflow.workflow.domain.vo.monitor;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

public final class MonitorVos {

    private MonitorVos() {
    }

    @Data
    public static class OverviewVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private long runningCount;
        private long todayCompletedCount;
        private long yesterdayCompletedCount;
        private long timeoutTodoCount;
        private long alertAndDlq24hCount;
        private long pendingDlqCount;
        private long unresolvedAlertCount;
        private List<TrendPointVO> trends = new ArrayList<>();
    }

    @Data
    public static class TrendPointVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String bucketLabel;
        private int startedCount;
        private int completedCount;
        private int rejectedCount;
        private int withdrawnCount;
        private int timeoutCount;
    }

    @Data
    public static class LatencySeriesVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String processKey;
        private long slaLineMs;
        private List<LatencyBucketVO> buckets = new ArrayList<>();
    }

    @Data
    public static class LatencyBucketVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String bucketLabel;
        private long avgMs;
        private long p50Ms;
        private long p95Ms;
        private long maxMs;
        private int sampleCount;
    }

    @Data
    public static class BottleneckItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String processKey;
        private String processName;
        private String nodeKey;
        private String nodeName;
        private long plannedSlaMs;
        private long actualAvgMs;
        private long p95Ms;
        private long sampleCount;
        private double overdueRatio;
    }

    @Data
    public static class MonitorInstanceVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String instanceId;
        private String processNo;
        private String processKey;
        private String processName;
        private String title;
        private String businessModule;
        private String businessType;
        private String status;
        private String currentNodeKeys;
        private String currentNodeNames;
        private String startUserName;
        private Integer hasTimeoutTask;
        private Long durationMs;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
    }

    @Data
    public static class AlertItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long alertId;
        private Long tenantId;
        private String alertCategory;
        private String alertCode;
        private String severity;
        private String instanceId;
        private String taskId;
        private String processKey;
        private String processName;
        private String nodeKey;
        private String nodeName;
        private String businessModule;
        private String businessType;
        private Long businessId;
        private Long assigneeId;
        private String assigneeName;
        private Integer levelNo;
        private String summary;
        private RootCauseNodeVO rootCauseTree;
        private Integer resolvedFlag;
        private String resolvedByName;
        private String resolveAction;
        private String resolveNote;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime alertTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime resolvedAt;
    }

    @Data
    public static class RootCauseNodeVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String label;
        private String severity;
        private String detail;
        private String suggestedAction;
        private List<RootCauseNodeVO> children = new ArrayList<>();
    }

    @Data
    public static class DlqItemVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private Long tenantId;
        private String sourceType;
        private String streamKey;
        private String instanceId;
        private String nodeKey;
        private String businessType;
        private Long businessId;
        private String dedupKey;
        private String payloadJson;
        private Integer retryCount;
        private String lastError;
        private String status;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;
    }

    @Data
    public static class SlaRuleVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private String businessModule;
        private Integer levelNo;
        private Integer timeoutMinutes;
        private String actionType;
        private String actionTarget;
        private Boolean enabled;
    }

    @Data
    public static class EfficiencyVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private List<FunnelStageVO> funnel = new ArrayList<>();
        private List<EfficiencyRankVO> processRanks = new ArrayList<>();
        private List<EfficiencyRankVO> approverRanks = new ArrayList<>();
    }

    @Data
    public static class FunnelStageVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String stageKey;
        private String stageName;
        private long enteredCount;
        private long passedCount;
        private long rejectedCount;
        private long withdrawnCount;
        private double passRate;
    }

    @Data
    public static class EfficiencyRankVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String targetId;
        private String targetName;
        private long completedCount;
        private long avgMs;
        private long p95Ms;
        private double overdueRate;
    }

    @Data
    public static class AuditLogVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String auditId;
        private String operationType;
        private String targetType;
        private String targetId;
        private String targetName;
        private String operatorId;
        private String operatorName;
        private String operationReason;
        private String operationDetailsJson;
        private String operationResult;
        private String ipAddress;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
    }
}
