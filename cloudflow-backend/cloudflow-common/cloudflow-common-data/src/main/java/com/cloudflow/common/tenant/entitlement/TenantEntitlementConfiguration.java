package com.cloudflow.common.tenant.entitlement;

import com.cloudflow.common.core.permission.TenantPermissionPolicy;
import com.cloudflow.common.tenant.entitlement.mapper.TenantEntitlementMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@MapperScan("com.cloudflow.common.tenant.entitlement.mapper")
public class TenantEntitlementConfiguration {
    @Bean
    public TenantPermissionPolicy tenantPermissionPolicy(TenantEntitlementMapper mapper,
                                                         PlatformTransactionManager transactions,
                                                         ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                                                         ObjectProvider<ObjectMapper> objectMapperProvider) {
        return new TenantPermissionPolicyService(
                mapper,
                transactions,
                redisTemplateProvider.getIfAvailable(),
                objectMapperProvider.getIfAvailable(ObjectMapper::new));
    }
}
