package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.crm.domain.CrmOpportunityStageHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmOpportunityStageHistoryMapper extends BaseMapper<CrmOpportunityStageHistory> {
    List<CrmOpportunityStageHistory> selectByOpportunityId(@Param("tenantId") Long tenantId, @Param("opportunityId") Long opportunityId);
    Page<CrmOpportunityStageHistory> selectPageByOpportunityId(Page<CrmOpportunityStageHistory> page, @Param("opportunityId") Long opportunityId);
}
