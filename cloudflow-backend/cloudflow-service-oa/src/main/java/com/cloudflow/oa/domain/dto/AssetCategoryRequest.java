package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaAssetCategory;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;

/**
 * 资产分类请求参数
 */
@Data
public class AssetCategoryRequest {

    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private Long parentId;
    private String levelPath;
    private Integer defaultUsefulLifeMonths;
    private String defaultDepreciationMethod;
    private BigDecimal defaultSalvageRate;
    private Integer maintenanceRequiredFlag;
    private Integer sortNo;
    private String status;
    private String remark;
    private Integer version;

    public OaAssetCategory toEntity() {
        OaAssetCategory entity = new OaAssetCategory();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
