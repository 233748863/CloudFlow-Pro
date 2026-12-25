package com.cloudflow.hr.event.consumer;

import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.hr.domain.dto.HrWorkflowCancelPayload;
import com.cloudflow.hr.service.HrHSupport;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * HR 统一工作流作废事件消费者。
 */
@Component
@RequiredArgsConstructor
public class HrUnifiedWorkflowCancelConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final HrWorkflowBridgeService workflowBridgeService;

    @Override
    public String eventType() {
        return HrWorkflowBridgeService.CANCEL_EVENT_TYPE;
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        HrWorkflowCancelPayload payload = objectMapper.readValue(envelope.getPayload(), HrWorkflowCancelPayload.class);
        if (payload == null || !"cloudflow-hr".equals(envelope.getSourceModule())
                || !Objects.equals(envelope.getTenantId(), payload.getTenantId())
                || !Objects.equals(envelope.getSourceId(), payload.getBusinessId())) {
            throw new IllegalArgumentException("HR统一工作流作废事件来源或租户校验失败");
        }
        HrHSupport.runAsTenant(envelope.getTenantId(), () -> workflowBridgeService.executeCancel(payload));
    }
}
