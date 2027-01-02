package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 公开租户选项视图对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthTenantOptionVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private String tenantCode;
    private String tenantName;
    private boolean platform;

    public AuthTenantOptionVO(Long tenantId, String tenantCode, String tenantName) {
        this.tenantId = tenantId;
        this.tenantCode = tenantCode;
        this.tenantName = tenantName;
        this.platform = false;
    }
}
