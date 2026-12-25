package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 角色权限工作台单接口聚合视图（角色详情 + 菜单树 + 部门树 + 互斥规则）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysRoleWorkspaceVO {
    private SysRoleVO role;
    private List<Long> checkedMenuIds;
    private List<Long> checkedDeptIds;
    private List<SysMenuTreeVO> menuTree;
    private List<SysDeptTreeVO> deptTree;
    private List<SysRoleMutexVO> mutexRules;
}
