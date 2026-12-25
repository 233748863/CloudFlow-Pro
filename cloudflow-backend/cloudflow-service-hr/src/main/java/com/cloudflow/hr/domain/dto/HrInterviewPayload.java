package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrInterviewPayload {

    private Long id;

    private Long tenantId;
    private Long candidateId;
    private String interviewRound;
    private String interviewType;
    private LocalDateTime interviewTime;
    private LocalDateTime interviewEndTime;
    private String location;
    private String evaluation;
    private BigDecimal score;
    private String result;
    private String status;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private List<Long> interviewerIds;

    private List<String> interviewerNames;
}
