package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysDictOrphanAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysDictOrphanAlertMapper extends BaseMapper<SysDictOrphanAlert> {

    int deleteByTenantId(@Param("tenantId") Long tenantId);
}
