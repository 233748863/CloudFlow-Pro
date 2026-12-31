package com.cloudflow.workflow.service.monitor;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.InstanceControlReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskActionReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.AlertHandleReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.AlertQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.AuditLogQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.DlqQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.InstanceQuery;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.InterveneReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.SlaRuleItemReq;
import com.cloudflow.workflow.domain.dto.monitor.MonitorDtos.SlaRuleSaveReq;
import com.cloudflow.workflow.domain.entity.WfAlert;
import com.cloudflow.workflow.domain.entity.WfAuditLog;
import com.cloudflow.workflow.domain.entity.WfDeadLetter;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfMetricHourly;
import com.cloudflow.workflow.domain.entity.WfSlaEscalationRule;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ActionResultVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.AlertItemVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.AuditLogVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.BottleneckItemVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.DlqItemVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.EfficiencyVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.FunnelStageVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.LatencyBucketVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.LatencySeriesVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.MonitorInstanceVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.OverviewVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.RootCauseNodeVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.SlaRuleVO;
import com.cloudflow.workflow.domain.vo.monitor.MonitorVos.TrendPointVO;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.lock.InstanceLockManager;
import com.cloudflow.workflow.mapper.MonitorQueryMapper;
import com.cloudflow.workflow.mapper.WfAlertMapper;
import com.cloudflow.workflow.mapper.WfAuditLogMapper;
import com.cloudflow.workflow.mapper.WfDeadLetterMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfMetricHourlyMapper;
import com.cloudflow.workflow.mapper.WfSlaEscalationRuleMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.approval.TaskActionService;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 流程监控驾驶舱、真实分位延迟、实例干预、统一告警/根因诊断、死信查询、SLA 规则配置与效能分析服务。
 */
@Service
@RequiredArgsConstructor
public class MonitorService {

    private final MonitorQueryMapper monitorQueryMapper;
    private final WfMetricHourlyMapper metricHourlyMapper;
    private final WfAlertMapper alertMapper;
    private final WfDeadLetterMapper deadLetterMapper;
    private final WfSlaEscalationRuleMapper slaRuleMapper;
    private final WfAuditLogMapper auditLogMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final TaskActionService taskActionService;
    private final ExecutionEngine executionEngine;
    private final InstanceLockManager lockManager;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowNotificationService notificationService;
    private final WorkflowAuditService auditService;
    private final ObjectMapper objectMapper;

    public OverviewVO getOverview(Long tenantId, int days) {
        int safeDays = Math.min(90, Math.max(1, days));
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime now = LocalDateTime.now();

        OverviewVO vo = new OverviewVO();
        vo.setRunningCount(monitorQueryMapper.countRunningInstances(tenantId));
        vo.setTodayCompletedCount(monitorQueryMapper.countCompletedBetween(tenantId, todayStart, now));
        vo.setYesterdayCompletedCount(monitorQueryMapper.countCompletedBetween(tenantId, todayStart.minusDays(1), todayStart));
        vo.setTimeoutTodoCount(monitorQueryMapper.countTimeoutTodoTasks(tenantId));
        long alerts24h = alertMapper.countSince(tenantId, now.minusHours(24));
        long dlq24h = deadLetterMapper.countSince(tenantId, now.minusHours(24));
        vo.setAlertAndDlq24hCount(alerts24h + dlq24h);
        vo.setPendingDlqCount(deadLetterMapper.countPending(tenantId));
        vo.setUnresolvedAlertCount(alertMapper.countUnresolved(tenantId));

        List<WfMetricHourly> metrics = metricHourlyMapper.selectRange(
                tenantId, "__ALL__", now.minusDays(safeDays), now);
        DateTimeFormatter fmt = safeDays <= 2 ? DateTimeFormatter.ofPattern("MM-dd HH:00") : DateTimeFormatter.ofPattern("MM-dd");
        for (WfMetricHourly m : metrics) {
            TrendPointVO pt = new TrendPointVO();
            pt.setBucketLabel(m.getBucketHour().format(fmt));
            pt.setStartedCount(m.getStartedCount());
            pt.setCompletedCount(m.getCompletedCount());
            pt.setRejectedCount(m.getRejectedCount());
            pt.setWithdrawnCount(m.getWithdrawnCount());
            pt.setTimeoutCount(m.getTimeoutCount());
            vo.getTrends().add(pt);
        }
        return vo;
    }

    public LatencySeriesVO getLatencySeries(Long tenantId, String processKey, int days) {
        int safeDays = Math.min(90, Math.max(1, days));
        String effectiveKey = (processKey == null || processKey.isBlank()) ? "__ALL__" : processKey.trim();
        LocalDateTime now = LocalDateTime.now();
        List<WfMetricHourly> metrics = metricHourlyMapper.selectRange(
                tenantId, effectiveKey, now.minusDays(safeDays), now);

        LatencySeriesVO vo = new LatencySeriesVO();
        vo.setProcessKey(effectiveKey);
        vo.setSlaLineMs(86_400_000L);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd HH:00");
        for (WfMetricHourly m : metrics) {
            LatencyBucketVO b = new LatencyBucketVO();
            b.setBucketLabel(m.getBucketHour().format(fmt));
            b.setAvgMs(m.getAvgDurationMs() != null ? m.getAvgDurationMs() : 0L);
            b.setP50Ms(m.getP50DurationMs() != null ? m.getP50DurationMs() : 0L);
            b.setP95Ms(m.getP95DurationMs() != null ? m.getP95DurationMs() : 0L);
            b.setMaxMs(m.getMaxDurationMs() != null ? m.getMaxDurationMs() : 0L);
            b.setSampleCount((m.getCompletedCount() != null ? m.getCompletedCount() : 0)
                    + (m.getRejectedCount() != null ? m.getRejectedCount() : 0));
            vo.getBuckets().add(b);
        }
        return vo;
    }

    public List<BottleneckItemVO> getBottlenecks(Long tenantId, int days, int limit) {
        return monitorQueryMapper.selectNodeBottlenecks(
                tenantId, LocalDateTime.now().minusDays(Math.max(1, days)), Math.min(30, Math.max(1, limit)));
    }

    public PageResult<MonitorInstanceVO> pageInstances(Long tenantId, InstanceQuery query) {
        InstanceQuery q = query != null ? query : new InstanceQuery();
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        IPage<MonitorInstanceVO> page = monitorQueryMapper.selectMonitorInstancePage(new Page<>(pageNum, pageSize), tenantId, q);
        for (MonitorInstanceVO item : page.getRecords()) {
            if (item.getBusinessType() != null) {
                BusinessTypeDef def = businessTypeRegistry.find(item.getBusinessType()).orElse(null);
                item.setBusinessModule(def != null && def.getModule() != null ? def.getModule().toUpperCase(Locale.ROOT) : "WORKFLOW");
            } else {
                item.setBusinessModule("WORKFLOW");
            }
        }
        return PageResult.build(page);
    }

    public ActionResultVO intervene(Long tenantId, Long adminUserId, String instanceId, InterveneReq req) {
        if (req == null || req.getAction() == null || req.getAction().isBlank()) {
            throw WorkflowException.validationError("请指定管理员干预动作");
        }
        String action = req.getAction().trim().toUpperCase(Locale.ROOT);
        InstanceControlReq ctrl = new InstanceControlReq();
        ctrl.setReason(req.getReason() != null ? req.getReason() : "监控中心管理员干预");
        return switch (action) {
            case "PAUSE" -> taskActionService.pause(tenantId, adminUserId, instanceId, ctrl);
            case "RESUME" -> taskActionService.resume(tenantId, adminUserId, instanceId, ctrl);
            case "TERMINATE" -> taskActionService.terminate(tenantId, adminUserId, instanceId, ctrl);
            case "REASSIGN" -> adminReassign(tenantId, adminUserId, instanceId, req);
            case "COMPLETE_TIMER" -> completeTimerEarly(tenantId, adminUserId, instanceId, req);
            default -> throw WorkflowException.validationError("不支持的管理员干预动作: " + action);
        };
    }

    public PageResult<AlertItemVO> pageAlerts(Long currentTenantId, AlertQuery query) {
        AlertQuery q = query != null ? query : new AlertQuery();
        Long filterTenant = q.getTenantId() != null ? q.getTenantId() : currentTenantId;
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        IPage<WfAlert> page = alertMapper.selectAlertPage(new Page<>(pageNum, pageSize), filterTenant, q);
        List<AlertItemVO> items = new ArrayList<>();
        for (WfAlert a : page.getRecords()) {
            AlertItemVO vo = new AlertItemVO();
            vo.setAlertId(a.getAlertId());
            vo.setTenantId(a.getTenantId());
            vo.setAlertCategory(a.getAlertCategory());
            vo.setAlertCode(a.getAlertCode());
            vo.setSeverity(a.getSeverity());
            vo.setInstanceId(a.getInstanceId());
            vo.setTaskId(a.getTaskId());
            vo.setProcessKey(a.getProcessKey());
            vo.setProcessName(a.getProcessName());
            vo.setNodeKey(a.getNodeKey());
            vo.setNodeName(a.getNodeName());
            vo.setBusinessModule(a.getBusinessModule());
            vo.setBusinessType(a.getBusinessType());
            vo.setBusinessId(a.getBusinessId());
            vo.setAssigneeId(a.getAssigneeId());
            vo.setAssigneeName(a.getAssigneeName());
            vo.setLevelNo(a.getLevelNo());
            vo.setSummary(a.getSummary());
            vo.setResolvedFlag(a.getResolvedFlag());
            vo.setResolvedByName(a.getResolvedByName());
            vo.setResolveAction(a.getResolveAction());
            vo.setResolveNote(a.getResolveNote());
            vo.setAlertTime(a.getAlertTime());
            vo.setResolvedAt(a.getResolvedAt());
            if (a.getDiagnosticJson() != null && !a.getDiagnosticJson().isBlank()) {
                try {
                    vo.setRootCauseTree(objectMapper.readValue(a.getDiagnosticJson(), RootCauseNodeVO.class));
                } catch (Exception ignored) {
                }
            }
            items.add(vo);
        }
        return PageResult.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Transactional(rollbackFor = Exception.class)
    public void handleAlert(Long tenantId, Long userId, Long alertId, AlertHandleReq req) {
        WfAlert alert = alertMapper.selectById(alertId);
        if (alert == null) {
            throw WorkflowException.notFound("告警记录不存在: " + alertId);
        }
        String action = req != null && req.getAction() != null ? req.getAction().toUpperCase(Locale.ROOT) : "MANUAL_CLOSE";
        if ("URGE".equals(action) && alert.getTaskId() != null) {
            TaskActionReq urgeReq = new TaskActionReq();
            urgeReq.setComment(req.getNote() != null ? req.getNote() : "监控中心告警催办");
            taskActionService.urge(alert.getTenantId(), userId, alert.getTaskId(), urgeReq);
        } else if ("REASSIGN".equals(action) && alert.getInstanceId() != null && req.getTargetUserId() != null) {
            InterveneReq ir = new InterveneReq();
            ir.setAction("REASSIGN");
            ir.setTaskId(alert.getTaskId());
            ir.setTargetUserId(req.getTargetUserId());
            ir.setReason(req.getNote() != null ? req.getNote() : "告警处置强制改派");
            adminReassign(alert.getTenantId(), userId, alert.getInstanceId(), ir);
        }
        alert.setResolvedFlag(1);
        alert.setResolvedBy(userId);
        alert.setResolvedByName(directoryService.getUserDisplayName(tenantId, userId));
        alert.setResolveAction(action);
        alert.setResolveNote(req != null ? req.getNote() : "已处置");
        alert.setResolvedAt(LocalDateTime.now());
        alertMapper.updateById(alert);
        auditService.record("ALERT_HANDLE", "ALERT", String.valueOf(alertId), alert.getSummary(), action, req);
    }

    public PageResult<DlqItemVO> pageDlq(Long currentTenantId, DlqQuery query) {
        DlqQuery q = query != null ? query : new DlqQuery();
        Long filterTenant = q.getTenantId() != null ? q.getTenantId() : currentTenantId;
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        IPage<WfDeadLetter> page = deadLetterMapper.selectDlqPage(new Page<>(pageNum, pageSize), filterTenant, q);
        List<DlqItemVO> items = new ArrayList<>();
        for (WfDeadLetter d : page.getRecords()) {
            DlqItemVO vo = new DlqItemVO();
            vo.setId(d.getId());
            vo.setTenantId(d.getTenantId());
            vo.setSourceType(d.getSourceType());
            vo.setStreamKey(d.getStreamKey());
            vo.setInstanceId(d.getInstanceId());
            vo.setNodeKey(d.getNodeKey());
            vo.setBusinessType(d.getBusinessType());
            vo.setBusinessId(d.getBusinessId());
            vo.setDedupKey(d.getDedupKey());
            vo.setPayloadJson(d.getPayloadJson());
            vo.setRetryCount(d.getRetryCount());
            vo.setLastError(d.getLastError());
            vo.setStatus(d.getStatus());
            vo.setCreateTime(d.getCreateTime());
            vo.setUpdateTime(d.getUpdateTime());
            items.add(vo);
        }
        return PageResult.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<SlaRuleVO> listSlaRules(Long tenantId) {
        List<WfSlaEscalationRule> list = slaRuleMapper.selectByTenant(tenantId);
        List<SlaRuleVO> out = new ArrayList<>();
        for (WfSlaEscalationRule r : list) {
            SlaRuleVO vo = new SlaRuleVO();
            vo.setId(r.getId());
            vo.setBusinessModule(r.getBusinessModule());
            vo.setLevelNo(r.getLevelNo());
            vo.setTimeoutMinutes(r.getTimeoutMinutes());
            vo.setActionType(r.getActionType());
            vo.setActionTarget(r.getActionTarget());
            vo.setEnabled(r.getEnabled() != null && r.getEnabled() == 1);
            out.add(vo);
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<SlaRuleVO> saveSlaRules(Long tenantId, SlaRuleSaveReq req) {
        if (req == null || req.getRules() == null) {
            return listSlaRules(tenantId);
        }
        LocalDateTime now = LocalDateTime.now();
        for (SlaRuleItemReq item : req.getRules()) {
            if (item.getBusinessModule() == null || item.getLevelNo() == null) {
                continue;
            }
            WfSlaEscalationRule existing = slaRuleMapper.selectByModuleAndLevel(
                    tenantId, item.getBusinessModule().toUpperCase(Locale.ROOT), item.getLevelNo());
            if (existing != null) {
                existing.setTimeoutMinutes(item.getTimeoutMinutes());
                existing.setActionType(item.getActionType());
                existing.setActionTarget(item.getActionTarget());
                existing.setEnabled(Boolean.TRUE.equals(item.getEnabled()) ? 1 : 0);
                existing.setUpdateTime(now);
                slaRuleMapper.updateById(existing);
            } else {
                WfSlaEscalationRule fresh = new WfSlaEscalationRule();
                fresh.setTenantId(tenantId);
                fresh.setBusinessModule(item.getBusinessModule().toUpperCase(Locale.ROOT));
                fresh.setLevelNo(item.getLevelNo());
                fresh.setTimeoutMinutes(item.getTimeoutMinutes());
                fresh.setActionType(item.getActionType());
                fresh.setActionTarget(item.getActionTarget());
                fresh.setEnabled(Boolean.TRUE.equals(item.getEnabled()) ? 1 : 0);
                fresh.setCreateTime(now);
                fresh.setUpdateTime(now);
                slaRuleMapper.insert(fresh);
            }
        }
        auditService.record("SLA_RULE_SAVE", "SLA", String.valueOf(tenantId), "多级SLA升级规则", "更新升级链规则", req);
        return listSlaRules(tenantId);
    }

    public EfficiencyVO getEfficiency(Long tenantId, String processKey, int days) {
        LocalDateTime from = LocalDateTime.now().minusDays(Math.max(1, days));
        EfficiencyVO vo = new EfficiencyVO();
        List<FunnelStageVO> funnel = monitorQueryMapper.selectProcessFunnel(tenantId, processKey, from);
        for (FunnelStageVO stage : funnel) {
            long entered = Math.max(1L, stage.getEnteredCount());
            stage.setPassRate(Math.round((stage.getPassedCount() * 10000.0) / entered) / 100.0);
        }
        vo.setFunnel(funnel);
        vo.setProcessRanks(monitorQueryMapper.selectProcessEfficiencyRanks(tenantId, from, 15));
        vo.setApproverRanks(monitorQueryMapper.selectApproverEfficiencyRanks(tenantId, from, 15));
        return vo;
    }

    public PageResult<AuditLogVO> pageAuditLogs(Long tenantId, AuditLogQuery query) {
        AuditLogQuery q = query != null ? query : new AuditLogQuery();
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        IPage<WfAuditLog> page = auditLogMapper.selectAuditPage(new Page<>(pageNum, pageSize), tenantId, q);
        List<AuditLogVO> items = new ArrayList<>();
        for (WfAuditLog a : page.getRecords()) {
            AuditLogVO vo = new AuditLogVO();
            vo.setAuditId(a.getAuditId());
            vo.setOperationType(a.getOperationType());
            vo.setTargetType(a.getTargetType());
            vo.setTargetId(a.getTargetId());
            vo.setTargetName(a.getTargetName());
            vo.setOperatorId(a.getOperatorId());
            vo.setOperatorName(a.getOperatorName());
            vo.setOperationReason(a.getOperationReason());
            vo.setOperationDetailsJson(a.getOperationDetailsJson());
            vo.setOperationResult(a.getOperationResult());
            vo.setIpAddress(a.getIpAddress());
            vo.setCreateTime(a.getCreateTime());
            items.add(vo);
        }
        return PageResult.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    private ActionResultVO adminReassign(Long tenantId, Long adminUserId, String instanceId, InterveneReq req) {
        if (req.getTargetUserId() == null) {
            throw WorkflowException.validationError("请选择改派目标人员");
        }
        return lockManager.executeWithLock(tenantId, instanceId, 10, 30, () -> {
            List<WfTask> todos = taskMapper.selectByInstanceAndStatus(tenantId, instanceId, "TODO");
            WfTask target = null;
            for (WfTask t : todos) {
                if (req.getTaskId() == null || req.getTaskId().equals(t.getTaskId())) {
                    target = t;
                    break;
                }
            }
            if (target == null) {
                throw WorkflowException.invalidState("未找到可改派的在途待办任务");
            }
            Long oldAssignee = target.getAssigneeId();
            target.setAssigneeId(req.getTargetUserId());
            target.setAssigneeName(directoryService.getUserDisplayName(tenantId, req.getTargetUserId()));
            target.setProxyUserId(null);
            target.setProxyUserName(null);
            taskMapper.updateById(target);

            notificationService.publishImCardSyncInTx(tenantId, "TASK_REASSIGNED",
                    instanceId, target.getTaskId(), List.of(oldAssignee, req.getTargetUserId()));
            auditService.record("ADMIN_REASSIGN", "TASK", target.getTaskId(), target.getNodeName(),
                    req.getReason(), Map.of("from", oldAssignee, "to", req.getTargetUserId()));

            ActionResultVO vo = new ActionResultVO();
            vo.setInstanceId(instanceId);
            vo.setTaskId(target.getTaskId());
            vo.setMessage("管理员强制改派成功");
            return vo;
        });
    }

    private ActionResultVO completeTimerEarly(Long tenantId, Long adminUserId, String instanceId, InterveneReq req) {
        return lockManager.executeWithLock(tenantId, instanceId, 10, 30, () -> {
            WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, instanceId);
            if (inst == null) {
                throw WorkflowException.notFound("流程实例不存在");
            }
            String nodeKey = req.getNodeKey() != null ? req.getNodeKey() : inst.getCurrentNodeKeys();
            ExecutionContext ctx = executionEngine.buildContext(inst, adminUserId, UserContext.getUserName(),
                    req.getReason() != null ? req.getReason() : "管理员人工提前结束定时等待");
            executionEngine.advanceFromCompletedNode(ctx, nodeKey, null);
            auditService.record("ADMIN_COMPLETE_TIMER", "INSTANCE", instanceId, inst.getTitle(), req.getReason(), Map.of("nodeKey", nodeKey));
            ActionResultVO vo = new ActionResultVO();
            vo.setInstanceId(instanceId);
            vo.setInstanceStatus(inst.getStatus());
            vo.setMessage("已提前结束定时等待并推进流程");
            return vo;
        });
    }
}
