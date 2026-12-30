package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaAssetRepair;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaAssetRepairMapper extends BaseMapper<OaAssetRepair> {

    OaAssetRepair selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaAssetRepair> selectByAssetId(@Param("tenantId") Long tenantId, @Param("assetId") Long assetId);

    Page<OaAssetRepair> selectRepairPage(Page<OaAssetRepair> page,
                                         @Param("tenantId") Long tenantId,
                                         @Param("assetId") Long assetId,
                                         @Param("repairStatus") String repairStatus);

    long countOpenByAssetId(@Param("assetId") Long assetId);

    int clearInstanceId(@Param("repairId") Long repairId,
                        @Param("tenantId") Long tenantId,
                        @Param("updateTime") LocalDateTime updateTime,
                        @Param("updateBy") String updateBy);
}
