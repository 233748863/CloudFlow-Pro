package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.hr.domain.vo.dashboard.HrDashboardOverviewVO;
import com.cloudflow.hr.service.HrDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HR 管理概览首页 BFF 控制器。
 */
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class HrDashboardController {

    private final HrDashboardService dashboardService;

    @GetMapping("/overview")
    @SaCheckPermission("hr:employees:list")
    public R<HrDashboardOverviewVO> overview() {
        return R.ok(dashboardService.getOverview());
    }
}
