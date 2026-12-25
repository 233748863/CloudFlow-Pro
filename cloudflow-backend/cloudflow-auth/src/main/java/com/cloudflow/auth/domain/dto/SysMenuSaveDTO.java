package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 菜单保存入参。
 */
@Data
public class SysMenuSaveDTO {
    private Long menuId;
    @NotBlank(message = "菜单名称不能为空")
    private String menuName;
    private Long parentId;
    private Integer orderNum;
    private String path;
    private String component;
    private String query;
    private String isFrame;
    private String isCache;
    private String menuType;
    private String visible;
    private String status;
    private String perms;
    private String icon;
    private Integer version;
    private String remark;
}
