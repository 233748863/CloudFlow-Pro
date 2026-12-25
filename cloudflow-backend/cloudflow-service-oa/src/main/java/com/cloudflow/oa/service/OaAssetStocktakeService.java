package com.cloudflow.oa.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.OaAssetStocktake;
import com.cloudflow.oa.domain.dto.AssetStocktakeCheckDTO;
import com.cloudflow.oa.domain.dto.AssetStocktakeCreateDTO;
import com.cloudflow.oa.domain.vo.AssetStocktakeDetailVO;
import com.cloudflow.oa.domain.vo.AssetStocktakeVO;

/**
 * 固定资产盘点服务接口。
 */
public interface OaAssetStocktakeService {

    PageResult<AssetStocktakeVO> page(OaAssetStocktake query, PageQuery pageQuery);

    AssetStocktakeDetailVO detail(Long stocktakeId);

    Long create(AssetStocktakeCreateDTO dto);

    AssetStocktakeDetailVO recordCheck(Long stocktakeId, AssetStocktakeCheckDTO dto);

    AssetStocktakeDetailVO finalizeStocktake(Long stocktakeId);
}
