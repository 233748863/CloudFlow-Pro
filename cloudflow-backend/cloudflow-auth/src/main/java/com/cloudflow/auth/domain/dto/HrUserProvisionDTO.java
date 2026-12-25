package com.cloudflow.auth.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * HR 唯一入职管道开通系统登录账号入参 DTO。
 */
@Data
public class HrUserProvisionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tenantId;

    private Long deptId;

    private String userName;

    private String nickName;

    private String email;

    private String phonenumber;

    private String sex;

    private String password;

    private String status;

    private List<Long> postIds;

    private List<Long> roleIds;

    private String remark;
}
