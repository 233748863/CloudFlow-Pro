import { http } from '@/services/http';
import type {
  HrBankCardVO,
  HrCertificateRequestVO,
  HrEmployeeContractVO,
  HrEmployeeProfileSensitiveVO,
  HrEssOverviewVO,
  HrFamilyMemberVO,
  HrGrievanceVO,
  HrSalarySlipVO,
  PageQuery,
  PageResult,
} from './types';

export interface HrEssShiftInfoVO {
  shiftId?: number;
  shiftName?: string;
  attendanceDate?: string;
  startTime?: string;
  endTime?: string;
}

export interface HrEssCheckinRecordVO {
  checkinId: number;
  employeeId?: number;
  logType?: string;
  checkTime?: string;
  shiftId?: number;
  attendanceDate?: string;
  checkMethod?: string;
  latitude?: number;
  longitude?: number;
  locationName?: string;
  locationValidFlag?: number;
  photoFileId?: number;
  remark?: string;
}

export interface HrEssGeofenceSummaryVO {
  enabled: boolean;
  latitude?: number | null;
  longitude?: number | null;
  radiusMeters?: number | null;
  outsidePolicy?: 'ALLOW_WITH_FLAG' | 'REQUIRE_OUTSIDE_REMARK' | 'BLOCK' | string;
  requirePhotoWhenOutside?: boolean;
  requirePhotoAlways?: boolean;
}

export interface HrEssTodayAttendanceVO {
  today?: string;
  serverTime?: string;
  shift?: HrEssShiftInfoVO | null;
  inShift?: HrEssShiftInfoVO | null;
  outShift?: HrEssShiftInfoVO | null;
  checkins?: HrEssCheckinRecordVO[];
  geofence?: HrEssGeofenceSummaryVO | null;
}

export interface HrEssAttendancePhotoVO {
  fileId: number;
  fileName: string;
}

export interface HrEssCheckinPayload {
  logType: 'IN' | 'OUT';
  shiftId?: number;
  deviceId?: string;
  checkMethod?: string;
  latitude?: number;
  longitude?: number;
  locationName?: string;
  photoFileId?: number;
  remark?: string;
}

export const hrEssApi = {
  getOverview: () => http.get<HrEssOverviewVO>('/hr/ess/overview'),
  getMyProfileSensitive: () => http.get<HrEmployeeProfileSensitiveVO>('/hr/ess/profile-sensitive'),
  getTodayAttendance: () => http.get<HrEssTodayAttendanceVO>('/hr/ess/attendance/today'),
  uploadAttendancePhoto: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return http.post<HrEssAttendancePhotoVO>('/hr/ess/attendance/photos', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  submitSelfCheckin: (data: HrEssCheckinPayload) =>
    http.post<number>('/hr/ess/attendance/checkins', data),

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
  sendContractSignOtp: (signatureId: number) =>
    http.post<{ signatureId: number; maskedContact: string; expiresAt: string }>(
      `/hr/ess/contracts/signatures/${signatureId}/send-otp`,
    ),
  completeContractEsign: (
    signatureId: number,
    data: { otpCode: string; coordX?: number; coordY?: number },
  ) =>
    http.post<{
      signatureId: number;
      contractId: number;
      esignProvider: string;
      esignTransactionId: string;
      esignDocHash: string;
      otpVerified: boolean;
      signedAt: string;
    }>(`/hr/ess/contracts/signatures/${signatureId}/esign`, data),
  downloadSignedContractPdf: (signatureId: number) =>
    http.get<Blob>(`/hr/ess/contracts/signatures/${signatureId}/pdf`, { responseType: 'blob' }),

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
