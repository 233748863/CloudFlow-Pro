package com.cloudflow.hr.service;

import com.cloudflow.hr.domain.vo.dashboard.HrDashboardOverviewVO;
import com.cloudflow.hr.mapper.HrDashboardMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * HR 管理概览单请求聚合服务（GET /dashboard/overview）。
 */
@Service
@RequiredArgsConstructor
public class HrDashboardService {

    private final HrDashboardMapper dashboardMapper;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrDomainGuardService guardService;

    public HrDashboardOverviewVO getOverview() {
        long tenantId = guardService.currentTenantId();
        LocalDate today = LocalDate.now();
        LocalDate thirtyDaysLater = today.plusDays(30);
        LocalDate sixMonthsAgo = YearMonth.from(today).minusMonths(5).atDay(1);

        HrDashboardOverviewVO vo = new HrDashboardOverviewVO();
        vo.setActiveHeadcount(dashboardMapper.countActiveEmployees(tenantId));
        vo.setProbationCount(dashboardMapper.countProbationEmployees(tenantId));

        long pendingOnboard = dashboardMapper.countPendingLifecycleByType(tenantId, "ONBOARDING");
        long pendingResign = dashboardMapper.countPendingLifecycleByType(tenantId, "RESIGNATION");
        long pendingRegular = dashboardMapper.countPendingLifecycleByType(tenantId, "REGULARIZATION");
        long pendingTransfer = dashboardMapper.countPendingLifecycleByType(tenantId, "TRANSFER");
        long pendingLeave = dashboardMapper.countPendingTimeRequests(tenantId);
        long pendingAppeal = dashboardMapper.countPendingAppeals(tenantId);
        long pendingOvertime = dashboardMapper.countPendingOvertime(tenantId);
        long pendingAdvance = dashboardMapper.countPendingAdvances(tenantId);

        vo.setPendingOnboardingCount(pendingOnboard);
        vo.setPendingOffboardingCount(pendingResign);
        vo.setOpenRequisitionCount(dashboardMapper.countOpenRequisitions(tenantId));
        vo.setOpenHeadcountGap(dashboardMapper.sumOpenHeadcountGap(tenantId));
        vo.setTodayAttendanceAbnormalCount(dashboardMapper.countTodayAbnormalAttendance(tenantId, today));
        vo.setPendingApprovalCount(pendingOnboard + pendingResign + pendingRegular + pendingTransfer
                + pendingLeave + pendingAppeal + pendingOvertime + pendingAdvance);
        vo.setExpiringContractCount(dashboardMapper.countExpiringContracts(tenantId, today, thirtyDaysLater));
        vo.setExpiringProbationCount(dashboardMapper.countExpiringProbation(tenantId, today, thirtyDaysLater));

        BigDecimal latestPayroll = guardService.isPrivilegedUser()
                ? dashboardMapper.sumLatestPayrollNet(tenantId)
                : BigDecimal.ZERO;
        vo.setLatestPayrollTotal(latestPayroll != null ? latestPayroll : BigDecimal.ZERO);

        List<HrDashboardOverviewVO.DepartmentCount> deptBreakdown = dashboardMapper.selectDepartmentBreakdown(tenantId);
        List<HrDashboardOverviewVO.ExpiryAlert> alerts = new ArrayList<>();
        alerts.addAll(dashboardMapper.selectExpiringContractAlerts(tenantId, today, thirtyDaysLater));
        alerts.addAll(dashboardMapper.selectExpiringProbationAlerts(tenantId, today, thirtyDaysLater));
        alerts.sort((a, b) -> Long.compare(a.getDaysRemaining(), b.getDaysRemaining()));

        Set<Long> deptIds = new LinkedHashSet<>();
        for (HrDashboardOverviewVO.DepartmentCount item : deptBreakdown) {
            if (item.getDeptId() != null) {
                deptIds.add(item.getDeptId());
            }
        }
        for (HrDashboardOverviewVO.ExpiryAlert alert : alerts) {
            if (alert.getDeptId() != null) {
                deptIds.add(alert.getDeptId());
            }
        }
        Map<Long, String> deptNames = orgDirectoryService.findDeptNames(tenantId, deptIds);
        for (HrDashboardOverviewVO.DepartmentCount item : deptBreakdown) {
            item.setDeptName(deptNames.getOrDefault(item.getDeptId(), "未分配部门"));
        }
        for (HrDashboardOverviewVO.ExpiryAlert alert : alerts) {
            alert.setDeptName(deptNames.getOrDefault(alert.getDeptId(), "-"));
        }
        vo.setDepartmentBreakdown(deptBreakdown);
        vo.setExpiryAlerts(alerts);

        Map<String, HrDashboardOverviewVO.MonthlyFlow> flowByMonth = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            String key = YearMonth.from(today).minusMonths(i).toString();
            HrDashboardOverviewVO.MonthlyFlow row = new HrDashboardOverviewVO.MonthlyFlow();
            row.setMonth(key);
            row.setHired(0L);
            row.setResigned(0L);
            flowByMonth.put(key, row);
        }
        for (HrDashboardOverviewVO.MonthlyFlow hiredRow : dashboardMapper.selectMonthlyHires(tenantId, sixMonthsAgo)) {
            HrDashboardOverviewVO.MonthlyFlow slot = flowByMonth.get(hiredRow.getMonth());
            if (slot != null) {
                slot.setHired(hiredRow.getHired());
            }
        }
        for (HrDashboardOverviewVO.MonthlyFlow resignRow : dashboardMapper.selectMonthlyResigns(tenantId, sixMonthsAgo)) {
            HrDashboardOverviewVO.MonthlyFlow slot = flowByMonth.get(resignRow.getMonth());
            if (slot != null) {
                slot.setResigned(resignRow.getResigned());
            }
        }
        vo.setMonthlyHeadcountFlow(new ArrayList<>(flowByMonth.values()));

        List<HrDashboardOverviewVO.PendingTaskBucket> buckets = new ArrayList<>();
        buckets.add(bucket("LIFECYCLE", "入转调离待审", pendingOnboard + pendingResign + pendingRegular + pendingTransfer, "/hr/lifecycle"));
        buckets.add(bucket("LEAVE", "请假待审", pendingLeave, "/hr/attendance"));
        buckets.add(bucket("APPEAL", "考勤申诉待审", pendingAppeal, "/hr/attendance"));
        buckets.add(bucket("OVERTIME", "加班待审", pendingOvertime, "/hr/attendance"));
        buckets.add(bucket("ADVANCE", "借款待审", pendingAdvance, "/hr/payroll"));
        vo.setPendingBuckets(buckets);

        return vo;
    }

    private HrDashboardOverviewVO.PendingTaskBucket bucket(String category, String label, long count, String routePath) {
        HrDashboardOverviewVO.PendingTaskBucket item = new HrDashboardOverviewVO.PendingTaskBucket();
        item.setCategory(category);
        item.setLabel(label);
        item.setCount(count);
        item.setRoutePath(routePath);
        return item;
    }
}
