package com.cloudflow.gateway.ratelimit;

import com.cloudflow.gateway.filter.AuthFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * GOV-P1-1 API 动态限流过滤器（网关纯响应式版，order = -80）。
 *
 * <p>位于 {@link AuthFilter} (-100) 与 {@link com.cloudflow.gateway.acl.BlacklistFilter} (-90) 之后，
 * 优先消费已验签的可信 {@code userId}/{@code tenantId}，且规则加载与计数全链路使用
 * {@link ReactiveStringRedisTemplate} 非阻塞执行。</p>
 */
@Slf4j
@Component
public class DynamicRateLimitFilter implements GlobalFilter, Ordered {

    public static final String REDIS_HASH_KEY = "cloudflow:ratelimit:rules:active";
    public static final String REDIS_CHANNEL = "cloudflow:ratelimit:rules";
    public static final String RELOAD_MESSAGE = "RELOAD";

    private static final String COUNTER_KEY_PREFIX = "ratelimit:";
    private static final DefaultRedisScript<Long> COUNT_WINDOW = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); "
                    + "if redis.call('TTL', KEYS[1]) < 0 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end; "
                    + "return count;", Long.class);

    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final AtomicReference<List<SysApiRatelimitRuleSnapshot>> activeRulesRef = new AtomicReference<>(List.of());

    @Autowired
    private ReactiveStringRedisTemplate reactiveStringRedisTemplate;

    @Autowired
    private ReactiveRedisMessageListenerContainer reactiveRedisMessageListenerContainer;

    @Autowired
    private ObjectMapper objectMapper;

    @PostConstruct
    public void init() {
        reloadFromRedis().subscribe();
        reactiveRedisMessageListenerContainer.receive(ChannelTopic.of(REDIS_CHANNEL))
                .map(ReactiveSubscription.Message::getMessage)
                .flatMap(msg -> RELOAD_MESSAGE.equalsIgnoreCase(msg) ? reloadFromRedis() : Mono.empty())
                .onErrorContinue((err, val) -> log.warn("API 限流规则订阅异常: {}", err.getMessage()))
                .subscribe();
        log.info("DynamicRateLimitFilter 已订阅 Redis 通道 {}", REDIS_CHANNEL);
    }

    private Mono<Void> reloadFromRedis() {
        return reactiveStringRedisTemplate.opsForHash().entries(REDIS_HASH_KEY)
                .collectList()
                .doOnNext(entries -> {
                    List<SysApiRatelimitRuleSnapshot> snapshots = new ArrayList<>(entries.size());
                    for (Map.Entry<Object, Object> entry : entries) {
                        try {
                            SysApiRatelimitRuleSnapshot rule = objectMapper.readValue(
                                    String.valueOf(entry.getValue()), SysApiRatelimitRuleSnapshot.class);
                            if (rule != null && rule.getId() != null && StringUtils.hasText(rule.getPathPattern())) {
                                snapshots.add(rule);
                            }
                        } catch (Exception ex) {
                            log.warn("解析 API 限流规则失败 key={} err={}", entry.getKey(), ex.getMessage());
                        }
                    }
                    snapshots.sort(Comparator.comparingInt(r -> r.getPriority() == null ? 100 : r.getPriority()));
                    activeRulesRef.set(snapshots);
                    log.info("API 限流规则缓存已异步刷新, 规则数={}", snapshots.size());
                })
                .onErrorResume(err -> {
                    log.error("异步加载 API 限流规则失败: {}", err.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        List<SysApiRatelimitRuleSnapshot> rules = activeRulesRef.get();
        if (rules.isEmpty()) {
            return chain.filter(exchange);
        }

        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod() == null ? "GET" : request.getMethod().name();
        Long verifiedTenantId = resolveVerifiedTenantId(exchange);

        SysApiRatelimitRuleSnapshot hit = matchRule(rules, path, method, verifiedTenantId);
        if (hit == null) {
            return chain.filter(exchange);
        }

        String dimensionKey = resolveDimensionKey(exchange, hit.getDimension());
        String counterKey = COUNTER_KEY_PREFIX + hit.getId() + ":" + dimensionKey;
        int rps = hit.getRps() == null ? 0 : hit.getRps();
        int burst = hit.getBurst() == null ? rps : Math.max(rps, hit.getBurst());
        int windowSeconds = hit.getWindowSeconds() == null || hit.getWindowSeconds() <= 0 ? 1 : hit.getWindowSeconds();
        if (rps <= 0) {
            return chain.filter(exchange);
        }

        return reactiveStringRedisTemplate.execute(COUNT_WINDOW, List.of(counterKey), List.of(String.valueOf(windowSeconds)))
                .single()
                .onErrorResume(err -> {
                    log.warn("API 限流计数异常 rule={} key={} err={}", hit.getRuleCode(), counterKey, err.getMessage());
                    return Mono.just(0L);
                })
                .flatMap(count -> {
                    if (count <= burst) {
                        return chain.filter(exchange);
                    }
                    return onExceeded(exchange, chain, hit, count);
                });
    }

    private SysApiRatelimitRuleSnapshot matchRule(List<SysApiRatelimitRuleSnapshot> rules, String path, String method, Long verifiedTenantId) {
        for (SysApiRatelimitRuleSnapshot rule : rules) {
            if (!"ACTIVE".equalsIgnoreCase(rule.getStatus())) {
                continue;
            }
            Long ruleTenantId = rule.getTenantId();
            if (ruleTenantId != null && ruleTenantId > 0L
                    && (verifiedTenantId == null || !ruleTenantId.equals(verifiedTenantId))) {
                continue;
            }
            String httpMethod = rule.getHttpMethod();
            if (StringUtils.hasText(httpMethod) && !"ALL".equalsIgnoreCase(httpMethod)
                    && !httpMethod.equalsIgnoreCase(method)) {
                continue;
            }
            String pattern = rule.getPathPattern();
            if (StringUtils.hasText(pattern) && pathMatcher.match(pattern, path)) {
                return rule;
            }
        }
        return null;
    }

    private Long resolveVerifiedTenantId(ServerWebExchange exchange) {
        String verifiedTenant = exchange.getAttribute(AuthFilter.VERIFIED_TENANT_ID);
        String candidate = verifiedTenant;
        if (!StringUtils.hasText(candidate) && exchange.getRequest().getHeaders() != null) {
            candidate = exchange.getRequest().getHeaders().getFirst("X-Tenant-Id");
        }
        if (!StringUtils.hasText(candidate)) {
            return null;
        }
        try {
            return Long.valueOf(candidate.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String resolveDimensionKey(ServerWebExchange exchange, String dimension) {
        if (!StringUtils.hasText(dimension)) {
            dimension = "IP";
        }
        switch (dimension.toUpperCase()) {
            case "GLOBAL":
                return "GLOBAL";
            case "USER":
                return resolveUserKey(exchange);
            case "TENANT":
                String verifiedTenant = exchange.getAttribute(AuthFilter.VERIFIED_TENANT_ID);
                if (StringUtils.hasText(verifiedTenant)) {
                    return verifiedTenant;
                }
                String tenantId = exchange.getRequest().getHeaders().getFirst("X-Tenant-Id");
                return StringUtils.hasText(tenantId) ? tenantId : "anonymous";
            case "IP":
            default:
                return resolveClientIp(exchange);
        }
    }

    private String resolveUserKey(ServerWebExchange exchange) {
        String verifiedUserId = exchange.getAttribute(AuthFilter.VERIFIED_USER_ID);
        if (StringUtils.hasText(verifiedUserId)) {
            return verifiedUserId;
        }
        String authorization = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7);
            return token.length() <= 16 ? token : token.substring(token.length() - 16);
        }
        return resolveClientIp(exchange);
    }

    private String resolveClientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        if (exchange.getRequest().getRemoteAddress() != null
                && exchange.getRequest().getRemoteAddress().getAddress() != null) {
            return exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }

    private Mono<Void> onExceeded(ServerWebExchange exchange, GatewayFilterChain chain,
                                  SysApiRatelimitRuleSnapshot rule, long count) {
        String strategy = StringUtils.hasText(rule.getRejectStrategy()) ? rule.getRejectStrategy() : "REJECT";
        if ("LOG".equalsIgnoreCase(strategy) || "QUEUE".equalsIgnoreCase(strategy)) {
            log.warn("API 限流命中(放行) rule={} path={} dim={} rps={} burst={} count={}",
                    rule.getRuleCode(), exchange.getRequest().getURI().getPath(),
                    rule.getDimension(), rule.getRps(), rule.getBurst(), count);
            return chain.filter(exchange);
        }
        log.warn("API 限流命中(拒绝) rule={} path={} dim={} rps={} burst={} count={}",
                rule.getRuleCode(), exchange.getRequest().getURI().getPath(),
                rule.getDimension(), rule.getRps(), rule.getBurst(), count);
        return tooManyRequests(exchange, rule);
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, SysApiRatelimitRuleSnapshot rule) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        response.getHeaders().add("Retry-After", "1");
        response.getHeaders().add("X-RateLimit-Rule", rule.getRuleCode() == null ? "" : rule.getRuleCode());
        String body = "{\"code\":429,\"msg\":\"请求过于频繁，请稍后再试\",\"rule\":\""
                + (rule.getRuleCode() == null ? "" : rule.getRuleCode()) + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -80;
    }
}
