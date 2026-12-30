package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.crm.domain.CrmAssignmentRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmAssignmentRuleMapper extends BaseMapper<CrmAssignmentRule> {
    List<CrmAssignmentRule> selectActiveByType(@Param("tenantId") Long tenantId, @Param("ruleType") String ruleType);
    Page<CrmAssignmentRule> selectRulePage(Page<CrmAssignmentRule> page, @Param("tenantId") Long tenantId,
                                           @Param("ruleType") String ruleType, @Param("status") String status,
                                           @Param("keyword") String keyword);
    int updateLastAssignedUser(@Param("tenantId") Long tenantId, @Param("ruleId") Long ruleId, @Param("userId") Long userId);

    Page<CrmAssignmentRule> selectAssignmentRulePage(Page<CrmAssignmentRule> page,
                                                     @Param("ruleName") String ruleName,
                                                     @Param("ruleType") String ruleType,
                                                     @Param("status") String status,
                                                     @Param("deptId") Long deptId);
}
