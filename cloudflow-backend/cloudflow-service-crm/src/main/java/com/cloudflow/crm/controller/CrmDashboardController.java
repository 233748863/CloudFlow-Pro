package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.search.BusinessSearchGroup;
import com.cloudflow.common.core.search.BusinessSearchQuery;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.crm.domain.vo.CrmDashboardOverviewVO;
import com.cloudflow.crm.domain.vo.CrmDashboardSummaryVO;
import com.cloudflow.crm.domain.vo.CrmDashboardWorkplaceVO;
import com.cloudflow.crm.service.ICrmCustomerWorkspaceService;
import com.cloudflow.crm.service.impl.CrmBusinessSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 驾驶舱概览与全局业务搜索控制器（合并原 CrmBusinessSearchController）。
 */
@RestController
@RequiredArgsConstructor
public class CrmDashboardController {

    private final ICrmCustomerWorkspaceService crmCustomerWorkspaceService;
    private final CrmBusinessSearchService businessSearchService;

    @GetMapping("/dashboard/overview")
    @SaCheckLogin
    @SaCheckPermission("crm:dashboard:view")
    public R<CrmDashboardOverviewVO> overview() {
        return R.ok(crmCustomerWorkspaceService.getDashboardOverview());
    }

    @GetMapping("/dashboard/summary")
    @SaCheckLogin
    @SaCheckPermission("crm:dashboard:view")
    public R<CrmDashboardSummaryVO> summary() {
        return R.ok(crmCustomerWorkspaceService.getDashboardSummary());
    }

    @GetMapping("/dashboard/workplace")
    @SaCheckLogin
    @SaCheckPermission("crm:dashboard:view")
    public R<CrmDashboardWorkplaceVO> workplace() {
        return R.ok(crmCustomerWorkspaceService.getDashboardWorkplace());
    }

    @GetMapping("/inner/crm/search")
    @Inner(allowedServices = "cloudflow-auth")
    @SaCheckPermission("system:search:business")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.USER)
    public R<List<BusinessSearchGroup>> search(@RequestParam("keyword") String keyword,
                                               @RequestParam(value = "limitPerType", defaultValue = "5") int limitPerType) {
        return R.ok(businessSearchService.search(new BusinessSearchQuery(keyword, limitPerType)));
    }
}
