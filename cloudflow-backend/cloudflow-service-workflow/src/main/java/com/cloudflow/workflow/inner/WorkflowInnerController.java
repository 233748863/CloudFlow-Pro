package com.cloudflow.workflow.inner;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.workflow.domain.dto.inner.BusinessProcessInvalidateReq;
import com.cloudflow.workflow.domain.dto.inner.InternalProcessStartReq;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.LegacyStartReq;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ActionResultVO;
import com.cloudflow.workflow.service.launch.ProcessStarterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨微服务内部流程发起与业务撤单作废统一控制器。
 */
@RestController
@RequiredArgsConstructor
public class WorkflowInnerController {

    private static final String INTERNAL_START_CALLERS =
            "${cloudflow.security.inner.workflow.start-callers:cloudflow-service-oa,cloudflow-service-hr,cloudflow-service-crm,cloudflow-auth}";
    private static final String INTERNAL_BUSINESS_INVALIDATE_CALLERS =
            "${cloudflow.security.inner.workflow.business-invalidate-callers:cloudflow-service-hr,cloudflow-service-oa,cloudflow-service-crm}";

    private final ProcessStarterService starterService;

    @Inner(allowedServices = {INTERNAL_START_CALLERS})
    @RepeatSubmit
    @PostMapping("/inner/workflow/process/start")
    public R<ProcessStartResult> startProcess(@RequestBody InternalProcessStartReq req) {
        if (req == null || req.getTenantId() == null) {
            return R.fail("tenantId不能为空");
        }
        return TenantBroker.applyAs(req.getTenantId(), tid -> R.ok(starterService.startInternal(req)));
    }

    @Inner(allowedServices = {INTERNAL_BUSINESS_INVALIDATE_CALLERS})
    @RepeatSubmit
    @PostMapping("/inner/workflow/process/invalidate-by-business")
    public R<ActionResultVO> invalidateByBusiness(@RequestBody BusinessProcessInvalidateReq req) {
        if (req == null || req.getTenantId() == null) {
            return R.fail("tenantId不能为空");
        }
        return TenantBroker.applyAs(req.getTenantId(), tid -> R.ok(starterService.invalidateByBusiness(req)));
    }

    /**
     * 兼容历史 CRM/OA 补偿重试队列可能残留的 /wf/start 调用。
     */
    @Inner(allowedServices = {INTERNAL_START_CALLERS})
    @RepeatSubmit
    @PostMapping("/wf/start")
    public R<ProcessStartResult> legacyStartCompat(@RequestBody LegacyStartReq req) {
        if (req == null) {
            return R.fail("启动参数不能为空");
        }
        Long tenantId = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        InternalProcessStartReq internal = new InternalProcessStartReq();
        internal.setTenantId(tenantId);
        internal.setProcessDefKey(req.getProcessDefKey() != null ? req.getProcessDefKey() : req.getProcessKey());
        internal.setBusinessKey(req.getBusinessKey());
        internal.setStartUserId(req.getStartUserId() != null ? req.getStartUserId() : UserContext.getUserId());
        internal.setStartUserName(req.getStartUserName());
        internal.setVariables(req.getVariables());
        internal.setNodeAssignees(req.getNodeAssignees());
        return TenantBroker.applyAs(tenantId, tid -> R.ok(starterService.startInternal(internal)));
    }
}
