package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.dto.RoleOptionDTO;
import com.cloudflow.auth.domain.dto.SysRoleSaveDTO;
import com.cloudflow.auth.domain.vo.SysRoleVO;
import com.cloudflow.auth.domain.vo.SysRoleWorkspaceVO;
import com.cloudflow.auth.service.ISysRoleService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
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
@RequestMapping({"/system/roles", "/system/role"})
@RequiredArgsConstructor
public class SysRoleController {

    private final ISysRoleService sysRoleService;

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:role:list")
    public R<PageResult<SysRoleVO>> list(
            @RequestParam(required = false) String roleName,
            @RequestParam(required = false) String roleKey,
            @RequestParam(required = false) String status,
            PageQuery pageQuery) {
        return R.ok(sysRoleService.selectRolePage(roleName, roleKey, status, pageQuery));
    }

    @GetMapping("/optionselect")
    @SaCheckPermission("system:role:list")
    public R<List<RoleOptionDTO>> optionselect() {
        return R.ok(sysRoleService.selectRoleOptions());
    }

    @GetMapping("/{roleId}")
    @SaCheckPermission("system:role:query")
    public R<SysRoleVO> getInfo(@PathVariable("roleId") Long roleId) {
        return R.ok(sysRoleService.selectRoleDetailVO(roleId));
    }

    @GetMapping("/{roleId}/workspace")
    @SaCheckPermission("system:role:query")
    public R<SysRoleWorkspaceVO> workspace(@PathVariable("roleId") Long roleId) {
        return R.ok(sysRoleService.getRoleWorkspace(roleId));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:role:add")
    public R<Integer> add(@Valid @RequestBody SysRoleSaveDTO dto) {
        return R.ok(sysRoleService.insertRole(toEntity(dto)));
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:role:edit")
    public R<Integer> edit(@Valid @RequestBody SysRoleSaveDTO dto) {
        return R.ok(sysRoleService.updateRole(toEntity(dto)));
    }

    @DeleteMapping("/{roleIds}")
    @SaCheckPermission("system:role:remove")
    public R<Integer> remove(@PathVariable("roleIds") Long[] roleIds) {
        return R.ok(sysRoleService.deleteRoleByIds(roleIds));
    }

    private SysRole toEntity(SysRoleSaveDTO dto) {
        SysRole role = new SysRole();
        role.setRoleId(dto.getRoleId());
        role.setRoleName(dto.getRoleName());
        role.setRoleKey(dto.getRoleKey());
        role.setRoleSort(dto.getRoleSort());
        role.setStatus(dto.getStatus());
        role.setDsType(dto.getDsType());
        role.setDsScope(dto.getDsScope());
        role.setMenuIds(dto.getMenuIds());
        role.setVersion(dto.getVersion());
        return role;
    }
}
