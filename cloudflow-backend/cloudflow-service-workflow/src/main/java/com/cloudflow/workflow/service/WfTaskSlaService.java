package com.cloudflow.workflow.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.job.annotation.DistributedJob;
import com.cloudflow.common.job.annotation.JobHandler;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.tenant.support.TenantIterator;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.monitor.ITimeoutDetectionService;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 统一任务 SLA 与超时管线（单通道扫描 wf_task.next_check_time + 驱动任务/流程超时告警与升级）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WfTaskSlaService {

    private static final int SCAN_BATCH_SIZE = 200;
    private static final long[] REMINDER_OFFSETS_MINUTES = new long[] {60L, 30L, 10L};
    private static final String EVENT_TASK_REMINDER = "WORKFLOW_TASK_REMINDER";

    private final WfTaskMapper taskMapper;
    private final INotificationService notificationService;
    private final ITimeoutDetectionService timeoutDetectionService;
    private final TenantIterator tenantIterator;

    /**
     * 为待办任务计算并落库下一次 SLA 检查时间（替代旧 Redis ZSet 催办/超时双通道）。
     */
    public void scheduleTaskSla(WfTask task, LocalDateTime dueTime) {
        if (task == null || !StringUtils.hasText(task.getTaskId())) {
            return;
        }
        LocalDateTime effectiveDue = dueTime != null ? dueTime : task.getDueTime();
        if (effectiveDue == null) {
            return;
        }
        LocalDateTime nextCheck = computeNextCheckTime(LocalDateTime.now(), effectiveDue);
        task.setDueTime(effectiveDue);
        task.setNextCheckTime(nextCheck);
        taskMapper.updateSlaCheckTime(task.getTaskId(), effectiveDue, nextCheck);
    }

    public void scheduleReminders(WfTask task) {
        if (task != null && task.getDueTime() != null) {
            scheduleTaskSla(task, task.getDueTime());
        }
    }

    @Audit(name = "取消审批任务SLA", highRisk = true)
    public void cancelTaskSla(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            return;
        }
        taskMapper.clearSlaCheckTime(taskId);
    }

    @Audit(name = "取消审批任务提醒", highRisk = true)
    public void cancelReminders(String taskId) {
        cancelTaskSla(taskId);
    }

    public void registerAfterCommit(String taskId, Integer slaHours) {
        if (!StringUtils.hasText(taskId) || slaHours == null || slaHours <= 0) {
            return;
        }
        LocalDateTime dueTime = LocalDateTime.now().plusHours(slaHours);
        LocalDateTime nextCheck = computeNextCheckTime(LocalDateTime.now(), dueTime);
        taskMapper.updateSlaCheckTime(taskId, dueTime, nextCheck);
    }

    @Audit(name = "提交后取消任务SLA", highRisk = true)
    public void cancelAfterCommit(String taskId) {
        cancelTaskSla(taskId);
    }

    /**
     * 全模块唯一的任务 SLA 与超时扫描定时任务。
     */
    @DistributedJob(name = "wfTaskSlaScan", lockTime = 300)
    @JobHandler(value = "wfTaskSlaScan", desc = "工作流任务SLA与超时统一扫描")
    public void scanAllTenants() {
        LocalDateTime now = LocalDateTime.now();
        for (Long tenantId : tenantIterator.listActiveTenantIds()) {
            try {
                TenantBroker.runAs(tenantId, ignored -> processDueTasksForTenant(tenantId, now));
            } catch (Exception ex) {
                log.error("租户任务SLA扫描异常: tenantId={}", tenantId, ex);
            }
        }
        timeoutDetectionService.detectTimeoutTasks();
        timeoutDetectionService.detectTimeoutProcesses();
    }

    private void processDueTasksForTenant(Long tenantId, LocalDateTime now) {
        List<WfTask> dueTasks = taskMapper.selectDueSlaTasks(tenantId, now, SCAN_BATCH_SIZE);
        for (WfTask task : dueTasks) {
            try {
                handleSingleTaskSla(task, now);
            } catch (Exception ex) {
                log.warn("单任务SLA处理失败: taskId={}, err={}", task.getTaskId(), ex.getMessage());
            }
        }
    }

    private void handleSingleTaskSla(WfTask task, LocalDateTime now) {
        LocalDateTime dueTime = task.getDueTime();
        if (dueTime == null) {
            taskMapper.clearSlaCheckTime(task.getTaskId());
            return;
        }
        Long recipient = task.getProxyUserId() != null ? task.getProxyUserId() : task.getAssignee();
        if (now.isBefore(dueTime)) {
            long remainingMinutes = Math.max(1L, ChronoUnit.MINUTES.between(now, dueTime));
            if (recipient != null) {
                notificationService.sendNotification(
                        recipient,
                        "任务即将超时提醒",
                        String.format("待办任务【%s】距离截止时间还剩约 %d 分钟，请尽快处理。",
                                task.getNodeName() != null ? task.getNodeName() : task.getTaskId(),
                                remainingMinutes),
                        EVENT_TASK_REMINDER);
            }
            LocalDateTime nextCheck = computeNextCheckTime(now.plusSeconds(30), dueTime);
            taskMapper.updateSlaCheckTime(task.getTaskId(), dueTime, nextCheck);
            return;
        }
        if (task.getIsTimeout() == null || task.getIsTimeout() == 0) {
            task.setIsTimeout(1);
            task.setNextCheckTime(null);
            taskMapper.updateById(task);
        } else {
            taskMapper.clearSlaCheckTime(task.getTaskId());
        }
    }

    private LocalDateTime computeNextCheckTime(LocalDateTime now, LocalDateTime dueTime) {
        for (long offset : REMINDER_OFFSETS_MINUTES) {
            LocalDateTime milestone = dueTime.minusMinutes(offset);
            if (milestone.isAfter(now)) {
                return milestone;
            }
        }
        return dueTime;
    }
}
