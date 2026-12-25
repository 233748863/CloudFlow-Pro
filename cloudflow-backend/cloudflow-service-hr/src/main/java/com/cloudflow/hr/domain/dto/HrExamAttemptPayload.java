package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class HrExamAttemptPayload {

    private Long id;

    private Long tenantId;
    private Long paperId;
    private Long employeeId;
    private Long sessionId;
    private LocalDateTime startTime;
    private LocalDateTime submitTime;
    private BigDecimal score;
    private Boolean passFlag;

    private List<Map<String, Object>> answers;

    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
