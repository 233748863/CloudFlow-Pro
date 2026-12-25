package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 字典类型保存入参。
 */
@Data
public class SysDictTypeSaveDTO {
    private Long dictId;
    @NotBlank(message = "字典名称不能为空")
    private String dictName;
    @NotBlank(message = "字典类型不能为空")
    private String dictType;
    private String status;
    private Integer version;
    private String remark;
}
