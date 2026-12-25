package com.cloudflow.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户创建与更新入参。
 */
@Data
public class SysUserSaveDTO {
    private Long userId;
    private Long deptId;
    @NotBlank(message = "登录账号不能为空")
    private String userName;
    private String nickName;
    private String email;
    private String phonenumber;
    private String sex;
    private String password;
    private String status;
    private Integer version;
    private String remark;
    private Long[] roleIds;
    private Long[] postIds;
    private Boolean forceDeptSync;
}
