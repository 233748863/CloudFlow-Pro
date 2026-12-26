package com.cloudflow.hr.domain.vo;

import lombok.Data;

@Data
public class HrReferenceEmployeeVO {
    private Long id;
    private String name;
    private String employeeNo;
    private Long deptId;
    private Long postId;
    private Long positionId;
    private String positionName;
}
