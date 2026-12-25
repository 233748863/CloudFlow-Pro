package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaLicense;
import com.cloudflow.oa.domain.OaLicenseBorrow;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.OaLicenseBorrowMapper;
import com.cloudflow.oa.mapper.OaLicenseMapper;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaBorrowConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 证照借用审批结果处理器与统一工作流参与者。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LicenseBorrowApprovalHandler implements OaApprovalParticipant {

    private final OaLicenseBorrowMapper licenseBorrowMapper;
    private final OaLicenseMapper licenseMapper;
    private final MessageSender sysNoticeService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.LICENSE_BORROW;
    }

    @Override
    public String currentInstance(Long businessId) {
        OaLicenseBorrow borrow = licenseBorrowMapper.selectById(businessId);
        return borrow == null ? null : borrow.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = licenseBorrowMapper.update(null, new LambdaUpdateWrapper<OaLicenseBorrow>()
                .eq(OaLicenseBorrow::getId, request.getBusinessId())
                .eq(OaLicenseBorrow::getInstanceId, request.getReservation())
                .set(OaLicenseBorrow::getInstanceId, instanceId)
                .set(OaLicenseBorrow::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaLicenseBorrow::getUpdateTime, LocalDateTime.now()));
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        if (updateStatus(dto, OaBorrowConstants.STATUS_APPROVED)) {
            notifyKeeper(dto);
        }
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        updateStatus(dto, OaBorrowConstants.STATUS_REJECTED);
    }

    private boolean updateStatus(ApprovalResultDTO dto, String status) {
        LambdaUpdateWrapper<OaLicenseBorrow> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(OaLicenseBorrow::getId, dto.getBusinessId())
                .eq(OaLicenseBorrow::getInstanceId, dto.getProcessInstanceId())
                .set(OaLicenseBorrow::getStatus, status)
                .set(OaLicenseBorrow::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaLicenseBorrow::getUpdateTime, LocalDateTime.now());

        int updated = licenseBorrowMapper.update(null, wrapper);
        if (updated <= 0) {
            OaLicenseBorrow borrow = licenseBorrowMapper.selectById(dto.getBusinessId());
            if (borrow == null) {
                throw new IllegalStateException("未找到证照借用记录，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(borrow.getInstanceId())) {
                oaWorkflowBridgeService.matches(borrow.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "证照借用", dto.getBusinessId(), borrow.getInstanceId(), dto.getProcessInstanceId())) {
                return false;
            }
            throw new IllegalStateException("证照借用审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("证照借用审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
        return true;
    }

    private void notifyKeeper(ApprovalResultDTO dto) {
        OaLicenseBorrow borrow = licenseBorrowMapper.selectById(dto.getBusinessId());
        if (borrow == null) {
            return;
        }
        OaLicense license = licenseMapper.selectById(borrow.getLicenseId());
        if (license == null || license.getKeeperId() == null) {
            return;
        }
        String content = "证照借用申请已审批通过，请处理借出：" + borrow.getBorrowNo() + " / " + borrow.getLicenseName();
        sysNoticeService.send(license.getKeeperId(), "证照待借出处理", content, "2",
                null, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
    }
}
