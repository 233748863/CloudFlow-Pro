package com.cloudflow.hr.client.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 用户创建与 HR 入职开通账号 DTO。
 */
@Data
public class UserCreateDTO implements Serializable {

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
