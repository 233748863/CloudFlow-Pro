package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.OaSeal;
import com.cloudflow.oa.domain.OaSealApplication;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.OaSealApplicationMapper;
import com.cloudflow.oa.mapper.OaSealMapper;
import com.cloudflow.oa.service.IOaTraceEventService;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaBorrowConstants;
import com.cloudflow.oa.util.OaContractConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用印申请审批结果处理器与统一工作流参与者。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SealApplicationApprovalHandler implements OaApprovalParticipant {

    private final OaSealApplicationMapper sealApplicationMapper;
    private final OaSealMapper sealMapper;
    private final IOaTraceEventService oaTraceEventService;
    private final MessageSender sysNoticeService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.SEAL_APPLICATION;
    }

    @Override
    public String currentInstance(Long businessId) {
        OaSealApplication application = sealApplicationMapper.selectById(businessId);
        return application == null ? null : application.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = sealApplicationMapper.update(null, new LambdaUpdateWrapper<OaSealApplication>()
                .eq(OaSealApplication::getId, request.getBusinessId())
                .eq(OaSealApplication::getInstanceId, request.getReservation())
                .set(OaSealApplication::getInstanceId, instanceId)
                .set(OaSealApplication::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaSealApplication::getUpdateTime, LocalDateTime.now()));
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        if (updateStatus(dto, OaBorrowConstants.STATUS_APPROVED)) {
            traceApproval(dto, "SEAL_APPROVAL_APPROVED", "用印审批通过");
            notifyKeeper(dto);
        }
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        updateStatus(dto, OaBorrowConstants.STATUS_REJECTED);
        traceApproval(dto, "SEAL_APPROVAL_REJECTED", "用印审批驳回");
    }

    private boolean updateStatus(ApprovalResultDTO dto, String status) {
        LambdaUpdateWrapper<OaSealApplication> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(OaSealApplication::getId, dto.getBusinessId())
                .eq(OaSealApplication::getInstanceId, dto.getProcessInstanceId())
                .set(OaSealApplication::getStatus, status)
                .set(OaSealApplication::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(OaSealApplication::getUpdateTime, LocalDateTime.now());

        int updated = sealApplicationMapper.update(null, wrapper);
        if (updated <= 0) {
            OaSealApplication application = sealApplicationMapper.selectById(dto.getBusinessId());
            if (application == null) {
                throw new IllegalStateException("未找到用印申请记录，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(application.getInstanceId())) {
                oaWorkflowBridgeService.matches(application.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "用印申请", dto.getBusinessId(), application.getInstanceId(), dto.getProcessInstanceId())) {
                return false;
            }
            throw new IllegalStateException("用印申请审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("用印申请审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
        return true;
    }

    private void traceApproval(ApprovalResultDTO dto, String eventType, String title) {
        OaSealApplication application = sealApplicationMapper.selectById(dto.getBusinessId());
        if (application == null || application.getContractId() == null) {
            return;
        }
        oaTraceEventService.record(application.getTenantId(), OaContractConstants.BUSINESS_TYPE_CONTRACT,
                application.getContractId(), OaContractConstants.BUSINESS_TYPE_SEAL, application.getId(),
                eventType, title, application.getApplicationNo(), dto.getApproverId(), dto.getApproverName(), null);
    }

    private void notifyKeeper(ApprovalResultDTO dto) {
        OaSealApplication application = sealApplicationMapper.selectById(dto.getBusinessId());
        if (application == null) {
            return;
        }
        OaSeal seal = sealMapper.selectById(application.getSealId());
        if (seal == null || seal.getKeeperId() == null) {
            return;
        }
        String content = "用印申请已审批通过，请处理借出：" + application.getApplicationNo() + " / " + application.getSealName();
        sysNoticeService.send(seal.getKeeperId(), "用印待借出处理", content, "2",
                null, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY);
    }
}
