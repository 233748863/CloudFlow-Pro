package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.BusinessRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 业务规则 Mapper。
 */
@Mapper
public interface BusinessRuleMapper extends BaseMapper<BusinessRule> {

    Page<BusinessRule> selectRulePage(
            Page<BusinessRule> page,
            @Param("module") String module,
            @Param("ruleCode") String ruleCode,
            @Param("enabled") Integer enabled);

    List<BusinessRule> selectEffectiveCandidates(
            @Param("ruleCode") String ruleCode,
            @Param("module") String module,
            @Param("tenantIds") List<Long> tenantIds);

    Long countByTenantAndRuleCode(
            @Param("tenantId") Long tenantId,
            @Param("ruleCode") String ruleCode,
            @Param("excludeId") Long excludeId);
}
