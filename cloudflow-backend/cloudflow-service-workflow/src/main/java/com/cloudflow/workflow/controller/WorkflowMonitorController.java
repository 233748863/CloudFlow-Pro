package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.WfReconcileAlert;
import com.cloudflow.workflow.domain.monitor.AnomalyAlert;
import com.cloudflow.workflow.domain.monitor.MonitorOverview;
import com.cloudflow.workflow.domain.monitor.PerformanceDashboardResponse;
import com.cloudflow.workflow.domain.monitor.PerformanceRiskBreakdownResponse;
import com.cloudflow.workflow.domain.monitor.ProcessMonitor;
import com.cloudflow.workflow.domain.monitor.ProcessTrend;
import com.cloudflow.workflow.domain.monitor.TimeoutAlert;
import com.cloudflow.workflow.domain.monitor.TimeoutAlertHandleResult;
import com.cloudflow.workflow.domain.vo.AnomalyAlertVO;
import com.cloudflow.workflow.domain.vo.PerformanceStatsVO;
import com.cloudflow.workflow.domain.vo.ProcessMonitorVO;
import com.cloudflow.workflow.domain.vo.ReconcileAlertVO;
import com.cloudflow.workflow.domain.vo.TimeoutAlertVO;
import com.cloudflow.workflow.service.IWorkflowMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工作流监控告警控制器（全量强类型 VO）。
 */
@Tag(name = "工作流监控", description = "工作流监控告警相关接口")
@RestController
@RequestMapping("/monitor")
@RequiredArgsConstructor
public class WorkflowMonitorController {

    private final IWorkflowMonitorService workflowMonitorService;

    @Operation(summary = "获取监控概览")
    @SaCheckPermission("workflow:monitor:list")
    @GetMapping("/overview")
    public R<MonitorOverview> getMonitorOverview() {
        return R.ok(workflowMonitorService.getMonitorOverview());
    }

    @Operation(summary = "获取流程趋势")
    @SaCheckPermission("workflow:monitor:list")
    @GetMapping("/trend")
    public R<List<ProcessTrend>> getProcessTrend(
            @RequestParam(defaultValue = "7") Integer days,
            @RequestParam(required = false) String processDefKey) {
        return R.ok(workflowMonitorService.getProcessTrend(days, processDefKey));
    }

    @Operation(summary = "获取流程监控列表")
    @SaCheckPermission("workflow:monitor:list")
    @GetMapping("/process/list")
    public R<PageResult<ProcessMonitorVO>> getProcessMonitors(
            @RequestParam(required = false) String processDefKey,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") String startTimeFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") String startTimeTo,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<ProcessMonitor> page = workflowMonitorService.getProcessMonitors(
                processDefKey, status, startTimeFrom, startTimeTo, pageNum, pageSize);
        List<ProcessMonitorVO> items = page.getItems().stream().map(ProcessMonitorVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "获取流程监控详情")
    @SaCheckPermission("workflow:monitor:list")
    @GetMapping("/process/{instanceId}")
    public R<ProcessMonitorVO> getProcessMonitor(@PathVariable String instanceId) {
        return R.ok(ProcessMonitorVO.from(workflowMonitorService.getProcessMonitor(instanceId)));
    }

    @Operation(summary = "获取超时告警列表")
    @SaCheckPermission("workflow:alert:list")
    @GetMapping("/timeout/list")
    public R<PageResult<TimeoutAlertVO>> getTimeoutAlerts(
            @RequestParam(required = false) String alertType,
            @RequestParam(required = false) String alertLevel,
            @RequestParam(required = false) Boolean resolved,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<TimeoutAlert> page = workflowMonitorService.getTimeoutAlerts(
                alertType, alertLevel, resolved, pageNum, pageSize);
        List<TimeoutAlertVO> items = page.getItems().stream().map(TimeoutAlertVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "处理超时告警")
    @SaCheckPermission("workflow:alert:handle")
    @RepeatSubmit
    @PostMapping("/timeout/{alertId}/handle")
    public R<TimeoutAlertHandleResult> handleTimeoutAlert(
            @PathVariable Long alertId,
            @RequestBody HandleAlertRequest request) {
        return R.ok(workflowMonitorService.handleTimeoutAlert(alertId, request.getAction()));
    }

    @Operation(summary = "获取超时告警升级待办")
    @SaCheckPermission("workflow:alert:list")
    @GetMapping("/timeout/escalation-tasks")
    public R<PageResult<TimeoutAlertVO>> getTimeoutEscalationTasks(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<TimeoutAlert> page = workflowMonitorService.getTimeoutEscalationTasks(pageNum, pageSize);
        List<TimeoutAlertVO> items = page.getItems().stream().map(TimeoutAlertVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "解决超时告警")
    @SaCheckPermission("workflow:alert:resolve")
    @RepeatSubmit
    @PostMapping("/timeout/{alertId}/resolve")
    public R<TimeoutAlertVO> resolveTimeoutAlert(
            @PathVariable Long alertId,
            @RequestBody ResolveAlertRequest request) {
        return R.ok(TimeoutAlertVO.from(workflowMonitorService.resolveTimeoutAlert(alertId, request.getResolveNote())));
    }

    @Operation(summary = "获取异常告警列表")
    @SaCheckPermission("workflow:alert:list")
    @GetMapping("/anomaly/list")
    public R<PageResult<AnomalyAlertVO>> getAnomalyAlerts(
            @RequestParam(required = false) String anomalyType,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Boolean resolved,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<AnomalyAlert> page = workflowMonitorService.getAnomalyAlerts(
                anomalyType, severity, resolved, pageNum, pageSize);
        List<AnomalyAlertVO> items = page.getItems().stream().map(AnomalyAlertVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "解决异常告警")
    @SaCheckPermission("workflow:alert:resolve")
    @RepeatSubmit
    @PostMapping("/anomaly/{alertId}/resolve")
    public R<Void> resolveAnomalyAlert(
            @PathVariable Long alertId,
            @RequestBody ResolveAlertRequest request) {
        workflowMonitorService.resolveAnomalyAlert(alertId, request.getResolveNote());
        return R.ok();
    }

    @Operation(summary = "获取对账告警列表")
    @SaCheckPermission("workflow:alert:list")
    @GetMapping("/reconcile/list")
    public R<PageResult<ReconcileAlertVO>> getReconcileAlerts(
            @RequestParam(required = false) String bizModule,
            @RequestParam(required = false) Boolean resolved,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<WfReconcileAlert> page = workflowMonitorService.getReconcileAlerts(bizModule, resolved, pageNum, pageSize);
        List<ReconcileAlertVO> items = page.getItems().stream().map(ReconcileAlertVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @Operation(summary = "关闭对账告警")
    @SaCheckPermission("workflow:alert:resolve")
    @RepeatSubmit(interval = 3000)
    @PostMapping("/reconcile/{alertId}/resolve")
    public R<ReconcileAlertVO> resolveReconcileAlert(@PathVariable Long alertId) {
        return R.ok(ReconcileAlertVO.from(workflowMonitorService.resolveReconcileAlert(alertId)));
    }

    @Operation(summary = "获取性能分析看板")
    @SaCheckPermission("workflow:performance:view")
    @GetMapping("/performance/dashboard")
    public R<PerformanceDashboardResponse> getPerformanceDashboard(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam(required = false) String processDefKey) {
        return R.ok(workflowMonitorService.getPerformanceDashboard(startDate, endDate, processDefKey));
    }

    @Operation(summary = "获取性能风险拆解")
    @SaCheckPermission("workflow:performance:view")
    @GetMapping("/performance/risk-breakdown")
    public R<PerformanceRiskBreakdownResponse> getPerformanceRiskBreakdown(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam(required = false) String processDefKey) {
        return R.ok(workflowMonitorService.getPerformanceRiskBreakdown(startDate, endDate, processDefKey));
    }

    @Operation(summary = "获取性能统计")
    @SaCheckPermission("workflow:performance:view")
    @GetMapping("/performance/stats")
    public R<List<PerformanceStatsVO>> getPerformanceStats(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam(required = false) String processDefKey) {
        List<PerformanceStatsVO> stats = workflowMonitorService.getPerformanceStats(
                startDate, endDate, processDefKey).stream()
                .map(PerformanceStatsVO::from)
                .toList();
        return R.ok(stats);
    }

    @Data
    public static class HandleAlertRequest {
        private String action;
    }

    @Data
    public static class ResolveAlertRequest {
        private String resolveNote;
    }
}
