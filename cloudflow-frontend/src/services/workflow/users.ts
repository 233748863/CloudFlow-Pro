import request from '@/services/http';
import type { RoleInfo, UserBrief } from '@/types/workflow';

interface RoleOptionItem {
  roleId: number;
  roleName: string;
  roleKey: string;
}

export async function getUsers(): Promise<UserBrief[]> {
  const users: UserBrief[] = [];
  let pageNum = 1;
  let total = 1;
  while (users.length < total) {
    const response = await request.get<
      | { userId: number; nickName?: string; userName?: string; deptId?: number; deptName?: string }[]
      | {
          items?: { userId: number; nickName?: string; userName?: string; deptId?: number; deptName?: string }[];
          rows?: { userId: number; nickName?: string; userName?: string; deptId?: number; deptName?: string }[];
          total?: number;
        }
    >('/auth/system/user/options', { params: { pageNum, pageSize: 100 } });
    const list = Array.isArray(response) ? response : (response?.items ?? response?.rows ?? []);
    if (!list.length) break;
    users.push(
      ...list.map((user) => ({
        id: String(user.userId),
        name: user.nickName || user.userName || String(user.userId),
        deptId: user.deptId ? String(user.deptId) : undefined,
        deptName: user.deptName,
      })),
    );
    total = Array.isArray(response) ? list.length : (response?.total ?? list.length);
    if (Array.isArray(response)) break;
    pageNum++;
  }
  return users;
}

export async function getRoles(): Promise<RoleInfo[]> {
  const roles = await request.get<RoleOptionItem[]>('/auth/system/role/optionselect');
  return (Array.isArray(roles) ? roles : []).map((role) => ({
    id: String(role.roleId),
    name: role.roleName,
    code: role.roleKey,
    key: role.roleKey,
    roleKey: role.roleKey,
  }));
}
