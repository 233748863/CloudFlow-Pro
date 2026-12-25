package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.auth.domain.report.ReportDefinitionView;
import com.cloudflow.auth.service.report.ReportQueryService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.report.ReportDataset;
import com.cloudflow.common.core.report.ReportQuery;
import com.cloudflow.common.core.report.ReportRegistry;
import com.cloudflow.common.core.report.ReportResult;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/system/reports", "/system/report"})
@RequiredArgsConstructor
public class ReportQueryController {
    private final ReportQueryService service;

    @PostMapping({"/datasets/{datasetCode}/query", "/dataset/{datasetCode}/query"})
    @SaCheckPermission("system:report:dataset:list")
    @RateLimiter(key = "report-query", time = 60, count = 30, limitType = LimitType.USER)
    public R<ReportResult> queryDataset(@PathVariable String datasetCode, @RequestBody ReportQuery input) {
        ReportDataset dataset;
        try {
            dataset = ReportRegistry.require(datasetCode);
        } catch (ServiceException ex) {
            throw new ServiceException("报表数据集未注册", 404);
        }
        StpUtil.checkPermission(dataset.permission());
        return R.ok(service.query(dataset.code(), input));
    }

    @PostMapping({"/dashboards/{id}/render", "/dashboard/{id}/render"})
    @SaCheckPermission("system:report:dashboard:list")
    @RateLimiter(key = "report-dashboard-render", time = 60, count = 30, limitType = LimitType.USER)
    public R<ReportDefinitionView.DashboardRender> renderDashboard(
            @PathVariable String id,
            @RequestBody(required = false) ReportDefinitionView.DashboardRenderRequest request) {
        return R.ok(service.renderDashboard(id, request));
    }
}
