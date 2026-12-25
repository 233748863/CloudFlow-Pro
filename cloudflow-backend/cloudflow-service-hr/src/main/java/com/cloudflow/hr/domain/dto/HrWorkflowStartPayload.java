package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * HR 统一工作流发件箱启动载荷。
 */
@Data
public class HrWorkflowStartPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tenantId;

    private String businessType;

    private Long businessId;

    private String businessNo;

    private String processDefinitionKey;

    private String processTitle;

    private Long startUserId;

    private String reservationToken;

    private Map<String, Object> variables;
}
