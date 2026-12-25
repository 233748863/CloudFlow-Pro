package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrPositionPayload {

    private Long id;

    private Long tenantId;
    private String positionCode;
    private String positionName;
    private Long familyId;
    private Long levelId;
    private Long postId;
    private String jobDescription;
    private String requirements;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
