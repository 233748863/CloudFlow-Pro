package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrFamilyMemberPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private String memberName;
    private String relationship;

    @EncryptField
    private String idCardNo;

    private LocalDate birthDate;
    private String occupation;
    private String phone;
    private Boolean isDependent;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
