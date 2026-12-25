import request from '@/services/api/request';
import type { PageQueryParams, PageResult } from './types';
import type { SysDeptTreeVO } from './organization';

export interface SysMenuTreeVO {
  menuId: number;
  menuName: string;
  parentId: number;
  orderNum?: number;
  path?: string;
  component?: string;
  query?: string;
  isFrame?: string;
  isCache?: string;
  menuType: 'M' | 'C' | 'F' | string;
  visible?: string;
  status: string;
  perms?: string;
  icon?: string;
  version?: number;
  remark?: string;
  createTime?: string;
  children?: SysMenuTreeVO[];
}

export interface SysMenuSavePayload {
  menuId?: number;
  parentId: number;
  menuName: string;
  orderNum?: number;
  path?: string;
  component?: string;
  query?: string;
  isFrame?: string;
  isCache?: string;
  menuType: string;
  visible?: string;
  status?: string;
  perms?: string;
  icon?: string;
  remark?: string;
  version?: number;
}

export interface SysRoleVO {
  roleId: number;
  tenantId?: number;
  roleName: string;
  roleKey: string;
  roleSort?: number;
  status: string;
  dsType?: number;
  dsScope?: string;
  menuIds?: number[];
  createBy?: string;
  createTime?: string;
  version?: number;
}

export interface SysRoleMutexVO {
  id: number;
  tenantId?: number;
  roleId1: number;
  roleName1?: string;
  roleId2: number;
  roleName2?: string;
  createBy?: string;
  createTime?: string;
}

export interface SysRoleWorkspaceVO {
  role: SysRoleVO;
  checkedMenuIds: number[];
  checkedDeptIds: number[];
  menuTree: SysMenuTreeVO[];
  deptTree: SysDeptTreeVO[];
  mutexRules: SysRoleMutexVO[];
}

export interface SysRoleQueryParams extends PageQueryParams {
  roleName?: string;
  roleKey?: string;
  status?: string;
}

export interface SysRoleSavePayload {
  roleId?: number;
  roleName: string;
  roleKey: string;
  roleSort?: number;
  status?: string;
  dsType?: number;
  dsScope?: string;
  menuIds?: number[];
  version?: number;
}

export function getRolePage(params: SysRoleQueryParams): Promise<PageResult<SysRoleVO>> {
  return request.get<PageResult<SysRoleVO>>('/auth/system/role/list', { params });
}

export function getRoleOptions(): Promise<SysRoleVO[]> {
  return request.get<SysRoleVO[]>('/auth/system/role/optionselect');
}

export function getRoleWorkspace(roleId: number): Promise<SysRoleWorkspaceVO> {
  return request.get<SysRoleWorkspaceVO>(`/auth/system/role/${roleId}/workspace`);
}

export function createRole(payload: SysRoleSavePayload): Promise<number> {
  return request.post<number>('/auth/system/role', payload);
}

export function updateRole(payload: SysRoleSavePayload): Promise<void> {
  return request.put<void>('/auth/system/role', payload);
}

export function deleteRoles(roleIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/role/${roleIds.join(',')}`);
}

export function getRoleMutexList(): Promise<SysRoleMutexVO[]> {
  return request.get<SysRoleMutexVO[]>('/auth/system/role/mutex/list');
}

export function createRoleMutex(roleId1: number, roleId2: number): Promise<number> {
  return request.post<number>('/auth/system/role/mutex', { roleId1, roleId2 });
}

export function deleteRoleMutex(id: number): Promise<number> {
  return request.delete<number>(`/auth/system/role/mutex/${id}`);
}

export function getMenuTree(params?: { menuName?: string; status?: string }): Promise<SysMenuTreeVO[]> {
  return request.get<SysMenuTreeVO[]>('/auth/system/menu/tree', { params });
}

export function createMenu(payload: SysMenuSavePayload): Promise<number> {
  return request.post<number>('/auth/system/menu', payload);
}

export function updateMenu(payload: SysMenuSavePayload): Promise<void> {
  return request.put<void>('/auth/system/menu', payload);
}

export function deleteMenu(menuId: number): Promise<void> {
  return request.delete<void>(`/auth/system/menu/${menuId}`);
}
