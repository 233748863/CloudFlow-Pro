package com.cloudflow.workflow.domain.dto.inner;

import java.io.Serializable;
import lombok.Data;

@Data
public class BusinessProcessInvalidateReq implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private String processInstanceId;
    private String businessType;
    private Long businessId;
    private String businessKey;
    private String reason;
}
