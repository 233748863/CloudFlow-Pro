package com.cloudflow.auth.domain.vo;

import com.cloudflow.auth.portal.PortalAuthenticationService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 外部客户门户登录响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PortalLoginVO {
    private String portalToken;
    private String tokenHeader;
    private Long expiresIn;
    private Long idleSeconds;
    private PortalAuthenticationService.SessionView session;
}
