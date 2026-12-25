package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.vo.workplace.WorkplaceOverviewVO;
import com.cloudflow.oa.service.WorkplaceOverviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 综合办公工作台首页单接口聚合控制器（阶段 0 样板页 2）
 */
@RestController
@RequestMapping("/workplace")
@RequiredArgsConstructor
public class WorkplaceOverviewController {

    private final WorkplaceOverviewService workplaceOverviewService;

    @GetMapping("/overview")
    @SaCheckPermission("oa:workplace:view")
    public R<WorkplaceOverviewVO> getOverview() {
        return R.ok(workplaceOverviewService.getOverview());
    }
}
