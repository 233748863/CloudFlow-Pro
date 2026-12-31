package com.cloudflow.workflow.lock;

import com.cloudflow.workflow.exception.WorkflowException;
import java.lang.reflect.Method;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

/**
 * 分布式实例锁切面：Order 高于事务切面，确保先拿锁再开事务。
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class WorkflowInstanceLockAspect {

    private final InstanceLockManager lockManager;
    private final ExpressionParser parser = new SpelExpressionParser();
    private final ParameterNameDiscoverer nameDiscoverer = new DefaultParameterNameDiscoverer();

    @Around("@annotation(lockAnnotation)")
    public Object around(ProceedingJoinPoint joinPoint, WorkflowInstanceLock lockAnnotation) throws Throwable {
        String instanceId = evaluateInstanceId(joinPoint, lockAnnotation.instanceId());
        if (instanceId == null || instanceId.isBlank()) {
            throw WorkflowException.validationError("未能解析流程实例锁标识");
        }
        Throwable[] failure = new Throwable[1];
        Object result = lockManager.executeWithLock(null, instanceId, lockAnnotation.waitSeconds(),
                lockAnnotation.leaseSeconds(), () -> {
                    try {
                        return joinPoint.proceed();
                    } catch (Throwable ex) {
                        failure[0] = ex;
                        return null;
                    }
                });
        if (failure[0] != null) {
            throw failure[0];
        }
        return result;
    }

    private String evaluateInstanceId(ProceedingJoinPoint joinPoint, String spel) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String[] paramNames = nameDiscoverer.getParameterNames(method);
        Object[] args = joinPoint.getArgs();
        EvaluationContext context = new StandardEvaluationContext();
        if (paramNames != null) {
            for (int i = 0; i < paramNames.length && i < args.length; i++) {
                context.setVariable(paramNames[i], args[i]);
            }
        }
        Object value = parser.parseExpression(spel).getValue(context);
        return value == null ? null : String.valueOf(value);
    }
}
