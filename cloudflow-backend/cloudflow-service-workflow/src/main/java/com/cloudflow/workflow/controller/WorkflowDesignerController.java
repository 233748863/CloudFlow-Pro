package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.workflow.domain.dto.designer.WorkflowDesignerSaveDTO;
import com.cloudflow.workflow.domain.vo.designer.WorkflowDesignerSaveResultVO;
import com.cloudflow.workflow.domain.vo.designer.WorkflowDesignerViewVO;
import com.cloudflow.workflow.service.WorkflowDesignerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程设计器统一单接口聚合与原子保存控制器（BFF 3）。
 */
@RestController
@RequestMapping("/designer-views")
@RequiredArgsConstructor
public class WorkflowDesignerController {

    private final WorkflowDesignerService designerService;

    @GetMapping("/{definitionId}")
    @SaCheckPermission("workflow:definition:view")
    public R<WorkflowDesignerViewVO> getDesignerView(
            @PathVariable("definitionId") String definitionId,
            @RequestParam(required = false) String formId) {
        return R.ok(designerService.getDesignerView(definitionId, formId));
    }

    @PostMapping("/save")
    @RepeatSubmit
    @SaCheckPermission("workflow:definition:add")
    @SysLog(value = "流程设计器原子保存", logParams = false)
    public R<WorkflowDesignerSaveResultVO> saveDesigner(@RequestBody WorkflowDesignerSaveDTO request) {
        return R.ok(designerService.saveDesigner(request));
    }
}
