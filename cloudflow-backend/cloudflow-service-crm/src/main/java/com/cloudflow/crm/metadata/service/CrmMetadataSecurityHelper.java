package com.cloudflow.crm.metadata.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.crm.metadata.constant.CrmMetadataConstants;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Set;

/**
 * CRM 元数据与多视图模块统一的上下文与权限校验辅助组件。
 */
@Component
public class CrmMetadataSecurityHelper {

    public Long requireTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null) {
            throw new ServiceException("缺少租户上下文", ErrorCodeConstants.UNAUTHORIZED);
        }
        return tenantId;
    }

    public Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录", ErrorCodeConstants.UNAUTHORIZED);
        }
        return userId;
    }

    public String currentUserName() {
        String userName = UserContext.getUserName();
        return StringUtils.hasText(userName) ? userName : "";
    }

    public Long currentDeptId() {
        return UserContext.getDeptId();
    }

    public boolean isAdmin() {
        return SecurityUtils.isAdmin();
    }

    public boolean hasPermission(String permission) {
        if (isAdmin()) {
            return true;
        }
        Set<String> perms = UserContext.getPermissions();
        if (perms == null || perms.isEmpty()) {
            return false;
        }
        return perms.contains("*:*:*") || perms.contains(permission);
    }

    public boolean canManageFields() {
        return hasPermission(CrmMetadataConstants.PERM_FIELD_MANAGE);
    }

    public boolean canManageViews() {
        return hasPermission(CrmMetadataConstants.PERM_VIEW_MANAGE)
                || hasPermission(CrmMetadataConstants.PERM_VIEW_SHARE);
    }

    public boolean canShareViews() {
        return hasPermission(CrmMetadataConstants.PERM_VIEW_SHARE);
    }

    public String normalizeObjectType(String rawObjectType) {
        if (!StringUtils.hasText(rawObjectType)) {
            throw new ServiceException("所属对象类型不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        String normalized = rawObjectType.trim().toUpperCase(Locale.ROOT);
        if (!CrmMetadataConstants.SUPPORTED_OBJECT_TYPES.contains(normalized)) {
            throw new ServiceException("不支持的对象类型: " + rawObjectType, ErrorCodeConstants.BAD_REQUEST);
        }
        return normalized;
    }

    public void requireObjectReadPermission(String objectType) {
        String normalized = normalizeObjectType(objectType);
        if (isAdmin() || canManageFields() || canManageViews()) {
            return;
        }
        String listPerm = resolveObjectPermission(normalized, "list");
        if (!hasPermission(listPerm)) {
            throw new ServiceException("无权访问对象元数据或记录数据: " + normalized, ErrorCodeConstants.FORBIDDEN);
        }
    }

    public void requireObjectWritePermission(String objectType) {
        String normalized = normalizeObjectType(objectType);
        if (isAdmin() || canManageFields()) {
            return;
        }
        String editPerm = resolveObjectPermission(normalized, "edit");
        String addPerm = resolveObjectPermission(normalized, "add");
        if (!hasPermission(editPerm) && !hasPermission(addPerm)) {
            throw new ServiceException("无权修改对象扩展字段值: " + normalized, ErrorCodeConstants.FORBIDDEN);
        }
    }

    private String resolveObjectPermission(String objectType, String action) {
        if (CrmMetadataConstants.OBJECT_LEAD.equals(objectType)) {
            return "crm:lead:" + action;
        }
        if (CrmMetadataConstants.OBJECT_CUSTOMER.equals(objectType)) {
            return "crm:customer:" + action;
        }
        if (CrmMetadataConstants.OBJECT_CONTACT.equals(objectType)) {
            return "crm:contact:" + action;
        }
        if (CrmMetadataConstants.OBJECT_OPPORTUNITY.equals(objectType)) {
            return "crm:opportunity:" + action;
        }
        return "crm:ticket:" + action;
    }
}
