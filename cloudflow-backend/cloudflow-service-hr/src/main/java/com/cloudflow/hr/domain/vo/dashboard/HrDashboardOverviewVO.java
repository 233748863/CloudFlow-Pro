package com.cloudflow.hr.domain.vo.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * HR 管理概览首页单请求聚合 VO（GET /dashboard/overview）。
 */
@Data
@Schema(name = "HrDashboardOverviewVO", description = "HR管理概览单请求聚合VO")
public class HrDashboardOverviewVO {

    private long activeHeadcount;

    private long probationCount;

    private long pendingOnboardingCount;

    private long pendingOffboardingCount;

    private long openRequisitionCount;

    private long openHeadcountGap;

    private long todayAttendanceAbnormalCount;

    private long pendingApprovalCount;

    private long expiringContractCount;

    private long expiringProbationCount;

    private BigDecimal latestPayrollTotal;

    private List<DepartmentCount> departmentBreakdown;

    private List<MonthlyFlow> monthlyHeadcountFlow;

    private List<ExpiryAlert> expiryAlerts;

    private List<PendingTaskBucket> pendingBuckets;

    @Data
    public static class DepartmentCount {
        private Long deptId;
        private String deptName;
        private long count;
    }

    @Data
    public static class MonthlyFlow {
        private String month;
        private long hired;
        private long resigned;
    }

    @Data
    public static class ExpiryAlert {
        private String alertType;
        private Long employeeId;
        private String employeeName;
        private String employeeNo;
        private Long deptId;
        private String deptName;
        private LocalDate dueDate;
        private long daysRemaining;
    }

    @Data
    public static class PendingTaskBucket {
        private String category;
        private String label;
        private long count;
        private String routePath;
    }
}
