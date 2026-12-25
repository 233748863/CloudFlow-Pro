package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmOpportunityItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmOpportunityItemMapper extends BaseMapper<CrmOpportunityItem> {
    List<CrmOpportunityItem> selectByOpportunityId(@Param("tenantId") Long tenantId, @Param("opportunityId") Long opportunityId);
    int softDeleteByOpportunityId(@Param("tenantId") Long tenantId, @Param("opportunityId") Long opportunityId, @Param("updateBy") String updateBy);
}
