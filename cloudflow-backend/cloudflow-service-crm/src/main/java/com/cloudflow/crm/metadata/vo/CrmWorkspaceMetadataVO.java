package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 对象工作台元数据聚合 VO（自定义字段定义 + 当前用户可见视图 + 权限标记）。
 */
@Data
public class CrmWorkspaceMetadataVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String objectType;

    private Integer maxFieldsLimit;

    private Integer activeFieldCount;

    private Boolean canManageFields;

    private Boolean canManageViews;

    private Boolean canShareViews;

    private List<CrmCustomFieldDefVO> fields;

    private List<CrmSavedViewVO> views;

    private Long defaultViewId;
}
