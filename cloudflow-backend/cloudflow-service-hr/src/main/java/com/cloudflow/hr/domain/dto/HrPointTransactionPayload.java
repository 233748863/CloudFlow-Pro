package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrPointTransactionPayload {

    private Long id;

    private Long tenantId;
    private Long accountId;
    private Long employeeId;
    private String txnNo;
    private String direction;
    private String sourceType;
    private Long sourceId;
    private Integer points;
    private Integer balanceAfter;
    private LocalDate effectiveDate;
    private LocalDate expireDate;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
