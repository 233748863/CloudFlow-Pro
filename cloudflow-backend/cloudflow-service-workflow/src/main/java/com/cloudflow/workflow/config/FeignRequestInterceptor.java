package com.cloudflow.workflow.config;

import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.context.TraceContext;
import com.cloudflow.common.core.context.UserContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import java.util.concurrent.ExecutorService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Workflow Feign 内部调用头透传拦截器。
 */
@Configuration
public class FeignRequestInterceptor implements RequestInterceptor {

    private final String applicationName;

    public FeignRequestInterceptor(@Value("${spring.application.name}") String applicationName) {
        this.applicationName = applicationName;
    }

    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> feignCircuitBreakerContext(
            @Qualifier("feignContextExecutor") ExecutorService executor) {
        return factory -> factory.configureExecutorService(executor);
    }

    @Override
    public void apply(RequestTemplate template) {
        template.removeHeader(TraceContext.HEADER);
        template.header(TraceContext.HEADER, TraceContext.currentOrCreate());
        template.header(SecurityConstants.INNER_CALL_HEADER, SecurityConstants.INNER_CALL_VALUE);
        template.header(SecurityConstants.FROM_SERVICE_HEADER, applicationName);

        if ("/inner/auth/im-callback/verify".equals(template.path())
                || "/inner/auth/im-todo/verify".equals(template.path())) {
            template.removeHeader("Authorization");
            template.removeHeader("Cookie");
            template.removeHeader("X-User-Id");
            template.removeHeader(SecurityConstants.TENANT_ID_HEADER);
            if (UserContext.getTenantId() != null) {
                template.header(SecurityConstants.TENANT_ID_HEADER, String.valueOf(UserContext.getTenantId()));
            }
            return;
        }

        String authToken = UserContext.getAuthToken();
        if (StringUtils.hasText(authToken)) {
            template.header("Authorization", "Bearer " + authToken);
        }
        Long tenantId = UserContext.getTenantId();
        if (tenantId != null) {
            template.header(SecurityConstants.TENANT_ID_HEADER, String.valueOf(tenantId));
        }

        if (!StringUtils.hasText(authToken)) {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String authorization = request.getHeader("Authorization");
                if (StringUtils.hasText(authorization)) {
                    template.header("Authorization", authorization);
                }
                String headerTenant = request.getHeader(SecurityConstants.TENANT_ID_HEADER);
                if (StringUtils.hasText(headerTenant) && tenantId == null) {
                    template.header(SecurityConstants.TENANT_ID_HEADER, headerTenant);
                }
            }
        }
    }
}
