package com.cloudflow.workflow.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.enums.WfTaskStatus;
import com.cloudflow.workflow.domain.monitor.TaskMonitor;
import com.cloudflow.workflow.mapper.TaskMonitorMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.monitor.IAnomalyDetectionService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WfUserDisabledCleanupService {

    private final WfTaskMapper taskMapper;
    private final WfTaskCandidateMapper taskCandidateMapper;
    private final TaskMonitorMapper taskMonitorMapper;
    private final IAnomalyDetectionService anomalyDetectionService;
    private final WfCandidateOffboardService candidateOffboardService;

    @Audit(name = "停用用户释放工作流待办", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void cleanupDisabledUserTasks(Long userId, String sourceEventId) {
        if (userId == null) {
            return;
        }
        Long tenantId = Objects.requireNonNull(TenantContext.getTenantId(), "停用用户待办处理缺少租户上下文");
        if (sourceEventId == null || sourceEventId.isBlank()) {
            throw new IllegalArgumentException("停用用户待办处理缺少来源事件");
        }

        candidateOffboardService.deactivatePendingCandidatesForEmployeeLeft(userId, sourceEventId);

        List<WfTask> todoTasks = taskMapper.selectTodoByAssignee(tenantId, userId);
        int releasedTasks = 0;
        int noAssigneeAlerts = 0;
        LocalDateTime now = LocalDateTime.now();

        for (WfTask observed : todoTasks) {
            WfTask task = taskMapper.selectForUpdate(tenantId, observed.getTaskId());
            if (task == null || !WfTaskStatus.TODO.getCode().equals(task.getStatus())
                    || !Objects.equals(userId, task.getAssignee())) {
                continue;
            }
            int nextVersion = task.getVersion() == null ? 1 : Math.addExact(task.getVersion(), 1);
            int released = taskMapper.releaseDisabledUserTask(
                    tenantId, task.getTaskId(), userId, task.getAssigneeName(), nextVersion, sourceEventId);
            if (released != 1) {
                throw new IllegalStateException("停用用户待办已变更，请重试");
            }
            releasedTasks++;

            TaskMonitor monitor = taskMonitorMapper.selectByTaskId(task.getTaskId());
            if (monitor != null && Objects.equals(tenantId, monitor.getTenantId())) {
                int version = Objects.requireNonNull(monitor.getVersion(), "任务监控缺少版本号");
                int changed = taskMonitorMapper.releaseDisabledTaskMonitor(
                        tenantId, monitor.getId(), version, Math.addExact(version, 1), now);
                if (changed != 1) {
                    throw new IllegalStateException("停用用户任务监控已变更，请重试");
                }
            }

            if (taskCandidateMapper.selectPendingForTaskForUpdate(tenantId, task.getTaskId()).isEmpty()) {
                anomalyDetectionService.detectNoAssignee(task.getTaskId(), task.getInstanceId(), task.getNodeKey());
                noAssigneeAlerts++;
            }
        }

        log.warn("workflow disabled-user cleanup completed, eventId={}, userId={}, releasedTasks={}, noAssigneeAlerts={}",
                sourceEventId, userId, releasedTasks, noAssigneeAlerts);
    }
}
