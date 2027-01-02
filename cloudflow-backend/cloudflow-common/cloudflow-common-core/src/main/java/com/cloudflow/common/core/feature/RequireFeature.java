package com.cloudflow.common.core.feature;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明接口或业务方法受指定功能灰度开关（Feature Flag）保护。
 * 未对当前租户开通时拦截并返回明确业务提示。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireFeature {

    /**
     * 功能开关唯一标识，如 {@code v2.crm.cpq}。
     */
    String value();

    /**
     * 未开通时提示语。
     */
    String message() default "当前企业未开通该功能特性，请联系平台运营开启";
}
