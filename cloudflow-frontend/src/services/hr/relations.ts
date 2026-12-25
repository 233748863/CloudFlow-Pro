import { http } from '@/services/http';
import type {
  HrGrievanceVO,
  HrLaborDisputeDetailVO,
  HrLaborDisputeVO,
  HrWorkInjuryDetailVO,
  HrWorkInjuryVO,
  PageQuery,
  PageResult,
} from './types';

export const hrRelationsApi = {
  listGrievances: (params?: PageQuery & { grievanceType?: string }) =>
    http.get<PageResult<HrGrievanceVO>>('/hr/grievances', { params }),
  getGrievance: (id: number) => http.get<Record<string, unknown>>(`/hr/grievances/${id}`),
  actionGrievance: (id: number, action: string, data?: Record<string, unknown>) =>
    http.post<void>(`/hr/grievances/${id}/${action}`, data ?? {}),

  listDisputes: (params?: PageQuery & { disputeType?: string }) =>
    http.get<PageResult<HrLaborDisputeVO>>('/hr/labor/disputes', { params }),
  getDisputeDetail: (id: number) =>
    http.get<HrLaborDisputeDetailVO>(`/hr/labor/disputes/${id}/detail`),
  createDispute: (data: Record<string, unknown>) =>
    http.post<number>('/hr/labor/disputes', data),
  submitDispute: (id: number) =>
    http.post<string>(`/hr/labor/disputes/${id}/submit`),
  closeDispute: (id: number, reason?: string) =>
    http.post<void>(`/hr/labor/disputes/${id}/close`, null, { params: { reason } }),
  createMediation: (disputeId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/labor/disputes/${disputeId}/mediations`, data),
  createArbitration: (disputeId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/labor/disputes/${disputeId}/arbitrations`, data),

  listWorkInjuries: (params?: PageQuery) =>
    http.get<PageResult<HrWorkInjuryVO>>('/hr/labor/work-injuries', { params }),
  getWorkInjuryDetail: (id: number) =>
    http.get<HrWorkInjuryDetailVO>(`/hr/labor/work-injuries/${id}/detail`),
  createWorkInjury: (data: Record<string, unknown>) =>
    http.post<number>('/hr/labor/work-injuries', data),
  submitWorkInjuryDetermination: (id: number) =>
    http.post<string>(`/hr/labor/work-injuries/${id}/submit-determination`),
  closeWorkInjury: (id: number, reason?: string) =>
    http.post<void>(`/hr/labor/work-injuries/${id}/close`, null, { params: { reason } }),
  createInvestigation: (injuryId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/labor/work-injuries/${injuryId}/investigations`, data),
  createTreatment: (injuryId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/labor/work-injuries/${injuryId}/treatments`, data),
  createCompensation: (injuryId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/labor/work-injuries/${injuryId}/compensations`, data),
  markCompensationPaid: (injuryId: number, compensationId: number) =>
    http.post<void>(`/hr/labor/work-injuries/${injuryId}/compensations/${compensationId}/pay`),
  createRehabilitation: (injuryId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/labor/work-injuries/${injuryId}/rehabilitation`, data),
};
