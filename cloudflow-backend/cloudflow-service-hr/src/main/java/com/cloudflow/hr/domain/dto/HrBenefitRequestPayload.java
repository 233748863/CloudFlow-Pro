package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrBenefitRequestPayload {

    private Long id;

    private Long tenantId;
    private String requestNo;
    private Long employeeId;
    private Long schemeId;
    private String requestType;
    private BigDecimal amount;
    private Integer pointAmount;
    private String reason;

    private List<Object> attachments;

    private String status;
    private String processInstanceId;
    private Long approverId;
    private LocalDateTime paidAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
