package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 角色保存入参。
 */
@Data
public class SysRoleSaveDTO {
    private Long roleId;
    @NotBlank(message = "角色名称不能为空")
    private String roleName;
    @NotBlank(message = "权限字符不能为空")
    private String roleKey;
    private Integer roleSort;
    private String status;
    private Integer dsType;
    private String dsScope;
    private Long[] menuIds;
    private Integer version;
}
