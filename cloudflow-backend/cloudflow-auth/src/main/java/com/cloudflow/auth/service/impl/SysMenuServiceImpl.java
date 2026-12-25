package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cloudflow.auth.domain.SysMenu;
import com.cloudflow.auth.domain.vo.SysMenuTreeVO;
import com.cloudflow.auth.mapper.SysMenuMapper;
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
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<>();
        if (menu != null && StringUtils.hasText(menu.getMenuName())) {
            wrapper.like(SysMenu::getMenuName, menu.getMenuName());
        }
        if (menu != null && StringUtils.hasText(menu.getStatus())) {
            wrapper.eq(SysMenu::getStatus, menu.getStatus());
        }
        wrapper.orderByAsc(SysMenu::getParentId, SysMenu::getOrderNum);
        return permittedMenus(menuMapper.selectList(wrapper));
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
    public List<SysMenu> selectMenuTreeByUserId(Long userId) {
        if (SecurityUtils.isAdmin(userId)) {
            LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(SysMenu::getMenuType, "M", "C");
            wrapper.eq(SysMenu::getStatus, "0");
            wrapper.orderByAsc(SysMenu::getParentId, SysMenu::getOrderNum);
            return getChildPerms(permittedTreeMenus(menuMapper.selectList(wrapper), userId), 0);
        }
        return getChildPerms(permittedTreeMenus(menuMapper.selectMenuTreeByUserId(userId), userId), 0);
    }

    private List<SysMenu> permittedMenus(List<SysMenu> menus) {
        Entitlement entitlement = currentPermissions.current(UserContext.getTenantId());
        return entitlement.restricted() ? menus.stream().filter(menu -> entitlement.menuIds().contains(menu.getMenuId())).toList() : menus;
    }

    private List<SysMenu> permittedTreeMenus(List<SysMenu> menus, Long userId) {
        Entitlement entitlement = currentPermissions.current(UserContext.getTenantId());
        if (!entitlement.restricted()) {
            return menus;
        }
        Set<Long> allowed = new HashSet<>(entitlement.menuIds());
        Set<String> control = com.cloudflow.common.core.permission.PermissionIntersection.retain(UserContext.getPermissions(),
                currentPermissions.controlPermissions(userId, UserContext.getTenantId()));
        Map<Long, SysMenu> indexed = menus.stream().collect(java.util.stream.Collectors.toMap(SysMenu::getMenuId, menu -> menu));
        for (SysMenu menu : menus) {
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
        return menus.stream().filter(menu -> allowed.contains(menu.getMenuId())).toList();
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
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenu::getParentId, menuId);
        if (menuMapper.selectCount(wrapper) > 0) {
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

    public List<SysMenu> getChildPerms(List<SysMenu> list, int parentId) {
        Map<Long, List<SysMenu>> children = new HashMap<>();
        for (SysMenu menu : list) {
            children.computeIfAbsent(menu.getParentId(), ignored -> new ArrayList<>()).add(menu);
        }
        List<SysMenu> roots = children.getOrDefault((long) parentId, List.of());
        Set<Long> visited = new HashSet<>();
        for (SysMenu root : roots) {
            attachChildren(root, children, visited);
        }
        return roots;
    }

    private void attachChildren(SysMenu menu, Map<Long, List<SysMenu>> children, Set<Long> visited) {
        if (!visited.add(menu.getMenuId())) {
            throw new IllegalStateException("菜单关系存在循环或重复编号");
        }
        List<SysMenu> nested = children.getOrDefault(menu.getMenuId(), List.of());
        menu.setChildren(nested);
        for (SysMenu child : nested) {
            attachChildren(child, children, visited);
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
