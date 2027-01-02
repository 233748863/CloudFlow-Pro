package com.cloudflow.workflow.job;

import com.cloudflow.common.job.annotation.JobHandler;
import com.cloudflow.common.job.model.JobResult;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.workflow.domain.entity.WfAgentRule;
import com.cloudflow.workflow.domain.entity.WfAlert;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.AlertCategory;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.lock.InstanceLockManager;
import com.cloudflow.workflow.mapper.WfAgentRuleMapper;
import com.cloudflow.workflow.mapper.WfAlertMapper;
import com.cloudflow.workflow.mapper.WfGatewayActivationMapper;
import com.cloudflow.workflow.mapper.WfGatewayBranchArrivalMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfLaunchDraftMapper;
import com.cloudflow.workflow.mapper.WfNodeExecutionMapper;
import com.cloudflow.workflow.service.approval.AgentRuleService;
import com.cloudflow.workflow.service.monitor.MetricAggregationService;
import com.cloudflow.workflow.service.sla.SlaScanService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 工作流 v2 收口后的 6 个标准集中调度定时任务处理器。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowPlatformJobs {

    private final SlaScanService slaScanService;
    private final WfNodeExecutionMapper nodeExecutionMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfAgentRuleMapper agentRuleMapper;
    private final WfAlertMapper alertMapper;
    private final WfLaunchDraftMapper draftMapper;
    private final WfGatewayActivationMapper gatewayActivationMapper;
    private final WfGatewayBranchArrivalMapper gatewayBranchArrivalMapper;
    private final AgentRuleService agentRuleService;
    private final MetricAggregationService metricAggregationService;
    private final ExecutionEngine executionEngine;
    private final InstanceLockManager lockManager;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    @JobHandler(value = "wfTaskSlaScan", desc = "工作流任务SLA超时与多级升级链分租户短事务巡检")
    public JobResult wfTaskSlaScan(String param) {
        int count = TenantBroker.applyWithoutTenant(ignored -> slaScanService.scanDueTasks(100));
        return JobResult.success(count, "SLA巡检处理任务数: " + count);
    }

    @JobHandler(value = "wfTimerNodeScan", desc = "工作流定时等待节点到期自动推进扫描")
    public JobResult wfTimerNodeScan(String param) {
        LocalDateTime now = LocalDateTime.now();
        List<WfNodeExecution> timers = TenantBroker.applyWithoutTenant(ignored -> nodeExecutionMapper.selectRunningTimers(100));
        int fired = 0;
        for (WfNodeExecution exec : timers) {
            if (!isTimerDue(exec.getMetaJson(), now)) {
                continue;
            }
            try {
                TenantBroker.runAs(exec.getTenantId(), tid -> lockManager.executeWithLock(tid, exec.getInstanceId(), 3, 20, () -> {
                    transactionTemplate.executeWithoutResult(status -> {
                        WfInstance inst = instanceMapper.selectByTenantAndId(tid, exec.getInstanceId());
                        if (inst != null && "RUNNING".equals(inst.getStatus())) {
                            ExecutionContext ctx = executionEngine.buildContext(inst, null, "定时调度器", "定时等待到期推进");
                            executionEngine.advanceFromCompletedNode(ctx, exec.getNodeKey(), null);
                        }
                    });
                    return null;
                }));
                fired++;
            } catch (Exception ex) {
                log.warn("[WfTimerScan] 推进定时节点失败 instanceId={} nodeKey={} err={}",
                        exec.getInstanceId(), exec.getNodeKey(), ex.getMessage());
            }
        }
        return JobResult.success(fired, "到期推进定时节点数: " + fired);
    }

    @JobHandler(value = "wfAgentRuleSync", desc = "个人审批代理规则生效与过期任务同步")
    public JobResult wfAgentRuleSync(String param) {
        LocalDateTime now = LocalDateTime.now();
        int synced = TenantBroker.applyWithoutTenant(ignored -> {
            int total = 0;
            for (WfAgentRule active : agentRuleMapper.selectAllActiveRules(now)) {
                agentRuleService.syncTodoTasksForRule(active);
                total++;
            }
            for (WfAgentRule expired : agentRuleMapper.selectExpiredRules(now)) {
                agentRuleService.releaseTasksForRule(expired);
                expired.setStatus("DISABLED");
                agentRuleMapper.updateById(expired);
                total++;
            }
            return total;
        });
        return JobResult.success(synced, "代理规则同步完成: " + synced);
    }

    @JobHandler(value = "wfMetricAggregate", desc = "小时级真实P50/P95效能指标聚合与长尾卡单扫描")
    public JobResult wfMetricAggregate(String param) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = now.minusHours(2);
        List<Long> tenantIds = TenantBroker.applyWithoutTenant(ignored ->
                instanceMapper.selectActiveTenantIdsInRange(from, now));
        int totalBuckets = 0;
        if (tenantIds != null) {
            for (Long tenantId : tenantIds) {
                if (tenantId == null) {
                    continue;
                }
                totalBuckets += TenantBroker.applyAs(tenantId, tid ->
                        metricAggregationService.aggregateWindow(tid, from, now));
            }
        }
        return JobResult.success(totalBuckets, "多租户真实分位指标聚合桶数: " + totalBuckets);
    }

    @JobHandler(value = "wfBizReconcileScan", desc = "运行中流程滞留巡检与业务对账告警（零跨库SQL）")
    public JobResult wfBizReconcileScan(String param) {
        LocalDateTime staleBefore = LocalDateTime.now().minusDays(7);
        int alerted = TenantBroker.applyWithoutTenant(ignored -> {
            List<WfInstance> staleList = instanceMapper.selectRunningStale(staleBefore, 50);
            int created = 0;
            for (WfInstance inst : staleList) {
                String dedup = "STALE_CHECK:" + inst.getInstanceId();
                if (alertMapper.selectByDedupKey(inst.getTenantId(), dedup) == null) {
                    WfAlert alert = new WfAlert();
                    alert.setTenantId(inst.getTenantId());
                    alert.setAlertCategory(AlertCategory.BIZ_RECONCILE.name());
                    alert.setAlertCode("INSTANCE_STALE_7D");
                    alert.setSeverity("WARN");
                    alert.setInstanceId(inst.getInstanceId());
                    alert.setProcessKey(inst.getProcessKey());
                    alert.setProcessName(inst.getProcessName());
                    alert.setBusinessType(inst.getBusinessType());
                    alert.setBusinessId(inst.getBusinessId());
                    alert.setSummary("流程实例已超过 7 天无推进状态变更，请核对业务单据一致性");
                    alert.setDedupKey(dedup);
                    alert.setResolvedFlag(0);
                    alert.setAlertTime(LocalDateTime.now());
                    alertMapper.insert(alert);
                    created++;
                }
            }
            return created;
        });
        return JobResult.success(alerted, "滞留与对账巡检告警数: " + alerted);
    }

    @JobHandler(value = "wfHousekeeping", desc = "清理过期发起草稿与历史已完成网关记录")
    public JobResult wfHousekeeping(String param) {
        LocalDateTime now = LocalDateTime.now();
        int cleaned = TenantBroker.applyWithoutTenant(ignored -> {
            int d = draftMapper.deleteExpired(now);
            int g = gatewayActivationMapper.deleteReleasedBefore(now.minusDays(30));
            int a = gatewayBranchArrivalMapper.deleteBefore(now.minusDays(30));
            return d + g + a;
        });
        return JobResult.success(cleaned, "清理历史临时记录数: " + cleaned);
    }

    private boolean isTimerDue(String metaJson, LocalDateTime now) {
        if (metaJson == null || metaJson.isBlank()) {
            return true;
        }
        try {
            JsonNode root = objectMapper.readTree(metaJson);
            String target = root.path("targetFireAt").asText("");
            if (target.isBlank()) {
                return true;
            }
            return !LocalDateTime.parse(target).isAfter(now);
        } catch (Exception ignored) {
            return true;
        }
    }
}
