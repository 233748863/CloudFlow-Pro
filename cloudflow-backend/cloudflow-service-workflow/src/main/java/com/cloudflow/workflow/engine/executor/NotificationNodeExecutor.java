package com.cloudflow.workflow.engine.executor;

import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 零代码多通道通知推送节点执行器（支持站内信、邮件、企微/钉钉/飞书群机器人 Webhook 加密别名播报）。
 */
@Component
@RequiredArgsConstructor
public class NotificationNodeExecutor implements NodeExecutor {

    private final SafeExpressionEvaluator expressionEvaluator;
    private final WorkflowNotificationService notificationService;

    @Override
    public NodeType supportedType() {
        return NodeType.NOTIFICATION;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        WfInstance instance = ctx.getInstance();
        Map<String, Object> vars = ctx.mergedVariables();
        String title = cfg.getTemplateTitle() != null && !cfg.getTemplateTitle().isBlank()
                ? expressionEvaluator.renderTemplate(cfg.getTemplateTitle(), vars)
                : ("流程通知：" + instance.getTitle());
        String content = cfg.getTemplateMarkdown() != null && !cfg.getTemplateMarkdown().isBlank()
                ? expressionEvaluator.renderTemplate(cfg.getTemplateMarkdown(), vars)
                : ("流程「" + instance.getTitle() + "」已流转至节点「" + node.getTitle() + "」");

        List<String> channels = cfg.getChannels() != null ? cfg.getChannels() : List.of("IN_APP");
        List<MessageChannelType> msgChannels = new ArrayList<>();
        if (channels.contains("IN_APP")) {
            msgChannels.add(MessageChannelType.INTERNAL);
        }
        if (channels.contains("EMAIL")) {
            msgChannels.add(MessageChannelType.EMAIL);
        }
        if (channels.contains("SMS")) {
            msgChannels.add(MessageChannelType.SMS);
        }
        if (!msgChannels.isEmpty()) {
            Set<Long> receivers = new LinkedHashSet<>();
            if (cfg.getNotifyUserIds() != null) {
                receivers.addAll(cfg.getNotifyUserIds());
            }
            if (receivers.isEmpty() && instance.getStartUserId() != null) {
                receivers.add(instance.getStartUserId());
            }
            notificationService.sendInAppNotification(
                    instance.getTenantId(), receivers, title, content,
                    MessageCategory.BIZ_REMINDER, instance.getInstanceId(),
                    "/workflow/tasks?instanceId=" + instance.getInstanceId(), msgChannels);
        }

        if ((channels.contains("IM_BOT") || channels.contains("BOT_WEBHOOK"))
                && cfg.getBotSecretAlias() != null && !cfg.getBotSecretAlias().isBlank()) {
            String alias = cfg.getBotSecretAlias();
            String platform = cfg.getBotPlatform();
            Runnable robotSend = () -> notificationService.sendGroupRobotWebhookAsync(alias, platform, title, content);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        robotSend.run();
                    }
                });
            } else {
                robotSend.run();
            }
        }
        return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
    }
}
