package com.cloudflow.gateway.filter;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Cache;
import com.cloudflow.common.redis.config.SysConfigChangeEvent;
import com.cloudflow.common.redis.config.SysConfigChangeListener;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.gateway.reactive.ReactiveSysConfigService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * 租户运营状态网关侧拦截器（P2.4）。
 *
 * 业务背景：
 * - 运营在 sys_tenant 把某租户 status='1' 停用、或 expire_time 设为过去
 * - 该租户已签发的 token 仍有效（最长 24h），下游 Sa-Token 不会主动失活
 * - 因此必须在网关每次请求都校验"租户运营状态"，否则停用形同虚设
 *
 * 设计：
 * - Caffeine 本地缓存 60s（默认）；缓存命中直接返回，避免对 auth 服务的高并发轰炸
 * - 缓存未命中通过 WebClient 调 auth 服务 `/inner/auth/tenant/status/{id}`，
 *   走 spring-cloud-loadbalancer + @LoadBalanced 服务发现
 * - 调用失败回退为"允许通过"（fail-open）防止 auth 服务波动连带网关熔断；
 *   真正的拦截兜底由业务侧的 Sa-Token 验证 + DataPermission 解决
 */
@Slf4j
@Component
public class TenantStatusChecker implements SysConfigChangeListener {

    /** auth 服务在 Nacos 注册的服务名 */
    private static final String AUTH_SERVICE_NAME = "cloudflow-auth";

    private final WebClient webClient;
    private final ReactiveSysConfigService reactiveSysConfigService;

    private Cache<Long, TenantAccessState> cache;

    public record TenantAccessState(boolean available, boolean readOnly, String reason) {
        public static TenantAccessState allow() {
            return new TenantAccessState(true, false, "OK");
        }

        public static TenantAccessState readOnly(String reason) {
            return new TenantAccessState(true, true, reason == null ? "EXPIRED_READONLY" : reason);
        }

        public static TenantAccessState deny(String reason) {
            return new TenantAccessState(false, false, reason == null ? "DISABLED" : reason);
        }
    }

    public TenantStatusChecker(WebClient.Builder tenantStatusWebClientBuilder,
                               ReactiveSysConfigService reactiveSysConfigService) {
        this.webClient = tenantStatusWebClientBuilder.build();
        this.reactiveSysConfigService = reactiveSysConfigService;
    }

    @PostConstruct
    public void init() {
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(reactiveSysConfigService.getLong(
                        SysConfigKeys.GATEWAY_TENANT_STATUS_CACHE_SECONDS,
                        60L)))
                .maximumSize(reactiveSysConfigService.getLong(
                        SysConfigKeys.GATEWAY_TENANT_STATUS_CACHE_MAX_SIZE,
                        1024L))
                .build();
    }

    /**
     * @return Mono.just(true) 可通过；Mono.just(false) 拒绝
     */
    public Mono<Boolean> isAvailable(Long tenantId) {
        return checkAccess(tenantId).map(TenantAccessState::available);
    }

    /**
     * 返回租户详细访问态：正常可用、到期只读宽限期或完全停用。
     */
    public Mono<TenantAccessState> checkAccess(Long tenantId) {
        if (tenantId == null) {
            return Mono.just(TenantAccessState.allow());
        }
        TenantAccessState cached = cache.getIfPresent(tenantId);
        if (cached != null) {
            return Mono.just(cached);
        }
        return webClient.get()
                .uri("http://" + AUTH_SERVICE_NAME + "/inner/auth/tenant/status/{id}", tenantId)
                .retrieve()
                .bodyToMono(TenantStatusResponse.class)
                .timeout(Duration.ofSeconds(reactiveSysConfigService.getLong(
                        SysConfigKeys.GATEWAY_TENANT_STATUS_TIMEOUT_SECONDS,
                        3L)))
                .map(response -> {
                    if (response == null || response.data() == null) {
                        throw new IllegalStateException("empty tenant status wrapper");
                    }
                    TenantStatus data = response.data();
                    if (Boolean.FALSE.equals(data.available())) {
                        return TenantAccessState.deny(data.reason());
                    }
                    if (Boolean.TRUE.equals(data.readOnly())) {
                        return TenantAccessState.readOnly(data.reason());
                    }
                    return TenantAccessState.allow();
                })
                .doOnNext(state -> cache.put(tenantId, state))
                .onErrorResume(ex -> {
                    log.warn("查询租户状态失败，fail-open 放行: tenantId={}, err={}", tenantId, ex.getMessage());
                    return Mono.just(TenantAccessState.allow());
                });
    }

    private record TenantStatusResponse(TenantStatus data) {}

    private record TenantStatus(Boolean available, Boolean readOnly, String reason) {}

    @Override
    public void onSysConfigChanged(SysConfigChangeEvent event) {
        String key = event.configKey();
        if (SysConfigKeys.GATEWAY_TENANT_STATUS_CACHE_SECONDS.equals(key)
                || SysConfigKeys.GATEWAY_TENANT_STATUS_CACHE_MAX_SIZE.equals(key)) {
            init();
            log.info("网关租户状态缓存配置已刷新: key={}", key);
        }
    }
}
