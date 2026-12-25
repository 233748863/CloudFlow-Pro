package com.cloudflow.oa.service.remote;

import com.cloudflow.common.core.domain.ProcessStartResult;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.dto.InternalWorkflowStartDTO;
import com.cloudflow.oa.domain.dto.BusinessProcessInvalidateDTO;
import com.cloudflow.oa.domain.dto.WorkflowProcessStartDTO;
import com.cloudflow.oa.domain.dto.WorkflowRecallDTO;
import com.cloudflow.oa.domain.dto.WorkflowTaskCompleteDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 远程调用工作流服务
 *
 * 注意：WorkflowController 类级别 @RequestMapping("/wf")，
 * 其他控制器走自身前缀（如 /enhance, /copy 等）。
 *
 * @author CloudFlow
 */
@FeignClient(
    name = "cloudflow-service-workflow",
    url = "${cloudflow.remote.workflow.url:}",
    contextId = "oaRemoteWorkflowService",
    fallbackFactory = RemoteWorkflowFallbackFactory.class
)
public interface RemoteWorkflowService {

    @PostMapping("/wf/start")
    R<ProcessStartResult> startProcess(@RequestBody WorkflowProcessStartDTO req);

    @PostMapping("/inner/workflow/process/start")
    R<ProcessStartResult> startProcessInternal(@RequestBody InternalWorkflowStartDTO req);

    @PostMapping("/inner/workflow/process/invalidate-by-business")
    R<?> invalidateByBusiness(@RequestBody BusinessProcessInvalidateDTO req);

    @PostMapping("/wf/complete")
    R<?> completeTask(@RequestBody WorkflowTaskCompleteDTO req);

    @PostMapping("/wf/recall")
    R<?> recallProcess(@RequestBody WorkflowRecallDTO req);

    @GetMapping("/wf/instance/{processInstanceId}")
    R<?> getProcessInstance(@PathVariable("processInstanceId") String processInstanceId);

    @GetMapping("/wf/tasks/count")
    R<Map<String, Integer>> getTasksCount();

    @GetMapping("/wf/tasks/statistics")
    R<Map<String, Object>> getTaskStatistics(
        @RequestParam(value = "userId", required = false) Long userId,
        @RequestParam(value = "startDate", required = false) String startDate,
        @RequestParam(value = "endDate", required = false) String endDate
    );

    @GetMapping("/wf/tasks/groups")
    R<Map<String, Object>> getTaskGroups(@RequestParam(value = "userId", required = false) Long userId);

    @GetMapping("/inner/workflow/workplace/pending")
    R<com.cloudflow.oa.domain.vo.workplace.RemoteWorkflowPendingVO> getWorkplacePending(
        @RequestHeader("X-Inner-Call") String innerCall,
        @RequestHeader("X-From-Service") String fromService,
        @RequestParam(value = "userId", required = false) Long userId,
        @RequestParam(value = "limit", defaultValue = "5") int limit
    );
}
