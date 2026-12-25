package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * HR 统一工作流发件箱作废载荷。
 */
@Data
public class HrWorkflowCancelPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tenantId;

    private String businessType;

    private Long businessId;

    private String processInstanceId;

    private String reason;
}
