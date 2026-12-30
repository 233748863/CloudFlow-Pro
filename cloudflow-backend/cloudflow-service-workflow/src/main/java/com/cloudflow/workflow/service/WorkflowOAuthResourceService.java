package com.cloudflow.workflow.service;

import com.cloudflow.common.security.oauth2.OAuthResources;
import com.cloudflow.workflow.domain.WfProcessInstance;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 第三方 OAuth2 受限读取流程实例视图的服务实现。
 */
@Service
@RequiredArgsConstructor
public class WorkflowOAuthResourceService {

    private final IWfInstanceService instances;
    private final WorkflowFormAccessService forms;

    public OAuthResources.Instance readInstance(String instanceId) {
        WfProcessInstance instance = instances.getProcessInstance(instanceId);
        WorkflowFormAccessService.ReadContext context = forms.instance(instance.getInstanceId(), null);
        Map<String, Object> visible = context.form() == null
                ? Map.of()
                : forms.projection(context, context.rawValues()).values();
        return new OAuthResources.Instance(
                instance.getInstanceId(),
                instance.getProcessNo(),
                instance.getTitle(),
                instance.getStatus(),
                instance.getStartTime(),
                instance.getEndTime(),
                context.form() == null ? "UNDECLARED" : "DECLARED",
                visible);
    }
}
