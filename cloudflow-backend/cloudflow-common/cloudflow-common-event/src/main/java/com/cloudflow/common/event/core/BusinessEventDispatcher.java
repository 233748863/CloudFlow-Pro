package com.cloudflow.common.event.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 事件分发器（支持精确事件类型匹配与 "*" 平台级通配订阅）。
 */
public class BusinessEventDispatcher {

    public static final String WILDCARD_EVENT_TYPE = "*";

    private final Map<String, List<BusinessEventConsumer>> consumersByType;
    private final List<BusinessEventConsumer> wildcardConsumers;

    public BusinessEventDispatcher(List<BusinessEventConsumer> consumers) {
        Map<String, List<BusinessEventConsumer>> grouped = new HashMap<>();
        List<BusinessEventConsumer> wildcards = new ArrayList<>();
        if (consumers != null) {
            for (BusinessEventConsumer consumer : consumers) {
                if (consumer == null || consumer.eventType() == null || consumer.eventType().isBlank()) {
                    continue;
                }
                String type = consumer.eventType().trim();
                if (WILDCARD_EVENT_TYPE.equals(type)) {
                    wildcards.add(consumer);
                } else {
                    grouped.computeIfAbsent(type, k -> new ArrayList<>()).add(consumer);
                }
            }
        }
        this.consumersByType = Map.copyOf(grouped);
        this.wildcardConsumers = List.copyOf(wildcards);
    }

    public boolean dispatch(BusinessEventEnvelope envelope) throws Exception {
        if (envelope == null) {
            return false;
        }
        boolean handled = false;
        List<BusinessEventConsumer> exact = consumersByType.get(envelope.getEventType());
        if (exact != null) {
            for (BusinessEventConsumer consumer : exact) {
                consumer.consume(envelope);
                handled = true;
            }
        }
        for (BusinessEventConsumer wildcard : wildcardConsumers) {
            wildcard.consume(envelope);
            handled = true;
        }
        return handled;
    }

    public boolean supports(String eventType) {
        return !wildcardConsumers.isEmpty() || (eventType != null && consumersByType.containsKey(eventType));
    }
}
