package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程版本回滚结果视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionRollbackVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String versionId;
    private String versionNumber;
    private String message;
    private Boolean hasRunningInstances;
    private Boolean requireConfirmation;
    private List<String> affectedWorkflows;
}
