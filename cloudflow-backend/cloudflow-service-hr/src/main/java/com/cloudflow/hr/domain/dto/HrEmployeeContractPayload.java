package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrEmployeeContractPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private String contractType;
    private String contractNo;
    private LocalDate signDate;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String signStatus;
    private LocalDateTime signedAt;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private List<String> attachmentUrls;
}
