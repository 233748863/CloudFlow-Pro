package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 企业通讯录部门树节点视图对象。
 */
@Data
public class DirectoryDeptVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deptId;
    private Long parentId;
    private String deptName;
    private Integer orderNum;
    private Long leaderUserId;
    private String leaderName;
    private String phone;
    private String email;
}
