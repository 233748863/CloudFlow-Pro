package com.cloudflow.workflow.domain.dto;

import com.cloudflow.workflow.domain.WfProcessCategory;
import java.io.Serializable;
import lombok.Data;

/**
 * 流程分类保存 DTO。
 */
@Data
public class ProcessCategorySaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long categoryId;
    private Long parentId;
    private String categoryName;
    private String categoryCode;
    private String icon;
    private Integer sortOrder;
    private String status;
    private Integer version;
    private String remark;

    public WfProcessCategory toEntity() {
        WfProcessCategory entity = new WfProcessCategory();
        entity.setCategoryId(this.categoryId);
        entity.setParentId(this.parentId);
        entity.setCategoryName(this.categoryName);
        entity.setCategoryCode(this.categoryCode);
        entity.setIcon(this.icon);
        entity.setSortOrder(this.sortOrder);
        entity.setStatus(this.status);
        entity.setVersion(this.version);
        entity.setRemark(this.remark);
        return entity;
    }
}
