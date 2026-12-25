package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.workflow.domain.dto.SimulationPreviewRequest;
import com.cloudflow.workflow.domain.dto.SimulationRequest;
import com.cloudflow.workflow.domain.dto.SimulationResult;
import com.cloudflow.workflow.domain.dto.SimulationValidateRequest;
import com.cloudflow.workflow.service.ISimulationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/simulation")
public class SimulationController {

    @Autowired
    private ISimulationService simulationService;

    @PostMapping("/run")
    @RepeatSubmit.Disabled
    @SaCheckPermission("workflow:definition:view")
    public R<SimulationResult> simulate(@RequestBody SimulationRequest request) {
        return R.ok(simulationService.simulateProcess(request));
    }

    @PostMapping("/preview")
    @RepeatSubmit.Disabled
    @SaCheckPermission("workflow:definition:view")
    public R<SimulationResult> preview(@RequestBody SimulationPreviewRequest request) {
        return R.ok(simulationService.previewModel(request));
    }

    @PostMapping("/validate")
    @RepeatSubmit.Disabled
    @SaCheckPermission("workflow:definition:view")
    public R<SimulationResult> validate(@Validated @RequestBody SimulationValidateRequest request) {
        return R.ok(simulationService.validateDefinition(request.getDefinitionId()));
    }
}
