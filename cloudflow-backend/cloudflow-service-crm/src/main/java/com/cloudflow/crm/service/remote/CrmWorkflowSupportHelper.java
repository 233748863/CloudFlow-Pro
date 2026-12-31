package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.crm.exception.CrmBusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CRM 调用 Workflow 内部接口的强类型适配器，彻底替代跨库直查 wf_* 表。
 */
@Service
@RequiredArgsConstructor
public class CrmWorkflowSupportHelper {

    private final RemoteWorkflowCrmClient workflowClient;

    public RemoteWorkflowCrmClient.DefinitionInfo getLatestDefinitionByKey(String defKey) {
        R<RemoteWorkflowCrmClient.DefinitionInfo> res = workflowClient.getLatestDefinitionByKey(defKey);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("工作流定义服务暂时不可用");
        }
        return res.getData();
    }

    public RemoteWorkflowCrmClient.DefinitionInfo getDefinition(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return null;
        }
        R<RemoteWorkflowCrmClient.DefinitionInfo> res = workflowClient.getDefinition(definitionId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("工作流定义服务暂时不可用");
        }
        return res.getData();
    }

    public RemoteWorkflowCrmClient.InstanceInfo getInstance(String instanceId) {
        if (instanceId == null || instanceId.isBlank()) {
            return null;
        }
        R<RemoteWorkflowCrmClient.InstanceInfo> res = workflowClient.getInstance(instanceId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("工作流实例服务暂时不可用");
        }
        return res.getData();
    }

    public List<RemoteWorkflowCrmClient.HistoryInfo> listHistories(String instanceId) {
        if (instanceId == null || instanceId.isBlank()) {
            return List.of();
        }
        R<List<RemoteWorkflowCrmClient.HistoryInfo>> res = workflowClient.listHistories(instanceId);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("工作流审批历史服务暂时不可用");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public void invalidateBusiness(String businessKey, String reason) {
        RemoteWorkflowCrmClient.BusinessInvalidateRequest req = new RemoteWorkflowCrmClient.BusinessInvalidateRequest();
        req.setTenantId(UserContext.getTenantId());
        req.setBusinessKey(businessKey);
        req.setReason(reason);
        if (businessKey != null && businessKey.contains(":")) {
            int idx = businessKey.indexOf(':');
            req.setBusinessType(businessKey.substring(0, idx));
            String rawId = businessKey.substring(idx + 1);
            if (rawId.matches("\\d+")) {
                req.setBusinessId(Long.valueOf(rawId));
            }
        }
        R<Void> res = workflowClient.invalidateBusiness(req);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("工作流作废接口暂时不可用: " + (res != null ? res.getMsg() : "null"));
        }
    }
}
