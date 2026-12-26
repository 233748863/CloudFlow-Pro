import request from '@/services/http';
import { normalizePage } from './common';

export interface DirectoryEmployeeVO {
  userId: number;
  employeeNo?: string;
  nickName?: string;
  userName?: string;
  phonenumber?: string;
  email?: string;
  avatar?: string;
  sex?: string;
  deptId?: number;
  deptName?: string;
  postName?: string;
  status?: string;
  canViewPlaintext?: boolean;
}

export interface DirectoryEmployeeSensitiveVO {
  userId: number;
  phonenumber?: string;
  email?: string;
}

export interface DirectoryDeptVO {
  deptId: number;
  parentId?: number;
  deptName: string;
  orderNum?: number;
  leader?: string;
  memberCount?: number;
  children?: DirectoryDeptVO[];
}

export const oaDirectoryApi = {
  listContacts: async (params?: {
    keyword?: string;
    deptId?: number;
    pageNum?: number;
    pageSize?: number;
  }) => normalizePage<DirectoryEmployeeVO>(await request.get('/oa/contact/list', { params })),
  listDepts: () => request.get<DirectoryDeptVO[]>('/oa/contact/dept/tree'),
  revealSensitive: (userId: number) =>
    request.get<DirectoryEmployeeSensitiveVO>(`/oa/contact/user/${userId}/sensitive`),
};
