package com.cloudflow.auth.domain.vo;

import com.cloudflow.auth.portal.PortalAuthenticationService;
import lombok.Builder;
import lombok.Data;

/**
 * 客户门户首屏统一初始化视图（合并 /status 与 /session 为单接口）
 */
@Data
@Builder
public class PortalBootstrapVO {
    private String tenantCode;
    private String notice;
    private boolean authenticated;
    private PortalAuthenticationService.SessionView session;
}
