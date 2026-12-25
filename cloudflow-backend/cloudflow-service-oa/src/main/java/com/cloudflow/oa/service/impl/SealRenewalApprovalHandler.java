package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaSealRenewal;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.OaSealRenewalMapper;
import com.cloudflow.oa.service.IOaSealRenewalService;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 印章续期审批结果处理器与统一工作流参与者。
 */
@Service
@RequiredArgsConstructor
public class SealRenewalApprovalHandler implements OaApprovalParticipant {

    private final IOaSealRenewalService oaSealRenewalService;
    private final OaSealRenewalMapper sealRenewalMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.SEAL_RENEWAL;
    }

    @Override
    public String currentInstance(Long businessId) {
        OaSealRenewal renewal = sealRenewalMapper.selectById(businessId);
        return renewal == null ? null : renewal.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = sealRenewalMapper.update(null, new LambdaUpdateWrapper<OaSealRenewal>()
                .eq(OaSealRenewal::getId, request.getBusinessId())
                .eq(OaSealRenewal::getInstanceId, request.getReservation())
                .set(OaSealRenewal::getInstanceId, instanceId)
                .set(OaSealRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaSealRenewal::getUpdateTime, LocalDateTime.now()));
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        ensureInstanceReady(dto);
        oaSealRenewalService.approveRenewal(dto.getBusinessId(), dto.getProcessInstanceId());
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        ensureInstanceReady(dto);
        oaSealRenewalService.rejectRenewal(dto.getBusinessId(), dto.getProcessInstanceId());
    }

    private void ensureInstanceReady(ApprovalResultDTO dto) {
        String currentInstanceId = currentInstance(dto.getBusinessId());
        if (OaWorkflowBridgeServiceImpl.isReservationToken(currentInstanceId)) {
            oaWorkflowBridgeService.matches(currentInstanceId, dto);
        }
    }
}
