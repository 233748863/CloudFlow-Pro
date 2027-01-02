package com.cloudflow.auth.automation.bridge;

import com.cloudflow.auth.automation.engine.AutoExecutionContext;
import com.cloudflow.auth.automation.engine.AutoExecutionEngine;
import com.cloudflow.auth.automation.entity.SysAutoRun;
import com.cloudflow.auth.webhook.service.WebhookDeliveryService;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventDispatcher;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 平台领域事件总桥接消费者：订阅全局 Outbox Redis Stream，
 * 自动将所有 OA / CRM / HR / Workflow 真实业务事件归一化后分发给无代码自动化引擎与出站 Webhook 投递队列。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformDomainEventBridgeConsumer implements BusinessEventConsumer {

    private final AutoExecutionEngine autoExecutionEngine;
    private final WebhookDeliveryService webhookDeliveryService;

    @Override
    public String eventType() {
        return BusinessEventDispatcher.WILDCARD_EVENT_TYPE;
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) {
        if (envelope == null || envelope.getTenantId() == null || envelope.getTenantId() <= 0) {
            return;
        }
        dispatch(envelope.getTenantId(), envelope.getEventType(), envelope.getEventId(), envelope.getPayload());
    }

    public DispatchSummary dispatch(Long tenantId, String rawEventType, String eventId, String payloadJson) {
        if (tenantId == null || tenantId <= 0 || rawEventType == null || rawEventType.isBlank()) {
            return new DispatchSummary("", 0, 0);
        }
        String canonical = DomainEventAliasResolver.resolveCanonical(rawEventType);
        String safePayload = (payloadJson == null || payloadJson.isBlank()) ? "{}" : payloadJson;
        int automationRuns = 0;
        int webhookMessages = 0;

        List<SysAutoRun> canonicalRuns = autoExecutionEngine.dispatchDomainEvent(
                tenantId, canonical, eventId, safePayload, AutoExecutionContext.root(), false, "event-bridge");
        automationRuns += canonicalRuns == null ? 0 : canonicalRuns.size();
        webhookMessages += webhookDeliveryService.enqueueDomainEvent(tenantId, canonical, eventId, safePayload);

        if (!canonical.equals(rawEventType.trim())) {
            List<SysAutoRun> rawRuns = autoExecutionEngine.dispatchDomainEvent(
                    tenantId, rawEventType.trim(), eventId, safePayload, AutoExecutionContext.root(), false, "event-bridge");
            automationRuns += rawRuns == null ? 0 : rawRuns.size();
            webhookMessages += webhookDeliveryService.enqueueDomainEvent(tenantId, rawEventType.trim(), eventId, safePayload);
        }

        if (automationRuns > 0 || webhookMessages > 0) {
            log.info("平台领域事件桥接已分发: tenantId={}, rawEvent={}, canonicalEvent={}, autoRuns={}, webhookEnqueued={}",
                    tenantId, rawEventType, canonical, automationRuns, webhookMessages);
        }
        return new DispatchSummary(canonical, automationRuns, webhookMessages);
    }

    public record DispatchSummary(String canonicalEventType, int automationRunCount, int webhookEnqueuedCount) {
    }
}
