package com.cloudflow.workflow.inner;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.domain.vo.inner.InnerContractModels;
import com.cloudflow.workflow.mapper.InnerCrmWorkflowMapper;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供 cloudflow-service-crm 调用的内部工作流查询接口。
 */
@RestController
@RequestMapping("/inner/workflow/crm")
@RequiredArgsConstructor
public class InnerCrmWorkflowController {

    private final InnerCrmWorkflowMapper crmWorkflowMapper;

    @GetMapping("/definitions/by-key/{defKey}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerContractModels.CrmDefinitionVO> getDefinitionByKey(@PathVariable("defKey") String defKey) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(defKey)) {
            return R.ok(null);
        }
        return R.ok(crmWorkflowMapper.selectLatestPublishedDefinitionByKey(tenantId, defKey.trim()));
    }

    @GetMapping("/definitions/{definitionId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerContractModels.CrmDefinitionVO> getDefinitionById(@PathVariable("definitionId") String definitionId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(definitionId)) {
            return R.ok(null);
        }
        return R.ok(crmWorkflowMapper.selectDefinitionById(tenantId, definitionId.trim()));
    }

    @GetMapping("/instances/{instanceId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerContractModels.CrmInstanceVO> getInstanceById(@PathVariable("instanceId") String instanceId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(instanceId)) {
            return R.ok(null);
        }
        return R.ok(crmWorkflowMapper.selectInstanceById(tenantId, instanceId.trim()));
    }

    @GetMapping("/instances/{instanceId}/histories")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerContractModels.CrmHistoryVO>> getInstanceHistories(@PathVariable("instanceId") String instanceId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(instanceId)) {
            return R.ok(Collections.emptyList());
        }
        List<InnerContractModels.CrmHistoryVO> list = crmWorkflowMapper.selectInstanceHistories(tenantId, instanceId.trim());
        return R.ok(list != null ? list : Collections.emptyList());
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        return tenantId != null ? tenantId : UserContext.getTenantId();
    }
}
