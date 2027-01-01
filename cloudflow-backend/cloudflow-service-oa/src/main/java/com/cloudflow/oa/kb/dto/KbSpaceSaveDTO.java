package com.cloudflow.oa.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 知识空间新增/编辑请求 DTO。
 */
@Data
public class KbSpaceSaveDTO {

    private Long spaceId;

    @NotBlank(message = "空间标识键不能为空")
    @Size(max = 64, message = "空间标识键不能超过64个字符")
    private String spaceKey;

    @NotBlank(message = "空间名称不能为空")
    @Size(max = 128, message = "空间名称不能超过128个字符")
    private String spaceName;

    @Size(max = 64, message = "图标标识不能超过64个字符")
    private String icon;

    @Size(max = 500, message = "空间描述不能超过500个字符")
    private String description;

    private String visibilityMode;

    private Integer sortNo;

    private String status;

    private Integer version;
}
