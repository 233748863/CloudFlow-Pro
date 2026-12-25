package com.cloudflow.hr.event.consumer;

import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.hr.domain.dto.OaBusinessTripSyncPayload;
import com.cloudflow.hr.service.HrBusinessTripSyncService;
import com.cloudflow.hr.service.HrHSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 监听 OA 出差取消事件，自动回滚 HR 考勤出差状态并重算。
 */
@Component
@RequiredArgsConstructor
public class OaBusinessTripCancelledConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final HrBusinessTripSyncService businessTripSyncService;

    @Override
    public String eventType() {
        return HrBusinessTripSyncService.EVENT_TRIP_CANCELLED;
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        OaBusinessTripSyncPayload payload = objectMapper.readValue(envelope.getPayload(), OaBusinessTripSyncPayload.class);
        if (payload == null || !"cloudflow-oa".equals(envelope.getSourceModule())
                || !Objects.equals(envelope.getTenantId(), payload.getTenantId())) {
            throw new IllegalArgumentException("OA出差取消事件来源或租户不匹配");
        }
        HrHSupport.runAsTenant(envelope.getTenantId(), () -> businessTripSyncService.onTripCancelled(payload));
    }
}
