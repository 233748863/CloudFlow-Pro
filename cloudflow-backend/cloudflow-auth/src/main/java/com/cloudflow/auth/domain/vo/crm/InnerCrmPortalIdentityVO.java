package com.cloudflow.auth.domain.vo.crm;

import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的客户门户身份视图。
 */
@Data
public class InnerCrmPortalIdentityVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long portalUserId;
    private Long tenantId;
    private Long customerId;
    private Long contactId;
    private String userType;
    private String refBizType;
    private Integer sessionVersion;
    private String status;
    private String tenantStatus;
    private Boolean tenantActive;
}
