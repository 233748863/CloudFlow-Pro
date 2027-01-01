package com.cloudflow.crm.metadata.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 自定义字段元数据新增/更新入参。
 */
@Data
public class CrmCustomFieldDefSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fieldId;

    @NotBlank(message = "所属对象类型不能为空")
    private String objectType;

    @NotBlank(message = "字段编码不能为空")
    @Size(min = 2, max = 32, message = "字段编码长度需为2~32位")
    private String fieldKey;

    @NotBlank(message = "字段显示名不能为空")
    @Size(max = 128, message = "字段显示名长度不能超过128个字符")
    private String fieldLabel;

    @NotBlank(message = "字段数据类型不能为空")
    private String fieldType;

    @Size(max = 64, message = "分组名长度不能超过64个字符")
    private String groupName;

    @Valid
    private List<CustomFieldOptionDTO> options;

    @Size(max = 500, message = "默认值长度不能超过500个字符")
    private String defaultValue;

    @Size(max = 255, message = "占位提示长度不能超过255个字符")
    private String placeholder;

    private Boolean requiredFlag;

    private Boolean filterableFlag;

    private Boolean defaultVisibleFlag;

    private Integer sortNo;

    private String status;
}
