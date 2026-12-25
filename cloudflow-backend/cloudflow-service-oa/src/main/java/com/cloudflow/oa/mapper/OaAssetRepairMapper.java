package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaAssetRepair;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaAssetRepairMapper extends BaseMapper<OaAssetRepair> {

    OaAssetRepair selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaAssetRepair> selectByAssetId(@Param("tenantId") Long tenantId, @Param("assetId") Long assetId);
}
