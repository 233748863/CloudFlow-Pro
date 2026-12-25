package com.cloudflow.oa.event.consumer;

import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.oa.domain.dto.InternalWorkflowStartDTO;
import com.cloudflow.oa.domain.dto.OaApprovalRequest;
import com.cloudflow.oa.service.OaApprovalParticipant;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.impl.OaRecordSupport;
import com.cloudflow.oa.service.impl.OaWorkflowFailureHelper;
import com.cloudflow.oa.service.remote.RemoteWorkflowService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

/**
 * OA 统一工作流启动 Outbox 消费者（唯一轨道）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OaWorkflowStartEventConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final RemoteWorkflowService remoteWorkflowService;
    private final List<OaApprovalParticipant> participants;
    private final OaWorkflowFailureHelper workflowFailureHelper;

    @Override
    public String eventType() {
        return OaWorkflowBridgeService.START_EVENT_TYPE;
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        OaApprovalRequest request = objectMapper.readValue(envelope.getPayload(), OaApprovalRequest.class);
        OaRecordSupport.same(OaRecordSupport.tenantId(), request.getTenantId(), "审批租户不一致");

        OaApprovalParticipant participant = participants.stream()
                .filter(item -> item.getSupportedBusinessType().equals(request.getBusinessType()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("未注册的 OA 审批参与者: " + request.getBusinessType()));

        String currentInstance = participant.currentInstance(request.getBusinessId());
        if (!Objects.equals(request.getReservation(), currentInstance)) {
            log.info("跳过已变更或已撤回的审批启动事件: businessType={}, businessId={}, expected={}, current={}",
                    request.getBusinessType(), request.getBusinessId(), request.getReservation(), currentInstance);
            return;
        }

        InternalWorkflowStartDTO startRequest = new InternalWorkflowStartDTO();
        startRequest.setTenantId(request.getTenantId());
        startRequest.setProcessDefKey(request.getProcessKey());
        startRequest.setBusinessKey(buildBusinessKey(request));
        startRequest.setStartUserId(request.getStartUserId());
        startRequest.setStartUserName(request.getStartUserName());
        startRequest.setVariables(request.getVariables());

        try {
            R<ProcessStartResult> response = remoteWorkflowService.startProcessInternal(startRequest);
            if (response == null || !response.isSuccess() || response.getData() == null) {
                String msg = response == null ? "工作流服务无响应" : response.getMsg();
                throw new IllegalStateException("工作流启动失败: " + msg);
            }
            String instanceId = response.getData().requireInstanceId();
            participant.bindInstance(request, instanceId);
        } catch (Exception ex) {
            workflowFailureHelper.handleWorkflowStartFailure(
                    request.getBusinessType(),
                    request.getBusinessId(),
                    request.getBusinessNo(),
                    request.getStartUserName(),
                    request.getStartUserId(),
                    ex);
            throw ex;
        }
    }

    private String buildBusinessKey(OaApprovalRequest request) throws Exception {
        String raw = request.getBusinessType() + ":" + request.getBusinessId() + ":" + request.getReservation();
        if (raw.length() <= 64) {
            return raw;
        }
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest((request.getTenantId() + ":" + raw).getBytes(StandardCharsets.UTF_8));
        return "WF:" + Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }
}
