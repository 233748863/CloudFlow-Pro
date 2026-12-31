package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.AgentRuleSaveReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.BatchApproveReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.CommentCreateReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.CopyReadReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.InstanceControlReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.SignatureSaveReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskActionReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskListQuery;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ActionResultVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.AgentPreviewVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.AgentRuleVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ApprovalWorkspaceVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.BatchActionResultVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.SignatureVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.TaskListResponseVO;
import com.cloudflow.workflow.service.approval.AgentRuleService;
import com.cloudflow.workflow.service.approval.ApprovalQueryService;
import com.cloudflow.workflow.service.approval.SecondaryVerifyService;
import com.cloudflow.workflow.service.approval.TaskActionService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审批中心 REST v2 控制器。
 */
@RestController
@RequestMapping("/v2/approvals")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalQueryService queryService;
    private final TaskActionService actionService;
    private final SecondaryVerifyService verifyService;
    private final AgentRuleService agentRuleService;

    @GetMapping("/tasks")
    @SaCheckPermission("workflow:task:list")
    public R<TaskListResponseVO> listTasks(@ModelAttribute TaskListQuery query) {
        return R.ok(queryService.queryTaskList(UserContext.getTenantId(), UserContext.getUserId(), query));
    }

    @GetMapping("/workspace/{instanceId}")
    @SaCheckPermission("workflow:task:list")
    public R<ApprovalWorkspaceVO> workspace(@PathVariable("instanceId") String instanceId,
                                            @RequestParam(value = "taskId", required = false) String taskId) {
        return R.ok(queryService.getWorkspace(UserContext.getTenantId(), UserContext.getUserId(), instanceId, taskId));
    }

    @GetMapping("/tasks/{taskId}/workspace")
    @SaCheckPermission("workflow:task:list")
    public R<ApprovalWorkspaceVO> workspaceByTask(@PathVariable("taskId") String taskId) {
        return R.ok(queryService.getWorkspaceByTask(UserContext.getTenantId(), UserContext.getUserId(), taskId));
    }

    @PostMapping("/tasks/{taskId}/approve")
    @SaCheckPermission("workflow:task:approve")
    @RepeatSubmit
    @SysLog("审批同意")
    public R<ActionResultVO> approve(@PathVariable("taskId") String taskId,
                                     @RequestBody(required = false) TaskActionReq req) {
        return R.ok(actionService.approve(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/handle")
    @SaCheckPermission("workflow:task:handle")
    @RepeatSubmit
    @SysLog("提交经办办理")
    public R<ActionResultVO> handle(@PathVariable("taskId") String taskId,
                                    @RequestBody(required = false) TaskActionReq req) {
        return R.ok(actionService.completeHandling(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/reject")
    @SaCheckPermission("workflow:task:reject")
    @RepeatSubmit
    @SysLog("审批驳回/退回")
    public R<ActionResultVO> reject(@PathVariable("taskId") String taskId,
                                    @RequestBody TaskActionReq req) {
        return R.ok(actionService.reject(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/transfer")
    @SaCheckPermission("workflow:task:transfer")
    @RepeatSubmit
    @SysLog("任务转办")
    public R<ActionResultVO> transfer(@PathVariable("taskId") String taskId,
                                      @RequestBody TaskActionReq req) {
        return R.ok(actionService.transfer(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/consult")
    @SaCheckPermission("workflow:task:consult")
    @RepeatSubmit
    @SysLog("委派征询")
    public R<ActionResultVO> consult(@PathVariable("taskId") String taskId,
                                     @RequestBody TaskActionReq req) {
        return R.ok(actionService.consult(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/add-sign")
    @SaCheckPermission("workflow:task:add-sign")
    @RepeatSubmit
    @SysLog("审批加签")
    public R<ActionResultVO> addSign(@PathVariable("taskId") String taskId,
                                     @RequestBody TaskActionReq req) {
        return R.ok(actionService.addSign(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/remove-sign")
    @SaCheckPermission("workflow:task:remove-sign")
    @RepeatSubmit
    @SysLog("审批减签")
    public R<ActionResultVO> removeSign(@PathVariable("taskId") String taskId,
                                        @RequestBody TaskActionReq req) {
        return R.ok(actionService.removeSign(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/{taskId}/urge")
    @SaCheckPermission("workflow:task:urge")
    @RepeatSubmit
    @SysLog("人工催办")
    public R<ActionResultVO> urge(@PathVariable("taskId") String taskId,
                                  @RequestBody(required = false) TaskActionReq req) {
        return R.ok(actionService.urge(UserContext.getTenantId(), UserContext.getUserId(), taskId, req));
    }

    @PostMapping("/tasks/batch-approve")
    @SaCheckPermission("workflow:task:approve")
    @RepeatSubmit
    @SysLog("批量审批同意")
    public R<BatchActionResultVO> batchApprove(@RequestBody BatchApproveReq req) {
        return R.ok(actionService.batchApprove(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @PostMapping("/instances/{instanceId}/withdraw")
    @SaCheckPermission("workflow:process:withdraw")
    @RepeatSubmit
    @SysLog("发起人撤回流程")
    public R<ActionResultVO> withdraw(@PathVariable("instanceId") String instanceId,
                                      @RequestBody(required = false) InstanceControlReq req) {
        return R.ok(actionService.withdraw(UserContext.getTenantId(), UserContext.getUserId(), instanceId, req));
    }

    @PostMapping("/instances/{instanceId}/terminate")
    @SaCheckPermission("workflow:process:intervene")
    @RepeatSubmit
    @SysLog("管理员强制终止流程")
    public R<ActionResultVO> terminate(@PathVariable("instanceId") String instanceId,
                                       @RequestBody(required = false) InstanceControlReq req) {
        return R.ok(actionService.terminate(UserContext.getTenantId(), UserContext.getUserId(), instanceId, req));
    }

    @PostMapping("/instances/{instanceId}/pause")
    @SaCheckPermission("workflow:process:intervene")
    @RepeatSubmit
    @SysLog("管理员挂起流程")
    public R<ActionResultVO> pause(@PathVariable("instanceId") String instanceId,
                                   @RequestBody(required = false) InstanceControlReq req) {
        return R.ok(actionService.pause(UserContext.getTenantId(), UserContext.getUserId(), instanceId, req));
    }

    @PostMapping("/instances/{instanceId}/resume")
    @SaCheckPermission("workflow:process:intervene")
    @RepeatSubmit
    @SysLog("管理员恢复流程")
    public R<ActionResultVO> resume(@PathVariable("instanceId") String instanceId,
                                    @RequestBody(required = false) InstanceControlReq req) {
        return R.ok(actionService.resume(UserContext.getTenantId(), UserContext.getUserId(), instanceId, req));
    }

    @PostMapping("/instances/{instanceId}/comments")
    @SaCheckPermission("workflow:task:list")
    @RepeatSubmit
    @SysLog("发表审批评论")
    public R<Void> addComment(@PathVariable("instanceId") String instanceId,
                              @RequestBody CommentCreateReq req) {
        actionService.addComment(UserContext.getTenantId(), UserContext.getUserId(), instanceId, req);
        return R.ok();
    }

    @PostMapping("/copies/read")
    @SaCheckPermission("workflow:copy:read")
    @RepeatSubmit.Disabled
    public R<Void> markCopyRead(@RequestBody CopyReadReq req) {
        actionService.markCopyRead(UserContext.getTenantId(), UserContext.getUserId(), req);
        return R.ok();
    }

    @GetMapping("/signatures/mine")
    @SaCheckPermission("workflow:task:list")
    public R<SignatureVO> mySignature() {
        return R.ok(verifyService.getMyLastSignature(UserContext.getTenantId(), UserContext.getUserId()));
    }

    @PostMapping("/signatures/mine")
    @SaCheckPermission("workflow:task:approve")
    @RepeatSubmit
    @SysLog("保存个人电子签名")
    public R<SignatureVO> saveSignature(@RequestBody SignatureSaveReq req) {
        return R.ok(verifyService.saveMySignature(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @GetMapping("/agent-rules")
    @SaCheckPermission("workflow:agent:manage")
    public R<List<AgentRuleVO>> listAgentRules() {
        return R.ok(agentRuleService.listMyRules(UserContext.getTenantId(), UserContext.getUserId()));
    }

    @PostMapping("/agent-rules/preview")
    @SaCheckPermission("workflow:agent:manage")
    @RepeatSubmit.Disabled
    public R<AgentPreviewVO> previewAgentRule(@RequestBody AgentRuleSaveReq req) {
        return R.ok(agentRuleService.previewRule(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @PostMapping("/agent-rules")
    @SaCheckPermission("workflow:agent:manage")
    @RepeatSubmit
    @SysLog("新增审批代理规则")
    public R<AgentRuleVO> createAgentRule(@RequestBody AgentRuleSaveReq req) {
        return R.ok(agentRuleService.createRule(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @PutMapping("/agent-rules/{ruleId}")
    @SaCheckPermission("workflow:agent:manage")
    @SysLog("编辑审批代理规则")
    public R<AgentRuleVO> updateAgentRule(@PathVariable("ruleId") String ruleId,
                                          @RequestBody AgentRuleSaveReq req) {
        return R.ok(agentRuleService.updateRule(UserContext.getTenantId(), UserContext.getUserId(), ruleId, req));
    }

    @DeleteMapping("/agent-rules/{ruleId}")
    @SaCheckPermission("workflow:agent:manage")
    @SysLog("删除审批代理规则")
    public R<Void> deleteAgentRule(@PathVariable("ruleId") String ruleId) {
        agentRuleService.deleteRule(UserContext.getTenantId(), UserContext.getUserId(), ruleId);
        return R.ok();
    }
}
