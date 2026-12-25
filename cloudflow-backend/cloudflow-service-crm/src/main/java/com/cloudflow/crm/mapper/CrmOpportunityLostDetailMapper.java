package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmOpportunityLostDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmOpportunityLostDetailMapper extends BaseMapper<CrmOpportunityLostDetail> {
    List<CrmOpportunityLostDetail> selectByOpportunityId(@Param("tenantId") Long tenantId, @Param("opportunityId") Long opportunityId);
}
