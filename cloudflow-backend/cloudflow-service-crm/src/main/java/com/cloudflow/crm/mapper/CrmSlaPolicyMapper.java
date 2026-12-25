package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmSlaPolicy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmSlaPolicyMapper extends BaseMapper<CrmSlaPolicy> {
    List<CrmSlaPolicy> selectEnabledPolicies(@Param("tenantId") Long tenantId);
    List<CrmSlaPolicy> selectAllPolicies(@Param("tenantId") Long tenantId, @Param("status") String status);
}
