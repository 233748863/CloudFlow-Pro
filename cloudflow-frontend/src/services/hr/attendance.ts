import { http } from '@/services/http';
import type {
  HrAttendanceAppealVO,
  HrAttendanceMonthlyVO,
  HrAttendanceRecordVO,
  HrAttendanceRuleVO,
  HrLeaveQuotaVO,
  HrLeaveTypeVO,
  HrOvertimeVO,
  HrScheduleAssignmentVO,
  HrShiftRequestVO,
  HrShiftVO,
  HrTimeRequestVO,
  PageQuery,
  PageResult,
} from './types';

export const hrAttendanceApi = {
  pageRecords: (params?: PageQuery & { employeeId?: number; startDate?: string; endDate?: string }) =>
    http.get<PageResult<HrAttendanceRecordVO>>('/hr/attendance/records/page', { params }),
  adjustRecord: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/attendance/records/${id}/adjust`, data),
  recalculate: (data: { startDate: string; endDate: string; employeeIds?: number[] }) =>
    http.post<{ asynchronous: boolean; executeNo?: string; affected?: number }>('/hr/attendance/recalculate', data),

  listMonthly: (params?: { employeeId?: number; yearMonth?: string; status?: string }) =>
    http.get<HrAttendanceMonthlyVO[]>('/hr/attendance/monthly', { params }),
  summarizeMonthly: (employeeId: number, month: string) =>
    http.post<HrAttendanceMonthlyVO>('/hr/attendance/monthly/summarize', null, { params: { employeeId, month } }),
  confirmMonthly: (employeeId: number, month: string) =>
    http.post<HrAttendanceMonthlyVO>('/hr/attendance/monthly/confirm', null, { params: { employeeId, month } }),

  listShifts: (params?: PageQuery) => http.get<HrShiftVO[]>('/hr/attendance/shifts', { params }),
  createShift: (data: Record<string, unknown>) => http.post<number>('/hr/attendance/shifts', data),
  updateShift: (id: number, data: Record<string, unknown>) => http.put<void>(`/hr/attendance/shifts/${id}`, data),
  deleteShift: (id: number) => http.delete<void>(`/hr/attendance/shifts/${id}`),

  listRules: (params?: PageQuery) => http.get<HrAttendanceRuleVO[]>('/hr/attendance/rules', { params }),
  createRule: (data: Record<string, unknown>) => http.post<number>('/hr/attendance/rules', data),
  deleteRule: (id: number) => http.delete<void>(`/hr/attendance/rules/${id}`),

  listSchedules: (params?: { shiftId?: number; ruleId?: number }) =>
    http.get<HrScheduleAssignmentVO[]>('/hr/attendance/schedules', { params }),
  createSchedule: (data: Record<string, unknown>) => http.post<number>('/hr/attendance/schedules', data),
  deleteSchedule: (id: number) => http.delete<void>(`/hr/attendance/schedules/${id}`),

  listLeaveTypes: () => http.get<HrLeaveTypeVO[]>('/hr/attendance/leave-types'),
  createLeaveType: (data: Record<string, unknown>) => http.post<number>('/hr/attendance/leave-types', data),
  listLeaveQuotas: (params?: { employeeId?: number; year?: number }) =>
    http.get<HrLeaveQuotaVO[]>('/hr/attendance/leave-quotas', { params }),
  listTimeRequests: (params?: { employeeId?: number; requestType?: string; status?: string }) =>
    http.get<HrTimeRequestVO[]>('/hr/attendance/time-requests', { params }),
  createTimeRequest: (data: Record<string, unknown>) =>
    http.post<number>('/hr/attendance/time-requests', data),
  changeTimeRequestStatus: (id: number, action: 'submit' | 'cancel') =>
    http.post<void>(`/hr/attendance/time-requests/${id}/${action}`),

  listOvertime: (params?: PageQuery) =>
    http.get<PageResult<HrOvertimeVO>>('/hr/attendance/overtime-requests', { params }),
  listMyOvertime: (params?: PageQuery) =>
    http.get<PageResult<HrOvertimeVO>>('/hr/attendance/overtime-requests/mine', { params }),
  createOvertime: (data: Record<string, unknown>, idempotencyKey: string) =>
    http.post<HrOvertimeVO>('/hr/attendance/overtime-requests', data, {
      headers: { 'Idempotency-Key': idempotencyKey },
    }),
  submitOvertime: (id: number, version: number) =>
    http.post<HrOvertimeVO>(`/hr/attendance/overtime-requests/${id}/submit`, { version }),
  cancelOvertime: (id: number, version: number, reason: string) =>
    http.post<HrOvertimeVO>(`/hr/attendance/overtime-requests/${id}/cancel`, { version, reason }),

  listShiftRequests: (params?: PageQuery) =>
    http.get<PageResult<HrShiftRequestVO>>('/hr/attendance/shift-requests', { params }),
  listMyShiftRequests: (params?: PageQuery) =>
    http.get<PageResult<HrShiftRequestVO>>('/hr/attendance/shift-requests/mine', { params }),
  createShiftRequest: (data: Record<string, unknown>, idempotencyKey: string) =>
    http.post<HrShiftRequestVO>('/hr/attendance/shift-requests', data, {
      headers: { 'Idempotency-Key': idempotencyKey },
    }),
  submitShiftRequest: (id: number, version: number) =>
    http.post<HrShiftRequestVO>(`/hr/attendance/shift-requests/${id}/submit`, { version }),
  cancelShiftRequest: (id: number, version: number, reason: string) =>
    http.post<HrShiftRequestVO>(`/hr/attendance/shift-requests/${id}/cancel`, { version, reason }),

  listAppeals: (params?: PageQuery) =>
    http.get<PageResult<HrAttendanceAppealVO>>('/hr/attendance/appeals', { params }),
  createAppeal: (data: Record<string, unknown>) =>
    http.post<number>('/hr/attendance/appeals', data),
  cancelAppeal: (id: number) =>
    http.post<void>(`/hr/attendance/appeals/${id}/cancel`),
};
