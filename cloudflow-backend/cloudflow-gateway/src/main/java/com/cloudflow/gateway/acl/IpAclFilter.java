package com.cloudflow.gateway.acl;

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
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 网关纯响应式 IP 访问控制过滤器（顺序 -175，位于认证之前）。
 *
 * <p>启动期与收到 pubsub RELOAD 事件时均通过 {@link ReactiveStringRedisTemplate}
 * 异步加载规则至本地内存快照，请求链路 0 阻塞 IO。</p>
 */
@Slf4j
@Component
public class IpAclFilter implements GlobalFilter, Ordered {

    public static final String REDIS_HASH_KEY = "cloudflow:acl:ip:active";
    public static final String REDIS_CHANNEL = "cloudflow:acl:ip";
    public static final String RELOAD_MESSAGE = "RELOAD";

    private final AtomicReference<List<IpAclSnapshot>> activeRulesRef = new AtomicReference<>(List.of());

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
                .onErrorContinue((err, val) -> log.warn("IP 黑白名单订阅异常: {}", err.getMessage()))
                .subscribe();
    }

    private Mono<Void> reloadFromRedis() {
        return reactiveStringRedisTemplate.opsForHash().entries(REDIS_HASH_KEY)
                .collectList()
                .doOnNext(entries -> {
                    List<IpAclSnapshot> snapshots = new ArrayList<>(entries.size());
                    LocalDateTime now = LocalDateTime.now();
                    for (java.util.Map.Entry<Object, Object> entry : entries) {
                        try {
                            IpAclSnapshot rule = objectMapper.readValue(
                                    String.valueOf(entry.getValue()), IpAclSnapshot.class);
                            if (rule == null || !StringUtils.hasText(rule.getIpPattern())) {
                                continue;
                            }
                            if (rule.getExpireAt() != null && rule.getExpireAt().isBefore(now)) {
                                continue;
                            }
                            snapshots.add(rule);
                        } catch (Exception ex) {
                            log.warn("解析 IP 黑白名单规则失败 key={} err={}", entry.getKey(), ex.getMessage());
                        }
                    }
                    snapshots.sort(Comparator.comparingInt(r -> r.getPriority() == null ? 100 : r.getPriority()));
                    activeRulesRef.set(snapshots);
                    log.info("IP 黑白名单缓存已异步刷新, 规则数={}", snapshots.size());
                })
                .onErrorResume(err -> {
                    log.error("异步加载 IP 黑白名单失败: {}", err.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        List<IpAclSnapshot> rules = activeRulesRef.get();
        if (rules.isEmpty()) {
            return chain.filter(exchange);
        }
        ServerHttpRequest request = exchange.getRequest();
        String ip = resolveClientIp(exchange);
        Long requestTenantId = resolveRequestTenantId(request);

        for (IpAclSnapshot rule : rules) {
            if (!"ACTIVE".equalsIgnoreCase(rule.getStatus())) {
                continue;
            }
            if (!matchesTenantScope(rule.getTenantId(), requestTenantId)) {
                continue;
            }
            if (!ipMatches(ip, rule)) {
                continue;
            }
            if ("WHITE".equalsIgnoreCase(rule.getMode())) {
                return chain.filter(exchange);
            }
            if ("BLACK".equalsIgnoreCase(rule.getMode())) {
                log.warn("IP {} 命中黑名单 rule={} path={}", ip, rule.getRuleCode(), request.getURI().getPath());
                return forbidden(exchange, rule.getRuleCode(), "IP 被黑名单禁止访问");
            }
        }
        return chain.filter(exchange);
    }

    boolean ipMatches(String ip, IpAclSnapshot rule) {
        if (!StringUtils.hasText(ip) || !StringUtils.hasText(rule.getIpPattern())) {
            return false;
        }
        String type = StringUtils.hasText(rule.getRuleType()) ? rule.getRuleType().toUpperCase() : "EXACT";
        try {
            return switch (type) {
                case "CIDR" -> cidrMatches(ip, rule.getIpPattern());
                case "RANGE" -> rangeMatches(ip, rule.getIpPattern());
                default -> rule.getIpPattern().equals(ip);
            };
        } catch (Exception e) {
            log.warn("IP 匹配异常 ip={} rule={} err={}", ip, rule.getIpPattern(), e.getMessage());
            return false;
        }
    }

    private boolean cidrMatches(String ip, String cidr) throws Exception {
        int slash = cidr.indexOf('/');
        if (slash < 0) {
            return cidr.equals(ip);
        }
        String base = cidr.substring(0, slash);
        int prefix = Integer.parseInt(cidr.substring(slash + 1));
        byte[] ipBytes = InetAddress.getByName(ip).getAddress();
        byte[] baseBytes = InetAddress.getByName(base).getAddress();
        if (ipBytes.length != baseBytes.length) {
            return false;
        }
        int fullBytes = prefix / 8;
        int rem = prefix % 8;
        for (int i = 0; i < fullBytes; i++) {
            if (ipBytes[i] != baseBytes[i]) {
                return false;
            }
        }
        if (rem == 0) {
            return true;
        }
        int mask = 0xFF << (8 - rem);
        return (ipBytes[fullBytes] & mask) == (baseBytes[fullBytes] & mask);
    }

    private boolean rangeMatches(String ip, String range) throws Exception {
        int dash = range.indexOf('-');
        if (dash < 0) {
            return range.equals(ip);
        }
        long ipLong = ipToLong(ip);
        long lo = ipToLong(range.substring(0, dash).trim());
        long hi = ipToLong(range.substring(dash + 1).trim());
        return ipLong >= Math.min(lo, hi) && ipLong <= Math.max(lo, hi);
    }

    private long ipToLong(String ip) throws Exception {
        byte[] bytes = InetAddress.getByName(ip).getAddress();
        long value = 0L;
        for (byte b : bytes) {
            value = (value << 8) | (b & 0xFF);
        }
        return value;
    }

    private boolean matchesTenantScope(Long ruleTenantId, Long requestTenantId) {
        if (ruleTenantId == null || ruleTenantId <= 0L) {
            return true;
        }
        return requestTenantId != null && ruleTenantId.equals(requestTenantId);
    }

    private Long resolveRequestTenantId(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst("X-Tenant-Id");
        if (!StringUtils.hasText(header)) {
            return null;
        }
        try {
            return Long.valueOf(header.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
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

    private Mono<Void> forbidden(ServerWebExchange exchange, String code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        response.getHeaders().add("X-Acl-Rule", code == null ? "" : code);
        String body = "{\"code\":403,\"msg\":\"" + message + "\",\"rule\":\"" + (code == null ? "" : code) + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -175;
    }
}
