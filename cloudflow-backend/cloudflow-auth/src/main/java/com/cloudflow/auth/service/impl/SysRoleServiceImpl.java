package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.SysRoleMenu;
import com.cloudflow.auth.domain.dto.RoleOptionDTO;
import com.cloudflow.auth.domain.vo.SysDeptTreeVO;
import com.cloudflow.auth.domain.vo.SysMenuTreeVO;
import com.cloudflow.auth.domain.vo.SysRoleMutexVO;
import com.cloudflow.auth.domain.vo.SysRoleVO;
import com.cloudflow.auth.domain.vo.SysRoleWorkspaceVO;
import com.cloudflow.auth.mapper.SysRoleMapper;
import com.cloudflow.auth.mapper.SysRoleMenuMapper;
import com.cloudflow.auth.service.ISysMenuService;
import com.cloudflow.auth.service.ISysRoleService;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.RoleMutexService;
import com.cloudflow.auth.service.SysDeptAdminService;
import com.cloudflow.auth.service.UserDataScopeService;
import com.cloudflow.auth.service.UserSessionRevoker;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.audit.annotation.HighRiskAction;
import com.cloudflow.common.core.constant.CacheConstants;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.permission.TenantPermissionPolicy.Entitlement;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.security.service.CurrentPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 角色服务实现
 * 角色变更时自动清除菜单缓存和用户菜单树缓存
 */
@Service
public class SysRoleServiceImpl implements ISysRoleService {

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysRoleMenuMapper roleMenuMapper;

    @Autowired
    private ISysMenuService sysMenuService;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private UserSessionRevoker userSessionRevoker;

    @Autowired
    private UserDataScopeService userDataScopeService;

    @Autowired
    private RoleMutexService roleMutexService;

    @Autowired
    private SysDeptAdminService sysDeptAdminService;

    @Autowired
    private CurrentPermissionService currentPermissions;

    @Override
    public PageResult<SysRoleVO> selectRolePage(String roleName, String roleKey, String status, PageQuery pageQuery) {
        PageQuery effective = pageQuery == null ? new PageQuery() : pageQuery;
        Page<SysRoleVO> page = new Page<>(effective.getPageNum(), effective.getPageSize());
        Page<SysRoleVO> result = roleMapper.selectRolePage(page, roleName, roleKey, status);
        List<SysRoleVO> items = result.getRecords();
        fillRoleVOMenuIds(items);
        return PageResult.of(items, result.getTotal(), effective.getPageNum(), effective.getPageSize());
    }

    @Override
    public SysRoleVO selectRoleDetailVO(Long roleId) {
        SysRole role = selectRoleById(roleId);
        return role == null ? null : toVO(role);
    }

    @Override
    public SysRoleWorkspaceVO getRoleWorkspace(Long roleId) {
        SysRoleVO role = selectRoleDetailVO(roleId);
        if (role == null) {
            throw new ServiceException("角色不存在", 404);
        }
        List<Long> checkedMenuIds = role.getMenuIds() == null ? List.of() : role.getMenuIds();
        List<Long> checkedDeptIds = parseDeptIds(role.getDsScope());
        Long userId = SecurityUtils.getUserId();
        List<SysMenuTreeVO> menuTree = sysMenuService.selectMenuTreeVO(null, null, userId != null ? userId : 1L);
        List<SysDeptTreeVO> deptTree = sysDeptAdminService.getDeptTreeWithStats();
        List<SysRoleMutexVO> mutexRules = roleMutexService.listRuleVOs();
        return SysRoleWorkspaceVO.builder()
                .role(role)
                .checkedMenuIds(checkedMenuIds)
                .checkedDeptIds(checkedDeptIds)
                .menuTree(menuTree)
                .deptTree(deptTree)
                .mutexRules(mutexRules)
                .build();
    }

    @Override
    public List<SysRole> selectRoleList(SysRole role) {
        String roleName = role == null ? null : role.getRoleName();
        String roleKey = role == null ? null : role.getRoleKey();
        String status = role == null ? null : role.getStatus();
        List<SysRole> roles = roleMapper.selectRoleListByFilter(roleName, roleKey, status);
        fillRoleMenuIds(roles);
        return roles;
    }

    @Override
    public List<RoleOptionDTO> selectRoleOptions() {
        return roleMapper.selectActiveRoleOptions();
    }

    @Override
    public SysRole selectRoleById(Long roleId) {
        SysRole role = roleMapper.selectById(roleId);
        if (role != null) {
            List<Long> menuIds = roleMenuMapper.selectMenuIdsByRoleId(roleId);
            role.setMenuIds(menuIds.toArray(new Long[0]));
        }
        return role;
    }

    @Override
    @Transactional
    @CacheEvict(value = {CacheConstants.MENU_DETAILS, CacheConstants.USER_MENUS, CacheConstants.USER_DETAILS}, allEntries = true)
    public int insertRole(SysRole role) {
        role.setTenantId(requireCurrentTenant());
        int rows = roleMapper.insert(role);
        insertRoleMenu(role);
        return rows;
    }

    @Override
    @HighRiskAction
    @Audit(name = "更新角色", spel = "#role", oldVal = "@sysRoleServiceImpl.selectRoleAuditSnapshot(#role.roleId)", diff = true, highRisk = true)
    @Transactional
    @CacheEvict(value = {CacheConstants.MENU_DETAILS, CacheConstants.USER_MENUS, CacheConstants.USER_DETAILS}, allEntries = true)
    public int updateRole(SysRole role) {
        role.setTenantId(requireStoredRole(role.getRoleId()).getTenantId());
        int rows = roleMapper.updateById(role);
        roleMenuMapper.deleteByRoleId(role.getRoleId());
        insertRoleMenu(role);
        revokeSessionsByRole(role.getRoleId());
        userDataScopeService.refreshByRoleId(role.getRoleId());
        return rows;
    }

    public void insertRoleMenu(SysRole role) {
        SysRole stored = requireStoredRole(role.getRoleId());
        Long[] menuIds = role.getMenuIds();
        if (menuIds != null && menuIds.length > 0) {
            Entitlement entitlement = currentPermissions.current(stored.getTenantId());
            for (Long menuId : menuIds) {
                if (menuId == null || menuId <= 0 || entitlement.restricted() && !entitlement.menuIds().contains(menuId)) {
                    throw new ServiceException("角色授权包含租户套餐未开放的功能", 403);
                }
            }
            for (Long menuId : menuIds) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(role.getRoleId());
                rm.setMenuId(menuId);
                rm.setTenantId(stored.getTenantId());
                roleMenuMapper.insert(rm);
            }
        }
    }

    private Long requireCurrentTenant() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null || tenantId <= 0) {
            throw new ServiceException("当前租户信息无效", 403);
        }
        return tenantId;
    }

    private SysRole requireStoredRole(Long roleId) {
        SysRole stored = roleId == null ? null : roleMapper.selectById(roleId);
        if (stored == null || !requireCurrentTenant().equals(stored.getTenantId())) {
            throw new ServiceException("当前租户无此角色", 403);
        }
        return stored;
    }

    private void fillRoleMenuIds(List<SysRole> roles) {
        if (roles == null || roles.isEmpty()) {
            return;
        }
        List<Long> roleIds = roles.stream()
                .map(SysRole::getRoleId)
                .filter(id -> id != null)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return;
        }
        Map<Long, List<Long>> menuIdsByRole = roleMenuMapper.selectByRoleIds(roleIds).stream()
                .collect(Collectors.groupingBy(
                        SysRoleMenu::getRoleId,
                        Collectors.mapping(SysRoleMenu::getMenuId, Collectors.toList())
                ));
        for (SysRole role : roles) {
            List<Long> menuIds = menuIdsByRole.getOrDefault(role.getRoleId(), List.of());
            role.setMenuIds(menuIds.toArray(new Long[0]));
        }
    }

    @Override
    @HighRiskAction
    @Transactional
    @CacheEvict(value = {CacheConstants.MENU_DETAILS, CacheConstants.USER_MENUS, CacheConstants.USER_DETAILS}, allEntries = true)
    @Audit(name = "删除角色", highRisk = true)
    public int deleteRoleByIds(Long[] roleIds) {
        roleMutexService.removeRulesByRoleIds(roleIds);
        for (Long roleId : roleIds) {
            revokeSessionsByRole(roleId);
            roleMapper.deleteById(roleId);
            roleMenuMapper.deleteByRoleId(roleId);
            userDataScopeService.refreshByRoleId(roleId);
        }
        return roleIds.length;
    }

    public SysRole selectRoleAuditSnapshot(Long roleId) {
        return selectRoleById(roleId);
    }

    private void revokeSessionsByRole(Long roleId) {
        if (roleId == null) {
            return;
        }
        sysUserService.selectUserList(new com.cloudflow.auth.domain.SysUser()).stream()
                .filter(user -> user.getRoleIds() != null)
                .filter(user -> Arrays.stream(user.getRoleIds()).anyMatch(roleId::equals))
                .map(com.cloudflow.auth.domain.SysUser::getUserId)
                .distinct()
                .forEach(userSessionRevoker::revokeByUserId);
    }

    private void fillRoleVOMenuIds(List<SysRoleVO> roles) {
        if (roles == null || roles.isEmpty()) {
            return;
        }
        List<Long> roleIds = roles.stream()
                .map(SysRoleVO::getRoleId)
                .filter(id -> id != null)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return;
        }
        Map<Long, List<Long>> menuIdsByRole = roleMenuMapper.selectByRoleIds(roleIds).stream()
                .collect(Collectors.groupingBy(
                        SysRoleMenu::getRoleId,
                        Collectors.mapping(SysRoleMenu::getMenuId, Collectors.toList())
                ));
        for (SysRoleVO role : roles) {
            role.setMenuIds(menuIdsByRole.getOrDefault(role.getRoleId(), List.of()));
        }
    }

    private SysRoleVO toVO(SysRole role) {
        SysRoleVO vo = new SysRoleVO();
        vo.setRoleId(role.getRoleId());
        vo.setTenantId(role.getTenantId());
        vo.setRoleName(role.getRoleName());
        vo.setRoleKey(role.getRoleKey());
        vo.setRoleSort(role.getRoleSort());
        vo.setStatus(role.getStatus());
        vo.setDsType(role.getDsType());
        vo.setDsScope(role.getDsScope());
        vo.setMenuIds(role.getMenuIds() == null ? List.of() : Arrays.asList(role.getMenuIds()));
        vo.setVersion(role.getVersion());
        vo.setCreateTime(role.getCreateTime());
        return vo;
    }

    private List<Long> parseDeptIds(String dsScope) {
        if (!StringUtils.hasText(dsScope)) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String part : dsScope.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                try {
                    ids.add(Long.valueOf(trimmed));
                } catch (NumberFormatException ignored) {
                    // ignore invalid token
                }
            }
        }
        return ids;
    }
}
