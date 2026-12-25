package com.cloudflow.common.security.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.interceptor.UserContextInterceptor;
import com.cloudflow.common.security.portal.PortalPaths;
import com.cloudflow.common.security.portal.PortalRequestInterceptor;
import com.cloudflow.common.tenant.TenantInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * MVC 安全配置。
 * 统一接入 Sa-Token 登录校验，并在鉴权通过后同步用户和租户上下文。
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityWebMvcConfig implements WebMvcConfigurer {

    private static final String SA_JUST_CREATED_KEY = "JUST_CREATED_";

    private static final String[] EXCLUDE_PATHS = {
            "/im/callback/{configId:[1-9][0-9]{0,18}}", "/auth/im/callback/{configId:[1-9][0-9]{0,18}}",
            "/im/WECOM/availability", "/auth/im/WECOM/availability",
            "/im/WECOM/auth-url", "/auth/im/WECOM/auth-url",
            "/im/WECOM/callback", "/auth/im/WECOM/callback",
            "/im/WECOM/binding-callback", "/auth/im/WECOM/binding-callback",
            "/im/WECOM/totp", "/auth/im/WECOM/totp",
            "/bootstrap",
            "/auth/bootstrap",
            "/session/login",
            "/auth/session/login",
            "/session/totp-verify",
            "/auth/session/totp-verify",
            "/login",
            "/login/totp",
            "/auth/login",
            "/auth/login/totp",
            "/register",
            "/auth/register",
            "/tenant/options",
            "/auth/tenant/options",
            "/legal/public/**",
            "/auth/legal/public/**",
            "/captcha/**",
            "/auth/captcha/**",
            "/doc.html",
            "/webjars/**",
            "/swagger-resources/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/health",
            "/ws/**"
    };

    @Autowired
    private UserContextInterceptor userContextInterceptor;

    @Autowired
    private TenantInterceptor tenantInterceptor;

    @Autowired
    private PortalRequestInterceptor portalRequestInterceptor;

    @Autowired
    private com.cloudflow.common.security.oauth2.OAuthRequestInterceptor oauthRequestInterceptor;

    @Bean
    public SaAnnotationStrategy saAnnotationStrategy() {
        return SaAnnotationStrategy.instance;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(portalRequestInterceptor).addPathPatterns("/**").order(-110);
        registry.addInterceptor(oauthRequestInterceptor).addPathPatterns("/**").order(-109);
        registry.addInterceptor(new SaInterceptor(handler -> {
                    ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                    if (attributes != null && PortalPaths.portal(attributes.getRequest().getRequestURI())) return;
                    if (attributes != null && com.cloudflow.common.security.oauth2.OAuthPaths.offloaded(attributes.getRequest().getRequestURI())) return;
                    if (isTrustedInnerRequest()) {
                        return;
                    }
                    bindTokenToSaStorage();
                    StpUtil.checkLogin();
                }))
                .addPathPatterns("/**")
                .excludePathPatterns(Arrays.asList(EXCLUDE_PATHS))
                .order(-100);

        registry.addInterceptor(userContextInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(Arrays.asList(EXCLUDE_PATHS))
                .order(0);

        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/oauth2/token", "/oauth2/revoke", "/auth/oauth2/token", "/auth/oauth2/revoke")
                .excludePathPatterns(Arrays.asList(EXCLUDE_PATHS))
                .order(1);
    }

    /**
     * 仅对显式约定的 `/inner/**` 内部接口放行登录校验，后续再由 `@Inner` 切面做来源校验。
     */
    private boolean isTrustedInnerRequest() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return false;
        }

        HttpServletRequest request = attributes.getRequest();
        if (request == null) {
            return false;
        }

        return request.getRequestURI().startsWith("/inner/")
                && SecurityConstants.INNER_CALL_VALUE.equals(
                request.getHeader(SecurityConstants.INNER_CALL_HEADER));
    }

    private void bindTokenToSaStorage() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return;
        }

        HttpServletRequest request = attributes.getRequest();
        if (request == null) {
            return;
        }

        String token = AuthCookieSupport.resolveRawToken(request);
        if (token == null || token.isBlank()) {
            return;
        }

        SaHolder.getStorage().set(SA_JUST_CREATED_KEY, toPrefixedToken(token));
    }

    private String toPrefixedToken(String token) {
        String tokenPrefix = SaManager.getConfig().getTokenPrefix();
        if (tokenPrefix == null || tokenPrefix.isBlank()) {
            return token;
        }

        String prefixedValue = tokenPrefix + " ";
        if (token.startsWith(prefixedValue)) {
            return token;
        }
        return prefixedValue + token;
    }

}
