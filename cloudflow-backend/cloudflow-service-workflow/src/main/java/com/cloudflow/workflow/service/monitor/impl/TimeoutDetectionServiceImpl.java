package com.cloudflow.workflow.service.monitor.impl;

import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.tenant.support.TenantIterator;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.WfEscalationChain;
import com.cloudflow.workflow.domain.WfEscalationLog;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.monitor.ProcessMonitor;
import com.cloudflow.workflow.domain.monitor.TaskMonitor;
import com.cloudflow.workflow.domain.monitor.TimeoutAlert;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.mapper.ProcessMonitorMapper;
import com.cloudflow.workflow.mapper.TaskMonitorMapper;
import com.cloudflow.workflow.mapper.TimeoutAlertMapper;
import com.cloudflow.workflow.mapper.WfEscalationChainMapper;
import com.cloudflow.workflow.mapper.WfEscalationLogMapper;
import com.cloudflow.workflow.mapper.WfProcessInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.INotificationService;
import com.cloudflow.workflow.service.WorkflowDepartmentLeaders;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.service.WorkflowHParticipantPolicy;
import com.cloudflow.workflow.service.monitor.ITimeoutDetectionService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * 超时检测与告警升级服务（由 WfTaskSlaService 统一调度，100% SQL 位于 XML，目录解析走 WorkflowDirectoryService）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimeoutDetectionServiceImpl implements ITimeoutDetectionService {

    private static final String EVENT_TIMEOUT_TASK = "WORKFLOW_TIMEOUT_TASK";
    private static final String EVENT_TIMEOUT_PROCESS = "WORKFLOW_TIMEOUT_PROCESS";

    private final TaskMonitorMapper taskMonitorMapper;
    private final ProcessMonitorMapper processMonitorMapper;
    private final TimeoutAlertMapper timeoutAlertMapper;
    private final WfTaskMapper wfTaskMapper;
    private final WorkflowHParticipantPolicy hParticipantPolicy;
    private final WfProcessInstanceMapper processInstanceMapper;
    private final INotificationService notificationService;
    private final PerformanceStatsRefreshService performanceStatsRefreshService;
    private final TenantIterator tenantIterator;
    private final WfEscalationChainMapper escalationChainMapper;
    private final WfEscalationLogMapper escalationLogMapper;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final ObjectMapper objectMapper;
    private final WorkflowDirectoryService directoryService;
    private final RuntimeSysConfigService runtimeSysConfigService;
    private final TransactionTemplate transactions;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void detectTimeoutTasks() {
        log.info("开始检测超时任务");
        tenantIterator.forEachActiveTenant(this::detectTimeoutTasksForTenant);
    }

    private void detectTimeoutTasksForTenant(Long tenantId) {
        try {
            List<TaskMonitor> timeoutTasks = taskMonitorMapper.selectTimeoutTasks(tenantId, resolveTaskScanThreshold(tenantId));
            int alertCount = 0;
            for (TaskMonitor task : timeoutTasks) {
                task.setTotalDuration(resolveCurrentTaskDuration(task));
                WfTask wfTask = wfTaskMapper.selectById(task.getTaskId());
                WfProcessInstance instance = resolveTaskInstance(task, wfTask);
                executeEscalationChains(tenantId, task, wfTask, instance);

                String level = determineTimeoutLevel(task.getTotalDuration());
                if (level == null) {
                    continue;
                }

                TimeoutAlert existingAlert = findLatestActiveAlert(tenantId, "TASK", task.getTaskId());
                if (existingAlert != null) {
                    upgradeExistingAlert(existingAlert, level);
                    performanceStatsRefreshService.refreshForTask(tenantId, task.getTaskId());
                    continue;
                }

                TimeoutAlert alert = new TimeoutAlert();
                alert.setTenantId(tenantId);
                alert.setAlertType("TASK");
                alert.setTargetId(task.getTaskId());
                alert.setTargetName(task.getTaskName());
                alert.setTimeoutLevel(level);
                alert.setTimeoutDuration(task.getTotalDuration());
                alert.setThreshold(getThresholdByLevel(level));
                alert.setAssigneeId(task.getAssigneeId());
                alert.setAssigneeName(task.getAssigneeName());
                alert.setAlertTime(LocalDateTime.now());
                alert.setNotificationSent("N");
                alert.setEscalated("N");
                alert.setResolved("N");
                alert.setCreateTime(LocalDateTime.now());
                alert.setUpdateTime(LocalDateTime.now());

                timeoutAlertMapper.insert(alert);
                alertCount++;
                performanceStatsRefreshService.refreshForTask(tenantId, task.getTaskId());
                sendTimeoutAlert(alert);
            }
            log.info("超时任务检测完成: tenantId={}, 检测数量={}, 新增告警={}", tenantId, timeoutTasks.size(), alertCount);
        } catch (Exception e) {
            log.error("检测超时任务失败, tenantId={}", tenantId, e);
        }
    }

    private Long resolveCurrentTaskDuration(TaskMonitor task) {
        if (task == null) {
            return 0L;
        }
        if (task.getCreateTimeTask() != null) {
            return ChronoUnit.MILLIS.between(task.getCreateTimeTask(), LocalDateTime.now());
        }
        return task.getTotalDuration() == null ? 0L : task.getTotalDuration();
    }

    private Long resolveTaskScanThreshold(Long tenantId) {
        WfEscalationChain first = escalationChainMapper.selectMinActiveTimeout(tenantId);
        if (first == null || first.getTimeoutMinutes() == null || first.getTimeoutMinutes() <= 0) {
            return runtimeSysConfigService.getLong(SysConfigKeys.WORKFLOW_TIMEOUT_ESCALATION_SCAN_THRESHOLD_MS, 60000L);
        }
        return Math.max(60000L, first.getTimeoutMinutes() * 60000L);
    }

    private WfProcessInstance resolveTaskInstance(TaskMonitor task, WfTask wfTask) {
        String instanceId = wfTask != null && StringUtils.hasText(wfTask.getInstanceId())
                ? wfTask.getInstanceId()
                : task.getInstanceId();
        return StringUtils.hasText(instanceId) ? processInstanceMapper.selectById(instanceId) : null;
    }

    private void executeEscalationChains(Long tenantId, TaskMonitor monitor, WfTask task, WfProcessInstance instance) {
        String bizModule = resolveBizModule(instance);
        List<WfEscalationChain> chains = selectMatchedChains(tenantId, bizModule, monitor.getTotalDuration());
        if (chains.isEmpty()) {
            return;
        }

        for (WfEscalationChain chain : chains) {
            EscalationTarget target = resolveEscalationTarget(chain, monitor, task, instance);
            WfEscalationLog escalationLog = buildEscalationLog(tenantId, monitor, instance, bizModule, chain, target);
            try {
                escalationLogMapper.insert(escalationLog);
            } catch (DuplicateKeyException e) {
                continue;
            }
            applyEscalationAction(chain, monitor, task, target);
        }
    }

    private List<WfEscalationChain> selectMatchedChains(Long tenantId, String bizModule, Long timeoutMillis) {
        long timeoutMinutes = timeoutMillis == null ? 0L : timeoutMillis / 60000L;
        List<WfEscalationChain> chains = escalationChainMapper.selectMatchedChains(tenantId, bizModule, timeoutMinutes);
        if (!chains.isEmpty() || "system".equals(bizModule)) {
            return chains;
        }
        return escalationChainMapper.selectMatchedChains(tenantId, "system", timeoutMinutes);
    }

    private WfEscalationLog buildEscalationLog(Long tenantId,
                                               TaskMonitor monitor,
                                               WfProcessInstance instance,
                                               String bizModule,
                                               WfEscalationChain chain,
                                               EscalationTarget target) {
        WfEscalationLog item = new WfEscalationLog();
        item.setTenantId(tenantId);
        item.setTaskId(monitor.getTaskId());
        item.setInstanceId(instance != null ? instance.getInstanceId() : monitor.getInstanceId());
        item.setBizModule(bizModule);
        item.setLevelNo(chain.getLevelNo());
        item.setActionType(chain.getActionType());
        item.setActionTarget(chain.getActionTarget());
        item.setTargetUserId(target.userId());
        item.setTargetUserName(target.userName());
        item.setTriggerAt(LocalDateTime.now());
        item.setCreateTime(LocalDateTime.now());
        return item;
    }

    private void applyEscalationAction(WfEscalationChain chain, TaskMonitor monitor, WfTask task, EscalationTarget target) {
        if (target.userId() == null) {
            log.warn("超时升级未找到目标用户: taskId={}, levelNo={}, actionTarget={}",
                    monitor.getTaskId(), chain.getLevelNo(), chain.getActionTarget());
            return;
        }

        if ("REASSIGN".equalsIgnoreCase(chain.getActionType()) && task != null && "TODO".equals(task.getStatus())) {
            hParticipantPolicy.assertParticipantChange(task, List.of(target.userId()));
            task.setAssignee(target.userId());
            task.setAssigneeName(target.userName());
            task.setIsTimeout(1);
            task.setNextCheckTime(null);
            wfTaskMapper.updateById(task);

            monitor.setAssigneeId(target.userId());
            monitor.setAssigneeName(target.userName());
            monitor.setAction("ESCALATE_REASSIGN");
            monitor.setUpdateTime(LocalDateTime.now());
            taskMonitorMapper.updateById(monitor);
        } else if (task != null) {
            task.setIsTimeout(1);
            wfTaskMapper.updateById(task);
        }

        notificationService.sendNotification(
                target.userId(),
                "任务超时升级提醒",
                buildEscalationContent(chain, monitor, target),
                EVENT_TIMEOUT_TASK);
    }

    private String buildEscalationContent(WfEscalationChain chain, TaskMonitor monitor, EscalationTarget target) {
        return String.format("任务【%s】已触发第%d级超时升级，动作=%s，目标处理人=%s，请及时处理。",
                monitor.getTaskName(),
                chain.getLevelNo(),
                chain.getActionType(),
                target.userName() != null ? target.userName() : target.userId());
    }

    private EscalationTarget resolveEscalationTarget(WfEscalationChain chain,
                                                     TaskMonitor monitor,
                                                     WfTask task,
                                                     WfProcessInstance instance) {
        String target = chain.getActionTarget();
        if (!StringUtils.hasText(target) || "CURRENT_ASSIGNEE".equalsIgnoreCase(target)) {
            return userTarget(monitor.getAssigneeId(), monitor.getAssigneeName(), monitor.getTenantId());
        }
        if ("DIRECT_LEADER".equalsIgnoreCase(target)) {
            return directLeaderTarget(monitor.getAssigneeId(), monitor.getTenantId());
        }
        if ("STARTER".equalsIgnoreCase(target)) {
            return instance == null
                    ? new EscalationTarget(null, null)
                    : userTarget(instance.getStartUserId(), instance.getStartUserName(), instance.getTenantId());
        }
        if ("STARTER_DIRECT_LEADER".equalsIgnoreCase(target)) {
            return instance == null
                    ? new EscalationTarget(null, null)
                    : directLeaderTarget(instance.getStartUserId(), instance.getTenantId());
        }
        if (target.startsWith("USER:")) {
            return userTarget(parseLong(target.substring("USER:".length())), null, monitor.getTenantId());
        }
        if (target.startsWith("ROLE:")) {
            return roleTarget(target.substring("ROLE:".length()), monitor.getTenantId());
        }
        if (task != null && task.getAssignee() != null) {
            return userTarget(task.getAssignee(), task.getAssigneeName(), task.getTenantId());
        }
        return userTarget(monitor.getAssigneeId(), monitor.getAssigneeName(), monitor.getTenantId());
    }

    private EscalationTarget userTarget(Long userId, String fallbackName, Long tenantId) {
        if (userId == null) {
            return new EscalationTarget(null, null);
        }
        DirectoryUserVO user = directoryService.getActiveUser(tenantId, userId);
        return new EscalationTarget(userId, user == null ? fallbackName : user.displayName());
    }

    private EscalationTarget directLeaderTarget(Long sourceUserId, Long tenantId) {
        DirectoryUserVO sourceUser = directoryService.getActiveUser(tenantId, sourceUserId);
        if (sourceUser == null || sourceUser.getDeptId() == null) {
            return new EscalationTarget(null, null);
        }
        DirectoryUserVO leader = WorkflowDepartmentLeaders.find(sourceUser.getDeptId(), tenantId, directoryService);
        return leader == null
                ? new EscalationTarget(null, null)
                : new EscalationTarget(leader.getUserId(), leader.displayName());
    }

    private EscalationTarget roleTarget(String roleKey, Long tenantId) {
        if (!StringUtils.hasText(roleKey)) {
            return new EscalationTarget(null, null);
        }
        List<DirectoryUserVO> users = directoryService.listActiveUsersByRoles(
                tenantId, null, List.of(roleKey.trim()), null);
        if (users.isEmpty()) {
            return new EscalationTarget(null, null);
        }
        DirectoryUserVO first = users.get(0);
        return new EscalationTarget(first.getUserId(), first.displayName());
    }

    private Long parseLong(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String resolveBizModule(WfProcessInstance instance) {
        if (instance == null) {
            return "workflow";
        }
        String businessType = resolveBusinessTypeFromVariables(instance.getVariables());
        if (StringUtils.hasText(businessType)) {
            BusinessTypeDef def = businessTypeRegistry.get(businessType);
            if (def != null && StringUtils.hasText(def.getModule())) {
                return normalizeBizModule(def.getModule());
            }
            return normalizeBizModule(businessType);
        }
        return normalizeBizModule(instance.getProcessDefKey());
    }

    private String resolveBusinessTypeFromVariables(String variables) {
        if (!StringUtils.hasText(variables)) {
            return null;
        }
        try {
            Map<String, Object> values = objectMapper.readValue(variables, new TypeReference<>() {});
            Object businessType = values.get("businessType");
            if (businessType == null) {
                businessType = values.get("bizModule");
            }
            if (businessType == null) {
                businessType = values.get("sourceModule");
            }
            return businessType == null ? null : String.valueOf(businessType);
        } catch (Exception e) {
            log.debug("解析流程变量业务模块失败: {}", e.getMessage());
            return null;
        }
    }

    private String normalizeBizModule(String value) {
        if (!StringUtils.hasText(value)) {
            return "workflow";
        }
        String normalized = value.trim().toLowerCase();
        if (normalized.startsWith("oa") || normalized.contains("_oa_")) {
            return "oa";
        }
        if (normalized.startsWith("crm") || normalized.contains("_crm_")) {
            return "crm";
        }
        if (normalized.startsWith("hr") || normalized.contains("_hr_") || normalized.startsWith("wf_hr")) {
            return "hr";
        }
        if (normalized.startsWith("auth") || normalized.startsWith("sys_")) {
            return "auth";
        }
        if (normalized.startsWith("workflow") || normalized.startsWith("wf_")) {
            return "workflow";
        }
        if (normalized.startsWith("system")) {
            return "system";
        }
        return "workflow";
    }

    private record EscalationTarget(Long userId, String userName) {
    }

    @Override
    public void detectTimeoutProcesses() {
        log.info("开始检测超时流程");
        TransactionTemplate itemTransaction = new TransactionTemplate(Objects.requireNonNull(transactions.getTransactionManager()));
        itemTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        itemTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        List<RuntimeException> failures = new ArrayList<>();
        for (Long tenantId : tenantIterator.listActiveTenantIds()) {
            try {
                TenantBroker.runAs(tenantId, ignored -> {
                    cleanupDuplicateActiveAlerts(tenantId);
                    List<ProcessMonitor> processes = processMonitorMapper.selectRunningProcesses(tenantId);
                    for (ProcessMonitor candidate : processes) {
                        try {
                            itemTransaction.executeWithoutResult(status -> detectTimeoutProcess(tenantId, candidate.getId()));
                        } catch (RuntimeException failure) {
                            log.error("流程超时检测失败, tenantId={}, monitorId={}", tenantId, candidate.getId(), failure);
                            failures.add(new IllegalStateException("流程超时检测失败，租户：" + tenantId + "，监控记录：" + candidate.getId(), failure));
                        }
                    }
                    log.info("超时流程检测完成: tenantId={}, 检测数量={}", tenantId, processes.size());
                });
            } catch (RuntimeException failure) {
                failures.add(new IllegalStateException("流程超时检测读取或告警收敛失败，租户：" + tenantId, failure));
            }
        }
        if (!failures.isEmpty()) {
            IllegalStateException failure = new IllegalStateException("流程超时检测存在失败项：" + failures.size() + "项");
            failures.forEach(failure::addSuppressed);
            throw failure;
        }
    }

    private void detectTimeoutProcess(Long tenantId, Long monitorId) {
        ProcessMonitor process = processMonitorMapper.lockForAnomalyScan(tenantId, monitorId);
        if (process == null || !"RUNNING".equals(process.getStatus())) {
            return;
        }
        long duration = ChronoUnit.MILLIS.between(process.getStartTime(), LocalDateTime.now());
        String level = determineTimeoutLevel(duration);
        if (level == null) {
            return;
        }

        performanceStatsRefreshService.lockAnomalyScanBucket(process);
        TimeoutAlert existingAlert = findLatestActiveAlert(tenantId, "PROCESS", process.getInstanceId());
        if (existingAlert != null) {
            upgradeExistingAlert(existingAlert, level);
            performanceStatsRefreshService.refreshForProcess(process);
            return;
        }

        TimeoutAlert alert = new TimeoutAlert();
        alert.setTenantId(tenantId);
        alert.setAlertType("PROCESS");
        alert.setTargetId(process.getInstanceId());
        alert.setTargetName(process.getProcessDefName());
        alert.setTimeoutLevel(level);
        alert.setTimeoutDuration(duration);
        alert.setThreshold(getThresholdByLevel(level));
        alert.setAssigneeId(process.getStartUserId());
        alert.setAssigneeName(process.getStartUserName());
        alert.setAlertTime(LocalDateTime.now());
        alert.setNotificationSent("N");
        alert.setEscalated("N");
        alert.setResolved("N");
        alert.setCreateTime(LocalDateTime.now());
        alert.setUpdateTime(LocalDateTime.now());

        timeoutAlertMapper.insert(alert);
        performanceStatsRefreshService.refreshForProcess(process);
        sendTimeoutAlert(alert);
    }

    @Override
    public void sendTimeoutAlert(TimeoutAlert alert) {
        try {
            Long recipientId = resolveRecipientId(alert);
            if (recipientId == null) {
                log.warn("超时告警未找到通知接收人: alertId={}, type={}, targetId={}",
                        alert.getId(), alert.getAlertType(), alert.getTargetId());
                return;
            }
            notificationService.sendNotification(
                    recipientId,
                    buildAlertTitle(alert),
                    buildAlertNoticeContent(alert),
                    resolveEventType(alert));
            alert.setNotificationSent("Y");
            alert.setUpdateTime(LocalDateTime.now());
            timeoutAlertMapper.updateById(alert);
        } catch (Exception e) {
            log.error("发送超时告警失败: alertId={}", alert.getId(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void escalateTimeoutAlert(Long alertId) {
        try {
            TimeoutAlert alert = timeoutAlertMapper.selectById(alertId);
            if (alert == null || "Y".equals(alert.getResolved())) {
                return;
            }
            String currentLevel = alert.getTimeoutLevel();
            String newLevel = escalateLevel(currentLevel);
            if (!currentLevel.equals(newLevel)) {
                alert.setTimeoutLevel(newLevel);
                alert.setEscalated("Y");
                alert.setUpdateTime(LocalDateTime.now());
                timeoutAlertMapper.updateById(alert);
                performanceStatsRefreshService.refreshForTimeoutAlert(alert);
                sendTimeoutAlert(alert);
            }
        } catch (Exception e) {
            log.error("升级超时告警失败: alertId={}", alertId, e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolveTimeoutAlert(Long alertId, String resolver, String solution) {
        TimeoutAlert alert = timeoutAlertMapper.selectById(alertId);
        if (alert == null) {
            return;
        }
        alert.setResolved("Y");
        alert.setResolveNote(solution);
        alert.setResolvedByName(resolver);
        alert.setResolveTime(LocalDateTime.now());
        alert.setUpdateTime(LocalDateTime.now());
        timeoutAlertMapper.updateById(alert);
        performanceStatsRefreshService.refreshForTimeoutAlert(alert);
    }

    private TimeoutAlert findLatestActiveAlert(Long tenantId, String alertType, String targetId) {
        List<TimeoutAlert> alerts = timeoutAlertMapper.selectActiveByTarget(tenantId, alertType, targetId);
        if (alerts.isEmpty()) {
            return null;
        }
        TimeoutAlert latestAlert = alerts.get(0);
        if (alerts.size() > 1) {
            autoResolveDuplicateAlerts(alerts, latestAlert);
        }
        return latestAlert;
    }

    private void cleanupDuplicateActiveAlerts(Long tenantId) {
        List<TimeoutAlert> activeAlerts = timeoutAlertMapper.selectAllActiveOrdered(tenantId);
        if (activeAlerts.isEmpty()) {
            return;
        }
        Set<String> keptKeys = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        int resolvedCount = 0;
        for (TimeoutAlert alert : activeAlerts) {
            String alertKey = alert.getTenantId() + "|" + alert.getAlertType() + "|" + alert.getTargetId();
            if (keptKeys.add(alertKey)) {
                continue;
            }
            alert.setResolved("Y");
            alert.setResolveTime(now);
            alert.setUpdateTime(now);
            timeoutAlertMapper.updateById(alert);
            resolvedCount++;
        }
        if (resolvedCount > 0) {
            log.warn("超时告警收敛完成: tenantId={}, resolvedDuplicates={}", tenantId, resolvedCount);
        }
    }

    private void autoResolveDuplicateAlerts(List<TimeoutAlert> alerts, TimeoutAlert latestAlert) {
        LocalDateTime now = LocalDateTime.now();
        for (int i = 1; i < alerts.size(); i++) {
            TimeoutAlert duplicateAlert = alerts.get(i);
            duplicateAlert.setResolved("Y");
            duplicateAlert.setResolveTime(now);
            duplicateAlert.setUpdateTime(now);
            timeoutAlertMapper.updateById(duplicateAlert);
        }
    }

    private void upgradeExistingAlert(TimeoutAlert existingAlert, String newLevel) {
        String currentLevel = existingAlert.getTimeoutLevel();
        if (getLevelPriority(newLevel) > getLevelPriority(currentLevel)) {
            existingAlert.setTimeoutLevel(newLevel);
            existingAlert.setThreshold(getThresholdByLevel(newLevel));
            existingAlert.setUpdateTime(LocalDateTime.now());
            timeoutAlertMapper.updateById(existingAlert);
            performanceStatsRefreshService.refreshForTimeoutAlert(existingAlert);
            sendTimeoutAlert(existingAlert);
        }
    }

    private int getLevelPriority(String level) {
        return switch (level) {
            case "CRITICAL" -> 3;
            case "WARNING" -> 2;
            case "REMIND" -> 1;
            default -> 0;
        };
    }

    private String determineTimeoutLevel(Long duration) {
        if (duration >= criticalThreshold()) {
            return "CRITICAL";
        }
        if (duration >= warningThreshold()) {
            return "WARNING";
        }
        if (duration >= remindThreshold()) {
            return "REMIND";
        }
        return null;
    }

    private String escalateLevel(String currentLevel) {
        return switch (currentLevel) {
            case "REMIND" -> "WARNING";
            case "WARNING" -> "CRITICAL";
            default -> currentLevel;
        };
    }

    private Long getThresholdByLevel(String level) {
        return switch (level) {
            case "WARNING" -> warningThreshold();
            case "CRITICAL" -> criticalThreshold();
            default -> remindThreshold();
        };
    }

    private long remindThreshold() {
        return runtimeSysConfigService.getLong(SysConfigKeys.WORKFLOW_TIMEOUT_REMIND_THRESHOLD_MS, 3600000L);
    }

    private long warningThreshold() {
        return runtimeSysConfigService.getLong(SysConfigKeys.WORKFLOW_TIMEOUT_WARNING_THRESHOLD_MS, 7200000L);
    }

    private long criticalThreshold() {
        return runtimeSysConfigService.getLong(SysConfigKeys.WORKFLOW_TIMEOUT_CRITICAL_THRESHOLD_MS, 14400000L);
    }

    private String buildAlertTitle(TimeoutAlert alert) {
        return "TASK".equals(alert.getAlertType()) ? "任务超时提醒" : "流程超时提醒";
    }

    private String buildAlertNoticeContent(TimeoutAlert alert) {
        return String.format("%s【%s】已达到%s级超时，当前超时时长 %s，请尽快处理。",
                "TASK".equals(alert.getAlertType()) ? "任务" : "流程",
                alert.getTargetName(),
                resolveLevelLabel(alert.getTimeoutLevel()),
                formatDuration(alert.getTimeoutDuration()));
    }

    private String resolveEventType(TimeoutAlert alert) {
        return "TASK".equals(alert.getAlertType()) ? EVENT_TIMEOUT_TASK : EVENT_TIMEOUT_PROCESS;
    }

    private String resolveLevelLabel(String level) {
        return switch (level) {
            case "CRITICAL" -> "严重";
            case "WARNING" -> "警告";
            case "REMIND" -> "提醒";
            default -> level;
        };
    }

    private Long resolveRecipientId(TimeoutAlert alert) {
        if (alert.getAssigneeId() != null) {
            return alert.getAssigneeId();
        }
        if ("TASK".equals(alert.getAlertType())) {
            WfTask task = wfTaskMapper.selectById(alert.getTargetId());
            if (task != null && task.getAssignee() != null) {
                alert.setAssigneeId(task.getAssignee());
                alert.setAssigneeName(task.getAssigneeName());
                return task.getAssignee();
            }
            return null;
        }
        WfProcessInstance instance = processInstanceMapper.selectById(alert.getTargetId());
        if (instance != null && instance.getStartUserId() != null) {
            alert.setAssigneeId(instance.getStartUserId());
            alert.setAssigneeName(instance.getStartUserName());
            return instance.getStartUserId();
        }
        return null;
    }

    private String formatDuration(Long millis) {
        long safe = millis == null ? 0L : millis;
        long hours = safe / 3600000L;
        long minutes = (safe % 3600000L) / 60000L;
        return String.format("%d小时%d分钟", hours, minutes);
    }
}
