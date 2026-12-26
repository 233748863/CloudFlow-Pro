import request from '@/services/http';

export interface MenuItem {
  menuId: number;
  menuName: string;
  parentId: number;
  orderNum: number;
  path: string;
  query?: string;
  component?: string;
  menuType: string;
  visible: string;
  status: string;
  perms?: string;
  icon: string;
  children?: MenuItem[];
}

export const getRouters = async (): Promise<MenuItem[]> => {
  return request.get<MenuItem[]>('/auth/getRouters');
};
