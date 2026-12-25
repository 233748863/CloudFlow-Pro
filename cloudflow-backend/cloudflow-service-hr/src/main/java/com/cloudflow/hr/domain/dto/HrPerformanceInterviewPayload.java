package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * HR-P1-3 绩效面谈记录。
 */
@Data
public class HrPerformanceInterviewPayload {

    private Long id;

    private Long tenantId;
    private Long objectiveId;
    private Long resultId;
    private Long evaluateeId;
    private String evaluateeName;
    private Long interviewerId;
    private String interviewerName;
    private Long hrObserverId;
    private String hrObserverName;
    private LocalDateTime interviewTime;
    private String location;
    private Integer durationMinutes;
    private String consensus;

    private JsonNode improvementItems;

    private String employeeFeedback;
    private String managerComment;

    private JsonNode attachmentUrls;

    private String status;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
