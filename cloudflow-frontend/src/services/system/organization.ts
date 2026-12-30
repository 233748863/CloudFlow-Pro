import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface SysDeptTreeVO {
  deptId: number;
  tenantId?: number;
  parentId: number;
  ancestors?: string;
  deptName: string;
  orderNum?: number;
  leaderUserId?: number;
  leaderName?: string;
  phone?: string;
  email?: string;
  holidayCalendarId?: number;
  holidayCalendarName?: string;
  memberCount?: number;
  status: string;
  version?: number;
  children?: SysDeptTreeVO[];
}

export interface SysDeptSavePayload {
  deptId?: number;
  parentId: number;
  deptName: string;
  orderNum?: number;
  leaderUserId?: number;
  phone?: string;
  email?: string;
  holidayCalendarId?: number;
  status?: string;
  version?: number;
}

export interface SysUserVO {
  userId: number;
  deptId?: number;
  deptName?: string;
  userName: string;
  nickName: string;
  email?: string;
  phonenumber?: string;
  sex?: string;
  avatar?: string;
  status: string;
  version?: number;
  pwdResetRequired?: string;
  loginIp?: string;
  loginDate?: string;
  tenantId?: number;
  createBy?: string;
  createTime?: string;
  remark?: string;
  role?: string;
  roleIds?: number[];
  roleNames?: string[];
  postIds?: number[];
  postNames?: string[];
}

export interface SysUserQueryParams extends PageQueryParams {
  deptId?: number;
  userName?: string;
  phonenumber?: string;
  status?: string;
  keyword?: string;
}

export interface SysUserSavePayload {
  userId?: number;
  deptId?: number;
  userName: string;
  nickName: string;
  password?: string;
  email?: string;
  phonenumber?: string;
  sex?: string;
  status?: string;
  remark?: string;
  roleIds?: number[];
  postIds?: number[];
  version?: number;
}

export interface SysPostVO {
  postId: number;
  postCode: string;
  postName: string;
  postSort?: number;
  status: string;
  version?: number;
  createBy?: string;
  createTime?: string;
  remark?: string;
}

export interface SysPostQueryParams extends PageQueryParams {
  postCode?: string;
  postName?: string;
  status?: string;
}

export interface SysPostSavePayload {
  postId?: number;
  postCode: string;
  postName: string;
  postSort?: number;
  status?: string;
  remark?: string;
  version?: number;
}

export function getDeptTree(params?: { deptName?: string; status?: string }): Promise<SysDeptTreeVO[]> {
  return request.get<SysDeptTreeVO[]>('/auth/system/dept/tree', { params });
}

export function createDept(payload: SysDeptSavePayload): Promise<number> {
  return request.post<number>('/auth/system/dept', payload);
}

export function updateDept(payload: SysDeptSavePayload): Promise<void> {
  return request.put<void>('/auth/system/dept', payload);
}

export function deleteDept(deptId: number): Promise<void> {
  return request.delete<void>(`/auth/system/dept/${deptId}`);
}

export interface SysUserSensitiveVO {
  userId: number;
  phonenumber?: string;
  email?: string;
}

export function getUserPage(params: SysUserQueryParams): Promise<PageResult<SysUserVO>> {
  return request.get<PageResult<SysUserVO>>('/auth/system/user/list', { params });
}

export function getUserDetail(userId: number): Promise<SysUserVO> {
  return request.get<SysUserVO>(`/auth/system/user/${userId}`);
}

export function getUserSensitive(userId: number): Promise<SysUserSensitiveVO> {
  return request.get<SysUserSensitiveVO>(`/auth/system/user/${userId}/sensitive`);
}

export function createUser(payload: SysUserSavePayload): Promise<number> {
  return request.post<number>('/auth/system/user', payload);
}

export function updateUser(payload: SysUserSavePayload): Promise<void> {
  return request.put<void>('/auth/system/user', payload);
}

export function deleteUsers(userIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/user/${userIds.join(',')}`);
}

export function resetUserPassword(userId: number, password: string): Promise<void> {
  return request.put<void>(`/auth/system/user/${userId}/password`, { password });
}

export function changeUserStatus(user: SysUserVO, status: string): Promise<void> {
  return request.put<void>('/auth/system/user', {
    userId: user.userId,
    deptId: user.deptId,
    userName: user.userName,
    nickName: user.nickName,
    email: user.email,
    phonenumber: user.phonenumber,
    sex: user.sex,
    status,
    roleIds: user.roleIds,
    postIds: user.postIds,
    version: user.version,
  });
}

export function getPostPage(params: SysPostQueryParams): Promise<PageResult<SysPostVO>> {
  return request.get<PageResult<SysPostVO>>('/auth/system/post/list', { params });
}

export function getPostOptions(): Promise<SysPostVO[]> {
  return request.get<SysPostVO[]>('/auth/system/post/optionselect');
}

export function createPost(payload: SysPostSavePayload): Promise<number> {
  return request.post<number>('/auth/system/post', payload);
}

export function updatePost(payload: SysPostSavePayload): Promise<void> {
  return request.put<void>('/auth/system/post', payload);
}

export function deletePosts(postIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/post/${postIds.join(',')}`);
}
