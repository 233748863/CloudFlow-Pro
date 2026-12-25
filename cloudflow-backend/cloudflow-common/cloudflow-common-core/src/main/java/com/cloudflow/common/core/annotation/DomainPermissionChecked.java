package com.cloudflow.common.core.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明接口已通过 {@code @SaCheckLogin} 强制认证，并由领域服务层按租户、业务对象与归属权执行细粒度权限校验。
 *
 * <p>仅用于跨模块通用资源接口（如通用文件下载、多业务文档打印），不得替代常规 CRUD 接口的 {@code @SaCheckPermission}。</p>
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface DomainPermissionChecked {

    /** 业务服务层权限校验说明 */
    String reason();
}
