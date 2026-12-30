package com.cloudflow.oa.service.impl;

import com.cloudflow.common.workflow.callback.config.WorkflowCallbackConstants;
import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.common.workflow.callback.util.WorkflowCallbackInstanceGuard;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.KnowledgeDocument;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.mapper.KnowledgeDocumentMapper;
import com.cloudflow.oa.service.IKnowledgeVersionService;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeApprovalHandler implements OaApprovalParticipant {

    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final IKnowledgeVersionService knowledgeVersionService;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;

    @Override
    public String getSupportedBusinessType() {
        return OaBusinessTypes.KNOWLEDGE_DOCUMENT;
    }

    @Override
    public String currentInstance(Long businessId) {
        KnowledgeDocument document = knowledgeDocumentMapper.selectById(businessId);
        return document == null ? null : document.getInstanceId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindInstance(OaApprovalRequest request, String instanceId) {
        int updated = knowledgeDocumentMapper.bindInstance(
                request.getBusinessId(),
                request.getReservation(),
                instanceId,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        if (updated > 0) {
            oaWorkflowBridgeService.recordBinding(request, instanceId);
        }
    }

    @Override
    public void handleApproved(ApprovalResultDTO dto) {
        LocalDateTime now = LocalDateTime.now();
        int updated = knowledgeDocumentMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                "PUBLISHED",
                now,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                now);
        if (!checkUpdated(dto, updated, "PUBLISHED")) {
            return;
        }

        // OA-P0-1 发布即生成版本快照
        try {
            KnowledgeDocument document = knowledgeDocumentMapper.selectById(dto.getBusinessId());
            if (document != null) {
                knowledgeVersionService.snapshot(document, "审批通过发布");
            }
        } catch (Exception e) {
            log.warn("知识库版本快照生成失败(发布回写已成功): businessId={}, err={}",
                    dto.getBusinessId(), e.getMessage());
        }
    }

    @Override
    public void handleRejected(ApprovalResultDTO dto) {
        int updated = knowledgeDocumentMapper.updateStatusByInstance(
                dto.getBusinessId(),
                dto.getProcessInstanceId(),
                "REJECTED",
                null,
                WorkflowCallbackConstants.WORKFLOW_UPDATE_BY,
                LocalDateTime.now());
        checkUpdated(dto, updated, "REJECTED");
    }

    private boolean checkUpdated(ApprovalResultDTO dto,
                                 int updated,
                                 String status) {
        if (updated <= 0) {
            KnowledgeDocument document = knowledgeDocumentMapper.selectById(dto.getBusinessId());
            if (document == null) {
                throw new IllegalStateException("未找到知识库文档，businessId=" + dto.getBusinessId());
            }
            if (OaWorkflowBridgeServiceImpl.isReservationToken(document.getInstanceId())) {
                oaWorkflowBridgeService.matches(document.getInstanceId(), dto);
            }
            if (WorkflowCallbackInstanceGuard.shouldSkipStaleCallback(
                    "知识库文档", dto.getBusinessId(), document.getInstanceId(), dto.getProcessInstanceId())) {
                return false;
            }
            throw new IllegalStateException("知识库文档审批结果回写失败，businessId=" + dto.getBusinessId());
        }
        log.info("知识库发布审批结果已回写: businessId={}, status={}, instanceId={}",
                dto.getBusinessId(), status, dto.getProcessInstanceId());
        return true;
    }
}
