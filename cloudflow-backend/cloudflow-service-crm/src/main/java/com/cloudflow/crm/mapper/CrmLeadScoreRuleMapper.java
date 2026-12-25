package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmLeadScoreRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmLeadScoreRuleMapper extends BaseMapper<CrmLeadScoreRule> {
    List<CrmLeadScoreRule> selectEnabledRules(@Param("tenantId") Long tenantId);
    List<CrmLeadScoreRule> selectAllRules(@Param("tenantId") Long tenantId);
}
