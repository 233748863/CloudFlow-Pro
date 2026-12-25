package com.cloudflow.workflow.strategy.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.strategy.AssignUserStrategy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 指定多用户策略（校验租户 + status=0 + deleted=0）。
 */
@Component
@RequiredArgsConstructor
public class UsersAssignStrategy implements AssignUserStrategy {

    private static final Logger log = LoggerFactory.getLogger(UsersAssignStrategy.class);

    private final WorkflowDirectoryService directoryService;

    @Override
    public Long resolve(WfNodeConfig node, WfProcessInstance instance) {
        List<Long> ids = resolveMultiple(node, instance);
        return ids.isEmpty() ? null : ids.get(0);
    }

    @Override
    public List<Long> resolveMultiple(WfNodeConfig node, WfProcessInstance instance) {
        String value = node.getApproverValue();
        if (!StringUtils.hasText(value)) {
            return new ArrayList<>();
        }
        List<Long> rawIds = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                rawIds.add(Long.valueOf(part.trim()));
            } catch (NumberFormatException e) {
                log.warn("[UsersAssignStrategy] 无效的用户ID: {}", part);
            }
        }
        if (rawIds.isEmpty()) {
            return new ArrayList<>();
        }
        Long tenantId = instance != null && instance.getTenantId() != null ? instance.getTenantId() : UserContext.getTenantId();
        Set<Long> activeIds = directoryService.filterActiveUserIds(tenantId, rawIds);
        List<Long> ordered = new ArrayList<>();
        for (Long id : rawIds) {
            if (activeIds.contains(id) && !ordered.contains(id)) {
                ordered.add(id);
            }
        }
        return ordered;
    }

    @Override
    public boolean supports(String approverType) {
        return "USERS".equals(approverType) || "USER_LIST".equals(approverType);
    }

    @Override
    public String getDescription(String approverType, String approverValue) {
        if (!StringUtils.hasText(approverValue)) {
            return "指定多人";
        }
        try {
            List<Long> userIds = new ArrayList<>();
            for (String id : approverValue.split(",")) {
                try {
                    userIds.add(Long.valueOf(id.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
            if (!userIds.isEmpty()) {
                List<DirectoryUserVO> users = directoryService.listUsersByIds(UserContext.getTenantId(), userIds, true);
                if (!users.isEmpty()) {
                    return users.stream().map(DirectoryUserVO::displayName).collect(Collectors.joining(", "));
                }
            }
        } catch (Exception e) {
            log.warn("[UsersAssignStrategy] 查询用户失败: {}", e.getMessage());
        }
        return "指定多人";
    }
}
