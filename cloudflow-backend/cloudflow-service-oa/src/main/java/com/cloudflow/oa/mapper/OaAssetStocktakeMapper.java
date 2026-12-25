package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaAssetStocktake;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaAssetStocktakeMapper extends BaseMapper<OaAssetStocktake> {

    OaAssetStocktake selectForUpdate(@Param("stocktakeId") Long stocktakeId,
                                     @Param("tenantId") Long tenantId);

    Integer selectTodayMaxSeq(@Param("tenantId") Long tenantId);
}
