package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfProcessCategory;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 流程分类视图（支持树形子节点嵌套）。
 */
@Data
public class ProcessCategoryVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long categoryId;
    private Long parentId;
    private String parentName;
    private String categoryName;
    private String categoryCode;
    private String icon;
    private Integer sortOrder;
    private String status;
    private Integer version;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private List<ProcessCategoryVO> children = new ArrayList<>();

    public static ProcessCategoryVO from(WfProcessCategory entity) {
        if (entity == null) {
            return null;
        }
        ProcessCategoryVO vo = new ProcessCategoryVO();
        vo.setCategoryId(entity.getCategoryId());
        vo.setParentId(entity.getParentId());
        vo.setCategoryName(entity.getCategoryName());
        vo.setCategoryCode(entity.getCategoryCode());
        vo.setIcon(entity.getIcon());
        vo.setSortOrder(entity.getSortOrder());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setRemark(entity.getRemark());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
