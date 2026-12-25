package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrEmployeePayload {

    private Long id;

    private Long tenantId;
    private String employeeNo;
    private String name;
    private String gender;
    private LocalDate birthDate;

    @EncryptField
    private String phone;

    @EncryptField
    private String email;

    private Long deptId;
    private Long postId;
    private Long positionId;
    private String employeeType;
    private String employeeStatus;
    private LocalDate hireDate;
    private LocalDate regularDate;
    private LocalDate resignDate;
    private Long userId;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private String deptName;

    private String postName;

    private String positionName;
}
