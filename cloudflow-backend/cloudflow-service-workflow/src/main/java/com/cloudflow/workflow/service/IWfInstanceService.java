package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.FlowchartVO;
import com.cloudflow.workflow.domain.vo.ProcessTraceVO;
import com.cloudflow.workflow.domain.vo.WorkflowActionResultVO;
import java.util.List;
import java.util.Map;

/**
 * 流程实例管理服务接口。
 */
public interface IWfInstanceService {

    R<ProcessStartResult> startProcess(String processDefKey, String businessKey, Map<String, Object> variables);

    R<ProcessStartResult> startProcess(String processDefKey, String businessKey, Map<String, Object> variables,
                      Map<String, List<Long>> nodeAssignees);

    R<ProcessStartResult> startProcessFromDraft(String expectedDefinitionId, String processDefKey, String businessKey,
                               Map<String, Object> variables, Map<String, List<Long>> nodeAssignees);

    R<ProcessStartResult> startProcessInternal(Long tenantId, String processDefKey, String businessKey, Long startUserId,
                              String startUserName, Map<String, Object> variables);

    R<ProcessStartResult> startProcessInternal(Long tenantId, String processDefKey, String businessKey, Long startUserId,
                              String startUserName, Map<String, Object> variables,
                              Map<String, List<Long>> nodeAssignees);

    R<Void> recallProcess(String instanceId);

    R<Void> pauseProcess(String instanceId);

    R<Void> resumeProcess(String instanceId);

    WfProcessInstance getProcessInstance(String instanceId);

    ProcessTraceVO getProcessTrace(String instanceId);

    PageResult<WfProcessInstance> getMyInstances(Long userId, PageQuery pageQuery);

    boolean continueFromTimerNode(String instanceId, String nodeKey, Map<String, Object> variables);

    void finishTimerNode(String instanceId, String nodeKey, String reason);

    void handleSubprocessFinished(String parentInstanceId, String parentNodeKey, String childInstanceId, String childStatus);

    FlowchartVO getFlowchartData(String instanceId);

    R<WorkflowActionResultVO> invalidateProcess(String instanceId, String reason);

    R<WorkflowActionResultVO> invalidateProcessByBusiness(Long tenantId, String instanceId, String businessType, Long businessId, String reason);

    R<WorkflowActionResultVO> terminateProcess(String instanceId, String reason);
}
