package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class HrTalentReviewParticipantPayload {

    private Long id;

    private Long tenantId;
    private Long reviewId;
    private Long employeeId;
    private BigDecimal performanceScore;
    private String performanceBand;
    private Integer potentialScore;
    private String potentialBand;
    private Integer gridCell;
    private String calibrationNotes;
    private String developActionSummary;
    private Long decidedBy;
    private LocalDateTime decidedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
