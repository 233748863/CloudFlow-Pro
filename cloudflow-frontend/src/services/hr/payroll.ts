import { http } from '@/services/http';
import type {
  HrAdvanceVO,
  HrBenefitRequestVO,
  HrCompensationSimulateVO,
  HrMallItemVO,
  HrMallOrderVO,
  HrPayrollBatchDetailVO,
  HrPayrollBatchVO,
  PageQuery,
  PageResult,
} from './types';

export const hrPayrollApi = {
  listBatches: () => http.get<HrPayrollBatchVO[]>('/hr/compensation/payroll/batches'),
  getBatchDetail: (id: number) =>
    http.get<HrPayrollBatchDetailVO>(`/hr/compensation/payroll/batches/${id}`),
  createBatch: (data: Record<string, unknown>) =>
    http.post<number>('/hr/compensation/payroll/batches', data),
  calculateBatch: (id: number) =>
    http.post<string>(`/hr/compensation/payroll/batches/${id}/calculate`),
  retryBatch: (id: number) =>
    http.post<string>(`/hr/compensation/payroll/batches/${id}/retry`),
  submitBatch: (id: number) =>
    http.post<void>(`/hr/compensation/payroll/batches/${id}/submit`),
  payBatch: (id: number) =>
    http.post<void>(`/hr/compensation/payroll/batches/${id}/pay`),
  cancelBatch: (id: number) =>
    http.post<void>(`/hr/compensation/payroll/batches/${id}/cancel`),

  listCorrections: () =>
    http.get<Array<Record<string, unknown>>>('/hr/compensation/payroll/corrections'),
  createCorrection: (data: Record<string, unknown>) =>
    http.post<number>('/hr/compensation/payroll/corrections', data),
  payCorrection: (id: number) =>
    http.post<void>(`/hr/compensation/payroll/corrections/${id}/pay`),

  simulateCompensation: (data: {
    employeeId?: number;
    structureId?: number;
    gradeId?: number;
    city?: string;
    baseSalary?: number;
    specialDeductions?: number;
  }) => http.post<HrCompensationSimulateVO>('/hr/compensation/simulate', data),

  listComponents: () => http.get<Array<Record<string, unknown>>>('/hr/compensation/components'),
  listStructures: () => http.get<Array<Record<string, unknown>>>('/hr/compensation/structures'),
  listGrades: () => http.get<Array<Record<string, unknown>>>('/hr/compensation/grades'),
  listCompChanges: (params?: PageQuery) =>
    http.get<PageResult<Record<string, unknown>>>('/hr/compensation/changes', { params }),
  changeCompChangeStatus: (id: number, action: 'submit' | 'cancel') =>
    http.post<void>(`/hr/compensation/changes/${id}/${action}`),

  listAdvances: (params?: PageQuery) =>
    http.get<PageResult<HrAdvanceVO>>('/hr/advance/list', { params }),
  listMyAdvances: (params?: PageQuery) =>
    http.get<PageResult<HrAdvanceVO>>('/hr/advance/mine', { params }),
  createAdvance: (data: Record<string, unknown>, idempotencyKey: string) =>
    http.post<number>('/hr/advance', data, { headers: { 'Idempotency-Key': idempotencyKey } }),
  submitAdvance: (id: number, version: number) =>
    http.post<void>(`/hr/advance/${id}/submit`, { version }),
  withdrawAdvance: (id: number, version: number, reason: string) =>
    http.post<void>(`/hr/advance/${id}/withdraw`, { version, reason }),
  repayAdvance: (id: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/advance/${id}/repayment`, data),

  listBenefitRequests: (params?: PageQuery) =>
    http.get<PageResult<HrBenefitRequestVO>>('/hr/benefit/requests', { params }),
  listMyBenefitRequests: (params?: PageQuery) =>
    http.get<PageResult<HrBenefitRequestVO>>('/hr/benefit/requests/mine', { params }),
  createBenefitRequest: (data: Record<string, unknown>) =>
    http.post<number>('/hr/benefit/requests', data),
  submitBenefitRequest: (id: number) =>
    http.post<string>(`/hr/benefit/requests/${id}/submit`),

  listMallItems: (params?: PageQuery) =>
    http.get<PageResult<HrMallItemVO>>('/hr/benefit/mall/items', { params }),
  createMallItem: (data: Record<string, unknown>) =>
    http.post<number>('/hr/benefit/mall/items', data),
  toggleMallItemShelf: (id: number, onShelf: boolean) =>
    http.post<void>(`/hr/benefit/mall/items/${id}/${onShelf ? 'on-shelf' : 'off-shelf'}`),
  listMallOrders: (params?: PageQuery) =>
    http.get<PageResult<HrMallOrderVO>>('/hr/benefit/mall/orders', { params }),
  placeMallOrder: (data: {
    itemId: number;
    quantity: number;
    receiverName: string;
    receiverPhone: string;
    receiverAddress: string;
    remark?: string;
  }) => http.post<number>('/hr/benefit/mall/orders', data),
  shipMallOrder: (id: number, expressCompany: string, expressNo: string) =>
    http.post<void>(`/hr/benefit/mall/orders/${id}/ship`, null, { params: { expressCompany, expressNo } }),
  cancelMallOrder: (id: number, reason?: string) =>
    http.post<void>(`/hr/benefit/mall/orders/${id}/cancel`, null, { params: { reason } }),
  completeMallOrder: (id: number) =>
    http.post<void>(`/hr/benefit/mall/orders/${id}/complete`),
};
