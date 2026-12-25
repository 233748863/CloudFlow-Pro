import { hrPeopleOrgApi } from '@/services/hr/peopleOrg';
import type { DeptTreeNode, EmployeeBrief, HrEmployeeVO, PositionOption, PostOption } from '@/services/hr/types';
import {
  clearEmployeeResolverCache,
  getHrSelfServiceRestrictionMessage,
  isHrSelfServiceCreatableEmployee,
  resolveCurrentEmployee,
} from './hr/self-service';

export type { DeptTreeNode, EmployeeBrief, PositionOption, PostOption };
export type HrEmployee = HrEmployeeVO;

export {
  clearEmployeeResolverCache,
  getHrSelfServiceRestrictionMessage,
  isHrSelfServiceCreatableEmployee,
  resolveCurrentEmployee,
};

export const getDeptTreeOptions = () => hrPeopleOrgApi.getDeptTree();
export const getPostOptions = () => hrPeopleOrgApi.getPostOptions();
export const getPositionOptions = (params?: { pageNum?: number; pageSize?: number; deptId?: number }) =>
  hrPeopleOrgApi.listPositions(params);

export const listEmployeesForSelect = async (options?: { onlyActive?: boolean }): Promise<EmployeeBrief[]> => {
  const page = await hrPeopleOrgApi.listEmployees({
    pageNum: 1,
    pageSize: 500,
    employeeStatus: options?.onlyActive ? 'ACTIVE' : undefined,
  });
  return page.items ?? [];
};
