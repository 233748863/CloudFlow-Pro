package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CrmContactSaveDTO {
    private Long contactId;
    private Long customerId;
    private String contactName;
    private String gender;
    private String mobile;
    private String phone;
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
}
