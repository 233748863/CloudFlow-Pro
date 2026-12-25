package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 岗位保存入参。
 */
@Data
public class SysPostSaveDTO {
    private Long postId;
    @NotBlank(message = "岗位编码不能为空")
    private String postCode;
    @NotBlank(message = "岗位名称不能为空")
    private String postName;
    private Integer postSort;
    private String status;
    private Integer version;
    private String remark;
}
