package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrDisputeMediationPayload {

    private Long id;

    private Long tenantId;
    private Long disputeId;
    private Long mediatorId;
    private LocalDate mediationDate;
    private String location;
    private String processSummary;
    private String result;
    private String agreementUrl;
    private LocalDateTime signedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
}
