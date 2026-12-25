package com.cloudflow.workflow.strategy.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryRoleVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.strategy.AssignUserStrategy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 角色分配策略（100% 通过 WorkflowDirectoryService 批量解析，严格校验租户与启用态）。
 */
@Component
@RequiredArgsConstructor
public class RoleAssignStrategy implements AssignUserStrategy {

    private static final Logger log = LoggerFactory.getLogger(RoleAssignStrategy.class);

    private final WorkflowDirectoryService directoryService;

    @Override
    public Long resolve(WfNodeConfig node, WfProcessInstance instance) {
        List<Long> userIds = resolveMultiple(node, instance);
        return userIds.isEmpty() ? null : userIds.get(0);
    }

    @Override
    public List<Long> resolveMultiple(WfNodeConfig node, WfProcessInstance instance) {
        List<String> roleKeys = parseRoleKeys(node.getApproverValue());
        if (roleKeys.isEmpty()) {
            return new ArrayList<>();
        }
        Long tenantId = instance != null && instance.getTenantId() != null ? instance.getTenantId() : UserContext.getTenantId();
        List<String> normalizedKeys = roleKeys.stream()
                .map(k -> k.toLowerCase(Locale.ROOT))
                .distinct()
                .collect(Collectors.toList());
        List<DirectoryUserVO> users = directoryService.listActiveUsersByRoles(tenantId, null, normalizedKeys, null);
        Set<Long> userIds = new LinkedHashSet<>();
        for (DirectoryUserVO u : users) {
            if (u != null && u.getUserId() != null && u.isActive()) {
                userIds.add(u.getUserId());
            }
        }
        return new ArrayList<>(userIds);
    }

    @Override
    public boolean supports(String approverType) {
        return "ROLE".equals(approverType);
    }

    @Override
    public String getDescription(String approverType, String approverValue) {
        List<String> roleKeys = parseRoleKeys(approverValue);
        if (roleKeys.isEmpty()) {
            return "指定角色";
        }
        try {
            List<String> normalized = roleKeys.stream().map(k -> k.toLowerCase(Locale.ROOT)).distinct().toList();
            List<DirectoryRoleVO> roles = directoryService.listRoles(UserContext.getTenantId(), null, normalized, null);
            Map<String, String> nameMap = new LinkedHashMap<>();
            for (DirectoryRoleVO r : roles) {
                if (r.getRoleKey() != null) {
                    nameMap.put(r.getRoleKey().toLowerCase(Locale.ROOT), r.getRoleName());
                }
            }
            List<String> labels = new ArrayList<>(roleKeys.size());
            for (String key : roleKeys) {
                labels.add(nameMap.getOrDefault(key.toLowerCase(Locale.ROOT), key));
            }
            return String.join(" / ", labels);
        } catch (Exception e) {
            log.warn("[RoleAssignStrategy] 查询角色失败: {}", e.getMessage());
        }
        return "指定角色";
    }

    private List<String> parseRoleKeys(String approverValue) {
        if (!StringUtils.hasText(approverValue)) {
            return new ArrayList<>();
        }
        return Arrays.stream(approverValue.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }
}
