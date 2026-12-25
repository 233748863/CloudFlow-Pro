package com.cloudflow.crm.domain.vo;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmContactVO {
    private Long contactId;
    private Long customerId;
    private String contactName;
    private String gender;
    @Sensitive(type = SensitiveType.PHONE)
    private String mobile;
    private String phone;
    @Sensitive(type = SensitiveType.EMAIL)
    private String email;
    private String position;
    private String department;
    private Integer primaryFlag;
    private String wechat;
    private String qq;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate birthday;
    private String remark;
    private String status;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
