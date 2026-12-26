package com.cloudflow.auth.domain.dto;

import lombok.Data;

@Data
public class InnerWorkflowOwnedFileQueryDTO {
    private Long tenantId;
    private String userName;
    private Long fileId;
    private String definitionId;
    private String instanceId;
    private String fieldPath;
}
