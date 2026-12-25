package com.cloudflow.oa.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 创建固定资产盘点计划请求参数。
 */
@Data
public class AssetStocktakeCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "盘点计划名称不能为空")
    private String title;

    private Long scopeDeptId;

    private Long scopeCategoryId;

    @NotNull(message = "计划盘点日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

    private Long ownerId;

    private String ownerName;

    private String remark;
}
