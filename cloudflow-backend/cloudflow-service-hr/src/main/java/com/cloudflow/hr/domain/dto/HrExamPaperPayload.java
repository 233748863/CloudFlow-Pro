package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class HrExamPaperPayload {

    private Long id;

    private Long tenantId;
    private Long courseId;
    private String paperName;
    private BigDecimal totalScore;
    private BigDecimal passScore;
    private Integer durationMinutes;
    private Integer questionCount;

    private List<Long> questionIds;

    private String generateMode;

    private Map<String, Object> config;

    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
