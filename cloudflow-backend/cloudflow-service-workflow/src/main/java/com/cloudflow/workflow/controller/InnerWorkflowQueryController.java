package com.cloudflow.workflow.controller;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.workflow.domain.vo.InnerWorkflowQueryModels;
import com.cloudflow.workflow.mapper.InnerWorkflowQueryMapper;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工作流内部只读查询接口，供 HR / OA 等微服务核验流程定义、实例状态、任务归属与审批决策记录。
 */
@RestController
@RequestMapping("/inner/workflow/query")
@RequiredArgsConstructor
public class InnerWorkflowQueryController {

    private static final String ALLOWED_CALLERS =
            "${cloudflow.security.inner.workflow.query-callers:cloudflow-service-hr,cloudflow-service-oa,cloudflow-service-crm,cloudflow-auth}";

    private final InnerWorkflowQueryMapper queryMapper;

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @GetMapping("/definition/latest")
    public R<InnerWorkflowQueryModels.DefinitionVO> latestDefinition(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam("processKey") String processKey) {
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectLatestDefinition(resolvedTenant, processKey));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/instance")
    public R<InnerWorkflowQueryModels.InstanceVO> getInstance(@RequestBody InnerWorkflowQueryModels.InstanceCheckReq req) {
        if (req == null || req.getInstanceId() == null || req.getInstanceId().isBlank()) {
            return R.ok(null);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(queryMapper.selectInstance(req));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/instances/batch")
    public R<List<InnerWorkflowQueryModels.InstanceVO>> batchInstances(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestBody List<String> instanceIds) {
        if (instanceIds == null || instanceIds.isEmpty()) {
            return R.ok(Collections.emptyList());
        }
        Long resolvedTenant = tenantId != null ? tenantId : UserContext.getTenantId();
        return R.ok(queryMapper.selectInstancesByIds(resolvedTenant, instanceIds));
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/decision/matches")
    public R<Boolean> decisionMatches(@RequestBody InnerWorkflowQueryModels.DecisionCheckReq req) {
        if (req == null || req.getInstanceId() == null || req.getInstanceId().isBlank()) {
            return R.ok(Boolean.FALSE);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(queryMapper.countMatchingDecision(req) > 0);
    }

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/task/business")
    public R<InnerWorkflowQueryModels.TaskBusinessVO> findTaskBusiness(@RequestBody InnerWorkflowQueryModels.TaskBusinessReq req) {
        if (req == null || req.getTaskId() == null || req.getTaskId().isBlank()) {
            return R.ok(null);
        }
        if (req.getTenantId() == null) {
            req.setTenantId(UserContext.getTenantId());
        }
        return R.ok(queryMapper.findTaskBusiness(req));
    }
}
