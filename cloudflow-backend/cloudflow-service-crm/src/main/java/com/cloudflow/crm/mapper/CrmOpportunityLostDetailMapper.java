package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmOpportunityLostDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface CrmOpportunityLostDetailMapper extends BaseMapper<CrmOpportunityLostDetail> {
    List<CrmOpportunityLostDetail> selectByOpportunityId(@Param("tenantId") Long tenantId, @Param("opportunityId") Long opportunityId);

    int softDeleteByOpportunityId(@Param("opportunityId") Long opportunityId);

    List<CrmOpportunityLostDetail> selectByOpportunityIdSimple(@Param("opportunityId") Long opportunityId);

    List<CrmOpportunityLostDetail> selectByOpportunityIds(@Param("opportunityIds") Collection<Long> opportunityIds);
}
