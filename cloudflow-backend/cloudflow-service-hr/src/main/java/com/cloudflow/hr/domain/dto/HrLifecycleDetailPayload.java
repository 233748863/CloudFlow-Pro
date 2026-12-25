package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrLifecycleDetailPayload {

    private Long id;

    private Long tenantId;
    private Long applicationId;
    private String detailType;

    private JsonNode detailJson;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
