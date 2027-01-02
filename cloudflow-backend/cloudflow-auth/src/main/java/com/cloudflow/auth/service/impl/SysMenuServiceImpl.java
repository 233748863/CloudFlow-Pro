package com.cloudflow.auth.service.impl;

import com.cloudflow.auth.domain.SysMenu;
import com.cloudflow.auth.domain.vo.SysMenuTreeVO;
import com.cloudflow.auth.mapper.SysMenuMapper;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.auth.platform.PlatformAccessService;
import com.cloudflow.auth.service.ISysMenuService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.audit.annotation.HighRiskAction;
import com.cloudflow.common.core.constant.CacheConstants;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.permission.TenantPermissionPolicy;
import com.cloudflow.common.core.permission.TenantPermissionPolicy.Entitlement;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.common.security.service.CurrentPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单服务实现
 */
@Service
public class SysMenuServiceImpl implements ISysMenuService {

    @Autowired
    private SysMenuMapper menuMapper;

    @Autowired
    private CurrentPermissionService currentPermissions;

    @Autowired(required = false)
    private TenantPermissionPolicy tenantPermissionPolicy;

    @Autowired(required = false)
    private PlatformAccessProperties platformAccessProperties;

    @Override
    @DistributedLock(key = "'cache:menu:role:' + #roleId", waitMs = 500, leaseMs = 10000)
    @Cacheable(value = CacheConstants.MENU_DETAILS, key = "#roleId", unless = "#result.isEmpty()")
    public List<SysMenu> findMenuByRoleId(Long roleId) {
        return menuMapper.selectMenusByRoleId(roleId);
    }

    @Override
    @DistributedLock(key = "'cache:menu:perms:' + #roleId", waitMs = 500, leaseMs = 10000)
    @Cacheable(value = CacheConstants.MENU_DETAILS, key = "'perms:' + #roleId", unless = "#result.isEmpty()")
    public List<String> findPermsByRoleId(Long roleId) {
        return menuMapper.selectMenuPermsByRoleId(roleId);
    }

    @Override
    @CacheEvict(value = CacheConstants.MENU_DETAILS, allEntries = true)
    public void clearMenuCache() {
    }

    @Override
    @CacheEvict(value = CacheConstants.USER_MENUS, key = "#userId")
    public void evictUserMenuCache(Long userId) {
    }

    @Override
    public List<SysMenu> selectMenuList(SysMenu menu, Long userId) {
        String menuName = menu != null && StringUtils.hasText(menu.getMenuName()) ? menu.getMenuName() : null;
        String status = menu != null && StringUtils.hasText(menu.getStatus()) ? menu.getStatus() : null;
        return permittedMenus(menuMapper.selectMenuListByFilter(menuName, status), userId);
    }

    @Override
    public List<SysMenuTreeVO> selectMenuTreeVO(String menuName, String status, Long userId) {
        SysMenu query = new SysMenu();
        query.setMenuName(menuName);
        query.setStatus(status);
        List<SysMenu> flat = selectMenuList(query, userId);
        return buildMenuTreeVO(flat);
    }

    @Override
    public SysMenuTreeVO selectMenuDetailVO(Long menuId) {
        SysMenu menu = menuMapper.selectById(menuId);
        return menu == null ? null : toVO(menu);
    }

    @Override
    public List<SysMenuTreeVO> selectMenuTreeByUserId(Long userId) {
        Long activeTenantId = UserContext.getTenantId();
        boolean platformControlMode = isPlatformAdminInManagementTenant(userId, activeTenantId);
        if (platformControlMode) {
            List<SysMenu> assignedPlatformMenus = menuMapper.selectMenuTreeByUserId(userId);
            List<SysMenu> source = (assignedPlatformMenus != null && !assignedPlatformMenus.isEmpty())
                    ? assignedPlatformMenus
                    : menuMapper.selectActiveAdminMenuTree();
            return buildMenuTreeVOByParent(permittedTreeMenus(source, userId, true), 0L);
        }
        if (SecurityUtils.isAdmin(userId)) {
            return buildMenuTreeVOByParent(permittedTreeMenus(menuMapper.selectActiveAdminMenuTree(), userId, false), 0L);
        }
        return buildMenuTreeVOByParent(permittedTreeMenus(menuMapper.selectMenuTreeByUserId(userId), userId, false), 0L);
    }

    private boolean isPlatformAdminInManagementTenant(Long userId, Long tenantId) {
        return platformAccessProperties != null
                && userId != null
                && tenantId != null
                && platformAccessProperties.permits(userId, tenantId);
    }

    private List<SysMenu> filterPlatformBoundary(List<SysMenu> menus, boolean allowPlatformMenus) {
        if (allowPlatformMenus || menus == null || menus.isEmpty()) {
            return menus;
        }
        List<SysMenu> filtered = new ArrayList<>(menus.size());
        for (SysMenu menu : menus) {
            if (!PlatformAccessService.isPlatformOnlyMenu(menu.getMenuId(), menu.getPerms())) {
                filtered.add(menu);
            }
        }
        return filtered;
    }

    private List<SysMenu> permittedMenus(List<SysMenu> menus, Long userId) {
        Long tenantId = UserContext.getTenantId();
        boolean allowPlatformMenus = isPlatformAdminInManagementTenant(userId, tenantId);
        List<SysMenu> scopedMenus = filterPlatformBoundary(menus, allowPlatformMenus);
        Entitlement entitlement = currentPermissions.current(tenantId);
        return entitlement.restricted() ? scopedMenus.stream().filter(menu -> entitlement.menuIds().contains(menu.getMenuId())).toList() : scopedMenus;
    }

    private List<SysMenu> permittedTreeMenus(List<SysMenu> menus, Long userId, boolean allowPlatformMenus) {
        List<SysMenu> scopedMenus = filterPlatformBoundary(menus, allowPlatformMenus);
        Entitlement entitlement = currentPermissions.current(UserContext.getTenantId());
        if (!entitlement.restricted()) {
            return scopedMenus;
        }
        Set<Long> allowed = new HashSet<>(entitlement.menuIds());
        Set<String> control = com.cloudflow.common.core.permission.PermissionIntersection.retain(UserContext.getPermissions(),
                currentPermissions.controlPermissions(userId, UserContext.getTenantId()));
        Map<Long, SysMenu> indexed = scopedMenus.stream().collect(java.util.stream.Collectors.toMap(SysMenu::getMenuId, menu -> menu));
        for (SysMenu menu : scopedMenus) {
            if (menu.getPerms() == null || java.util.Arrays.stream(menu.getPerms().split(",")).map(String::trim).noneMatch(control::contains)) {
                continue;
            }
            Set<Long> ancestors = new HashSet<>();
            SysMenu node = menu;
            boolean valid = true;
            while (node != null) {
                if (!ancestors.add(node.getMenuId()) || !"0".equals(node.getStatus())) {
                    valid = false;
                    break;
                }
                if (Long.valueOf(0).equals(node.getParentId())) {
                    break;
                }
                node = indexed.get(node.getParentId());
                if (node == null) {
                    valid = false;
                }
            }
            if (valid) {
                allowed.addAll(ancestors);
            }
        }
        return scopedMenus.stream().filter(menu -> allowed.contains(menu.getMenuId())).toList();
    }

    @Override
    public Set<String> selectMenuPermsByUserId(Long userId) {
        List<String> perms = menuMapper.selectMenuPermsByUserId(userId);
        Set<String> permsSet = new HashSet<>();
        for (String perm : perms) {
            if (StringUtils.hasText(perm)) {
                permsSet.addAll(Set.of(perm.trim().split(",")));
            }
        }
        return permsSet;
    }

    @Override
    public SysMenu selectMenuById(Long menuId) {
        return menuMapper.selectById(menuId);
    }

    @Override
    @CacheEvict(value = {CacheConstants.MENU_DETAILS, CacheConstants.USER_MENUS}, allEntries = true)
    public int insertMenu(SysMenu menu) {
        int rows = menuMapper.insert(menu);
        evictTenantEntitlements();
        return rows;
    }

    @Override
    @HighRiskAction
    @Audit(name = "更新菜单", spel = "#menu", oldVal = "@sysMenuServiceImpl.selectMenuById(#menu.menuId)", diff = true, highRisk = true)
    @CacheEvict(value = {CacheConstants.MENU_DETAILS, CacheConstants.USER_MENUS}, allEntries = true)
    public int updateMenu(SysMenu menu) {
        int rows = menuMapper.updateById(menu);
        evictTenantEntitlements();
        return rows;
    }

    @Override
    @HighRiskAction
    @Audit(name = "删除菜单", highRisk = true)
    @CacheEvict(value = {CacheConstants.MENU_DETAILS, CacheConstants.USER_MENUS}, allEntries = true)
    public int deleteMenuById(Long menuId) {
        if (menuMapper.countByParentId(menuId) > 0) {
            throw new RuntimeException("存在子菜单,不允许删除");
        }
        int rows = menuMapper.deleteById(menuId);
        evictTenantEntitlements();
        return rows;
    }

    private void evictTenantEntitlements() {
        if (tenantPermissionPolicy != null) {
            tenantPermissionPolicy.evictAll();
        }
    }

    private List<SysMenuTreeVO> buildMenuTreeVOByParent(List<SysMenu> list, Long parentId) {
        Map<Long, List<SysMenuTreeVO>> children = new HashMap<>();
        for (SysMenu menu : list) {
            children.computeIfAbsent(menu.getParentId(), ignored -> new ArrayList<>()).add(toVO(menu));
        }
        List<SysMenuTreeVO> roots = children.getOrDefault(parentId, List.of());
        Set<Long> visited = new HashSet<>();
        for (SysMenuTreeVO root : roots) {
            attachChildrenVO(root, children, visited);
        }
        return roots;
    }

    private void attachChildrenVO(SysMenuTreeVO menu, Map<Long, List<SysMenuTreeVO>> children, Set<Long> visited) {
        if (!visited.add(menu.getMenuId())) {
            throw new IllegalStateException("菜单关系存在循环或重复编号");
        }
        List<SysMenuTreeVO> nested = children.getOrDefault(menu.getMenuId(), List.of());
        menu.setChildren(nested);
        for (SysMenuTreeVO child : nested) {
            attachChildrenVO(child, children, visited);
        }
    }

    private List<SysMenuTreeVO> buildMenuTreeVO(List<SysMenu> flat) {
        if (flat == null || flat.isEmpty()) {
            return List.of();
        }
        Map<Long, SysMenuTreeVO> byId = new LinkedHashMap<>();
        for (SysMenu menu : flat) {
            SysMenuTreeVO vo = toVO(menu);
            byId.put(vo.getMenuId(), vo);
        }
        List<SysMenuTreeVO> roots = new ArrayList<>();
        for (SysMenuTreeVO node : byId.values()) {
            SysMenuTreeVO parent = node.getParentId() != null ? byId.get(node.getParentId()) : null;
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private SysMenuTreeVO toVO(SysMenu menu) {
        SysMenuTreeVO vo = new SysMenuTreeVO();
        vo.setMenuId(menu.getMenuId());
        vo.setMenuName(menu.getMenuName());
        vo.setParentId(menu.getParentId());
        vo.setOrderNum(menu.getOrderNum());
        vo.setPath(menu.getPath());
        vo.setComponent(menu.getComponent());
        vo.setQuery(menu.getQuery());
        vo.setIsFrame(menu.getIsFrame());
        vo.setIsCache(menu.getIsCache());
        vo.setMenuType(menu.getMenuType());
        vo.setVisible(menu.getVisible());
        vo.setStatus(menu.getStatus());
        vo.setPerms(menu.getPerms());
        vo.setIcon(menu.getIcon());
        vo.setVersion(menu.getVersion());
        vo.setRemark(menu.getRemark());
        vo.setCreateTime(menu.getCreateTime());
        vo.setChildren(new ArrayList<>());
        return vo;
    }
}
