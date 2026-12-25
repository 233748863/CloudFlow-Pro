package com.cloudflow.crm.domain.vo;

import com.cloudflow.common.core.domain.PageResult;
import lombok.Data;

@Data
public class CrmMassEmailDetailVO {
    private CrmMassEmailVO task;
    private PageResult<CrmMassEmailRecipientVO> recipients;
    private CrmMassEmailPolicyVO policy;
}
