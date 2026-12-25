package com.cloudflow.workflow.service.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.vo.TaskCountVO;
import com.cloudflow.workflow.domain.vo.TaskGroupsVO;
import com.cloudflow.workflow.domain.vo.TaskStatisticsVO;
import com.cloudflow.workflow.domain.vo.TaskStatisticsVO.AssigneeStatItem;
import com.cloudflow.workflow.domain.vo.TaskStatisticsVO.StatusStats;
import com.cloudflow.workflow.domain.vo.TaskStatisticsVO.TimePeriodStats;
import com.cloudflow.workflow.mapper.WfProcessInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskHistoryMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.ITaskStatisticsService;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.service.WorkflowPermissionService;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 任务统计服务实现（100% XML SQL + WorkflowDirectoryService + 强类型 VO）。
 */
@Service
@RequiredArgsConstructor
public class TaskStatisticsServiceImpl implements ITaskStatisticsService {

    private final WfTaskMapper taskMapper;
    private final WfTaskHistoryMapper taskHistoryMapper;
    private final WfProcessInstanceMapper processInstanceMapper;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowPermissionService permissionService;

    @Override
    public TaskStatisticsVO getTaskStatistics(Long userId, LocalDateTime startTime, LocalDateTime endTime) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new IllegalStateException("用户未登录");
        }
        return buildTaskStatistics(currentUserId, startTime, endTime, false);
    }

    @Override
    public TaskStatisticsVO getAdminTaskStatistics(Long userId, LocalDateTime startTime, LocalDateTime endTime) {
        Long currentUserId = UserContext.getUserId();
        if (!permissionService.isAdmin(currentUserId)) {
            throw new SecurityException("无权查看管理员任务统计");
        }
        Long targetUserId = userId != null ? userId : currentUserId;
        return buildTaskStatistics(targetUserId, startTime, endTime, true);
    }

    private TaskStatisticsVO buildTaskStatistics(Long userId, LocalDateTime startTime, LocalDateTime endTime, boolean adminView) {
        TaskStatisticsVO vo = new TaskStatisticsVO();
        Long currentTenantId = UserContext.getTenantId();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime todayStart = now.withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime weekStart = now.with(DayOfWeek.MONDAY).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime monthStart = now.withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);

        TimePeriodStats period = new TimePeriodStats();
        period.setTodayTodo(taskMapper.countTodoByAssigneeSince(currentTenantId, userId, todayStart));
        period.setWeekTodo(taskMapper.countTodoByAssigneeSince(currentTenantId, userId, weekStart));
        period.setMonthTodo(taskMapper.countTodoByAssigneeSince(currentTenantId, userId, monthStart));
        vo.setTimePeriod(period);

        long todoCount = taskMapper.countTodoByAssignee(currentTenantId, userId);
        Long doneRaw = taskHistoryMapper.countCompletedByOwner(currentTenantId, userId, startTime, endTime);
        long doneCount = doneRaw != null ? doneRaw : 0L;
        long timeoutCount = taskMapper.countTimeoutTodoByAssignee(currentTenantId, userId);

        StatusStats status = new StatusStats();
        status.setTodo(todoCount);
        status.setDone(doneCount);
        status.setTimeout(timeoutCount);
        vo.setStatus(status);

        List<WfTask> userTasks = taskMapper.selectTodoByAssignee(currentTenantId, userId);
        vo.setProcessType(groupByProcessDefKey(userTasks, currentTenantId));

        if (adminView) {
            vo.setAssignees(buildAssigneeStats(currentTenantId));
        }

        Double avgDuration = taskHistoryMapper.selectAvgDurationSecondsByOwner(currentTenantId, userId);
        long avgSeconds = avgDuration != null ? avgDuration.longValue() : 0L;
        vo.setAvgDurationSeconds(avgSeconds);
        vo.setAvgDurationMinutes(avgSeconds / 60L);

        long totalAssigned = todoCount + doneCount;
        if (totalAssigned > 0L) {
            double completionRate = (doneCount * 100.0) / totalAssigned;
            vo.setCompletionRate(String.format("%.2f%%", completionRate));
        } else {
            vo.setCompletionRate("0.00%");
        }

        vo.setMyInstanceCount(processInstanceMapper.countByStarter(currentTenantId, userId));
        return vo;
    }

    @Override
    public TaskGroupsVO getTaskGroups(Long userId) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new IllegalStateException("用户未登录");
        }
        return buildTaskGroups(currentUserId, false);
    }

    @Override
    public TaskGroupsVO getAdminTaskGroups(Long userId) {
        Long currentUserId = UserContext.getUserId();
        if (!permissionService.isAdmin(currentUserId)) {
            throw new SecurityException("无权查看管理员任务分组");
        }
        return buildTaskGroups(userId != null ? userId : currentUserId, true);
    }

    private TaskGroupsVO buildTaskGroups(Long userId, boolean adminView) {
        Long currentTenantId = UserContext.getTenantId();
        TaskGroupsVO vo = new TaskGroupsVO();

        List<WfTask> tasks = taskMapper.selectTodoByAssignee(currentTenantId, userId);
        vo.setTotal(tasks.size());

        if (!tasks.isEmpty()) {
            vo.setByProcessType(groupByProcessDefKey(tasks, currentTenantId));
            Map<String, Long> byStatus = tasks.stream()
                    .collect(Collectors.groupingBy(
                            task -> task.getStatus() != null ? task.getStatus() : "UNKNOWN",
                            Collectors.counting()));
            vo.setByStatus(byStatus);

            Map<String, Long> byPriority = tasks.stream()
                    .collect(Collectors.groupingBy(
                            task -> (task.getPriority() == null || task.getPriority().isEmpty()) ? "NORMAL" : task.getPriority(),
                            Collectors.counting()));
            vo.setByPriority(byPriority);
        }

        if (adminView) {
            vo.setByAssignee(buildAssigneeStats(currentTenantId));
        }
        return vo;
    }

    @Override
    public TaskCountVO getTasksCount(Long userId) {
        Long currentTenantId = UserContext.getTenantId();
        int pending = taskMapper.countTodoByAssignee(currentTenantId, userId);
        Long doneRaw = taskHistoryMapper.countCompletedByOwner(currentTenantId, userId, null, null);
        int completed = doneRaw != null ? doneRaw.intValue() : 0;
        int myApplications = (int) processInstanceMapper.countByStarter(currentTenantId, userId);
        return new TaskCountVO(pending, pending, completed, completed, myApplications, myApplications);
    }

    private Map<String, Long> groupByProcessDefKey(List<WfTask> tasks, Long currentTenantId) {
        Map<String, Long> stats = new LinkedHashMap<>();
        if (tasks == null || tasks.isEmpty()) {
            return stats;
        }
        List<String> instanceIds = tasks.stream().map(WfTask::getInstanceId).distinct().collect(Collectors.toList());
        List<WfProcessInstance> instances = processInstanceMapper.selectBatchIds(instanceIds).stream()
                .filter(inst -> currentTenantId == null || Objects.equals(currentTenantId, inst.getTenantId()))
                .collect(Collectors.toList());
        Map<String, String> instanceDefKeyMap = instances.stream()
                .collect(Collectors.toMap(WfProcessInstance::getInstanceId, WfProcessInstance::getProcessDefKey, (a, b) -> a));
        for (WfTask task : tasks) {
            String defKey = instanceDefKeyMap.getOrDefault(task.getInstanceId(), "unknown");
            stats.merge(defKey, 1L, Long::sum);
        }
        return stats;
    }

    private List<AssigneeStatItem> buildAssigneeStats(Long currentTenantId) {
        List<WfTask> allTasks = taskMapper.selectAllTodoByTenant(currentTenantId);
        Map<Long, Long> countMap = allTasks.stream()
                .filter(task -> task.getAssignee() != null)
                .collect(Collectors.groupingBy(WfTask::getAssignee, Collectors.counting()));
        if (countMap.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, String> names = directoryService.resolveUserDisplayNames(currentTenantId, countMap.keySet());
        List<AssigneeStatItem> items = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : countMap.entrySet()) {
            AssigneeStatItem item = new AssigneeStatItem();
            item.setUserId(entry.getKey());
            item.setUserName(names.getOrDefault(entry.getKey(), "用户" + entry.getKey()));
            item.setTaskCount(entry.getValue());
            items.add(item);
        }
        return items;
    }
}
