package com.cloudflow.hr.domain.vo.inner;

import lombok.Data;

import java.io.Serializable;

/**
 * HR 供 CRM 内部查询的在职负责人强类型视图对象。
 */
@Data
public class InnerCrmActiveOwnerVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private Long employeeId;
    private String employeeNo;
    private String employeeName;
    private Long deptId;
    private String deptName;
}
