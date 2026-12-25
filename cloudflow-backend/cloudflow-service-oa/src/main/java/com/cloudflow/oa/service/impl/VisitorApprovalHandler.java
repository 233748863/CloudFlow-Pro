package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.Visitor;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.VisitorMapper;
import com.cloudflow.oa.service.IVisitorService;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class VisitorApprovalHandler implements OaApprovalParticipant {

    private final IVisitorService visitorService;
    private final VisitorMapper visitorMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.VISITOR_APPROVAL;
    }

    @Override
    public String currentInstance(Long businessId) {
        Visitor visitor = visitorMapper.selectById(businessId);
        return visitor == null ? null : visitor.getProcessInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = visitorMapper.update(null, new LambdaUpdateWrapper<Visitor>()
                .eq(Visitor::getVisitorId, request.getBusinessId())
                .eq(Visitor::getProcessInstanceId, request.getReservation())
                .set(Visitor::getProcessInstanceId, instanceId)
                .set(Visitor::getUpdateBy, WorkflowCallbackConstants.WORKFLOW_UPDATE_BY)
                .set(Visitor::getUpdateTime, LocalDateTime.now()));
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        ensureInstanceReady(dto);
        visitorService.handleWorkflowResult(dto.getBusinessId(), dto.getProcessInstanceId(), true);
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        ensureInstanceReady(dto);
        visitorService.handleWorkflowResult(dto.getBusinessId(), dto.getProcessInstanceId(), false);
    }

    private void ensureInstanceReady(ApprovalResultDTO dto) {
        String currentInstanceId = currentInstance(dto.getBusinessId());
        if (OaWorkflowBridgeServiceImpl.isReservationToken(currentInstanceId)) {
            oaWorkflowBridgeService.matches(currentInstanceId, dto);
        }
    }
}
