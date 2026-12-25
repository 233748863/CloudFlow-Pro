package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.WfFormDefinition;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.dto.FormDefinitionSaveDTO;
import com.cloudflow.workflow.domain.dto.InstanceIdRequest;
import com.cloudflow.workflow.domain.dto.ProcessDefinitionSaveDTO;
import com.cloudflow.workflow.domain.dto.ProcessRejectRequest;
import com.cloudflow.workflow.domain.dto.ProcessStartReq;
import com.cloudflow.workflow.domain.dto.SignatureChangeRequest;
import com.cloudflow.workflow.domain.dto.TaskCompleteReq;
import com.cloudflow.workflow.domain.dto.TerminateProcessRequest;
import com.cloudflow.workflow.domain.dto.TimerFinishRequest;
import com.cloudflow.workflow.domain.dto.UrgeTaskRequest;
import com.cloudflow.workflow.domain.dto.WorkflowFilterPageQuery;
import com.cloudflow.workflow.domain.vo.FlowchartVO;
import com.cloudflow.workflow.domain.vo.FormDefinitionVO;
import com.cloudflow.workflow.domain.vo.ProcessDefinitionVO;
import com.cloudflow.workflow.domain.vo.ProcessInstanceVO;
import com.cloudflow.workflow.domain.vo.ProcessTraceVO;
import com.cloudflow.workflow.domain.vo.StartableDefinitionVO;
import com.cloudflow.workflow.domain.vo.TaskActionResultVO;
import com.cloudflow.workflow.domain.vo.TaskCountVO;
import com.cloudflow.workflow.domain.vo.TaskGroupsVO;
import com.cloudflow.workflow.domain.vo.TaskStatisticsVO;
import com.cloudflow.workflow.domain.vo.WfTaskVO;
import com.cloudflow.workflow.domain.vo.WorkflowActionResultVO;
import com.cloudflow.workflow.domain.vo.WorkflowHealthVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.service.ITaskStatisticsService;
import com.cloudflow.workflow.service.IWfDefinitionService;
import com.cloudflow.workflow.service.IWfFormService;
import com.cloudflow.workflow.service.IWfInstanceService;
import com.cloudflow.workflow.service.IWfTaskService;
import com.cloudflow.workflow.service.IWorkflowHealthCheckService;
import com.cloudflow.workflow.service.WfFormDraftService;
import com.cloudflow.workflow.service.WorkflowFormAccessService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/wf")
public class WorkflowController {

    @Autowired
    private IWfInstanceService wfInstanceService;

    @Autowired
    private IWfTaskService wfTaskService;

    @Autowired
    private IWfDefinitionService wfDefinitionService;

    @Autowired
    private IWfFormService wfFormService;

    @Autowired
    private ITaskStatisticsService taskStatisticsService;

    @Autowired
    private IWorkflowHealthCheckService healthCheckService;

    @Autowired
    private BusinessTypeRegistry businessTypeRegistry;

    @Autowired
    private WfFormDraftService formDraftService;

    @Autowired
    private WorkflowFormAccessService formAccess;

    @PostMapping("/instance/{instanceId}/timer/{nodeKey}/finish")
    @SaCheckPermission("workflow:process:resume")
    @RepeatSubmit
    @SysLog("人工提前结束定时等待")
    public R<Void> finishTimerNode(@PathVariable String instanceId,
                                   @PathVariable String nodeKey,
                                   @RequestBody TimerFinishRequest request) {
        wfInstanceService.finishTimerNode(instanceId, nodeKey, request != null ? request.getReason() : null);
        return R.ok();
    }

    @GetMapping("/business-types")
    @SaCheckPermission(value = {"workflow:definition:list", "workflow:monitor:list"}, mode = SaMode.OR)
    public R<Collection<BusinessTypeDef>> listBusinessTypes() {
        return R.ok(businessTypeRegistry.all());
    }

    @PostMapping("/start")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    @SysLog(value = "发起流程", logParams = false)
    public R<ProcessStartResult> startProcess(@RequestBody ProcessStartReq req) {
        if (req == null) {
            throw WorkflowException.validationError("发起流程请求体不能为空");
        }
        if (req.getDraftId() != null) {
            StpUtil.checkPermission("workflow:draft:submit");
            if (req.getProcessDefKey() != null || req.getBusinessKey() != null || req.getVariables() != null
                    || req.getNodeAssignees() != null) {
                throw WorkflowException.validationError("草稿提交不能覆盖已保存内容");
            }
            return formDraftService.submit(req.getDraftId(), req.getExpectedVersion());
        }
        if (req.getExpectedVersion() != null) {
            throw WorkflowException.validationError("普通发起不能携带草稿版本");
        }
        return wfInstanceService.startProcess(req.getProcessDefKey(), req.getBusinessKey(), req.getVariables(), req.getNodeAssignees());
    }

    @PostMapping("/complete")
    @RepeatSubmit
    @SaCheckPermission("workflow:task:complete")
    public R<TaskActionResultVO> completeTask(@RequestBody TaskCompleteReq req) {
        return wfTaskService.completeTask(req.getTaskId(), req.getAction(), req.getComment(), req.getVariables(), req.getDelegateUserId());
    }

    @GetMapping("/todo")
    @SaCheckPermission("workflow:task:todo")
    public R<PageResult<WfTaskVO>> getTodoTasks(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        Long userId = UserContext.getUserId();
        return R.ok(wfTaskService.getTodoTasks(userId, pageQuery));
    }

    @GetMapping("/todo/{taskId}")
    @SaCheckPermission(value = {"workflow:task:todo", "workflow:process:view"}, mode = SaMode.AND)
    public R<WfTaskVO> getTodoTask(@PathVariable("taskId") String taskId) {
        return R.ok(wfTaskService.getTodoTask(taskId));
    }

    @GetMapping("/done")
    @SaCheckPermission("workflow:task:done")
    public R<PageResult<WfTaskVO>> getDoneTasks(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        Long userId = UserContext.getUserId();
        return R.ok(wfTaskService.getDoneTasks(userId, pageQuery));
    }

    @GetMapping("/my-instances")
    @SaCheckPermission("workflow:process:mine")
    public R<PageResult<ProcessInstanceVO>> getMyInstances(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        Long userId = UserContext.getUserId();
        PageResult<WfProcessInstance> page = wfInstanceService.getMyInstances(userId, pageQuery);
        List<ProcessInstanceVO> items = page.getItems().stream().map(ProcessInstanceVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/instance/{instanceId}")
    @SaCheckPermission("workflow:process:view")
    public R<ProcessInstanceVO> getProcessInstance(@PathVariable("instanceId") String instanceId) {
        return R.ok(ProcessInstanceVO.from(wfInstanceService.getProcessInstance(instanceId)));
    }

    @GetMapping("/instance/{instanceId}/trace")
    @SaCheckPermission("workflow:process:view")
    public R<ProcessTraceVO> getProcessTrace(@PathVariable("instanceId") String instanceId) {
        return R.ok(wfInstanceService.getProcessTrace(instanceId));
    }

    @GetMapping("/instance/{instanceId}/flowchart")
    @SaCheckPermission("workflow:process:view")
    public R<FlowchartVO> getInstanceFlowchart(@PathVariable("instanceId") String instanceId) {
        return R.ok(wfInstanceService.getFlowchartData(instanceId));
    }

    @GetMapping("/definition/{definitionId}/flowchart")
    @SaCheckPermission("workflow:definition:view")
    public R<FlowchartVO> getDefinitionFlowchart(@PathVariable("definitionId") String definitionId) {
        return R.ok(wfDefinitionService.getFlowchartStructure(definitionId));
    }

    @GetMapping("/definitions")
    @SaCheckPermission("workflow:definition:list")
    public R<PageResult<ProcessDefinitionVO>> listProcessDefinitions(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        PageResult<WfProcessDefinition> page = wfDefinitionService.listProcessDefinitions(pageQuery);
        List<ProcessDefinitionVO> items = page.getItems().stream().map(ProcessDefinitionVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/startable-definitions")
    @SaCheckPermission("workflow:process:start")
    public R<PageResult<StartableDefinitionVO>> listStartableDefinitions(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        return R.ok(wfDefinitionService.listStartableDefinitions(pageQuery));
    }

    @GetMapping("/form/{formId}")
    @SaCheckPermission(value = {"workflow:form:view", "workflow:process:start", "workflow:process:view"}, mode = SaMode.OR)
    public R<FormDefinitionVO> getFormDefinition(@PathVariable("formId") String formId,
                                                 @RequestParam(required = false) String instanceId,
                                                 @RequestParam(required = false) String definitionId,
                                                 @RequestParam(required = false) String taskId) {
        if (instanceId != null || definitionId != null || taskId != null) {
            return R.ok(FormDefinitionVO.from(formAccess.form(formId, instanceId, definitionId, taskId).form()));
        }
        StpUtil.checkPermission("workflow:form:view");
        return R.ok(FormDefinitionVO.from(wfFormService.getFormDefinition(formId)));
    }

    @GetMapping("/forms")
    @SaCheckPermission("workflow:form:list")
    public R<PageResult<FormDefinitionVO>> listFormDefinitions(@ModelAttribute WorkflowFilterPageQuery pageQuery) {
        PageResult<WfFormDefinition> page = wfFormService.listFormDefinitions(pageQuery);
        List<FormDefinitionVO> items = page.getItems().stream().map(FormDefinitionVO::from).toList();
        return R.ok(PageResult.of(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @RepeatSubmit
    @PostMapping("/definition/save")
    @SaCheckPermission("workflow:definition:add")
    public R<WorkflowActionResultVO> saveProcessDefinition(@RequestBody ProcessDefinitionSaveDTO definition) {
        return wfDefinitionService.saveProcessDefinition(definition.toEntity());
    }

    @RepeatSubmit
    @PostMapping("/definition/deploy/{definitionId}")
    @SaCheckPermission("workflow:definition:deploy")
    public R<Void> deployProcessDefinition(@PathVariable("definitionId") String definitionId) {
        return wfDefinitionService.deployProcessDefinition(definitionId);
    }

    @RepeatSubmit
    @PostMapping("/form/save")
    @SaCheckPermission("workflow:form:add")
    public R<FormDefinitionVO> saveFormDefinition(@RequestBody FormDefinitionSaveDTO definition) {
        return wfFormService.saveFormDefinition(definition.toEntity());
    }

    @RepeatSubmit.Disabled
    @PostMapping("/task/read/{taskId}")
    @SaCheckPermission("workflow:task:read")
    public R<Void> readTask(@PathVariable("taskId") String taskId) {
        wfTaskService.readTask(taskId, UserContext.getUserId());
        return R.ok();
    }

    @RepeatSubmit
    @PostMapping("/task/urge")
    @SaCheckPermission("workflow:task:urge")
    public R<TaskActionResultVO> urgeTask(@RequestBody UrgeTaskRequest dto) {
        return wfTaskService.urgeTask(dto.getTaskId(), dto.getReason());
    }

    @GetMapping("/tasks/count")
    @SaCheckPermission("workflow:task:count")
    public R<TaskCountVO> getTasksCount() {
        Long userId = UserContext.getUserId();
        return R.ok(taskStatisticsService.getTasksCount(userId));
    }

    @GetMapping("/health")
    @SaCheckPermission("workflow:monitor:list")
    public R<WorkflowHealthVO> healthCheck() {
        return R.ok(healthCheckService.performHealthCheck());
    }

    @DeleteMapping("/definition/{definitionId}")
    @SaCheckPermission("workflow:definition:remove")
    public R<String> deleteProcessDefinition(@PathVariable("definitionId") String definitionId) {
        return wfDefinitionService.deleteProcessDefinition(definitionId);
    }

    @GetMapping("/tasks/statistics")
    @SaCheckPermission("workflow:task:statistics")
    public R<TaskStatisticsVO> getTaskStatistics(
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            LocalDateTime start = parseDateTimeParam(startTime, false);
            LocalDateTime end = parseDateTimeParam(endTime, true);
            return R.ok(taskStatisticsService.getTaskStatistics(UserContext.getUserId(), start, end));
        } catch (IllegalArgumentException ex) {
            return R.fail("时间参数格式错误，请使用 yyyy-MM-dd 或 yyyy-MM-ddTHH:mm:ss");
        }
    }

    @GetMapping("/admin/tasks/statistics")
    @SaCheckPermission("workflow:task:admin-statistics")
    public R<TaskStatisticsVO> getAdminTaskStatistics(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            LocalDateTime start = parseDateTimeParam(startTime, false);
            LocalDateTime end = parseDateTimeParam(endTime, true);
            return R.ok(taskStatisticsService.getAdminTaskStatistics(userId, start, end));
        } catch (IllegalArgumentException ex) {
            return R.fail("时间参数格式错误，请使用 yyyy-MM-dd 或 yyyy-MM-ddTHH:mm:ss");
        }
    }

    @GetMapping("/tasks/groups")
    @SaCheckPermission("workflow:task:groups")
    public R<TaskGroupsVO> getTaskGroups() {
        return R.ok(taskStatisticsService.getTaskGroups(UserContext.getUserId()));
    }

    @GetMapping("/admin/tasks/groups")
    @SaCheckPermission("workflow:task:admin-statistics")
    public R<TaskGroupsVO> getAdminTaskGroups(@RequestParam(required = false) Long userId) {
        return R.ok(taskStatisticsService.getAdminTaskGroups(userId));
    }

    @RepeatSubmit
    @PostMapping("/recall")
    @SaCheckPermission("workflow:process:recall")
    public R<Void> recallProcess(@RequestBody InstanceIdRequest dto) {
        String instanceId = dto.getInstanceId();
        if (instanceId == null || instanceId.isBlank()) {
            return R.fail("instanceId不能为空");
        }
        return wfInstanceService.recallProcess(instanceId);
    }

    @RepeatSubmit
    @PostMapping("/reject")
    @SaCheckPermission("workflow:task:reject")
    public R<TaskActionResultVO> rejectTask(@RequestBody ProcessRejectRequest dto) {
        String taskId = dto.getTaskId();
        String targetNodeKey = dto.getTargetNodeKey();
        String comment = dto.getComment();
        if (taskId == null || taskId.isBlank()) {
            return R.fail("taskId不能为空");
        }
        return wfTaskService.rejectTask(taskId, targetNodeKey, comment, dto.getStrategy());
    }

    @RepeatSubmit
    @PostMapping("/pause")
    @SaCheckPermission("workflow:process:pause")
    public R<Void> pauseProcess(@RequestBody InstanceIdRequest dto) {
        String instanceId = dto.getInstanceId();
        if (instanceId == null || instanceId.isBlank()) {
            return R.fail("instanceId不能为空");
        }
        return wfInstanceService.pauseProcess(instanceId);
    }

    @RepeatSubmit
    @PostMapping("/resume")
    @SaCheckPermission("workflow:process:resume")
    public R<Void> resumeProcess(@RequestBody InstanceIdRequest dto) {
        String instanceId = dto.getInstanceId();
        if (instanceId == null || instanceId.isBlank()) {
            return R.fail("instanceId不能为空");
        }
        return wfInstanceService.resumeProcess(instanceId);
    }

    @GetMapping("/definition/{definitionId}")
    @SaCheckPermission("workflow:definition:view")
    public R<ProcessDefinitionVO> getProcessDefinition(@PathVariable("definitionId") String definitionId) {
        return R.ok(ProcessDefinitionVO.from(wfDefinitionService.getProcessDefinition(definitionId)));
    }

    @RepeatSubmit
    @PostMapping("/task/add-signature")
    @SaCheckPermission("workflow:task:add-sign")
    public R<TaskActionResultVO> addSignature(@RequestBody SignatureChangeRequest dto) {
        String taskId = dto.getTaskId();
        List<Long> userIds = dto.getUserIds();
        String comment = dto.getComment();
        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            return R.fail("加签人员列表不能为空");
        }
        if (comment == null || comment.isBlank()) {
            return R.fail("加签说明不能为空");
        }
        return wfTaskService.addSignature(taskId, userIds, comment);
    }

    @RepeatSubmit
    @PostMapping("/task/reduction-signature")
    @SaCheckPermission("workflow:task:reduce-sign")
    public R<TaskActionResultVO> reductionSignature(@RequestBody SignatureChangeRequest dto) {
        String taskId = dto.getTaskId();
        List<Long> userIds = dto.getUserIds();
        String comment = dto.getComment();
        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            return R.fail("减签人员列表不能为空");
        }
        if (comment == null || comment.isBlank()) {
            return R.fail("减签说明不能为空");
        }
        return wfTaskService.reductionSignature(taskId, userIds, comment);
    }

    @RepeatSubmit
    @PostMapping("/instance/terminate")
    @SaCheckPermission("workflow:process:terminate")
    public R<WorkflowActionResultVO> terminateProcess(@RequestBody TerminateProcessRequest dto) {
        String instanceId = dto.getInstanceId();
        String reason = dto.getReason();
        if (instanceId == null || instanceId.isBlank()) {
            return R.fail("流程实例ID不能为空");
        }
        if (reason == null || reason.isBlank()) {
            return R.fail("终止原因不能为空");
        }
        return wfInstanceService.terminateProcess(instanceId, reason);
    }

    private LocalDateTime parseDateTimeParam(String value, boolean endOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed);
        } catch (DateTimeParseException ignore) {
            try {
                LocalDate date = LocalDate.parse(trimmed);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("时间参数格式错误，请使用 yyyy-MM-dd 或 yyyy-MM-ddTHH:mm:ss");
            }
        }
    }
}
