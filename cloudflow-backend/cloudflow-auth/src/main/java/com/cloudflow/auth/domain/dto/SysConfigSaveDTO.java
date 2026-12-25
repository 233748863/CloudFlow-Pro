package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 系统参数保存入参。
 */
@Data
public class SysConfigSaveDTO {
    private Long configId;
    @NotBlank(message = "参数名称不能为空")
    private String configName;
    @NotBlank(message = "参数键名不能为空")
    private String configKey;
    private String configValue;
    private String configType;
    private String configScope;
    private String remark;
}
