import { http } from '@/services/http';
import type {
  HrCandidateVO,
  HrInterviewVO,
  HrOfferVO,
  HrRecruitmentChannelVO,
  HrRecruitmentRequisitionVO,
  HrReferralVO,
  PageQuery,
  PageResult,
} from './types';

export const hrRecruitmentApi = {
  listRequisitions: (params?: PageQuery & { deptId?: number }) =>
    http.get<PageResult<HrRecruitmentRequisitionVO>>('/hr/recruitment/requisitions', { params }),
  createRequisition: (data: Record<string, unknown>) =>
    http.post<number>('/hr/recruitment/requisitions', data),
  updateRequisition: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/recruitment/requisitions/${id}`, data),
  changeRequisitionStatus: (id: number, action: 'submit' | 'cancel' | 'complete') =>
    http.post<void>(`/hr/recruitment/requisitions/${id}/${action}`),

  listCandidates: (params?: PageQuery & { requisitionId?: number }) =>
    http.get<PageResult<HrCandidateVO>>('/hr/recruitment/candidates', { params }),
  createCandidate: (data: Record<string, unknown>) =>
    http.post<number>('/hr/recruitment/candidates', data),
  updateCandidate: (id: number, data: Record<string, unknown>) =>
    http.put<void>(`/hr/recruitment/candidates/${id}`, data),
  updateCandidateStatus: (id: number, status: string) =>
    http.put<void>(`/hr/recruitment/candidates/${id}/status`, null, { params: { status } }),

  listInterviews: (params?: { candidateId?: number }) =>
    http.get<HrInterviewVO[]>('/hr/recruitment/interviews', { params }),
  createInterview: (data: Record<string, unknown>) =>
    http.post<number>('/hr/recruitment/interviews', data),
  changeInterviewStatus: (id: number, action: string) =>
    http.post<void>(`/hr/recruitment/interviews/${id}/${action}`),

  listOffers: (params?: { candidateId?: number; status?: string }) =>
    http.get<HrOfferVO[]>('/hr/recruitment/offers', { params }),
  createOffer: (data: Record<string, unknown>) =>
    http.post<number>('/hr/recruitment/offers', data),
  changeOfferStatus: (id: number, action: 'submit' | 'accept' | 'decline' | 'cancel') =>
    http.post<void>(`/hr/recruitment/offers/${id}/${action}`),
  convertOfferToOnboarding: (id: number) =>
    http.post<number>(`/hr/recruitment/offers/${id}/convert-to-onboarding`),

  listChannels: () => http.get<HrRecruitmentChannelVO[]>('/hr/recruitment/channels'),
  createChannel: (data: Record<string, unknown>) =>
    http.post<number>('/hr/recruitment/channels', data),
  deleteChannel: (id: number) => http.delete<void>(`/hr/recruitment/channels/${id}`),
  getChannelStats: () => http.get<Array<Record<string, unknown>>>('/hr/recruitment/channels/stats'),

  listReferrals: (params?: PageQuery) =>
    http.get<PageResult<HrReferralVO>>('/hr/referral/list', { params }),
  listMyReferrals: (params?: PageQuery) =>
    http.get<PageResult<HrReferralVO>>('/hr/referral/mine', { params }),
  submitReferral: (data: Record<string, unknown>) =>
    http.post<HrReferralVO>('/hr/referral', data),
  screenReferral: (id: number, data: Record<string, unknown>) =>
    http.put<HrReferralVO>(`/hr/referral/${id}/screening`, data),
  convertReferral: (id: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/referral/${id}/convert`, data),
};
