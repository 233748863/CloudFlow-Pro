package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmTerritoryDTO {
    private Long territoryId;
    private String territoryCode;
    private String territoryName;
    private Long parentId;
    private String levelPath;
    private Integer sortNo;
    private Long ownerId;
    private String status;
    private String remark;
    private Integer version;
}
