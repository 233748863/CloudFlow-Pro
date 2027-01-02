package com.cloudflow.common.redis.feature;

import com.cloudflow.common.redis.metering.TenantUsageRecorder;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * 灰度开关读取/切面与实时资源用量计量自动配置。
 */
@Slf4j
@AutoConfiguration
@ConditionalOnClass(StringRedisTemplate.class)
public class FeatureAndMeteringAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public RedisFeatureFlagReader redisFeatureFlagReader(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectProvider<ObjectMapper> objectMapperProvider) {
        return new RedisFeatureFlagReader(
                redisTemplateProvider.getIfAvailable(),
                objectMapperProvider.getIfAvailable(ObjectMapper::new));
    }

    @Bean
    @ConditionalOnMissingBean
    public FeatureFlagAspect featureFlagAspect(RedisFeatureFlagReader reader) {
        return new FeatureFlagAspect(reader);
    }

    @Bean
    @ConditionalOnMissingBean
    public TenantUsageRecorder tenantUsageRecorder(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        return new TenantUsageRecorder(redisTemplateProvider.getIfAvailable());
    }

    @Bean
    @ConditionalOnBean(RedisConnectionFactory.class)
    public RedisMessageListenerContainer featureFlagInvalidateListenerContainer(
            RedisConnectionFactory connectionFactory,
            RedisFeatureFlagReader reader) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) -> {
            reader.invalidateLocalCache();
            log.debug("收到灰度开关失效广播，已清空本地缓存");
        }, ChannelTopic.of(RedisFeatureFlagReader.INVALIDATE_CHANNEL));
        return container;
    }
}
