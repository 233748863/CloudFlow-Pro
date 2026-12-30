package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaAssetMaintenancePlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaAssetMaintenancePlanMapper extends BaseMapper<OaAssetMaintenancePlan> {

    OaAssetMaintenancePlan selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaAssetMaintenancePlan> selectByAssetId(@Param("tenantId") Long tenantId, @Param("assetId") Long assetId);

    List<OaAssetMaintenancePlan> selectActiveByTenant(@Param("tenantId") Long tenantId);
}
