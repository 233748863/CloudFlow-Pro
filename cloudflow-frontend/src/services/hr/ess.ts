import { http } from '@/services/http';
import type {
  HrBankCardVO,
  HrCertificateRequestVO,
  HrEmployeeContractVO,
  HrEssOverviewVO,
  HrFamilyMemberVO,
  HrGrievanceVO,
  HrSalarySlipVO,
  PageQuery,
  PageResult,
} from './types';

export const hrEssApi = {
  getOverview: () => http.get<HrEssOverviewVO>('/hr/ess/overview'),

  listSalarySlips: (params?: PageQuery) =>
    http.get<PageResult<HrSalarySlipVO>>('/hr/ess/salary-slips', { params }),
  confirmSalarySlip: (id: number) =>
    http.post<void>(`/hr/ess/salary-slips/${id}/confirm`),
  downloadSalarySlipPdf: (id: number) =>
    http.get<Blob>(`/hr/ess/salary-slips/${id}/pdf`, { responseType: 'blob' }),

  listBankCards: () => http.get<HrBankCardVO[]>('/hr/ess/bank-cards'),
  createBankCard: (data: Record<string, unknown>) =>
    http.post<number>('/hr/ess/bank-cards', data),
  deleteBankCard: (id: number) => http.delete<void>(`/hr/ess/bank-cards/${id}`),

  listFamilyMembers: () => http.get<HrFamilyMemberVO[]>('/hr/ess/family-members'),
  createFamilyMember: (data: Record<string, unknown>) =>
    http.post<number>('/hr/ess/family-members', data),
  deleteFamilyMember: (id: number) => http.delete<void>(`/hr/ess/family-members/${id}`),

  listCertificates: (params?: PageQuery) =>
    http.get<PageResult<HrCertificateRequestVO>>('/hr/ess/certificates', { params }),
  submitCertificate: (data: { certificateType: string; purpose?: string; remark?: string }) =>
    http.post<number>('/hr/ess/certificates', data),
  cancelCertificate: (id: number) =>
    http.post<void>(`/hr/ess/certificates/${id}/cancel`),
  downloadCertificatePdf: (id: number) =>
    http.get<Blob>(`/hr/ess/certificates/${id}/pdf`, { responseType: 'blob' }),

  listMyContracts: () => http.get<HrEmployeeContractVO[]>('/hr/ess/contracts/mine'),
  requestContractSign: (contractId: number, data?: Record<string, unknown>) =>
    http.post<number>(`/hr/ess/contracts/${contractId}/sign-request`, data ?? {}),

  listMyTaxDeductions: () => http.get<Array<Record<string, unknown>>>('/hr/ess/tax-deductions'),
  createMyTaxDeduction: (data: Record<string, unknown>) =>
    http.post<number>('/hr/ess/tax-deductions', data),

  listMyGrievances: (params?: PageQuery) =>
    http.get<PageResult<HrGrievanceVO>>('/hr/ess/grievances', { params }),
  submitGrievance: (data: {
    grievanceType: string;
    subject: string;
    description: string;
    priority?: string;
    anonymousFlag?: number;
  }) => http.post<number>('/hr/ess/grievances', data),
  actionMyGrievance: (id: number, action: 'withdraw' | 'confirm' | 'comment', data: Record<string, unknown>) =>
    http.post<void>(`/hr/ess/grievances/${id}/${action}`, data),
};
