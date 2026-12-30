package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaAssetMovement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaAssetMovementMapper extends BaseMapper<OaAssetMovement> {

    OaAssetMovement selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaAssetMovement> selectByAssetId(@Param("tenantId") Long tenantId, @Param("assetId") Long assetId);

    List<OaAssetMovement> selectCompletedDispositionByUser(@Param("tenantId") Long tenantId,
                                                           @Param("assetId") Long assetId,
                                                           @Param("userId") Long userId);

    Page<OaAssetMovement> selectMovementPage(Page<OaAssetMovement> page,
                                             @Param("tenantId") Long tenantId,
                                             @Param("assetId") Long assetId,
                                             @Param("status") String status);
}
