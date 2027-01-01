package com.cloudflow.crm.metadata.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 对象自定义字段元数据定义返回 VO。
 */
@Data
public class CrmCustomFieldDefVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fieldId;

    private String objectType;

    private String fieldKey;

    private String fieldLabel;

    private String fieldType;

    private String groupName;

    private List<CustomFieldOptionVO> options;

    private String defaultValue;

    private String placeholder;

    private Boolean requiredFlag;

    private Boolean filterableFlag;

    private Boolean defaultVisibleFlag;

    private Integer sortNo;

    private String status;

    private Integer version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
