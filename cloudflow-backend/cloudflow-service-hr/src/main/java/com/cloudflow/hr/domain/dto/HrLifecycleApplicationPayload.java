package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrLifecycleApplicationPayload {

    private Long id;

    private Long tenantId;
    private String applicationNo;
    private String type;
    private Long employeeId;
    private Long candidateId;
    private String name;
    private Long deptId;
    private Long postId;
    private Long positionId;
    private LocalDate effectiveDate;
    private String status;
    private String processInstanceId;
    private String remark;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private JsonNode detailJson;

    private Long successorUserId;
}
