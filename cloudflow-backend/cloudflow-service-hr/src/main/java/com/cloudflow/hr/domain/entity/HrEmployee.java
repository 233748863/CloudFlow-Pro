package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.cloudflow.common.encrypt.annotation.EncryptField;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_employee")
public class HrEmployee implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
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
}
