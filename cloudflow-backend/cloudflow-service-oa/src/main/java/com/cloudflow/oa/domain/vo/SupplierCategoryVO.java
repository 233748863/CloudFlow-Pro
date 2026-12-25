package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSupplierCategory;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 供应商分类视图对象
 */
@Data
public class SupplierCategoryVO {

    private Long categoryId;
    private Long tenantId;
    private String categoryCode;
    private String categoryName;
    private Long parentId;
    private String levelPath;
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

    public static SupplierCategoryVO from(OaSupplierCategory entity) {
        if (entity == null) {
            return null;
        }
        SupplierCategoryVO vo = new SupplierCategoryVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
