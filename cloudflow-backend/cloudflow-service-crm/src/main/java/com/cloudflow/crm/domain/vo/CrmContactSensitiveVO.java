package com.cloudflow.crm.domain.vo;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import lombok.Data;

/**
 * CRM 联系人敏感字段受控明文视图 VO。
 * <p>
 * 字段仍声明 @Sensitive，仅当经权限校验与审计留痕开启 SensitiveContext 后才输出明文。
 */
@Data
public class CrmContactSensitiveVO {
    private Long contactId;
    private Long customerId;
    @Sensitive(type = SensitiveType.PHONE)
    private String mobile;
    @Sensitive(type = SensitiveType.PHONE)
    private String phone;
    @Sensitive(type = SensitiveType.EMAIL)
    private String email;
    private Integer version;
}
