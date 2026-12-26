package com.cloudflow.auth.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * HR 向 Auth 同步员工基础档案（部门、岗位、姓名、邮箱、手机）的内部请求 DTO。
 */
@Data
public class HrUserProfileSyncDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Boolean forceDeptSync;

    private String nickName;

    private String email;

    private String phonenumber;

    private List<Long> postIds;
}
