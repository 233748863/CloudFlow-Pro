package com.cloudflow.auth.domain.dto;

import lombok.Data;

/**
 * 用户分页查询参数。
 */
@Data
public class SysUserQueryDTO {
    private Long deptId;
    private String keyword;
    private String userName;
    private String nickName;
    private String phonenumber;
    private String status;
}
