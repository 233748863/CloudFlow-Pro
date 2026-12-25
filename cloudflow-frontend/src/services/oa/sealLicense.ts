import request from '@/services/api/request';
import { normalizePage } from './common';

export interface OaSealVO {
  sealId: number;
  sealNo?: string;
  sealName: string;
  sealType?: string;
  custodianId?: number;
  custodianName?: string;
  storageLocation?: string;
  status?: string;
  expiryDate?: string;
  remark?: string;
  version?: number;
}

export interface OaSealApplicationVO {
  applicationId: number;
  applicationNo?: string;
  sealId?: number;
  sealName?: string;
  applicantId?: number;
  applicantName?: string;
  deptName?: string;
  useMode?: string;
  documentName?: string;
  documentCount?: number;
  useReason?: string;
  plannedUseTime?: string;
  expectedReturnTime?: string;
  actualBorrowTime?: string;
  actualReturnTime?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
}

export interface OaLicenseVO {
  licenseId: number;
  licenseNo?: string;
  licenseName: string;
  licenseType?: string;
  custodianId?: number;
  custodianName?: string;
  storageLocation?: string;
  status?: string;
  expiryDate?: string;
  remark?: string;
  version?: number;
}

export interface OaLicenseBorrowVO {
  borrowId: number;
  borrowNo?: string;
  licenseId?: number;
  licenseName?: string;
  applicantId?: number;
  applicantName?: string;
  deptName?: string;
  purpose?: string;
  plannedBorrowTime?: string;
  expectedReturnTime?: string;
  actualBorrowTime?: string;
  actualReturnTime?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
}

export interface BorrowSummaryVO {
  pendingHandoverCount?: number;
  borrowedCount?: number;
  overdueCount?: number;
  expiringCount?: number;
  sealBorrowedCount?: number;
  licenseBorrowedCount?: number;
  items?: Array<Record<string, unknown>>;
}

export const oaSealLicenseApi = {
  listSeals: async (params?: Record<string, unknown>) =>
    normalizePage<OaSealVO>(await request.get('/oa/seal/list', { params })),
  listAvailableSeals: () => request.get<OaSealVO[]>('/oa/seal/available'),
  createSeal: (data: Partial<OaSealVO>) => request.post('/oa/seal', data),
  updateSeal: (data: Partial<OaSealVO>) => request.put('/oa/seal', data),
  deleteSeals: (ids: number[]) => request.delete(`/oa/seal/${ids.join(',')}`),
  remindSealExpiry: (id: number, remark?: string) =>
    request.post(`/oa/seal/${id}/expiry-remind`, { remark }),

  listSealApps: async (params?: Record<string, unknown>) =>
    normalizePage<OaSealApplicationVO>(await request.get('/oa/seal/application/list', { params })),
  createSealApp: (data: Partial<OaSealApplicationVO>) => request.post('/oa/seal/application', data),
  updateSealApp: (data: Partial<OaSealApplicationVO>) => request.put('/oa/seal/application', data),
  deleteSealApps: (ids: number[]) => request.delete(`/oa/seal/application/${ids.join(',')}`),
  submitSealApp: (id: number) => request.post(`/oa/seal/application/submit/${id}`),
  cancelSealApp: (id: number) => request.put(`/oa/seal/application/cancel/${id}`),
  confirmSealBorrow: (id: number, remark?: string) =>
    request.put(`/oa/seal/application/${id}/borrow`, { remark }),
  confirmSealReturn: (id: number, remark?: string) =>
    request.put(`/oa/seal/application/${id}/return`, { remark }),
  remindSealBorrow: (id: number, remark?: string) =>
    request.post(`/oa/seal/application/${id}/remind`, { remark }),

  listLicenses: async (params?: Record<string, unknown>) =>
    normalizePage<OaLicenseVO>(await request.get('/oa/license/list', { params })),
  listAvailableLicenses: () => request.get<OaLicenseVO[]>('/oa/license/available'),
  createLicense: (data: Partial<OaLicenseVO>) => request.post('/oa/license', data),
  updateLicense: (data: Partial<OaLicenseVO>) => request.put('/oa/license', data),
  deleteLicenses: (ids: number[]) => request.delete(`/oa/license/${ids.join(',')}`),
  remindLicenseExpiry: (id: number, remark?: string) =>
    request.post(`/oa/license/${id}/expiry-remind`, { remark }),

  listLicenseBorrows: async (params?: Record<string, unknown>) =>
    normalizePage<OaLicenseBorrowVO>(await request.get('/oa/license/borrow/list', { params })),
  createLicenseBorrow: (data: Partial<OaLicenseBorrowVO>) => request.post('/oa/license/borrow', data),
  updateLicenseBorrow: (data: Partial<OaLicenseBorrowVO>) => request.put('/oa/license/borrow', data),
  deleteLicenseBorrows: (ids: number[]) => request.delete(`/oa/license/borrow/${ids.join(',')}`),
  submitLicenseBorrow: (id: number) => request.post(`/oa/license/borrow/submit/${id}`),
  cancelLicenseBorrow: (id: number) => request.put(`/oa/license/borrow/cancel/${id}`),
  confirmLicenseBorrow: (id: number, remark?: string) =>
    request.put(`/oa/license/borrow/${id}/borrow`, { remark }),
  confirmLicenseReturn: (id: number, remark?: string) =>
    request.put(`/oa/license/borrow/${id}/return`, { remark }),
  remindLicenseBorrow: (id: number, remark?: string) =>
    request.post(`/oa/license/borrow/${id}/remind`, { remark }),

  getBorrowSummary: () => request.get<BorrowSummaryVO>('/oa/borrow-management/summary'),
  getBorrowStats: () => request.get<Record<string, unknown>>('/oa/borrow-management/stats'),
};
