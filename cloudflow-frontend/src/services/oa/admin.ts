import request from '@/services/http';
import { normalizePage } from './common';

export interface VisitorVO {
  visitorId: number;
  visitorName: string;
  visitorPhone?: string;
  visitorCompany?: string;
  idCard?: string;
  idCardNo?: string;
  hostId?: number;
  hostUserId?: number;
  hostName?: string;
  hostUserName?: string;
  hostDept?: string;
  hostDeptName?: string;
  visitReason?: string;
  visitPurpose?: string;
  expectedArriveTime?: string;
  expectedLeaveTime?: string;
  actualArriveTime?: string;
  actualLeaveTime?: string;
  passCode?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
  canViewPlaintext?: boolean;
}

export interface VisitorSensitiveVO {
  visitorId: number;
  visitorPhone?: string;
  idCard?: string;
}

export interface DutyScheduleVO {
  scheduleId: number;
  dutyDate: string;
  shiftType?: string;
  deptId?: number;
  deptName?: string;
  userId?: number;
  userName?: string;
  backupUserId?: number;
  backupUserName?: string;
  status?: string;
  checkInTime?: string;
  checkOutTime?: string;
  remark?: string;
}

export const oaVisitorApi = {
  list: async (params?: Record<string, unknown>) =>
    normalizePage<VisitorVO>(await request.get('/oa/visitor/list', { params })),
  getInfo: (id: number) => request.get<VisitorVO>(`/oa/visitor/${id}`),
  getSensitive: (id: number) => request.get<VisitorSensitiveVO>(`/oa/visitor/${id}/sensitive`),
  create: (data: Partial<VisitorVO>) => request.post('/oa/visitor', data),
  update: (data: Partial<VisitorVO>) => request.put('/oa/visitor', data),
  remove: (ids: number[]) => request.delete(`/oa/visitor/${ids.join(',')}`),
  confirm: (id: number) => request.put(`/oa/visitor/confirm/${id}`),
  checkIn: (id: number) => request.put(`/oa/visitor/checkin/${id}`),
  checkOut: (id: number) => request.put(`/oa/visitor/checkout/${id}`),
  cancel: (id: number) => request.put(`/oa/visitor/cancel/${id}`),
  qrCodeUrl: (id: number) => `/api/oa/visitor/${id}/qrcode`,
};

export const oaDutyApi = {
  list: async (params?: Record<string, unknown>) =>
    normalizePage<DutyScheduleVO>(await request.get('/oa/duty/list', { params })),
  calendar: (year: number, month: number, deptId?: number) =>
    request.get<DutyScheduleVO[]>('/oa/duty/calendar', { params: { year, month, deptId } }),
  create: (data: Partial<DutyScheduleVO>) => request.post('/oa/duty', data),
  update: (data: Partial<DutyScheduleVO>) => request.put('/oa/duty', data),
  remove: (ids: number[]) => request.delete(`/oa/duty/${ids.join(',')}`),
  checkIn: (id: number) => request.put(`/oa/duty/checkin/${id}`),
  checkOut: (id: number) => request.put(`/oa/duty/checkout/${id}`),
  swap: (id: number, data: { backupUserId: number; backupUserName: string; reason?: string }) =>
    request.put(`/oa/duty/swap/${id}`, data),
};
