package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSupplierCategory;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * 供应商分类请求参数
 */
@Data
public class SupplierCategoryRequest {

    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private Long parentId;
    private String levelPath;
    private Integer sortNo;
    private String status;
    private String remark;
    private Integer version;

    public OaSupplierCategory toEntity() {
        OaSupplierCategory entity = new OaSupplierCategory();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
