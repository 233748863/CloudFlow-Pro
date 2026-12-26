package com.cloudflow.common.sensitive.annotation;

import com.cloudflow.common.sensitive.enums.SensitiveType;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记字段在 JSON 序列化时需要脱敏。
 */
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Sensitive {

    SensitiveType type() default SensitiveType.AUTO;

    String[] extraSensitiveFields() default {};

    /**
     * 是否允许在显式授权并审计的业务解敏上下文中输出明文。
     * 凭据类（SECRET / SECRET_LAST_FOUR）即使设置为 true 也会永久脱敏。
     */
    boolean allowPlaintext() default true;
}
