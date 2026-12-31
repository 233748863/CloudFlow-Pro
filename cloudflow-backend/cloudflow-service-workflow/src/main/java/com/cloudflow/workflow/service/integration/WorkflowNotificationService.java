package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.message.api.MessageReceiver;
import com.cloudflow.common.message.api.MessageSendRequest;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.workflow.config.NotificationWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 工作流统一通知中枢：WebSocket 实时推流、站内信/邮件、企微/钉钉/飞书群机器人 Webhook 及企微交互卡片 6 态同步。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowNotificationService {

    public static final String WS_TOPIC_TASK_CHANGED = "WORKFLOW_TASK_CHANGED";
    public static final String EVENT_IM_CARD_SYNC = "WORKFLOW_IM_CARD_SYNC";

    private final NotificationWebSocketHandler webSocketHandler;
    private final WorkflowSecretVaultService secretVaultService;
    private final OutboxPublisher outboxPublisher;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private MessageSender messageSender;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    /**
     * 向指定用户推送前端待办/审批状态实时刷新事件（驱动审批中心、侧栏角标与综合工作台即时同步）。
     */
    public void pushTaskChangedWs(Collection<Long> userIds, String instanceId, String taskId,
                                  String action, String businessType, Long businessId) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("instanceId", instanceId);
        payload.put("taskId", taskId);
        payload.put("action", action);
        payload.put("businessType", businessType);
        payload.put("businessId", businessId);
        payload.put("timestamp", System.currentTimeMillis());
        for (Long uid : userIds) {
            if (uid != null) {
                webSocketHandler.sendTopicMessage(uid, WS_TOPIC_TASK_CHANGED, payload);
            }
        }
    }

    /**
     * 通过统一消息中心发送站内信/邮件（支持带 /workflow/task/{taskId} 深链）。
     */
    public void sendInAppNotification(Long tenantId, Collection<Long> userIds, String title,
                                      String content, MessageCategory category, String bizId,
                                      String linkUrl, List<MessageChannelType> channels) {
        if (messageSender == null || userIds == null || userIds.isEmpty()) {
            return;
        }
        List<MessageReceiver> receivers = new ArrayList<>();
        for (Long uid : userIds) {
            if (uid != null) {
                receivers.add(MessageReceiver.ofUser(uid));
            }
        }
        if (receivers.isEmpty()) {
            return;
        }
        List<MessageChannelType> targetChannels = (channels == null || channels.isEmpty())
                ? List.of(MessageChannelType.INTERNAL) : channels;
        try {
            MessageSendRequest request = MessageSendRequest.builder()
                    .templateCode("WF_NOTIFICATION_" + (category != null ? category.name() : "TODO"))
                    .channelTypes(targetChannels)
                    .receivers(receivers)
                    .category(category != null ? category : MessageCategory.TODO)
                    .bizType("WORKFLOW")
                    .bizId(bizId)
                    .linkUrl(linkUrl)
                    .title(title)
                    .content(content)
                    .params(Map.of("title", title != null ? title : "", "content", content != null ? content : ""))
                    .build();
            messageSender.send(request);
        } catch (Exception ex) {
            log.warn("[WorkflowNotify] 发送站内消息失败 bizId={} err={}", bizId, ex.getMessage());
        }
    }

    /**
     * 在当前事务内登记企微/钉钉/飞书交互卡片同步事件（覆盖创建/完成/转办/改派/代理变更/撤回终止 6 类触发）。
     */
    public void publishImCardSyncInTx(Long tenantId, String triggerType, String instanceId,
                                      String taskId, Collection<Long> affectedUserIds) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("tenantId", tenantId);
            body.put("triggerType", triggerType);
            body.put("instanceId", instanceId);
            body.put("taskId", taskId);
            body.put("affectedUserIds", affectedUserIds == null ? List.of() : new ArrayList<>(affectedUserIds));
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventId("imcard_" + UUID.randomUUID().toString().replace("-", ""))
                    .eventType(EVENT_IM_CARD_SYNC)
                    .sourceModule("cloudflow-workflow")
                    .sourceId(0L)
                    .tenantId(tenantId)
                    .payload(objectMapper.writeValueAsString(body))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception ex) {
            log.warn("[WorkflowNotify] 写入 IM 卡片同步 Outbox 失败 instanceId={} err={}", instanceId, ex.getMessage());
        }
    }

    /**
     * 异步推送企微 / 钉钉 / 飞书群机器人 Webhook（通过加密别名解析 URL，在事务和锁外执行）。
     */
    @Async("notificationExecutor")
    public void sendGroupRobotWebhookAsync(String botSecretAlias, String platform, String title, String markdown) {
        String webhookUrl = secretVaultService.resolveAlias(botSecretAlias);
        if (webhookUrl == null || webhookUrl.isBlank()) {
            log.warn("[GroupRobot] 未找到密钥别名对应的群机器人 Webhook: alias={}", botSecretAlias);
            return;
        }
        String normalizedPlatform = platform == null ? detectPlatform(webhookUrl) : platform.trim().toUpperCase(Locale.ROOT);
        try {
            Map<String, Object> payload = buildRobotPayload(normalizedPlatform, title, markdown);
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(webhookUrl.trim()))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 400) {
                log.warn("[GroupRobot] 推送失败 alias={} status={} body={}", botSecretAlias, response.statusCode(), response.body());
            }
        } catch (Exception ex) {
            log.warn("[GroupRobot] 推送异常 alias={} err={}", botSecretAlias, ex.getMessage());
        }
    }

    private String detectPlatform(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains("oapi.dingtalk.com")) {
            return "DINGTALK";
        }
        if (lower.contains("open.feishu.cn") || lower.contains("open.larksuite.com")) {
            return "FEISHU";
        }
        return "WECOM";
    }

    private Map<String, Object> buildRobotPayload(String platform, String title, String markdown) {
        String safeTitle = title != null && !title.isBlank() ? title : "流程审批通知";
        String safeBody = markdown != null ? markdown : safeTitle;
        if ("DINGTALK".equals(platform)) {
            return Map.of("msgtype", "markdown", "markdown", Map.of("title", safeTitle, "text", safeBody));
        }
        if ("FEISHU".equals(platform)) {
            return Map.of("msg_type", "interactive", "card", Map.of(
                    "header", Map.of("title", Map.of("tag", "plain_text", "content", safeTitle)),
                    "elements", List.of(Map.of("tag", "markdown", "content", safeBody))));
        }
        return Map.of("msgtype", "markdown", "markdown", Map.of("content", "### " + safeTitle + "\n" + safeBody));
    }
}
