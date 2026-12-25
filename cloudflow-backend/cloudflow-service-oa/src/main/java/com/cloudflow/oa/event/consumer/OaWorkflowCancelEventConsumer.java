package com.cloudflow.oa.event.consumer;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.oa.domain.dto.BusinessProcessInvalidateDTO;
import com.cloudflow.oa.domain.dto.OaWorkflowCancelRequest;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.service.remote.RemoteWorkflowService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * OA 统一工作流作废 Outbox 消费者。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OaWorkflowCancelEventConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final RemoteWorkflowService remoteWorkflowService;

    @Override
    public String eventType() {
        return OaWorkflowBridgeService.CANCEL_EVENT_TYPE;
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        OaWorkflowCancelRequest request = objectMapper.readValue(envelope.getPayload(), OaWorkflowCancelRequest.class);
        BusinessProcessInvalidateDTO dto = new BusinessProcessInvalidateDTO();
        dto.setTenantId(request.getTenantId());
        dto.setProcessInstanceId(request.getInstanceId());
        dto.setBusinessType(request.getBusinessType());
        dto.setBusinessId(request.getBusinessId());
        dto.setReason(request.getReason());
        R<?> response = remoteWorkflowService.invalidateByBusiness(dto);
        if (response == null || !response.isSuccess()) {
            String msg = response == null ? "工作流服务无响应" : response.getMsg();
            log.warn("作废流程实例失败，将等待重试: businessType={}, businessId={}, msg={}",
                    request.getBusinessType(), request.getBusinessId(), msg);
            throw new IllegalStateException("作废流程实例失败: " + msg);
        }
    }
}
