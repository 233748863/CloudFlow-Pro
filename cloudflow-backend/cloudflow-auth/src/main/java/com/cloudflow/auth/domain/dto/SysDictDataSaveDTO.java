package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 字典数据项保存入参。
 */
@Data
public class SysDictDataSaveDTO {
    private Long dictCode;
    private Integer dictSort;
    @NotBlank(message = "字典标签不能为空")
    private String dictLabel;
    @NotBlank(message = "字典键值不能为空")
    private String dictValue;
    @NotBlank(message = "字典类型不能为空")
    private String dictType;
    private String cssClass;
    private String listClass;
    private String isDefault;
    private String status;
    private String riskLevel;
    private Integer version;
    private String remark;
}
