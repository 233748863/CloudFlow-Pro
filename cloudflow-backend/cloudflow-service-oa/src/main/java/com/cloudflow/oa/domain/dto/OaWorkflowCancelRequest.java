package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * OA 业务单据撤单/离职作废流程实例的 Outbox 载荷。
 */
@Data
public class OaWorkflowCancelRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private String businessType;
    private Long businessId;
    private String instanceId;
    private String reason;
}
