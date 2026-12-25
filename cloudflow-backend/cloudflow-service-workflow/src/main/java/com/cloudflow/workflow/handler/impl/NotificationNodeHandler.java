package com.cloudflow.workflow.handler.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.handler.INodeHandler;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 通知节点处理器（100% 通过 WorkflowDirectoryService 解析同租户启用态接收人）。
 */
@Component
@RequiredArgsConstructor
public class NotificationNodeHandler implements INodeHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationNodeHandler.class);

    private final MessageSender sysNoticeService;
    private final WorkflowDirectoryService directoryService;

    @Override
    public String getNodeType() {
        return "NOTIFICATION";
    }

    @Override
    public boolean handle(WfNodeConfig node, WfProcessInstance instance, Map<String, Object> variables) {
        try {
            Map<String, Object> props = node.getProps();
            if (props == null) {
                return true;
            }
            String noticeTitle = String.valueOf(props.getOrDefault("notificationTitle", node.getTitle()));
            String noticeContent = String.valueOf(props.getOrDefault("notificationContent", "流程通知"));
            String noticeType = String.valueOf(props.getOrDefault("noticeType", "1"));
            String recipientType = String.valueOf(props.getOrDefault("recipientType", "INITIATOR"));

            if (variables != null) {
                for (Map.Entry<String, Object> entry : variables.entrySet()) {
                    String placeholder = "${" + entry.getKey() + "}";
                    if (noticeContent.contains(placeholder)) {
                        noticeContent = noticeContent.replace(placeholder, String.valueOf(entry.getValue()));
                    }
                }
            }

            List<Long> recipientIds = resolveRecipients(recipientType, props, instance);
            for (Long recipientId : recipientIds) {
                sysNoticeService.send(recipientId, noticeTitle, noticeContent, noticeType,
                        UserContext.getUserId(), UserContext.getUserName());
            }
            log.info("[NotificationNodeHandler] 通知发送完成, nodeKey={}, recipients={}", node.getId(), recipientIds.size());
        } catch (Exception e) {
            log.error("[NotificationNodeHandler] 通知节点执行失败, nodeKey={}: {}", node.getId(), e.getMessage(), e);
        }
        return true;
    }

    private List<Long> resolveRecipients(String recipientType, Map<String, Object> props, WfProcessInstance instance) {
        Set<Long> recipientIds = new LinkedHashSet<>();
        Long tenantId = instance.getTenantId();
        String normalizedType = recipientType == null ? "INITIATOR" : recipientType.trim().toUpperCase(Locale.ROOT);

        if ("INITIATOR".equals(normalizedType)) {
            if (instance.getStartUserId() != null) {
                DirectoryUserVO user = directoryService.getActiveUser(tenantId, instance.getStartUserId());
                if (user != null) {
                    recipientIds.add(user.getUserId());
                }
            }
        } else if ("ROLE".equals(normalizedType)) {
            String roleKey = props.get("recipientValue") != null ? String.valueOf(props.get("recipientValue")).trim() : "";
            if (StringUtils.hasText(roleKey)) {
                List<DirectoryUserVO> users = directoryService.listActiveUsersByRoles(
                        tenantId, null, Collections.singletonList(roleKey.toLowerCase(Locale.ROOT)), null);
                for (DirectoryUserVO u : users) {
                    recipientIds.add(u.getUserId());
                }
            }
        } else if ("USER".equals(normalizedType)) {
            String userIdStr = props.get("recipientValue") != null ? String.valueOf(props.get("recipientValue")).trim() : "";
            if (StringUtils.hasText(userIdStr)) {
                try {
                    DirectoryUserVO user = directoryService.getActiveUser(tenantId, Long.valueOf(userIdStr));
                    if (user != null) {
                        recipientIds.add(user.getUserId());
                    }
                } catch (NumberFormatException ignored) {
                    log.warn("[NotificationNodeHandler] 无效的用户ID: {}", userIdStr);
                }
            }
        } else if ("DEPT".equals(normalizedType)) {
            String deptIdStr = props.get("recipientValue") != null ? String.valueOf(props.get("recipientValue")).trim() : "";
            if (StringUtils.hasText(deptIdStr)) {
                try {
                    List<DirectoryUserVO> users = directoryService.listActiveUsersByDeptIds(
                            tenantId, Collections.singletonList(Long.valueOf(deptIdStr)));
                    for (DirectoryUserVO u : users) {
                        recipientIds.add(u.getUserId());
                    }
                } catch (NumberFormatException ignored) {
                    log.warn("[NotificationNodeHandler] 无效的部门ID: {}", deptIdStr);
                }
            }
        } else if ("ALL".equals(normalizedType)) {
            List<DirectoryUserVO> users = directoryService.listAllActiveTenantUsers(tenantId);
            for (DirectoryUserVO u : users) {
                recipientIds.add(u.getUserId());
            }
        }

        return new ArrayList<>(recipientIds);
    }
}
