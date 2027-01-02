package com.cloudflow.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.service.analytics.WorkflowProcessMiningService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程挖掘（DFG 流转拓扑与瓶颈耗时统计）控制器。
 */
@RestController
@RequestMapping("/mining")
@RequiredArgsConstructor
public class WorkflowProcessMiningController {

    private final WorkflowProcessMiningService miningService;

    @GetMapping("/dfg")
    @SaCheckPermission("workflow:process:view")
    public R<WorkflowProcessMiningService.ProcessMiningDfgVO> dfg(
            @RequestParam(required = false) String processKey,
            @RequestParam(defaultValue = "30") int days) {
        return R.ok(miningService.analyzeDfg(processKey, days));
    }
}
