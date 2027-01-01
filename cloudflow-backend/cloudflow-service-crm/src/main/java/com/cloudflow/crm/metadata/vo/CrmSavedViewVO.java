package com.cloudflow.crm.metadata.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 可保存共享多视图返回 VO。
 */
@Data
public class CrmSavedViewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long viewId;

    private String objectType;

    private String viewName;

    private String viewType;

    private String groupByField;

    private List<ViewColumnConfigVO> visibleColumns;

    private ViewFilterDslVO filterDsl;

    private ViewSortConfigVO sortConfig;

    private String shareScope;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private Boolean isDefault;

    /** 当前登录用户是否有权修改或删除该视图 */
    private Boolean editable;

    private Integer sortNo;

    private Integer version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
