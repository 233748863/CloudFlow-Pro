package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HrCompStructurePayload {

    private Long id;

    private Long tenantId;
    private String structureCode;
    private String structureName;
    private String description;
    private Integer status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    private JsonNode componentConfig;
}
