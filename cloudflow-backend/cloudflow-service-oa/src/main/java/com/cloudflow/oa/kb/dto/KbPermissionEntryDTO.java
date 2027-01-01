package com.cloudflow.oa.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 知识空间/页面单条权限配置项 DTO。
 */
@Data
public class KbPermissionEntryDTO {

    @NotBlank(message = "授权主体类型不能为空")
    private String subjectType;

    @NotNull(message = "授权主体ID不能为空")
    private Long subjectId;

    @Size(max = 128, message = "主体名称不能超过128个字符")
    private String subjectName;

    @NotBlank(message = "权限等级不能为空")
    private String roleLevel;
}
