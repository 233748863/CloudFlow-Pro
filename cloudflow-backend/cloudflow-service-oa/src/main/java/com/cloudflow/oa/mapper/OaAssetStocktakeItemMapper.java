package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaAssetStocktakeItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaAssetStocktakeItemMapper extends BaseMapper<OaAssetStocktakeItem> {

    List<OaAssetStocktakeItem> selectByStocktakeId(@Param("tenantId") Long tenantId,
                                                   @Param("stocktakeId") Long stocktakeId);
}
