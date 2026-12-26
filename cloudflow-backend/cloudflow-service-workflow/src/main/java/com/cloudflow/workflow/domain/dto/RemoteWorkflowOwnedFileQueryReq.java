package com.cloudflow.workflow.domain.dto;

import lombok.Data;

@Data
public class RemoteWorkflowOwnedFileQueryReq {
    private Long tenantId;
    private String userName;
    private Long fileId;
    private String definitionId;
    private String instanceId;
    private String fieldPath;
}
