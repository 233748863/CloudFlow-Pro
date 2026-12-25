package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrPositionFamilyPayload {

    private Long id;

    private Long tenantId;
    private String familyCode;
    private String familyName;
    private String description;
    private Integer sortOrder;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;
}
