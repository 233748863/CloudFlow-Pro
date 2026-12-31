package com.cloudflow.workflow.inner;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.workflow.domain.vo.inner.InnerContractModels;
import com.cloudflow.workflow.service.approval.ApprovalQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供 OA 综合工作台聚合待办摘要的内部接口。
 */
@RestController
@RequestMapping("/inner/workflow/workplace")
@RequiredArgsConstructor
public class InnerWorkplaceWorkflowController {

    private final ApprovalQueryService approvalQueryService;

    @GetMapping("/pending")
    @Inner
    public R<InnerContractModels.WorkplacePendingVO> getPendingSummary(
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "limit", defaultValue = "5") int limit) {
        Long effectiveUser = userId != null ? userId : UserContext.getUserId();
        return R.ok(approvalQueryService.getWorkplacePendingSummary(UserContext.getTenantId(), effectiveUser, limit));
    }
}
