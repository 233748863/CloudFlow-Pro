package com.cloudflow.workflow.lock;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 流程实例级分布式互斥锁注解（恒定先于 @Transactional 获取锁，提交前校验 Fence）。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface WorkflowInstanceLock {

    /** SpEL 表达式解析实例ID（例如 #instanceId 或 #req.instanceId） */
    String instanceId();

    /** 等待锁最大秒数，<=0 使用系统默认配置 */
    int waitSeconds() default -1;

    /** 锁租约秒数，<=0 使用系统默认配置 */
    int leaseSeconds() default -1;
}
