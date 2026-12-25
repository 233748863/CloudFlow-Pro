package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.WorkflowVersion;
import com.cloudflow.workflow.domain.dto.RollbackVersionRequest;
import com.cloudflow.workflow.domain.dto.VersionComparisonDTO;
import com.cloudflow.workflow.domain.dto.VersionDTO;
import com.cloudflow.workflow.domain.dto.VersionDetailDTO;
import com.cloudflow.workflow.domain.vo.RunningInstancesCheckVO;
import com.cloudflow.workflow.domain.vo.VersionRollbackVO;
import com.cloudflow.workflow.exception.PermissionDeniedException;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfProcessDefinitionMapper;
import com.cloudflow.workflow.service.IVersionComparisonService;
import com.cloudflow.workflow.service.IVersionService;
import com.cloudflow.workflow.service.WorkflowPermissionService;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程版本控制器。
 */
@Slf4j
@RestController
@RequestMapping("/versions")
public class VersionController {

    @Autowired
    private IVersionService versionService;

    @Autowired
    private IVersionComparisonService versionComparisonService;

    @Autowired
    private WfProcessDefinitionMapper definitionMapper;

    @Autowired
    private WorkflowPermissionService permissionService;

    @GetMapping("/workflow/{workflowId}")
    @SaCheckPermission("workflow:definition:view")
    public R<List<VersionDTO>> getVersionHistory(@PathVariable String workflowId) {
        log.info("查询流程版本历史, workflowId={}", workflowId);
        ensureWorkflowOwnerOrAdmin(workflowId);
        List<VersionDTO> versions = versionService.getVersionHistory(workflowId);
        return R.ok(versions);
    }

    @GetMapping("/{versionId}")
    @SaCheckPermission("workflow:definition:view")
    public R<VersionDetailDTO> getVersionDetail(@PathVariable String versionId) {
        log.info("查询版本详情, versionId={}", versionId);
        WfProcessDefinition versionRow = definitionMapper.selectById(versionId);
        if (versionRow == null) {
            throw new WorkflowException("版本不存在: " + versionId);
        }
        ensureWorkflowOwnerOrAdmin(versionRow.getDefinitionId());
        VersionDetailDTO detail = versionService.getVersionDetail(versionId);
        return R.ok(detail);
    }

    @GetMapping("/compare")
    @SaCheckPermission("workflow:definition:view")
    public R<VersionComparisonDTO> compareVersions(
            @RequestParam String fromVersionId,
            @RequestParam String toVersionId) {
        log.info("对比流程版本, fromVersionId={}, toVersionId={}", fromVersionId, toVersionId);
        WfProcessDefinition fromVersion = definitionMapper.selectById(fromVersionId);
        WfProcessDefinition toVersion = definitionMapper.selectById(toVersionId);
        if (fromVersion == null) {
            throw new WorkflowException("版本不存在: " + fromVersionId);
        }
        if (toVersion == null) {
            throw new WorkflowException("版本不存在: " + toVersionId);
        }
        if (!Objects.equals(fromVersion.getProcessKey(), toVersion.getProcessKey())) {
            throw WorkflowException.validationError("只能对比同一流程的版本");
        }
        ensureWorkflowOwnerOrAdmin(fromVersion.getDefinitionId());
        VersionComparisonDTO comparison = versionComparisonService.compareVersions(fromVersionId, toVersionId);
        return R.ok(comparison);
    }

    @RepeatSubmit
    @PostMapping("/rollback")
    @SaCheckPermission("workflow:deploy:manage")
    public R<VersionRollbackVO> rollbackToVersion(@RequestBody RollbackVersionRequest request) {
        log.info("回滚流程版本, workflowId={}, targetVersionId={}",
                request.getWorkflowId(), request.getTargetVersionId());
        ensureWorkflowOwnerOrAdmin(request.getWorkflowId());
        String operatorId = UserContext.getUserId() != null
                ? UserContext.getUserId().toString()
                : "system";

        boolean hasRunning = versionService.hasRunningInstances(request.getWorkflowId());
        if (hasRunning && !Boolean.TRUE.equals(request.getForceRollback())) {
            return R.ok(VersionRollbackVO.builder()
                    .hasRunningInstances(true)
                    .requireConfirmation(true)
                    .affectedWorkflows(List.of(request.getWorkflowId()))
                    .message("流程存在运行中的实例，回滚可能影响运行中的流程")
                    .build());
        }

        WorkflowVersion newVersion = versionService.rollbackToVersion(
                request.getWorkflowId(),
                request.getTargetVersionId(),
                request.getReason(),
                request.getForceRollback(),
                operatorId
        );

        return R.ok(VersionRollbackVO.builder()
                .versionId(newVersion.getId())
                .versionNumber(newVersion.getVersionNumber())
                .hasRunningInstances(hasRunning)
                .requireConfirmation(false)
                .message("版本回滚成功")
                .build());
    }

    @GetMapping("/check-running/{workflowId}")
    @SaCheckPermission("workflow:definition:view")
    public R<RunningInstancesCheckVO> checkRunningInstances(@PathVariable String workflowId) {
        log.info("检查流程运行实例, workflowId={}", workflowId);
        ensureWorkflowOwnerOrAdmin(workflowId);
        boolean hasRunning = versionService.hasRunningInstances(workflowId);
        return R.ok(new RunningInstancesCheckVO(workflowId, hasRunning));
    }

    private void ensureWorkflowOwnerOrAdmin(String workflowId) {
        Long currentUserId = UserContext.getUserId();
        Long currentTenantId = UserContext.getTenantId();
        if (currentUserId == null) {
            throw new PermissionDeniedException("用户未登录");
        }
        WfProcessDefinition definition = definitionMapper.selectById(workflowId);
        if (definition == null) {
            throw WorkflowException.processNotFound(workflowId);
        }
        if (currentTenantId != null && !Objects.equals(currentTenantId, definition.getTenantId())) {
            throw new PermissionDeniedException("租户不匹配");
        }
        boolean isCreator = Objects.equals(currentUserId.toString(), definition.getCreateBy());
        boolean isAdmin = permissionService.isAdmin(currentUserId);
        if (!isCreator && !isAdmin) {
            throw new PermissionDeniedException("仅流程创建者或管理员可访问版本数据");
        }
    }
}
