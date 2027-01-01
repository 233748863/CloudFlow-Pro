package com.cloudflow.crm.metadata.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 自定义枚举字段选项配置入参。
 */
@Data
public class CustomFieldOptionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "选项值不能为空")
    @Size(max = 64, message = "选项值长度不能超过64个字符")
    private String value;

    @NotBlank(message = "选项名称不能为空")
    @Size(max = 64, message = "选项名称长度不能超过64个字符")
    private String label;

    @Size(max = 32, message = "选项色标长度不能超过32个字符")
    private String color;
}
