package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaActivityType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaActivityTypeMapper extends BaseMapper<OaActivityType> {
    OaActivityType selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaActivityType> selectActiveByTenant(@Param("tenantId") Long tenantId);
}
