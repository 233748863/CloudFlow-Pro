package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 固定资产盘点单详情视图对象（主表头 + 盘点明细列表）。
 */
@Data
public class AssetStocktakeDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private AssetStocktakeVO header;

    private List<AssetStocktakeItemVO> items;

    public AssetStocktakeVO getStocktake() {
        return header;
    }
}
