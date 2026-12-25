package com.cloudflow.crm.service;

import com.cloudflow.crm.domain.vo.CrmCustomerWorkspaceVO;
import com.cloudflow.crm.domain.vo.CrmDashboardOverviewVO;
import com.cloudflow.crm.domain.vo.CrmDashboardSummaryVO;
import com.cloudflow.crm.domain.vo.CrmDashboardWorkplaceVO;

/**
 * 客户工作台聚合与 CRM Dashboard。
 * 纯只读查询聚合，严禁在 GET 路径触发写库副作用或 N+1 远程调用。
 */
public interface ICrmCustomerWorkspaceService {

    CrmCustomerWorkspaceVO getWorkspace(Long customerId);

    CrmDashboardOverviewVO getDashboardOverview();

    CrmDashboardSummaryVO getDashboardSummary();

    CrmDashboardWorkplaceVO getDashboardWorkplace();
}
