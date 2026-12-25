package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrTimeRequestPayload {

    private Long id;

    private Long tenantId;
    private String requestNo;
    private String requestType;
    private Long employeeId;
    private Long leaveTypeId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal duration;
    private String unit;
    private String reason;
    private String status;
    private String processInstanceId;
    private List<Long> attachmentFileIds;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
