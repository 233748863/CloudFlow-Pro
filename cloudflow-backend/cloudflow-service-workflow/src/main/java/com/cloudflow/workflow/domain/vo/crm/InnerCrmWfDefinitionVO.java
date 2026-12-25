package com.cloudflow.workflow.domain.vo.crm;

import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的流程定义视图。
 */
@Data
public class InnerCrmWfDefinitionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String definitionId;
    private String processKey;
    private String processName;
    private Integer version;
    private String status;
    private String modelJson;
    private String formId;
    private Boolean latest;
    private Boolean archived;
}
