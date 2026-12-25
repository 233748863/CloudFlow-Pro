package com.cloudflow.oa.domain.vo.workplace;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 综合办公工作台首页单接口聚合视图 VO（GET /oa/workplace/overview）
 */
@Data
public class WorkplaceOverviewVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Metrics metrics;
    private Analytics analytics;
    private List<QuickTaskItem> pendingApprovals;
    private List<ScheduleItem> todaySchedules;
    private List<AnnouncementItem> announcements;
    private List<MessageItem> recentMessages;
    private List<RiskAlertItem> riskAlerts;
    private List<ShortcutItem> shortcuts;
    private List<String> degradedModules;

    @Data
    public static class Metrics implements Serializable {
        private static final long serialVersionUID = 1L;

        private int pendingApprovals;
        private int overdueApprovals;
        private int todaySchedules;
        private int unreadMessages;
        private int unreadAnnouncements;
        private int activeRisks;
    }

    @Data
    public static class QuickTaskItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String taskId;
        private String instanceId;
        private String processNo;
        private String title;
        private String processName;
        private String nodeName;
        private String startUserName;
        private String priority;
        private Integer isTimeout;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
    }

    @Data
    public static class ScheduleItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long eventId;
        private String title;
        private String type;
        private Integer isAllDay;
        private String roomName;
        private String joinUrl;
        private String meetingPlatform;
        private String status;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
    }

    @Data
    public static class AnnouncementItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long announcementId;
        private String title;
        private String type;
        private String priority;
        private Integer isTop;
        private Boolean readFlag;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime publishTime;
    }

    @Data
    public static class MessageItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long recordId;
        private String title;
        private String content;
        private String messageCategory;
        private String bizType;
        private String linkUrl;
        private Integer readFlag;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime sendTime;
    }

    @Data
    public static class RiskAlertItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long id;
        private String businessType;
        private String riskCode;
        private String riskName;
        private String riskLevel;
        private String riskStatus;
        private String ownerName;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime detectedTime;
    }

    @Data
    public static class ShortcutItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String id;
        private String label;
        private String description;
        private String path;
        private String iconKey;
        private String category;
    }

    @Data
    public static class Analytics implements Serializable {
        private static final long serialVersionUID = 1L;

        private List<DailyTrendItem> dailyTrends;
        private List<CategoryStatItem> riskLevelStats;
        private List<CategoryStatItem> contractTypeStats;
        private List<CategoryStatItem> taskStatusStats;
        private List<CategoryStatItem> assetStatusStats;
        private BudgetUsageSummary budgetUsage;
    }

    @Data
    public static class DailyTrendItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String date;
        private int messageCount;
        private BigDecimal contractAmount;
        private int contractCount;
        private int riskCount;
        private int taskCount;
    }

    @Data
    public static class CategoryStatItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String key;
        private String label;
        private int count;
        private BigDecimal amount;
    }

    @Data
    public static class BudgetUsageSummary implements Serializable {
        private static final long serialVersionUID = 1L;

        private BigDecimal totalBudget;
        private BigDecimal usedAmount;
        private BigDecimal reservedAmount;
        private BigDecimal availableAmount;
        private List<CategoryStatItem> topSubjects;
    }
}
