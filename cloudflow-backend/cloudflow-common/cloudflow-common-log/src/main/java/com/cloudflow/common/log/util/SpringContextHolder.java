package com.cloudflow.common.log.util;

import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

/**
 * 轻量 Spring 上下文持有器，替代 cn.hutool.extra.spring.SpringUtil。
 */
public class SpringContextHolder implements ApplicationContextAware {

    private static volatile ApplicationContext applicationContext;

    @Override
    public void setApplicationContext(ApplicationContext context) {
        applicationContext = context;
    }

    public static void bind(ApplicationContext context) {
        applicationContext = context;
    }

    public static <T> T getBean(Class<T> beanType) {
        ApplicationContext context = applicationContext;
        if (context == null) {
            throw new IllegalStateException("Spring ApplicationContext 尚未初始化");
        }
        return context.getBean(beanType);
    }

    public static String getProperty(String key) {
        ApplicationContext context = applicationContext;
        if (context == null) {
            return null;
        }
        return context.getEnvironment().getProperty(key);
    }
}
