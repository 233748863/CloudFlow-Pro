package com.cloudflow.crm.metadata.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 可保存共享多视图新增/更新入参。
 */
@Data
public class CrmSavedViewSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long viewId;

    @NotBlank(message = "所属对象类型不能为空")
    private String objectType;

    @NotBlank(message = "视图名称不能为空")
    @Size(max = 128, message = "视图名称长度不能超过128个字符")
    private String viewName;

    /** 展示形态：TABLE / KANBAN / GROUPED */
    @NotBlank(message = "视图展示形态不能为空")
    private String viewType;

    /** 看板或分组依据字段（如 levelCode / healthLevel / cf.deploy_mode） */
    @Size(max = 64, message = "分组字段长度不能超过64个字符")
    private String groupByField;

    @Valid
    private List<ViewColumnConfigDTO> visibleColumns;

    @Valid
    private ViewFilterDslDTO filterDsl;

    @Valid
    private ViewSortConfigDTO sortConfig;

    /** 共享范围：PRIVATE / DEPT / TENANT */
    private String shareScope;

    private Boolean isDefault;

    private Integer sortNo;
}
