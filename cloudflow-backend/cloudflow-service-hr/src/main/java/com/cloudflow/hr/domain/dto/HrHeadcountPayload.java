package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrHeadcountPayload {

    private Long id;

    private Long tenantId;
    private String targetType;
    private Long targetId;
    private String targetName;
    private Integer approvedCount;
    private Integer actualCount;
    private Integer vacancyCount;
    private LocalDate effectiveDate;
    private LocalDate expiryDate;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
