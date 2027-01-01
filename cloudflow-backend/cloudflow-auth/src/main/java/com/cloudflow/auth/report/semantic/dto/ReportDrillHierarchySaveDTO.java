package com.cloudflow.auth.report.semantic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * BI 维度下钻层级路径保存入参。
 */
@Data
public class ReportDrillHierarchySaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long hierarchyId;

    @NotBlank(message = "下钻路径名称不能为空")
    @Size(max = 128, message = "路径名称不能超过128个字符")
    private String hierarchyName;

    @NotEmpty(message = "请至少选择 2 个有序钻取维度列")
    @Size(min = 2, max = 8, message = "钻取路径层级须在 2 到 8 级之间")
    private List<String> levelColumns;

    private String status;
    private Integer version;
}
