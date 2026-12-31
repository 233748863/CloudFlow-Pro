package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.event.SystemNoticeCreatedEvent;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.workflow.config.NotificationWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 全站系统站内信实时 WebSocket 推送消费者（寄宿于 workflow WS 网关，严禁移除）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SystemNoticeCreatedEventConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final NotificationWebSocketHandler webSocketHandler;

    @Override
    public String eventType() {
        return "SYSTEM_NOTICE_CREATED";
    }

    @Override
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        SystemNoticeCreatedEvent event = objectMapper.readValue(envelope.getPayload(), SystemNoticeCreatedEvent.class);
        if (event.getRecipientId() == null || event.getNoticeId() == null) {
            return;
        }
        Map<String, Object> notice = new LinkedHashMap<>();
        notice.put("noticeId", event.getNoticeId());
        notice.put("noticeTitle", event.getTitle());
        notice.put("noticeContent", event.getContent());
        notice.put("noticeType", event.getType());
        notice.put("status", event.getStatus());
        notice.put("linkUrl", event.getLinkUrl());
        notice.put("senderId", event.getSenderId());
        notice.put("recipientId", event.getRecipientId());
        notice.put("createBy", event.getSenderName());
        notice.put("createTime", event.getCreateTime());

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("type", "NOTICE");
        message.put("data", notice);
        webSocketHandler.sendMessage(event.getRecipientId(), message);
    }
}
