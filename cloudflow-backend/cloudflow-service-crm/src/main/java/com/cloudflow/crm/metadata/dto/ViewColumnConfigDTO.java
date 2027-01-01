package com.cloudflow.crm.metadata.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 视图可见列配置项入参。
 */
@Data
public class ViewColumnConfigDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "列标识不能为空")
    private String columnKey;

    private Integer width;

    private Boolean visible;

    private Integer sortNo;
}
