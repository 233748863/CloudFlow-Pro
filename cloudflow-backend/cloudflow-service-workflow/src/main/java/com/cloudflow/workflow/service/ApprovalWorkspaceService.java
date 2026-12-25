package com.cloudflow.workflow.service;

import com.cloudflow.workflow.domain.dto.approval.ApprovalTaskActionDTO;
import com.cloudflow.workflow.domain.dto.approval.WfApprovalListQueryDTO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalWorkspaceViewVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalCenterPageVO;
import com.cloudflow.workflow.domain.vo.approval.WfWorkplacePendingVO;

/**
 * 流程审批中心与沉浸式审批抽屉单接口聚合服务。
 */
public interface ApprovalWorkspaceService {

    WfApprovalCenterPageVO queryApprovalCenter(WfApprovalListQueryDTO query);

    ApprovalWorkspaceViewVO getApprovalWorkspace(String instanceId, String taskId);

    WfWorkplacePendingVO getWorkplacePendingSummary(Long userId, int limit);

    void approveTask(String taskId, ApprovalTaskActionDTO dto);

    void rejectTask(String taskId, ApprovalTaskActionDTO dto);

    void transferTask(String taskId, ApprovalTaskActionDTO dto);

    void consultTask(String taskId, ApprovalTaskActionDTO dto);

    void urgeTask(String taskId, ApprovalTaskActionDTO dto);

    void addSign(String taskId, ApprovalTaskActionDTO dto);

    void removeSign(String taskId, ApprovalTaskActionDTO dto);

    void withdrawInstance(String instanceId);

    void terminateInstance(String instanceId, ApprovalTaskActionDTO dto);

    void markCopyRead(Long copyId);
}
