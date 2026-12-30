package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmSlaStatusRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmSlaStatusRuleMapper extends BaseMapper<CrmSlaStatusRule> {
    int deactivateChildren(@Param("parentId") Long parentId);
    int upsert(@Param("entity") CrmSlaStatusRule entity);

    List<CrmSlaStatusRule> selectByPolicyId(@Param("policyId") Long policyId);
}
