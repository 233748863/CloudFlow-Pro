package com.cloudflow.crm.metadata.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 自定义字段启停状态变更入参。
 */
@Data
public class CrmCustomFieldDefStatusDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "目标状态不能为空")
    private String status;
}
