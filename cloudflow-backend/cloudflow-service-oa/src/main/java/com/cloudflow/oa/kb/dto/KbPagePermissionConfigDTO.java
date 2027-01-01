package com.cloudflow.oa.kb.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 文档页面级权限模式与自定义规则配置 DTO。
 */
@Data
public class KbPagePermissionConfigDTO {

    @NotBlank(message = "权限模式不能为空")
    private String permissionMode;

    @Valid
    private List<KbPermissionEntryDTO> permissions;
}
