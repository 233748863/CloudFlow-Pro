package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysApiRatelimitRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysApiRatelimitRuleMapper extends BaseMapper<SysApiRatelimitRule> {

    Page<SysApiRatelimitRule> selectRulePage(Page<SysApiRatelimitRule> page,
                                             @Param("keyword") String keyword,
                                             @Param("status") String status,
                                             @Param("dimension") String dimension);

    List<SysApiRatelimitRule> selectActiveList();

    @InterceptorIgnore(tenantLine = "true")
    List<SysApiRatelimitRule> selectAllActiveAcrossTenants();
}
