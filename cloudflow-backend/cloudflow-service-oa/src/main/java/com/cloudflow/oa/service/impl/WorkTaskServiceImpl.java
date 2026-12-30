package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.StringUtils;
import com.cloudflow.oa.domain.WorkTask;
import com.cloudflow.oa.domain.dto.ProjectWbsTreeNodeDTO;
import com.cloudflow.oa.mapper.WorkTaskMapper;
import com.cloudflow.oa.service.IWorkTaskService;
import com.cloudflow.common.audit.annotation.Audit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 协作任务 Service 实现类
 */
@Service
@RequiredArgsConstructor
public class WorkTaskServiceImpl extends ServiceImpl<WorkTaskMapper, WorkTask> implements IWorkTaskService {

    private static final Set<String> ALLOWED_STATUS = Set.of("TODO", "DOING", "DONE", "CANCELLED");
    private final ProjectExecutionStateService projectExecutionStateService;

    @Override
    public List<WorkTask> getMyTasks(Long userId, String status) {
        return baseMapper.selectMyTasks(userId, StringUtils.isNotEmpty(status) ? status : null);
    }

    @Override
    @Audit(name = "更新任务状态", spel = "@workTaskServiceImpl.getById(#taskId)", oldVal = "@workTaskServiceImpl.getById(#taskId)", diff = true, highRisk = true)
    public boolean updateStatus(Long taskId, String status) {
        WorkTask existing = requireTask(taskId);
        String nextStatus = normalizeStatus(status);
        validateTransition(existing, nextStatus);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime actualStartTime = null;
        LocalDateTime actualEndTime = null;
        BigDecimal progress = null;

        if ("DOING".equals(nextStatus) && existing.getActualStartTime() == null) {
            actualStartTime = now;
        }
        if ("DONE".equals(nextStatus)) {
            if (existing.getActualStartTime() == null) {
                actualStartTime = now;
            }
            actualEndTime = now;
            progress = BigDecimal.valueOf(100);
        }
        if ("CANCELLED".equals(nextStatus)) {
            actualEndTime = now;
        }

        boolean updated = baseMapper.updateTaskStatus(
                taskId, nextStatus, now, actualStartTime, actualEndTime, progress) > 0;
        if (!updated) {
            return false;
        }

        if (existing.getParentId() != null) {
            cascadeToParent(existing.getParentId(), nextStatus);
        }
        if (existing.getProjectId() != null) {
            projectExecutionStateService.syncProjectStatus(existing.getProjectId(), "system");
        }
        return true;
    }

    @Override
    public List<WorkTask> listProjectTasks(Long projectId) {
        return baseMapper.selectByProjectIdOrdered(projectId);
    }

    @Override
    @Audit(name = "删除项目任务", highRisk = true)
    public boolean removeProjectTasks(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        return baseMapper.softDeleteByIds(ids) > 0;
    }

    @Override
    public boolean batchUpdateTree(List<ProjectWbsTreeNodeDTO> nodes, String updateBy) {
        if (nodes == null || nodes.isEmpty()) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now();
        for (ProjectWbsTreeNodeDTO node : nodes) {
            if (node == null || node.getTaskId() == null) {
                continue;
            }
            baseMapper.updateTreeNode(node.getTaskId(), node.getParentId(), node.getSortOrder(), updateBy, now);
        }
        return true;
    }

    private WorkTask requireTask(Long taskId) {
        WorkTask task = baseMapper.selectActiveByTaskId(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在: " + taskId, ErrorCodeConstants.BAD_REQUEST);
        }
        return task;
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.isNotEmpty(status)) {
            throw new ServiceException("任务状态不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String normalized = status.trim().toUpperCase();
        if (!ALLOWED_STATUS.contains(normalized)) {
            throw new ServiceException("不支持的任务状态: " + status, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    private void validateTransition(WorkTask task, String nextStatus) {
        if (task.getParentId() != null && !"DONE".equals(nextStatus)) {
            WorkTask parent = getById(task.getParentId());
            if (parent != null && "DONE".equalsIgnoreCase(parent.getStatus())) {
                throw new ServiceException("父任务已完成，子任务不能回退到未完成状态", ErrorCodeConstants.CONCURRENT_MODIFICATION);
            }
        }
        if ("DONE".equals(nextStatus) && hasUnfinishedChildren(task.getTaskId())) {
            throw new ServiceException("存在未完成子任务，父任务不能直接完成", ErrorCodeConstants.CONCURRENT_MODIFICATION);
        }
    }

    private boolean hasUnfinishedChildren(Long parentTaskId) {
        return baseMapper.countUnfinishedChildren(parentTaskId) > 0L;
    }

    private void cascadeToParent(Long parentTaskId, String childStatus) {
        if (parentTaskId == null) {
            return;
        }
        WorkTask parent = requireTask(parentTaskId);
        LocalDateTime now = LocalDateTime.now();

        if ("DONE".equals(childStatus)) {
            boolean allChildrenDone = baseMapper.countUnfinishedChildren(parentTaskId) == 0L;
            if (allChildrenDone && !"DONE".equals(parent.getStatus())) {
                baseMapper.updateTaskStatus(
                        parentTaskId,
                        "DONE",
                        now,
                        parent.getActualStartTime() == null ? now : null,
                        now,
                        BigDecimal.valueOf(100));
                if (parent.getParentId() != null) {
                    cascadeToParent(parent.getParentId(), "DONE");
                }
            }
            return;
        }

        if ("CANCELLED".equals(childStatus) && !"CANCELLED".equals(parent.getStatus())) {
            baseMapper.updateTaskStatus(parentTaskId, "CANCELLED", now, null, now, null);
            if (parent.getParentId() != null) {
                cascadeToParent(parent.getParentId(), "CANCELLED");
            }
        }
    }
}
