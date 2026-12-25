package com.cloudflow.workflow.handler.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.enums.WfTaskStatus;
import com.cloudflow.workflow.domain.enums.WfTaskType;
import com.cloudflow.workflow.handler.INodeHandler;
import com.cloudflow.workflow.service.TaskSemanticContext;
import com.cloudflow.workflow.service.WorkflowAgentService;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.service.WorkflowHParticipantPolicy;
import com.cloudflow.workflow.strategy.AssignUserStrategyFactory;
import com.cloudflow.workflow.strategy.AssigneeResolutionException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 人工任务节点处理器。
 * 严格按节点 emptyAssigneePolicy 处理空审批人（AUTO_PASS / TO_ADMIN / ERROR），禁止兜底硬塞给 1L 超级管理员。
 */
@Component
@RequiredArgsConstructor
public class ManualNodeHandler implements INodeHandler {

    private static final Logger log = LoggerFactory.getLogger(ManualNodeHandler.class);

    private final MessageSender sysNoticeService;
    private final AssignUserStrategyFactory assignUserStrategyFactory;
    private final WorkflowHParticipantPolicy hParticipantPolicy;
    private final WorkflowAgentService agents;
    private final WorkflowDirectoryService directoryService;

    @Override
    public String getNodeType() {
        return "MANUAL";
    }

    @Override
    public boolean handle(WfNodeConfig node, WfProcessInstance instance, Map<String, Object> variables) {
        log.info("[ManualNodeHandler] 执行人工任务节点, nodeKey={}, instanceId={}", node.getId(), instance.getInstanceId());

        Long assigneeId = assignUserStrategyFactory.resolve(node, instance);
        if (assigneeId == null) {
            String policy = resolveEmptyAssigneePolicy(node);
            if ("AUTO_PASS".equals(policy)) {
                log.info("[ManualNodeHandler] 人工节点无可用处理人，按 AUTO_PASS 自动跳过: nodeKey={}", node.getId());
                return true;
            }
            if ("TO_ADMIN".equals(policy)) {
                List<Long> admins = directoryService.listActiveAdminUserIds(instance.getTenantId());
                if (admins.isEmpty()) {
                    throw new AssigneeResolutionException("人工任务节点 [" + node.getTitle() + "] 无可用处理人，且当前租户未配置启用中的流程管理员");
                }
                assigneeId = admins.get(0);
            } else {
                throw new AssigneeResolutionException("人工任务节点 [" + node.getTitle() + "] 未能解析到有效处理人，请检查节点配置");
            }
        }
        hParticipantPolicy.assertAssignees(instance, node, Collections.singletonList(assigneeId));

        Map<String, Object> props = node.getProps();
        String taskDescription = null;
        String priority = "NORMAL";
        if (props != null) {
            Object rawDesc = props.get("taskDescription");
            taskDescription = rawDesc != null ? String.valueOf(rawDesc) : null;
            Object configPriority = props.get("priority");
            if (configPriority != null) {
                priority = normalizePriority(String.valueOf(configPriority));
            }
        }

        WfTask task = new WfTask();
        task.setTaskType(TaskSemanticContext.resolve(WfTaskType.MANUAL.name()));
        task.setTaskKind("NORMAL");
        task.setTaskId(UUID.randomUUID().toString());
        task.setInstanceId(instance.getInstanceId());
        task.setTenantId(instance.getTenantId());
        task.setNodeName(node.getTitle());
        task.setNodeKey(node.getId());
        task.setAssignee(assigneeId);
        task.setAssigneeName(directoryService.resolveUserDisplayName(instance.getTenantId(), assigneeId));
        task.setStatus(WfTaskStatus.TODO.getCode());
        task.setPriority(priority);
        task.setCreateTime(LocalDateTime.now());
        hParticipantPolicy.assertTaskAssignment(task, task.getAssignee());
        agents.createTask(task);

        String noticeContent = "您有一个新的人工任务: " + node.getTitle() + " (流程: " + instance.getTitle() + ")";
        if (taskDescription != null && !taskDescription.isEmpty()) {
            noticeContent += "\n任务说明: " + taskDescription;
        }
        sysNoticeService.send(assigneeId, "人工任务通知", noticeContent,
                "1", UserContext.getUserId(), UserContext.getUserName());
        return false;
    }

    private String resolveEmptyAssigneePolicy(WfNodeConfig node) {
        if (node.getProps() != null && node.getProps().get("emptyAssigneePolicy") != null) {
            return String.valueOf(node.getProps().get("emptyAssigneePolicy")).trim().toUpperCase(Locale.ROOT);
        }
        return "ERROR";
    }

    private String normalizePriority(String rawPriority) {
        if (rawPriority == null) {
            return "NORMAL";
        }
        String value = rawPriority.trim().toUpperCase(Locale.ROOT);
        if ("MEDIUM".equals(value)) {
            return "NORMAL";
        }
        if ("LOW".equals(value) || "NORMAL".equals(value) || "HIGH".equals(value) || "URGENT".equals(value)) {
            return value;
        }
        return "NORMAL";
    }
}
