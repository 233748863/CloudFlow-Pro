package com.cloudflow.workflow.service.integration;

import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.search.BusinessSearchGroup;
import com.cloudflow.common.core.search.BusinessSearchQuery;
import com.cloudflow.common.core.search.BusinessSearchRow;
import com.cloudflow.common.core.search.BusinessSearchType;
import com.cloudflow.common.security.search.BusinessSearchAccess;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.mapper.WorkflowIntegrationMapper;
import com.cloudflow.workflow.service.approval.AgentRuleService;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 全站业务搜索工作流实例适配服务。
 */
@Service
@RequiredArgsConstructor
public class WorkflowBusinessSearchService {

    private final WorkflowIntegrationMapper integrationMapper;
    private final WorkflowDirectoryService directoryService;
    private final AgentRuleService agentRuleService;

    public List<BusinessSearchGroup> search(BusinessSearchQuery query) {
        BusinessSearchAccess.requireContext();
        BusinessSearchType type = BusinessSearchType.WORKFLOW_INSTANCE;
        if (!BusinessSearchAccess.allowed(type)) {
            return List.of(BusinessSearchGroup.forbidden(type));
        }
        Long tenantId = UserContext.getTenantId();
        Long userId = UserContext.getUserId();
        boolean admin = directoryService.isAdmin(tenantId, userId);
        Set<String> agentInstances = new HashSet<>();
        if (!admin) {
            for (WfTask task : integrationMapper.selectSearchProxyTasks(tenantId, userId, query.pattern())) {
                if (agentRuleService.canRead(task, userId)) {
                    agentInstances.add(task.getInstanceId());
                }
            }
        }
        Page<BusinessSearchRow> page = new Page<BusinessSearchRow>(1, query.limitPerType() + 1, false)
                .addOrder(OrderItem.desc("id"));
        List<BusinessSearchRow> rows = integrationMapper.selectSearchInstances(
                page, tenantId, userId, query.pattern(), admin, agentInstances).getRecords();
        return List.of(BusinessSearchGroup.available(type, rows, query.limitPerType()));
    }
}
