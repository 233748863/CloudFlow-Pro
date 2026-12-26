import { getCurrentUserSnapshot } from '@/utils/authStorage';
import { hrPeopleOrgApi } from '@/services/hr/peopleOrg';
import type { HrEmployeeVO } from '@/services/hr/types';

export type HrEmployee = HrEmployeeVO;

const employeeResolverMap = new Map<string, Promise<HrEmployeeVO>>();

export const clearEmployeeResolverCache = () => {
  employeeResolverMap.clear();
};

const getCacheKey = (userId?: number | string) => {
  const user = getCurrentUserSnapshot();
  const uid = userId ?? user?.id ?? user?.userId ?? 'self';
  return `hr:employee:${user?.tenantId ?? 'default'}:${uid}`;
};

export const resolveCurrentEmployee = async (userId?: number | string): Promise<HrEmployeeVO> => {
  const key = getCacheKey(userId);
  const cached = sessionStorage.getItem(key);
  if (cached) {
    try {
      return JSON.parse(cached) as HrEmployeeVO;
    } catch {
      sessionStorage.removeItem(key);
    }
  }
  if (!employeeResolverMap.has(key)) {
    const promise = hrPeopleOrgApi
      .getCurrentEmployee()
      .then((emp) => {
        sessionStorage.setItem(key, JSON.stringify(emp));
        return emp;
      })
      .finally(() => {
        employeeResolverMap.delete(key);
      });
    employeeResolverMap.set(key, promise);
  }
  return employeeResolverMap.get(key)!;
};

export const isHrSelfServiceCreatableEmployee = (employee?: HrEmployeeVO | null): boolean => {
  if (!employee) return false;
  const status = (employee.employeeStatus || '').toUpperCase();
  return status !== 'LEFT' && status !== 'RESIGNED' && status !== 'TERMINATED';
};

export const getHrSelfServiceRestrictionMessage = (
  employee?: HrEmployeeVO | null,
  actionLabel = '提交自助申请',
): string => {
  if (!employee) {
    return `当前账号尚未绑定 HR 员工档案，无法${actionLabel}`;
  }
  return isHrSelfServiceCreatableEmployee(employee)
    ? ''
    : `当前员工状态（${employee.employeeStatus || '未知'}）不允许${actionLabel}`;
};
