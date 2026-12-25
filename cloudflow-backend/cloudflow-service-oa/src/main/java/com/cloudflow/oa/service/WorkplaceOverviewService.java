package com.cloudflow.oa.service;

import com.cloudflow.oa.domain.vo.workplace.WorkplaceOverviewVO;

/**
 * 综合办公工作台首页单接口聚合只读服务
 */
public interface WorkplaceOverviewService {

    WorkplaceOverviewVO getOverview();
}
