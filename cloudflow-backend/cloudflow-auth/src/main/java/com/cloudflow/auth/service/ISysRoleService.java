package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.SysRole;
import com.cloudflow.auth.domain.dto.RoleOptionDTO;
import com.cloudflow.auth.domain.vo.SysRoleVO;
import com.cloudflow.auth.domain.vo.SysRoleWorkspaceVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

public interface ISysRoleService {
    PageResult<SysRoleVO> selectRolePage(String roleName, String roleKey, String status, PageQuery pageQuery);
    SysRoleVO selectRoleDetailVO(Long roleId);
    SysRoleWorkspaceVO getRoleWorkspace(Long roleId);
    List<SysRole> selectRoleList(SysRole role);
    List<RoleOptionDTO> selectRoleOptions();
    SysRole selectRoleById(Long roleId);
    int insertRole(SysRole role);
    int insertRole(SysRole role, Long[] menuIds);
    int updateRole(SysRole role);
    int updateRole(SysRole role, Long[] menuIds);
    int deleteRoleByIds(Long[] roleIds);
}
