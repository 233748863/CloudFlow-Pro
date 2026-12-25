package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class HrBenefitSchemePayload {

    private Long id;

    private Long tenantId;
    private String schemeCode;
    private String schemeName;
    private String city;
    private LocalDate effectiveDate;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    private JsonNode benefitConfig;
}
