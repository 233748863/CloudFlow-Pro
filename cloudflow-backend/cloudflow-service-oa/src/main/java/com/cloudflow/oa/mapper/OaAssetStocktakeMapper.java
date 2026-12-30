package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaAssetStocktake;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaAssetStocktakeMapper extends BaseMapper<OaAssetStocktake> {

    OaAssetStocktake selectForUpdate(@Param("stocktakeId") Long stocktakeId,
                                     @Param("tenantId") Long tenantId);

    Integer selectTodayMaxSeq(@Param("tenantId") Long tenantId);

    Page<OaAssetStocktake> selectStocktakePage(Page<OaAssetStocktake> page,
                                               @Param("tenantId") Long tenantId,
                                               @Param("stocktakeNo") String stocktakeNo,
                                               @Param("title") String title,
                                               @Param("status") String status,
                                               @Param("scopeDeptId") Long scopeDeptId,
                                               @Param("scopeCategoryId") Long scopeCategoryId,
                                               @Param("ownerId") Long ownerId);
}
