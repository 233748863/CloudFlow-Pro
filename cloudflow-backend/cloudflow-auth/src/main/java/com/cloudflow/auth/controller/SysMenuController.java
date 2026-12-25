package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysMenu;
import com.cloudflow.auth.domain.dto.SysMenuSaveDTO;
import com.cloudflow.auth.domain.vo.SysMenuTreeVO;
import com.cloudflow.auth.service.ISysMenuService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/system/menus", "/system/menu"})
@RequiredArgsConstructor
public class SysMenuController {

    private final ISysMenuService sysMenuService;

    @GetMapping({"/tree", "/list", "/treeselect"})
    @SaCheckPermission("system:menu:list")
    public R<List<SysMenuTreeVO>> tree(
            @RequestParam(required = false) String menuName,
            @RequestParam(required = false) String status) {
        Long userId = SecurityUtils.getUserId();
        return R.ok(sysMenuService.selectMenuTreeVO(menuName, status, userId != null ? userId : 1L));
    }

    @GetMapping("/{menuId}")
    @SaCheckPermission("system:menu:query")
    public R<SysMenuTreeVO> getInfo(@PathVariable("menuId") Long menuId) {
        return R.ok(sysMenuService.selectMenuDetailVO(menuId));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:menu:add")
    public R<Integer> add(@Valid @RequestBody SysMenuSaveDTO dto) {
        return R.ok(sysMenuService.insertMenu(toEntity(dto)));
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:menu:edit")
    public R<Integer> edit(@Valid @RequestBody SysMenuSaveDTO dto) {
        return R.ok(sysMenuService.updateMenu(toEntity(dto)));
    }

    @DeleteMapping("/{menuId}")
    @SaCheckPermission("system:menu:remove")
    public R<Integer> remove(@PathVariable("menuId") Long menuId) {
        return R.ok(sysMenuService.deleteMenuById(menuId));
    }

    private SysMenu toEntity(SysMenuSaveDTO dto) {
        SysMenu menu = new SysMenu();
        menu.setMenuId(dto.getMenuId());
        menu.setMenuName(dto.getMenuName());
        menu.setParentId(dto.getParentId());
        menu.setOrderNum(dto.getOrderNum());
        menu.setPath(dto.getPath());
        menu.setComponent(dto.getComponent());
        menu.setQuery(dto.getQuery());
        menu.setIsFrame(dto.getIsFrame());
        menu.setIsCache(dto.getIsCache());
        menu.setMenuType(dto.getMenuType());
        menu.setVisible(dto.getVisible());
        menu.setStatus(dto.getStatus());
        menu.setPerms(dto.getPerms());
        menu.setIcon(dto.getIcon());
        menu.setVersion(dto.getVersion());
        menu.setRemark(dto.getRemark());
        return menu;
    }
}
