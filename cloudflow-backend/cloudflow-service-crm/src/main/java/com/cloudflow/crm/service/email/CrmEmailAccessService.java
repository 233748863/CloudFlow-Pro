package com.cloudflow.crm.service.email;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.crm.domain.CrmCampaign;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.service.impl.CrmRecordSupport;
import com.cloudflow.crm.service.remote.CrmAuthSupportHelper;
import com.cloudflow.crm.service.remote.RemoteAuthCrmClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CrmEmailAccessService {
    private final CrmAuthSupportHelper authSupport;

    public record Actor(Long userId, String userName, boolean sending, boolean assigning, int scopeType, List<Long> departments) {
        public Actor { departments = List.copyOf(departments); }

        public DataScope scope(String departmentColumn, String ownerColumn) {
            DataScope scope = DataScopeUtils.listScope(departmentColumn, ownerColumn);
            if (scopeType == 0) scope.setSkip(true);
            else if (!departments.isEmpty() && departmentColumn != null) scope.setDeptList(departments);
            else scope.setUserId(userId);
            return scope;
        }

        public void assertSending(CrmCampaign campaign) {
            if (!sending || campaign == null || !Objects.equals(campaign.getOwnerId(), userId) && !assigning) {
                throw new CrmBusinessException("MAIL_FORBIDDEN: 无权操作该营销活动邮件");
            }
        }
    }

    public Actor current() { return resolve(UserContext.getUserId()); }

    public Actor resolve(Long userId) {
        if (userId == null || userId <= 0) throw new CrmBusinessException("MAIL_FORBIDDEN: 缺少邮件操作人");
        Long tenantId = CrmRecordSupport.tenantId();
        if (!authSupport.isTenantActive(tenantId)) {
            throw new CrmBusinessException("MAIL_FORBIDDEN: 操作人、角色或租户已失效");
        }
        RemoteAuthCrmClient.UserInfo user = authSupport.getUserInfo(userId);
        if (user == null || !"0".equals(user.getStatus())) {
            throw new CrmBusinessException("MAIL_FORBIDDEN: 操作人、角色或租户已失效");
        }
        List<RemoteAuthCrmClient.RoleInfo> roles = authSupport.listUserRoles(userId);
        if (roles.isEmpty()) {
            throw new CrmBusinessException("MAIL_FORBIDDEN: 操作人、角色或租户已失效");
        }
        List<String> perms = authSupport.listUserPermissions(userId);
        boolean admin = roles.stream().anyMatch(role -> "admin".equals(role.getRoleKey()));
        boolean sending = admin || perms.contains("crm:campaign:send");
        boolean assigning = admin || perms.contains("crm:campaign:assign");
        int scope = roles.stream().map(RemoteAuthCrmClient.RoleInfo::getDataScope)
                .filter(Objects::nonNull).filter(value -> value >= 0 && value <= 4)
                .min(Integer::compareTo).orElse(4);
        Long deptId = user.getDeptId();
        LinkedHashSet<Long> departments = new LinkedHashSet<>();
        if (scope == 1) {
            try {
                for (RemoteAuthCrmClient.RoleInfo role : roles) {
                    if (role.getDsScope() == null || role.getDsScope().isBlank()) continue;
                    for (String value : role.getDsScope().split(",")) {
                        if (!value.trim().matches("[1-9][0-9]{0,18}")) throw new IllegalArgumentException();
                        departments.add(Long.valueOf(value.trim()));
                    }
                }
            } catch (IllegalArgumentException invalid) {
                throw new CrmBusinessException("MAIL_FORBIDDEN: 操作人数据范围无效");
            }
        } else if (scope == 2 && deptId != null) {
            departments.addAll(authSupport.getDeptSubTreeIds(deptId));
        } else if (scope == 3 && deptId != null) {
            departments.add(deptId);
        }
        return new Actor(userId, user.getUserName(), sending, assigning, scope, List.copyOf(departments));
    }
}
