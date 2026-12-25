package com.cloudflow.gateway.reactive;

import com.cloudflow.common.redis.config.SysConfigChangeEvent;
import com.cloudflow.common.redis.config.SysConfigChangeListener;
import com.cloudflow.common.redis.config.SysConfigKeys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 网关纯响应式系统配置缓存服务。
 *
 * <p>启动期与变更订阅均通过 {@link ReactiveStringRedisTemplate} 异步刷新本地内存缓存，
 * 请求过滤链路只读内存，彻底消除网关在 Netty EventLoop 线程上的同步阻塞 Redis IO。</p>
 */
@Slf4j
@Component
public class ReactiveSysConfigService {

    private static final String GLOBAL_PREFIX = "sys:config:global:";

    private static final List<String> GATEWAY_PRELOAD_KEYS = List.of(
            SysConfigKeys.GATEWAY_DEFAULT_TENANT_ID,
            SysConfigKeys.GATEWAY_AUTH_WHITELIST,
            SysConfigKeys.GATEWAY_TENANT_STATUS_CACHE_SECONDS,
            SysConfigKeys.GATEWAY_TENANT_STATUS_CACHE_MAX_SIZE,
            SysConfigKeys.GATEWAY_TENANT_STATUS_TIMEOUT_SECONDS,
            SysConfigKeys.SECURITY_TOKEN_EXPIRATION,
            SysConfigKeys.SECURITY_TOKEN_REFRESH_TIME
    );

    private final ReactiveStringRedisTemplate reactiveStringRedisTemplate;
    private final ReactiveRedisMessageListenerContainer listenerContainer;
    private final ObjectProvider<List<SysConfigChangeListener>> listenerProvider;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public ReactiveSysConfigService(
            ReactiveStringRedisTemplate reactiveStringRedisTemplate,
            ReactiveRedisMessageListenerContainer listenerContainer,
            ObjectProvider<List<SysConfigChangeListener>> listenerProvider) {
        this.reactiveStringRedisTemplate = reactiveStringRedisTemplate;
        this.listenerContainer = listenerContainer;
        this.listenerProvider = listenerProvider;
    }

    @PostConstruct
    public void init() {
        Flux.fromIterable(GATEWAY_PRELOAD_KEYS)
                .flatMap(this::refreshKey)
                .doOnComplete(() -> notifyListeners(new SysConfigChangeEvent(SysConfigKeys.GATEWAY_AUTH_WHITELIST, "GLOBAL", null, "PRELOAD")))
                .onErrorContinue((err, key) -> log.warn("预加载网关配置失败 key={} err={}", key, err.getMessage()))
                .subscribe();

        listenerContainer.receive(ChannelTopic.of(SysConfigKeys.CONFIG_CHANGE_CHANNEL))
                .map(ReactiveSubscription.Message::getMessage)
                .flatMap(body -> {
                    SysConfigChangeEvent event = SysConfigChangeEvent.decode(body);
                    if (event == null || !StringUtils.hasText(event.configKey())) {
                        return Mono.empty();
                    }
                    return refreshKey(event.configKey())
                            .doFinally(signal -> notifyListeners(event));
                })
                .onErrorContinue((err, val) -> log.warn("订阅系统配置变更异常: {}", err.getMessage()))
                .subscribe();
    }

    private Mono<Void> refreshKey(String key) {
        return reactiveStringRedisTemplate.opsForValue().get(GLOBAL_PREFIX + key)
                .map(ReactiveSysConfigService::unwrapJsonString)
                .doOnNext(value -> cache.put(key, value))
                .switchIfEmpty(Mono.fromRunnable(() -> cache.remove(key)))
                .onErrorResume(err -> {
                    log.warn("异步读取系统配置失败 key={} err={}", key, err.getMessage());
                    return Mono.empty();
                })
                .then();
    }

    private void notifyListeners(SysConfigChangeEvent event) {
        List<SysConfigChangeListener> listeners = listenerProvider.getIfAvailable(List::of);
        for (SysConfigChangeListener listener : listeners) {
            try {
                listener.onSysConfigChanged(event);
            } catch (Exception ex) {
                log.warn("通知网关配置监听器失败 key={} listener={} err={}",
                        event.configKey(), listener.getClass().getName(), ex.getMessage());
            }
        }
    }

    public String getString(String key, String defaultValue) {
        String value = cache.get(key);
        return StringUtils.hasText(value) ? value : defaultValue;
    }

    public int getInt(String key, int defaultValue) {
        String value = cache.get(key);
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    public long getLong(String key, long defaultValue) {
        String value = cache.get(key);
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    public List<String> getCsv(String key, List<String> defaultValue) {
        String value = cache.get(key);
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
    }

    private static String unwrapJsonString(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }
}
