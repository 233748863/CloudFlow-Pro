package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmCompetitorSaveDTO {
    private Long competitorId;
    private String competitorCode;
    private String competitorName;
    private String website;
    private String industry;
    private String scale;
    private String strength;
    private String weakness;
    private String ourAdvantage;
    private String ourDisadvantage;
    private String threatLevel;
    private String status;
    private String remark;
    private Integer version;
}
