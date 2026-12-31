package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.ProcessStartResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.DraftSaveReq;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.LaunchSubmitReq;
import com.cloudflow.workflow.domain.dto.launch.LaunchDtos.RoutePreviewReq;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.DraftDetailVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.LaunchCatalogVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.LaunchWorkspaceVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.RoutePreviewVO;
import com.cloudflow.workflow.service.launch.LaunchCatalogService;
import com.cloudflow.workflow.service.launch.LaunchDraftService;
import com.cloudflow.workflow.service.launch.ProcessStarterService;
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
 * 发起申请大厅、实时审批路径预演与草稿箱 REST v2 控制器。
 */
@RestController
@RequestMapping("/v2/launch")
@RequiredArgsConstructor
public class LaunchController {

    private final LaunchCatalogService catalogService;
    private final LaunchDraftService draftService;
    private final ProcessStarterService starterService;

    @GetMapping("/catalog")
    @SaCheckPermission("workflow:process:start")
    public R<LaunchCatalogVO> catalog() {
        return R.ok(catalogService.getCatalog(UserContext.getTenantId(), UserContext.getUserId()));
    }

    @PostMapping("/favorites/{definitionId}")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    public R<Boolean> toggleFavorite(@PathVariable("definitionId") String definitionId) {
        return R.ok(catalogService.toggleFavorite(UserContext.getTenantId(), UserContext.getUserId(), definitionId));
    }

    @GetMapping("/workspace/{definitionId}")
    @SaCheckPermission("workflow:process:start")
    public R<LaunchWorkspaceVO> workspace(@PathVariable("definitionId") String definitionId,
                                          @RequestParam(value = "draftId", required = false) String draftId) {
        return R.ok(starterService.loadLaunchWorkspace(
                UserContext.getTenantId(), UserContext.getUserId(), definitionId, draftId));
    }

    @PostMapping("/preview-route")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit.Disabled
    public R<RoutePreviewVO> previewRoute(@RequestBody RoutePreviewReq req) {
        return R.ok(starterService.previewRoute(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @PostMapping("/submit")
    @SaCheckPermission("workflow:process:start")
    @RepeatSubmit
    @SysLog("发起流程申请")
    public R<ProcessStartResult> submit(@RequestBody LaunchSubmitReq req) {
        return R.ok(starterService.submitExternal(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @PostMapping("/drafts")
    @SaCheckPermission("workflow:draft:manage")
    @RepeatSubmit.Disabled
    public R<DraftDetailVO> saveDraft(@RequestBody DraftSaveReq req) {
        return R.ok(draftService.saveDraft(UserContext.getTenantId(), UserContext.getUserId(), req));
    }

    @DeleteMapping("/drafts/{draftId}")
    @SaCheckPermission("workflow:draft:manage")
    @SysLog("删除发起草稿")
    public R<Void> deleteDraft(@PathVariable("draftId") String draftId) {
        draftService.deleteDraft(UserContext.getTenantId(), UserContext.getUserId(), draftId);
        return R.ok();
    }
}
