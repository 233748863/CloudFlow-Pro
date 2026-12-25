package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaLicenseRenewal;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.OaLicenseRenewalMapper;
import com.cloudflow.oa.service.IOaLicenseRenewalService;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 证照续期审批结果处理器与统一工作流参与者。
 */
@Service
@RequiredArgsConstructor
public class LicenseRenewalApprovalHandler implements OaApprovalParticipant {

    private final IOaLicenseRenewalService oaLicenseRenewalService;
    private final OaLicenseRenewalMapper licenseRenewalMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.LICENSE_RENEWAL;
    }

    @Override
    public String currentInstance(Long businessId) {
        OaLicenseRenewal renewal = licenseRenewalMapper.selectById(businessId);
        return renewal == null ? null : renewal.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = licenseRenewalMapper.update(null, new LambdaUpdateWrapper<OaLicenseRenewal>()
                .eq(OaLicenseRenewal::getId, request.getBusinessId())
                .eq(OaLicenseRenewal::getInstanceId, request.getReservation())
                .set(OaLicenseRenewal::getInstanceId, instanceId)
                .set(OaLicenseRenewal::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaLicenseRenewal::getUpdateTime, LocalDateTime.now()));
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        ensureInstanceReady(dto);
        oaLicenseRenewalService.approveRenewal(dto.getBusinessId(), dto.getProcessInstanceId());
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        ensureInstanceReady(dto);
        oaLicenseRenewalService.rejectRenewal(dto.getBusinessId(), dto.getProcessInstanceId());
    }

    private void ensureInstanceReady(ApprovalResultDTO dto) {
        String currentInstanceId = currentInstance(dto.getBusinessId());
        if (OaWorkflowBridgeServiceImpl.isReservationToken(currentInstanceId)) {
            oaWorkflowBridgeService.matches(currentInstanceId, dto);
        }
    }
}
