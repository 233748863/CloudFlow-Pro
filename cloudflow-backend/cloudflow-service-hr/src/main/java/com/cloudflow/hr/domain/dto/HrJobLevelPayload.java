package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrJobLevelPayload {

    private Long id;

    private Long tenantId;
    private String levelCode;
    private String levelName;
    private String levelSeries;
    private Integer levelRank;
    private String description;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
