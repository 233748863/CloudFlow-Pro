package com.cloudflow.auth.controller.inner;

import com.cloudflow.auth.domain.dto.InnerUserResolveRequestDTO;
import com.cloudflow.auth.domain.vo.InnerDirectoryDeptVO;
import com.cloudflow.auth.domain.vo.InnerDirectoryRoleVO;
import com.cloudflow.auth.domain.vo.InnerDirectoryUserVO;
import com.cloudflow.auth.domain.vo.InnerUserResolveVO;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨服务统一组织/用户/角色批量解析内部接口（消除工作流等服务直查 sys_* 表）。
 */
@RestController
@RequestMapping("/inner/auth/users")
@RequiredArgsConstructor
public class InnerWorkflowDirectoryController {

    private static final String ALLOWED_CALLERS =
            "${cloudflow.security.inner.auth.directory-callers:cloudflow-service-workflow,cloudflow-service-oa,cloudflow-service-hr,cloudflow-service-crm}";

    private final SysUserMapper sysUserMapper;
    private final PlatformAccessProperties platformAccessProperties;

    @Inner(allowedServices = {ALLOWED_CALLERS})
    @RepeatSubmit.Disabled
    @PostMapping("/resolve")
    public R<InnerUserResolveVO> resolve(@RequestBody(required = false) InnerUserResolveRequestDTO request) {
        InnerUserResolveRequestDTO req = request != null ? request : new InnerUserResolveRequestDTO();
        Long tenantId = req.getTenantId() != null ? req.getTenantId() : UserContext.getTenantId();
        boolean includeInactive = Boolean.TRUE.equals(req.getIncludeInactive());
        boolean includeAllUsers = Boolean.TRUE.equals(req.getIncludeAllTenantUsers());
        boolean includeAllDepts = Boolean.TRUE.equals(req.getIncludeAllTenantDepts());
        boolean includeAllRoles = Boolean.TRUE.equals(req.getIncludeAllTenantRoles());

        boolean queryUsers = includeAllUsers
                || hasElements(req.getUserIds())
                || hasElements(req.getUserNames())
                || hasElements(req.getDeptIds())
                || hasElements(req.getRoleIds())
                || hasElements(req.getRoleKeys())
                || hasElements(req.getRoleNames());
        boolean queryDepts = includeAllDepts
                || hasElements(req.getDeptIds())
                || hasElements(req.getDeptNames());
        boolean queryRoles = includeAllRoles
                || hasElements(req.getRoleIds())
                || hasElements(req.getRoleKeys())
                || hasElements(req.getRoleNames());

        List<InnerDirectoryUserVO> users = queryUsers
                ? sysUserMapper.selectDirectoryUsers(
                        tenantId, req.getUserIds(), req.getUserNames(), req.getDeptIds(),
                        req.getRoleIds(), req.getRoleKeys(), req.getRoleNames(),
                        includeInactive, includeAllUsers)
                : Collections.emptyList();
        List<InnerDirectoryDeptVO> depts = queryDepts
                ? sysUserMapper.selectDirectoryDepts(tenantId, req.getDeptIds(), req.getDeptNames(), includeAllDepts)
                : Collections.emptyList();
        List<InnerDirectoryRoleVO> roles = queryRoles
                ? sysUserMapper.selectDirectoryRoles(tenantId, req.getRoleIds(), req.getRoleKeys(), req.getRoleNames(), includeAllRoles)
                : Collections.emptyList();

        List<String> userRoleKeys = Collections.emptyList();
        boolean isAdmin = false;
        if (req.getCheckAdminUserId() != null) {
            if (platformAccessProperties.configured()
                    && platformAccessProperties.getAdministratorUserIds().contains(req.getCheckAdminUserId())) {
                isAdmin = true;
            }
            userRoleKeys = sysUserMapper.selectActiveRoleKeysByUserId(tenantId, req.getCheckAdminUserId());
            if (!isAdmin && userRoleKeys != null) {
                for (String key : userRoleKeys) {
                    if ("admin".equalsIgnoreCase(key)
                            || "platform_admin".equalsIgnoreCase(key)
                            || "super_admin".equalsIgnoreCase(key)) {
                        isAdmin = true;
                        break;
                    }
                }
            }
        }

        InnerUserResolveVO vo = new InnerUserResolveVO();
        vo.setUsers(users != null ? users : Collections.emptyList());
        vo.setDepts(depts != null ? depts : Collections.emptyList());
        vo.setRoles(roles != null ? roles : Collections.emptyList());
        vo.setUserRoleKeys(userRoleKeys != null ? userRoleKeys : Collections.emptyList());
        vo.setAdmin(isAdmin);
        return R.ok(vo);
    }

    private boolean hasElements(List<?> list) {
        return list != null && !list.isEmpty();
    }
}
