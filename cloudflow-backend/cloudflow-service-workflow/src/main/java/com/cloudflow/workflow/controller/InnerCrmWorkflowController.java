package com.cloudflow.workflow.controller;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.domain.vo.crm.InnerCrmWfDefinitionVO;
import com.cloudflow.workflow.domain.vo.crm.InnerCrmWfHistoryVO;
import com.cloudflow.workflow.domain.vo.crm.InnerCrmWfInstanceVO;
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
 * 供 cloudflow-service-crm 调用的纯内部工作流查询接口（解耦 CRM 跨库直查 wf_* 表）。
 */
@RestController
@RequestMapping("/inner/workflow/crm")
@RequiredArgsConstructor
public class InnerCrmWorkflowController {

    private final InnerCrmWorkflowMapper innerCrmWorkflowMapper;

    @GetMapping("/definitions/by-key/{defKey}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmWfDefinitionVO> getDefinitionByKey(@PathVariable("defKey") String defKey) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(defKey)) {
            return R.ok(null);
        }
        InnerCrmWfDefinitionVO definition = innerCrmWorkflowMapper.selectLatestPublishedDefinitionByKey(
                tenantId, defKey.trim());
        return R.ok(definition);
    }

    @GetMapping("/definitions/{definitionId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmWfDefinitionVO> getDefinitionById(@PathVariable("definitionId") String definitionId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(definitionId)) {
            return R.ok(null);
        }
        InnerCrmWfDefinitionVO definition = innerCrmWorkflowMapper.selectDefinitionById(
                tenantId, definitionId.trim());
        return R.ok(definition);
    }

    @GetMapping("/instances/{instanceId}")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<InnerCrmWfInstanceVO> getInstanceById(@PathVariable("instanceId") String instanceId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(instanceId)) {
            return R.ok(null);
        }
        InnerCrmWfInstanceVO instance = innerCrmWorkflowMapper.selectInstanceById(
                tenantId, instanceId.trim());
        return R.ok(instance);
    }

    @GetMapping("/instances/{instanceId}/histories")
    @Inner(allowedServices = "cloudflow-service-crm")
    public R<List<InnerCrmWfHistoryVO>> getInstanceHistories(@PathVariable("instanceId") String instanceId) {
        Long tenantId = resolveTenantId();
        if (tenantId == null) {
            return R.fail("租户上下文缺失");
        }
        if (!StringUtils.hasText(instanceId)) {
            return R.ok(Collections.emptyList());
        }
        List<InnerCrmWfHistoryVO> histories = innerCrmWorkflowMapper.selectInstanceHistories(
                tenantId, instanceId.trim());
        return R.ok(histories != null ? histories : Collections.emptyList());
    }

    private Long resolveTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        return tenantId;
    }
}
