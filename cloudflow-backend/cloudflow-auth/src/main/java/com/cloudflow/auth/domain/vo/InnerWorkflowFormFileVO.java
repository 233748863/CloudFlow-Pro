package com.cloudflow.auth.domain.vo;

import lombok.Data;

@Data
public class InnerWorkflowFormFileVO {
    private Long fileId;
    private String fileName;
    private Long size;
    private String extension;
    private String owner;
    private String businessId;
    private String definitionId;
    private String fieldPath;
    private String instanceId;
}
