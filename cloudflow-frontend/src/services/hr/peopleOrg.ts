import { http } from '@/services/http';
import type {
  DeptTreeNode,
  HrEmployeeContractVO,
  HrEmployeeDocumentVO,
  HrEmployeeProfileDrawerVO,
  HrEmployeeProfileSensitiveVO,
  HrEmployeeVO,
  HrEmergencyContactVO,
  HrHeadcountVO,
  HrJobLevelVO,
  HrPositionFamilyVO,
  HrSkillDefinitionVO,
  PageQuery,
  PageResult,
  PositionOption,
  PostOption,
} from './types';

export interface EmployeeQuery extends PageQuery {
  deptId?: number;
  employeeStatus?: string;
  employeeType?: string;
}

export const hrPeopleOrgApi = {
  getDeptTree: () => http.get<DeptTreeNode[]>('/hr/organization/dept-tree'),
  getPostOptions: () => http.get<PostOption[]>('/auth/system/post/list'),

  getCurrentEmployee: () => http.get<HrEmployeeVO>('/hr/employees/current'),
  listComplianceAlerts: () =>
    http.get<Array<{
      alertType: string;
      severity: string;
      employeeId: number;
      employeeNo?: string;
      employeeName: string;
      deptId?: number;
      contractId?: number;
      contractNo?: string;
      dueDate?: string;
      daysRemaining: number;
      title: string;
      detail: string;
    }>>('/hr/employees/compliance-alerts'),
  listEmployees: (params?: EmployeeQuery) =>
    http.get<PageResult<HrEmployeeVO>>('/hr/employees', { params }),
  getEmployee: (id: number) => http.get<HrEmployeeVO>(`/hr/employees/${id}`),
  getEmployeeProfileDrawer: (id: number) =>
    http.get<HrEmployeeProfileDrawerVO>(`/hr/employees/${id}/profile-drawer`),
  getEmployeeSensitive: (id: number) =>
    http.get<HrEmployeeProfileSensitiveVO>(`/hr/employees/${id}/sensitive`),
  createEmployeeOnboardingRequest: (data: Record<string, unknown>) =>
    http.post<{ applicationId: number; applicationNo?: string }>('/hr/employees/onboarding-requests', data),
  updateEmployee: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/employees/${id}`, data),
  deleteEmployee: (id: number) => http.delete<void>(`/hr/employees/${id}`),

  listContracts: (employeeId: number) =>
    http.get<HrEmployeeContractVO[]>(`/hr/employees/${employeeId}/contracts`),
  createContract: (data: Record<string, unknown>) =>
    http.post<number>('/hr/employees/contracts', data),
  updateContract: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/employees/contracts/${id}`, data),
  deleteContract: (id: number) => http.delete<void>(`/hr/employees/contracts/${id}`),

  listDocuments: (employeeId: number) =>
    http.get<HrEmployeeDocumentVO[]>(`/hr/employees/${employeeId}/documents`),
  createDocument: (data: Record<string, unknown>) =>
    http.post<number>('/hr/employees/documents', data),
  deleteDocument: (id: number) => http.delete<void>(`/hr/employees/documents/${id}`),

  listEmergencyContacts: (employeeId: number) =>
    http.get<HrEmergencyContactVO[]>(`/hr/employees/${employeeId}/emergency-contacts`),
  createEmergencyContact: (data: Record<string, unknown>) =>
    http.post<number>('/hr/employees/emergency-contacts', data),
  deleteEmergencyContact: (id: number) =>
    http.delete<void>(`/hr/employees/emergency-contacts/${id}`),

  listFamilies: (params?: PageQuery) =>
    http.get<HrPositionFamilyVO[]>('/hr/organization/families', { params }),
  createFamily: (data: Record<string, unknown>) =>
    http.post<number>('/hr/organization/families', data),
  updateFamily: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/organization/families/${id}`, data),
  deleteFamily: (id: number) => http.delete<void>(`/hr/organization/families/${id}`),

  listLevels: (params?: PageQuery) =>
    http.get<HrJobLevelVO[]>('/hr/organization/levels', { params }),
  createLevel: (data: Record<string, unknown>) =>
    http.post<number>('/hr/organization/levels', data),
  updateLevel: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/organization/levels/${id}`, data),
  deleteLevel: (id: number) => http.delete<void>(`/hr/organization/levels/${id}`),

  listPositions: (params?: PageQuery & { deptId?: number }) =>
    http.get<PositionOption[]>('/hr/organization/positions', { params }),
  createPosition: (data: Record<string, unknown>) =>
    http.post<number>('/hr/organization/positions', data),
  updatePosition: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/organization/positions/${id}`, data),
  deletePosition: (id: number) => http.delete<void>(`/hr/organization/positions/${id}`),

  listHeadcounts: (params?: PageQuery & { deptId?: number; year?: number }) =>
    http.get<HrHeadcountVO[]>('/hr/organization/headcounts', { params }),
  createHeadcount: (data: Record<string, unknown>) =>
    http.post<number>('/hr/organization/headcounts', data),
  updateHeadcount: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/organization/headcounts/${id}`, data),

  listSkills: (params?: PageQuery) =>
    http.get<PageResult<HrSkillDefinitionVO>>('/hr/skill/list', { params }),
  createSkill: (data: Record<string, unknown>) => http.post<number>('/hr/skill', data),
  updateSkill: (data: Record<string, unknown>) => http.put<number>('/hr/skill', data),
  listSkillGaps: (params?: PageQuery) =>
    http.get<PageResult<Record<string, unknown>>>('/hr/skill/gap', { params }),
};
