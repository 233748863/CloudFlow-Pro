import { http } from '@/services/http';
import type {
  HrExitInterviewVO,
  HrLifecycleApplicationVO,
  HrLifecycleTaskVO,
  HrSettlementVO,
  HrSettlementWorkspaceVO,
  HrSeveranceRuleVO,
  PageQuery,
  PageResult,
} from './types';

export const hrLifecycleApi = {
  listApplications: (params?: PageQuery & { type?: string }) =>
    http.get<HrLifecycleApplicationVO[]>('/hr/lifecycle/applications', { params }),
  getApplication: (id: number) =>
    http.get<HrLifecycleApplicationVO>(`/hr/lifecycle/applications/${id}`),
  createApplication: (data: Record<string, unknown>) =>
    http.post<number>('/hr/lifecycle/applications', data),
  updateApplication: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/lifecycle/applications/${id}`, data),
  changeApplicationStatus: (id: number, action: 'submit' | 'cancel', data?: Record<string, unknown>) =>
    http.post<void>(`/hr/lifecycle/applications/${id}/${action}`, data ?? {}),
  listTasks: (applicationId: number) =>
    http.get<HrLifecycleTaskVO[]>(`/hr/lifecycle/applications/${applicationId}/tasks`),
  completeTask: (taskId: number, data?: Record<string, unknown>) =>
    http.post<void>(`/hr/lifecycle/tasks/${taskId}/complete`, data ?? {}),

  listSettlements: (params?: PageQuery) =>
    http.get<PageResult<HrSettlementVO>>('/hr/settlements/list', { params }),
  getSettlementWorkspace: (id: number) =>
    http.get<HrSettlementWorkspaceVO>(`/hr/settlements/${id}/workspace`),
  createSettlement: (data: Record<string, unknown>) =>
    http.post<number>('/hr/settlements', data),
  calculateSettlement: (id: number, data: { version: number }) =>
    http.post<HrSettlementVO>(`/hr/settlements/${id}/calculate`, data),
  submitSettlement: (id: number, data: { version: number }) =>
    http.post<void>(`/hr/settlements/${id}/submit`, data),
  withdrawSettlement: (id: number, data: { version: number; reason?: string }) =>
    http.post<void>(`/hr/settlements/${id}/withdraw`, data),
  confirmSettlement: (id: number, data: { version: number }) =>
    http.post<void>(`/hr/settlements/${id}/confirm`, data),
  closeSettlement: (id: number, data: { version: number }) =>
    http.post<void>(`/hr/settlements/${id}/close`, data),

  listExitInterviews: (params?: PageQuery) =>
    http.get<PageResult<HrExitInterviewVO>>('/hr/exit-interview/list', { params }),
  createExitInterview: (data: Record<string, unknown>) =>
    http.post<number>('/hr/exit-interview', data),
  updateExitInterview: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/exit-interview/${id}`, data),

  listSeveranceRules: (params?: PageQuery) =>
    http.get<PageResult<HrSeveranceRuleVO>>('/hr/severance-rule/list', { params }),
  createSeveranceRule: (data: Record<string, unknown>) =>
    http.post<number>('/hr/severance-rule', data),
  confirmSeveranceRule: (id: number, version: number) =>
    http.post<void>(`/hr/severance-rule/${id}/confirm`, { version }),
};
