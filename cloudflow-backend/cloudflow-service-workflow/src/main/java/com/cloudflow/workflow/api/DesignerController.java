package com.cloudflow.workflow.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.DesignerPublishReq;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.DesignerSaveReq;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.SimulateReq;
import com.cloudflow.workflow.domain.dto.designer.DesignerDtos.ValidateGraphReq;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.DesignerLoadVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.PublishResultVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.SimulationResultVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.ValidationResultVO;
import com.cloudflow.workflow.service.definition.DesignerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程设计器 REST v2 控制器（一体化加载、原子保存、静态拓扑预检、纯内存试跑与发布）。
 */
@RestController
@RequestMapping("/v2/designer")
@RequiredArgsConstructor
public class DesignerController {

    private final DesignerService designerService;

    @GetMapping("/{definitionId}")
    @SaCheckPermission("workflow:designer:access")
    public R<DesignerLoadVO> load(@PathVariable("definitionId") String definitionId,
                                  @RequestParam(value = "versionNo", required = false) Integer versionNo) {
        return R.ok(designerService.load(UserContext.getTenantId(), definitionId, versionNo));
    }

    @PostMapping("/save")
    @SaCheckPermission("workflow:definition:edit")
    @RepeatSubmit.Disabled
    @SysLog("保存流程设计器草稿")
    public R<DesignerLoadVO> saveDraft(@RequestBody DesignerSaveReq req) {
        return R.ok(designerService.saveDraft(UserContext.getTenantId(), req));
    }

    @PostMapping("/publish")
    @SaCheckPermission("workflow:definition:publish")
    @RepeatSubmit
    @SysLog("发布流程新版本")
    public R<PublishResultVO> publish(@RequestBody DesignerPublishReq req) {
        return R.ok(designerService.publish(UserContext.getTenantId(), req));
    }

    @PostMapping("/validate")
    @SaCheckPermission("workflow:designer:access")
    @RepeatSubmit.Disabled
    public R<ValidationResultVO> validate(@RequestBody ValidateGraphReq req) {
        return R.ok(designerService.validate(req));
    }

    @PostMapping("/simulate")
    @SaCheckPermission("workflow:designer:simulate")
    @RepeatSubmit.Disabled
    public R<SimulationResultVO> simulate(@RequestBody SimulateReq req) {
        return R.ok(designerService.simulate(UserContext.getTenantId(), UserContext.getUserId(), req));
    }
}
