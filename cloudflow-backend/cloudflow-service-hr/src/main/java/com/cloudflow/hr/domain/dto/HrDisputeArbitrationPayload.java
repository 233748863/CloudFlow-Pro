package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrDisputeArbitrationPayload {

    private Long id;

    private Long tenantId;
    private Long disputeId;
    private String arbitrationCommittee;
    private String caseNo;
    private LocalDate acceptedAt;

    private List<String> hearingDates;

    private String awardNo;
    private String awardResult;
    private BigDecimal awardAmount;
    private LocalDate effectiveDate;
    private String awardDocUrl;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
