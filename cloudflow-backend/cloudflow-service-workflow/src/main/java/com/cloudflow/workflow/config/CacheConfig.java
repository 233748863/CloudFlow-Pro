package com.cloudflow.workflow.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * 工作流 Redis 缓存配置（带防雪崩抖动与按租户精细失效支持）。
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String WF_DEFINITION_CACHE = "workflow:v2:definition";
    public static final String WF_FORM_CACHE = "workflow:v2:form";
    public static final String WF_DIRECTORY_CACHE = "workflow:v2:directory";

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY
        );
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer(objectMapper);
        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer))
                .disableCachingNullValues();
        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(base.entryTtl(jitter(Duration.ofMinutes(20))))
                .withCacheConfiguration(WF_DEFINITION_CACHE, base.entryTtl(jitter(Duration.ofMinutes(30))))
                .withCacheConfiguration(WF_FORM_CACHE, base.entryTtl(jitter(Duration.ofMinutes(30))))
                .withCacheConfiguration(WF_DIRECTORY_CACHE, base.entryTtl(jitter(Duration.ofMinutes(5))))
                .transactionAware()
                .build();
    }

    private RedisCacheWriter.TtlFunction jitter(Duration duration) {
        return (key, value) -> {
            long baseMs = duration.toMillis();
            long delta = Math.max(1000L, baseMs / 10L);
            return Duration.ofMillis(baseMs + ThreadLocalRandom.current().nextLong(delta));
        };
    }
}
