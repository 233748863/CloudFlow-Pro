package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.AlertHandleReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.AlertQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.AuditLogQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.DlqBatchReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.DlqQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.InstanceQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.InterveneReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.SlaRuleSaveReq;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ActionResultVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.AlertItemVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.AuditLogVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.BottleneckItemVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.DlqItemVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.EfficiencyVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.LatencySeriesVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.MonitorInstanceVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.OverviewVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.SlaRuleVO;
import com.cloudflow.workflow.service.callback.DeadLetterReplayService;
import com.cloudflow.workflow.service.monitor.MonitorService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程监控与运维中枢 REST v2 控制器。
 */
@RestController
@RequestMapping("/v2/monitor")
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorService monitorService;
    private final DeadLetterReplayService dlqReplayService;

    @GetMapping("/overview")
    @SaCheckPermission("workflow:monitor:list")
    public R<OverviewVO> overview(@RequestParam(value = "days", defaultValue = "14") int days) {
        return R.ok(monitorService.getOverview(UserContext.getTenantId(), days));
    }

    @GetMapping("/latency")
    @SaCheckPermission("workflow:monitor:list")
    public R<LatencySeriesVO> latency(
            @RequestParam(value = "processKey", required = false) String processKey,
            @RequestParam(value = "days", defaultValue = "14") int days) {
        return R.ok(monitorService.getLatencySeries(UserContext.getTenantId(), processKey, days));
    }

    @GetMapping("/bottlenecks")
    @SaCheckPermission("workflow:monitor:list")
    public R<List<BottleneckItemVO>> bottlenecks(
            @RequestParam(value = "days", defaultValue = "30") int days,
            @RequestParam(value = "limit", defaultValue = "10") int limit) {
        return R.ok(monitorService.getBottlenecks(UserContext.getTenantId(), days, limit));
    }

    @GetMapping("/instances")
    @SaCheckPermission("workflow:monitor:list")
    public R<PageResult<MonitorInstanceVO>> instances(@ModelAttribute InstanceQuery query) {
        return R.ok(monitorService.pageInstances(UserContext.getTenantId(), query));
    }

    @PostMapping("/instances/{instanceId}/intervene")
    @SaCheckPermission("workflow:process:intervene")
    @RepeatSubmit
    @SysLog("流程监控管理员干预")
    public R<ActionResultVO> intervene(@PathVariable("instanceId") String instanceId,
                                       @RequestBody InterveneReq req) {
        return R.ok(monitorService.intervene(UserContext.getTenantId(), UserContext.getUserId(), instanceId, req));
    }

    @GetMapping("/alerts")
    @SaCheckPermission("workflow:monitor:list")
    public R<PageResult<AlertItemVO>> alerts(@ModelAttribute AlertQuery query) {
        return R.ok(monitorService.pageAlerts(UserContext.getTenantId(), query));
    }

    @PostMapping("/alerts/{alertId}/handle")
    @SaCheckPermission("workflow:alert:handle")
    @RepeatSubmit
    @SysLog("处置工作流告警")
    public R<Void> handleAlert(@PathVariable("alertId") Long alertId, @RequestBody AlertHandleReq req) {
        monitorService.handleAlert(UserContext.getTenantId(), UserContext.getUserId(), alertId, req);
        return R.ok();
    }

    @GetMapping("/dlq")
    @SaCheckPermission("workflow:monitor:list")
    public R<PageResult<DlqItemVO>> dlq(@ModelAttribute DlqQuery query) {
        return R.ok(monitorService.pageDlq(UserContext.getTenantId(), query));
    }

    @PostMapping("/dlq/{id}/replay")
    @SaCheckPermission("workflow:dlq:replay")
    @RepeatSubmit
    @SysLog("重放死信队列记录")
    public R<Void> replayDlq(@PathVariable("id") Long id) {
        dlqReplayService.replay(id);
        return R.ok();
    }

    @PostMapping("/dlq/batch-replay")
    @SaCheckPermission("workflow:dlq:replay")
    @RepeatSubmit
    @SysLog("批量重放死信记录")
    public R<Integer> batchReplayDlq(@RequestBody DlqBatchReq req) {
        int count = 0;
        if (req != null && req.getIds() != null) {
            for (Long id : req.getIds()) {
                dlqReplayService.replay(id);
                count++;
            }
        }
        return R.ok(count);
    }

    @PostMapping("/dlq/{id}/ignore")
    @SaCheckPermission("workflow:dlq:replay")
    @RepeatSubmit
    @SysLog("忽略死信记录")
    public R<Void> ignoreDlq(@PathVariable("id") Long id, @RequestBody(required = false) DlqBatchReq req) {
        dlqReplayService.ignore(id, req != null ? req.getNote() : null);
        return R.ok();
    }

    @GetMapping("/sla-rules")
    @SaCheckPermission("workflow:monitor:list")
    public R<List<SlaRuleVO>> slaRules() {
        return R.ok(monitorService.listSlaRules(UserContext.getTenantId()));
    }

    @PutMapping("/sla-rules")
    @SaCheckPermission("workflow:sla:manage")
    @SysLog("保存多级SLA升级规则")
    public R<List<SlaRuleVO>> saveSlaRules(@RequestBody SlaRuleSaveReq req) {
        return R.ok(monitorService.saveSlaRules(UserContext.getTenantId(), req));
    }

    @GetMapping("/efficiency")
    @SaCheckPermission("workflow:monitor:list")
    public R<EfficiencyVO> efficiency(
            @RequestParam(value = "processKey", required = false) String processKey,
            @RequestParam(value = "days", defaultValue = "30") int days) {
        return R.ok(monitorService.getEfficiency(UserContext.getTenantId(), processKey, days));
    }

    @GetMapping("/audit-logs")
    @SaCheckPermission("workflow:audit:list")
    public R<PageResult<AuditLogVO>> auditLogs(@ModelAttribute AuditLogQuery query) {
        return R.ok(monitorService.pageAuditLogs(UserContext.getTenantId(), query));
    }
}
