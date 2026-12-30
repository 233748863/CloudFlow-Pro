package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.core.context.UserContext;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

abstract class CrmServiceSupport<M extends com.baomidou.mybatisplus.core.mapper.BaseMapper<T>, T>
        extends ServiceImpl<M, T> {

    protected String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    protected Long currentTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        return tenantId;
    }

    protected LocalDateTime now() {
        return LocalDateTime.now();
    }

    protected T requireById(Long id, String missingMessage) {
        T entity = getById(id);
        if (entity == null) {
            throw new IllegalArgumentException(missingMessage);
        }
        return entity;
    }
}
