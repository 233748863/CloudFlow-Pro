package com.cloudflow.oa.service.impl;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.VehicleUsage;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.VehicleUsageMapper;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.VehicleConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用车申请统一工作流参与者与审批结果处理器。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VehicleUsageApprovalHandler implements OaApprovalParticipant {

    private final VehicleUsageMapper vehicleUsageMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.VEHICLE_APPROVAL;
    }

    @Override
    public String currentInstance(Long businessId) {
        VehicleUsage usage = vehicleUsageMapper.selectById(businessId);
        return usage == null ? null : usage.getProcessInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = vehicleUsageMapper.bindProcessInstance(request.getBusinessId(), request.getReservation(), instanceId);
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        updateStatus(dto, VehicleConstants.USAGE_STATUS_APPROVED);
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        updateStatus(dto, VehicleConstants.USAGE_STATUS_REJECTED);
    }

    private void updateStatus(ApprovalResultDTO dto, String status) {
        int updated = vehicleUsageMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                status,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        if (updated <= 0) {
            VehicleUsage usage = vehicleUsageMapper.selectById(dto.getBusinessId());
            if (usage == null) {
                throw new IllegalStateException("未找到用车申请记录，businessId=" + dto.getBusinessId());
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "用车申请", dto.getBusinessId(), usage.getProcessInstanceId(), dto.getProcessInstanceId())) {
                return;
            }
            throw new IllegalStateException("用车申请审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("用车申请审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
    }
}
