package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 登录页单接口引导聚合视图对象（GET /auth/bootstrap）
 */
@Data
public class AuthBootstrapVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<AuthTenantOptionVO> tenants;
    private String defaultTenantCode;
    private LegalReleaseVO legalRelease;
    private boolean captchaEnabled;
    private boolean totpFeatureEnabled;
    private int passwordMinLength;
}
