package com.cloudflow.common.sensitive.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import jakarta.servlet.Filter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 敏感字段自动脱敏配置。
 */
@AutoConfiguration
@ConditionalOnClass({ObjectMapper.class, Jackson2ObjectMapperBuilderCustomizer.class})
public class SensitiveAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "cloudFlowSensitiveJacksonCustomizer")
    public Jackson2ObjectMapperBuilderCustomizer cloudFlowSensitiveJacksonCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("cloudflow-sensitive-module");
            module.setSerializerModifier(new SensitiveBeanSerializerModifier());
            builder.modulesToInstall(modules -> modules.add(module));
        };
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass({Filter.class, FilterRegistrationBean.class})
    static class SensitiveServletFilterConfiguration {

        @Bean
        @ConditionalOnMissingBean(name = "cloudFlowSensitiveContextFilter")
        public FilterRegistrationBean<SensitiveContextFilter> cloudFlowSensitiveContextFilter() {
            FilterRegistrationBean<SensitiveContextFilter> registration = new FilterRegistrationBean<>();
            registration.setFilter(new SensitiveContextFilter());
            registration.setName("cloudFlowSensitiveContextFilter");
            registration.addUrlPatterns("/*");
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
            return registration;
        }
    }
}
