package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 企业通讯录员工视图对象。
 */
@Data
public class DirectoryEmployeeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String employeeNo;
    private String nickName;
    private String userName;
    private String email;
    private String phonenumber;
    private String sex;
    private String avatar;
    private String status;
    private String remark;
    private Long deptId;
    private String deptName;
    private String postName;
    private Boolean canViewPlaintext;
}
