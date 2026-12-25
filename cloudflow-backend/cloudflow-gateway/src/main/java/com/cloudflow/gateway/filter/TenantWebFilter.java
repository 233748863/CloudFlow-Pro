package com.cloudflow.gateway.filter;

import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.security.oauth2.OAuthPaths;
import com.cloudflow.common.security.portal.PortalPaths;
import com.cloudflow.gateway.reactive.ReactiveSysConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * WebFlux 租户过滤器 - 用于 Gateway。
 * 从请求头提取租户 ID，缺失时从纯响应式内存配置回退默认值，零阻塞 IO。
 */
@Slf4j
@Component
public class TenantWebFilter implements WebFilter, Ordered {

    private final ReactiveSysConfigService reactiveSysConfigService;

    public TenantWebFilter(ReactiveSysConfigService reactiveSysConfigService) {
        this.reactiveSysConfigService = reactiveSysConfigService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (PortalPaths.portal(path) || OAuthPaths.offloaded(path)) {
            ServerHttpRequest request = exchange.getRequest().mutate().headers(headers -> {
                headers.remove(SecurityConstants.TENANT_ID_HEADER);
                headers.remove("X-User-Tenant-Id");
            }).build();
            return chain.filter(exchange.mutate().request(request).build());
        }
        String resolvedTenantId = exchange.getRequest().getHeaders().getFirst(SecurityConstants.TENANT_ID_HEADER);
        if (!StringUtils.hasText(resolvedTenantId)) {
            resolvedTenantId = reactiveSysConfigService.getString(SysConfigKeys.GATEWAY_DEFAULT_TENANT_ID, "100000");
            log.debug("未找到租户ID，使用默认值: {}", resolvedTenantId);
        } else {
            log.debug("从请求头获取租户ID: {}", resolvedTenantId);
        }

        final String tenantId = resolvedTenantId;
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> headers.set(SecurityConstants.TENANT_ID_HEADER, tenantId))
                .build();
        return chain.filter(exchange.mutate().request(request).build())
                .contextWrite(ctx -> ctx.put("tenantId", tenantId));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
