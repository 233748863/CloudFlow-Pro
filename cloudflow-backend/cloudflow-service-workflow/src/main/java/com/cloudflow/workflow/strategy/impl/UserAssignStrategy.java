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
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 指定单个用户策略（校验租户 + status=0 + deleted=0）。
 */
@Component
@RequiredArgsConstructor
public class UserAssignStrategy implements AssignUserStrategy {

    private static final Logger log = LoggerFactory.getLogger(UserAssignStrategy.class);

    private final WorkflowDirectoryService directoryService;

    @Override
    public Long resolve(WfNodeConfig node, WfProcessInstance instance) {
        List<Long> active = resolveMultiple(node, instance);
        return active.isEmpty() ? null : active.get(0);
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
                log.warn("[UserAssignStrategy] 无效的用户ID: {}", part);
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
        return "USER".equals(approverType);
    }

    @Override
    public String getDescription(String approverType, String approverValue) {
        if (!StringUtils.hasText(approverValue)) {
            return "指定用户";
        }
        try {
            DirectoryUserVO user = directoryService.getUser(UserContext.getTenantId(), Long.valueOf(approverValue.trim()), true);
            if (user != null) {
                return user.displayName();
            }
        } catch (Exception e) {
            log.warn("[UserAssignStrategy] 查询用户失败: {}", e.getMessage());
        }
        return "指定用户";
    }
}
