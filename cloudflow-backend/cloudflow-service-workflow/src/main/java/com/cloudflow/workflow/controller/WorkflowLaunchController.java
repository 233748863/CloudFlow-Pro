package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.DraftSaveRequest;
import com.cloudflow.workflow.domain.dto.launch.WorkflowStartCmdDTO;
import com.cloudflow.workflow.domain.vo.DraftSaveResult;
import com.cloudflow.workflow.domain.vo.launch.WorkflowLaunchCatalogVO;
import com.cloudflow.workflow.domain.vo.launch.WorkflowLaunchWorkspaceVO;
import com.cloudflow.workflow.service.WorkflowLaunchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 发起流程目录与工作台单接口聚合控制器（BFF 2）。
 */
@RestController
@RequestMapping("/launch-views")
@RequiredArgsConstructor
public class WorkflowLaunchController {

    private final WorkflowLaunchService launchService;

    @GetMapping("/catalog")
    @SaCheckPermission("workflow:process:start")
    public R<WorkflowLaunchCatalogVO> catalog(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId) {
        return R.ok(launchService.getCatalog(keyword, categoryId));
    }

    @GetMapping("/{definitionId}")
    @SaCheckPermission("workflow:process:start")
    public R<WorkflowLaunchWorkspaceVO> workspace(
            @PathVariable("definitionId") String definitionId,
            @RequestParam(required = false) String draftId) {
        return R.ok(launchService.getLaunchWorkspace(definitionId, draftId));
    }

    @PostMapping("/start")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    @SysLog(value = "发起流程工作台提交", logParams = false)
    public R<ProcessStartResult> start(@RequestBody WorkflowStartCmdDTO cmd) {
        return launchService.start(cmd);
    }

    @PostMapping("/drafts")
    @SaCheckPermission("workflow:draft:save")
    @RepeatSubmit
    @SysLog(value = "发起流程工作台保存草稿", logParams = false)
    public R<DraftSaveResult> saveDraft(@RequestBody DraftSaveRequest request) {
        return R.ok(launchService.saveDraft(request));
    }

    @DeleteMapping("/drafts/{draftId}")
    @SaCheckPermission("workflow:draft:remove")
    @RepeatSubmit
    @SysLog(value = "发起流程工作台删除草稿", logParams = false)
    public R<Void> removeDraft(@PathVariable("draftId") String draftId,
                               @RequestParam Integer expectedVersion) {
        launchService.removeDraft(draftId, expectedVersion);
        return R.ok();
    }
}
