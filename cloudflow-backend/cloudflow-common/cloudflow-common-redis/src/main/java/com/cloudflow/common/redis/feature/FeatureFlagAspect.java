package com.cloudflow.common.redis.feature;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.feature.RequireFeature;
import com.cloudflow.common.tenant.TenantContext;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;

import java.lang.reflect.Method;

/**
 * 拦截标注 {@link RequireFeature} 的方法或类，校验当前租户是否已开通对应功能灰度开关。
 */
@Aspect
public class FeatureFlagAspect {

    private final RedisFeatureFlagReader reader;

    public FeatureFlagAspect(RedisFeatureFlagReader reader) {
        this.reader = reader;
    }

    @Before("@annotation(com.cloudflow.common.core.feature.RequireFeature) || @within(com.cloudflow.common.core.feature.RequireFeature)")
    public void checkFeatureEnabled(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequireFeature annotation = method.getAnnotation(RequireFeature.class);
        if (annotation == null) {
            annotation = joinPoint.getTarget().getClass().getAnnotation(RequireFeature.class);
        }
        if (annotation == null) {
            return;
        }
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (!reader.isEnabled(annotation.value(), tenantId)) {
            throw new ServiceException(annotation.message(), 403);
        }
    }
}
