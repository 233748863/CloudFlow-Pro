package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.approval.ApprovalTaskActionDTO;
import com.cloudflow.workflow.domain.dto.approval.WfApprovalListQueryDTO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalWorkspaceViewVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalCenterPageVO;
import com.cloudflow.workflow.service.ApprovalWorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程审批中心与沉浸式审批抽屉单接口聚合控制器（BFF 1）。
 */
@RestController
@RequiredArgsConstructor
public class ApprovalWorkspaceController {

    private final ApprovalWorkspaceService approvalWorkspaceService;

    @GetMapping("/tasks")
    @SaCheckPermission("workflow:task:list")
    public R<WfApprovalCenterPageVO> listTasks(@Valid WfApprovalListQueryDTO query) {
        return R.ok(approvalWorkspaceService.queryApprovalCenter(query));
    }

    @GetMapping("/approval-views/{instanceId}")
    @SaCheckPermission("workflow:process:view")
    public R<ApprovalWorkspaceViewVO> getApprovalView(
            @PathVariable("instanceId") String instanceId,
            @RequestParam(value = "taskId", required = false) String taskId) {
        return R.ok(approvalWorkspaceService.getApprovalWorkspace(instanceId, taskId));
    }

    @SysLog("审批通过任务")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/approve")
    @SaCheckPermission("workflow:task:approve")
    public R<Void> approveTask(@PathVariable("taskId") String taskId,
                               @RequestBody(required = false) ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.approveTask(taskId, dto);
        return R.ok();
    }

    @SysLog("驳回审批任务")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/reject")
    @SaCheckPermission("workflow:task:reject")
    public R<Void> rejectTask(@PathVariable("taskId") String taskId,
                              @RequestBody(required = false) ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.rejectTask(taskId, dto);
        return R.ok();
    }

    @SysLog("转办审批任务")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/transfer")
    @SaCheckPermission("workflow:task:delegate")
    public R<Void> transferTask(@PathVariable("taskId") String taskId,
                                @RequestBody ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.transferTask(taskId, dto);
        return R.ok();
    }

    @SysLog("委派征询审批任务")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/consult")
    @SaCheckPermission("workflow:task:delegate")
    public R<Void> consultTask(@PathVariable("taskId") String taskId,
                               @RequestBody ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.consultTask(taskId, dto);
        return R.ok();
    }

    @SysLog("催办审批任务")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/urge")
    @SaCheckPermission("workflow:task:urge")
    public R<Void> urgeTask(@PathVariable("taskId") String taskId,
                            @RequestBody(required = false) ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.urgeTask(taskId, dto);
        return R.ok();
    }

    @SysLog("审批任务加签")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/add-sign")
    @SaCheckPermission("workflow:task:approve")
    public R<Void> addSign(@PathVariable("taskId") String taskId,
                           @RequestBody ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.addSign(taskId, dto);
        return R.ok();
    }

    @SysLog("审批任务减签")
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/remove-sign")
    @SaCheckPermission("workflow:task:approve")
    public R<Void> removeSign(@PathVariable("taskId") String taskId,
                              @RequestBody ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.removeSign(taskId, dto);
        return R.ok();
    }

    @SysLog("撤回流程实例")
    @RepeatSubmit
    @PostMapping("/instances/{instanceId}/withdraw")
    @SaCheckPermission("workflow:process:recall")
    public R<Void> withdrawInstance(@PathVariable("instanceId") String instanceId) {
        approvalWorkspaceService.withdrawInstance(instanceId);
        return R.ok();
    }

    @SysLog("终止流程实例")
    @RepeatSubmit
    @PostMapping("/instances/{instanceId}/terminate")
    @SaCheckPermission("workflow:process:terminate")
    public R<Void> terminateInstance(@PathVariable("instanceId") String instanceId,
                                     @RequestBody(required = false) ApprovalTaskActionDTO dto) {
        approvalWorkspaceService.terminateInstance(instanceId, dto);
        return R.ok();
    }

    @RepeatSubmit.Disabled
    @PostMapping("/copies/{copyId}/read")
    @SaCheckPermission("workflow:copy:read")
    public R<Void> markCopyRead(@PathVariable("copyId") Long copyId) {
        approvalWorkspaceService.markCopyRead(copyId);
        return R.ok();
    }
}
