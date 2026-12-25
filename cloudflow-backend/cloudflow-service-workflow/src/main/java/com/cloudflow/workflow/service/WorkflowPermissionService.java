package com.cloudflow.workflow.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryRoleVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.exception.PermissionDeniedException;
import com.cloudflow.workflow.mapper.WfProcessCopyMapper;
import com.cloudflow.workflow.mapper.WfTaskHistoryMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 工作流权限校验服务（目录走 WorkflowDirectoryService，查询 100% 位于 Mapper XML）。
 */
@Service
public class WorkflowPermissionService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowPermissionService.class);

    @Autowired
    private WorkflowDirectoryService directoryService;

    @Autowired
    private WfTaskMapper taskMapper;

    @Autowired
    private WfTaskHistoryMapper taskHistoryMapper;

    @Autowired
    private WfProcessCopyMapper processCopyMapper;

    @Autowired
    private WorkflowAgentService agents;

    public void checkTaskPermission(WfTask task) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new PermissionDeniedException("用户未登录");
        }
        checkTenantIsolation(task.getTenantId(), "任务");
        if (task.getAssignee() == null) {
            throw new PermissionDeniedException("任务未认领，请先认领或由管理员指派");
        }
        if (!Objects.equals(task.getAssignee(), currentUserId) && Objects.equals(task.getProxyUserId(), currentUserId)) {
            agents.assertAgentAction(task, currentUserId);
            return;
        }
        if (task.getAssignee() != null && !task.getAssignee().equals(currentUserId) && !isAdmin(currentUserId)) {
            log.warn("用户 {} 尝试处理非本人任务 {}", currentUserId, task.getTaskId());
            throw new PermissionDeniedException("无权处理此任务");
        }
    }

    public void checkRecallPermission(WfProcessInstance instance) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new PermissionDeniedException("用户未登录");
        }
        checkTenantIsolation(instance.getTenantId(), "流程实例");
        Long startUserId = instance.getStartUserId();
        if (!Objects.equals(startUserId, currentUserId) && !isAdmin(currentUserId)) {
            log.warn("用户 {} 尝试撤回非本人发起流程 {}", currentUserId, instance.getInstanceId());
            throw new PermissionDeniedException("非发起人无法撤回");
        }
    }

    public void checkUrgePermission(WfProcessInstance instance) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new PermissionDeniedException("用户未登录");
        }
        checkTenantIsolation(instance.getTenantId(), "流程实例");
        Long startUserId = instance.getStartUserId();
        if (!Objects.equals(startUserId, currentUserId) && !isAdmin(currentUserId)) {
            throw new PermissionDeniedException("仅发起人或管理员可催办");
        }
    }

    public void checkRejectPermission(WfTask task) {
        checkTaskPermission(task);
    }

    public void checkTaskReadPermission(WfTask task) {
        if (!canReadTask(task)) {
            throw new PermissionDeniedException("无权读取此任务");
        }
    }

    public boolean canReadTask(WfTask task) {
        Long userId = UserContext.getUserId();
        return task != null && userId != null && Objects.equals(UserContext.getTenantId(), task.getTenantId())
                && (Objects.equals(task.getAssignee(), userId) || agents.canRead(task, userId) || isAdmin(userId));
    }

    public void checkViewInstancePermission(WfProcessInstance instance) {
        Long currentUserId = UserContext.getUserId();
        Long currentTenantId = UserContext.getTenantId();
        if (currentUserId == null) {
            throw new PermissionDeniedException("用户未登录");
        }
        if (currentTenantId != null && !Objects.equals(currentTenantId, instance.getTenantId())) {
            throw new PermissionDeniedException("无权访问该租户流程实例");
        }
        if (isAdmin(currentUserId)) {
            return;
        }
        if (instance.getStartUserId() != null && instance.getStartUserId().equals(currentUserId)) {
            return;
        }
        int todoCount = taskMapper.countByInstanceAndAssignee(currentTenantId, instance.getInstanceId(), currentUserId);
        if (todoCount > 0) {
            return;
        }
        List<WfTask> proxyTasks = taskMapper.selectTodoByInstanceAndProxy(
                instance.getTenantId(), instance.getInstanceId(), currentUserId);
        if (proxyTasks.stream().anyMatch(task -> agents.canRead(task, currentUserId))) {
            return;
        }
        int historyCount = taskHistoryMapper.countParticipantByInstance(
                currentTenantId, instance.getInstanceId(), currentUserId);
        if (historyCount > 0) {
            return;
        }
        int copyCount = processCopyMapper.countByInstanceAndUser(
                currentTenantId, instance.getInstanceId(), currentUserId);
        if (copyCount > 0) {
            return;
        }
        log.warn("用户 {} 尝试查看无权限流程实例 {}", currentUserId, instance.getInstanceId());
        throw new PermissionDeniedException("无权查看此流程实例");
    }

    public void checkDefinitionPermission(String operation) {
        Long currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new PermissionDeniedException("用户未登录");
        }
        if (!isAdmin(currentUserId)) {
            throw new PermissionDeniedException("仅管理员可" + operation + "流程定义");
        }
    }

    public boolean canStartProcess(Long userId, String permissionType, String permissionValue) {
        return startPermissionCheck(userId).allows(permissionType, permissionValue);
    }

    public StartPermissionCheck startPermissionCheck(Long userId) {
        return new StartUserPermissions(userId);
    }

    @FunctionalInterface
    public interface StartPermissionCheck {
        boolean allows(String permissionType, String permissionValue);
    }

    private final class StartUserPermissions implements StartPermissionCheck {
        private final Long userId;
        private final Long tenantId = UserContext.getTenantId();
        private boolean departmentLoaded;
        private Long departmentId;
        private Set<Long> roleIds;

        private StartUserPermissions(Long userId) {
            this.userId = userId;
        }

        @Override
        public boolean allows(String permissionType, String permissionValue) {
            if (userId == null || permissionType == null) {
                return false;
            }
            if ("ALL".equals(permissionType)) {
                return true;
            }
            Set<Long> targets;
            try {
                targets = WorkflowStartPermissions.identifiers(permissionValue);
            } catch (com.cloudflow.workflow.exception.WorkflowException invalid) {
                log.warn("启动权限配置无效，拒绝发起: {}", invalid.getMessage());
                return false;
            }
            if (targets.isEmpty()) {
                return false;
            }
            return switch (permissionType) {
                case "USER" -> targets.contains(userId);
                case "DEPT" -> {
                    if (!departmentLoaded) {
                        DirectoryUserVO user = directoryService.getActiveUser(tenantId, userId);
                        if (user != null) {
                            departmentId = user.getDeptId();
                        }
                        departmentLoaded = true;
                    }
                    yield departmentId != null && targets.contains(departmentId);
                }
                case "ROLE" -> {
                    if (roleIds == null) {
                        roleIds = resolveUserRoleIds(tenantId, userId);
                    }
                    yield roleIds.stream().anyMatch(targets::contains);
                }
                default -> false;
            };
        }
    }

    public boolean isAdmin(Long userId) {
        if (userId == null) {
            return false;
        }
        return directoryService.isAdmin(UserContext.getTenantId(), userId);
    }

    private Set<Long> resolveUserRoleIds(Long tenantId, Long userId) {
        List<String> keys = directoryService.getUserRoleKeys(tenantId, userId);
        if (keys == null || keys.isEmpty()) {
            return Collections.emptySet();
        }
        List<DirectoryRoleVO> roles = directoryService.listRoles(tenantId, null, keys, null);
        Set<Long> ids = new LinkedHashSet<>();
        for (DirectoryRoleVO role : roles) {
            if (role != null && role.getRoleId() != null) {
                ids.add(role.getRoleId());
            }
        }
        return ids;
    }

    private void checkTenantIsolation(Long resourceTenantId, String resourceName) {
        Long currentTenantId = UserContext.getTenantId();
        if (currentTenantId != null && !Objects.equals(currentTenantId, resourceTenantId)) {
            throw new PermissionDeniedException("无权访问该租户" + resourceName);
        }
    }
}
