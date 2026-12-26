package com.cloudflow.auth.domain.dto;

import java.util.List;
import lombok.Data;

@Data
public class InnerWorkflowFormFileBindDTO {
    private Long tenantId;
    private String definitionId;
    private String instanceId;
    private String userName;
    private String fieldPath;
    private List<Long> fileIds;
}
