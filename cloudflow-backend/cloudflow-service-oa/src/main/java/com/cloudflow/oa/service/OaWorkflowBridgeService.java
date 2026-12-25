package com.cloudflow.oa.service;

import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;

import java.util.Map;

/**
 * OA 模块唯一工作流集成桥接服务。
 *
 * <p>收口全部 20+ 类 OA 审批单据的提交流程、实例绑定、防乱序校验与撤单/离职作废。</p>
 */
public interface OaWorkflowBridgeService {

    String START_EVENT_TYPE = "OA_WORKFLOW_START";
    String CANCEL_EVENT_TYPE = "OA_WORKFLOW_CANCEL";
    String CALLBACK_STREAM_KEY = "workflow:stream:approval-callback:oa";
    String RESERVATION_PREFIX = "WF:";

    /**
     * 在当前业务事务内原子写入工作流启动 Outbox 事件，返回预约令牌（写入单据 instanceId）。
     * 严禁调用方捕获吞掉异常。
     */
    String submitApproval(String businessType,
                          Long businessId,
                          String businessNo,
                          String processDefKey,
                          Map<String, Object> variables);

    /**
     * 在当前业务事务内原子写入工作流作废 Outbox 事件（若不在事务内则立即同步调用作废）。
     */
    void cancelWorkflow(String businessType,
                        Long businessId,
                        String instanceId,
                        String reason);

    /**
     * 指定租户作废流程实例（用于跨租户异步离职撤单等场景）。
     */
    void cancelWorkflowForTenant(Long tenantId,
                                 String businessType,
                                 Long businessId,
                                 String instanceId,
                                 String reason);

    /**
     * 记录流程实例绑定快照，用于回调防乱序与审计追踪。
     */
    void recordBinding(OaApprovalRequest request, String instanceId);

    /**
     * 读取已绑定的审批提交快照。
     */
    OaApprovalRequest snapshot(ApprovalResultDTO result);

    /**
     * 校验当前业务单据上的实例号是否与回调实例匹配，防止旧流程覆盖新提交。
     */
    boolean matches(String currentInstanceId, ApprovalResultDTO result);
}
