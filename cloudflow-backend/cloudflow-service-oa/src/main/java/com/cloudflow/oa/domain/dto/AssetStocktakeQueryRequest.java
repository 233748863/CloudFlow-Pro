package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaAssetStocktake;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 固定资产盘点查询参数
 */
@Data
public class AssetStocktakeQueryRequest {

    private Long stocktakeId;
    private String stocktakeNo;
    private String title;
    private Long scopeDeptId;
    private Long scopeCategoryId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

    private String status;
    private Long ownerId;
    private String ownerName;

    public OaAssetStocktake toEntity() {
        OaAssetStocktake entity = new OaAssetStocktake();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
