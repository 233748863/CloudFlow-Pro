package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaAssetCategory;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资产分类视图对象
 */
@Data
public class AssetCategoryVO {

    private Long categoryId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static AssetCategoryVO from(OaAssetCategory entity) {
        if (entity == null) {
            return null;
        }
        AssetCategoryVO vo = new AssetCategoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
