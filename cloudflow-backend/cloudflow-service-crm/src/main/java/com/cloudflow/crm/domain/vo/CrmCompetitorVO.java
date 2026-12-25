package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CrmCompetitorVO {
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
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
