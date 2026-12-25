package com.cloudflow.workflow.controller;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.workflow.domain.vo.approval.WfWorkplacePendingVO;
import com.cloudflow.workflow.service.ApprovalWorkspaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供 OA 综合工作台聚合待办摘要的内部接口（严格遵循微服务数据库隔离红线）
 */
@RestController
@RequestMapping("/inner/workflow/workplace")
@RequiredArgsConstructor
public class InnerWorkplaceWorkflowController {

    private final ApprovalWorkspaceService approvalWorkspaceService;

    @GetMapping("/pending")
    @Inner
    public R<WfWorkplacePendingVO> getPendingSummary(
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "limit", defaultValue = "5") int limit) {
        return R.ok(approvalWorkspaceService.getWorkplacePendingSummary(userId, limit));
    }
}
