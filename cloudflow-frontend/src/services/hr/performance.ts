import { http } from '@/services/http';
import type {
  HrAppraisalCycleVO,
  HrTalentNineGridVO,
  HrTalentPoolVO,
  HrTalentReviewVO,
  HrTalentSuccessionPlanVO,
  HrTrainingCourseVO,
  HrTrainingPlanVO,
  HrTrainingRecoveryVO,
  HrTrainingSessionVO,
  PageQuery,
  PageResult,
} from './types';

export const hrPerformanceApi = {
  listCycles: (params?: PageQuery) =>
    http.get<PageResult<HrAppraisalCycleVO>>('/hr/appraisal-cycle/list', { params }),
  listMyCycles: (params?: PageQuery) =>
    http.get<PageResult<HrAppraisalCycleVO>>('/hr/appraisal-cycle/mine', { params }),
  getCycleDetail: (id: number) =>
    http.get<Record<string, unknown>>(`/hr/appraisal-cycle/${id}`),
  createCycle: (data: Record<string, unknown>) =>
    http.post<number>('/hr/appraisal-cycle', data),
  transitionCycle: (id: number, data: { targetStatus: string; version: number; remark?: string }) =>
    http.post<string>(`/hr/appraisal-cycle/${id}/transition`, data),
  calculateCycle: (id: number, version: number) =>
    http.post<Record<string, unknown>>(`/hr/appraisal-cycle/${id}/calculate`, { version }),
  appealAppraisalResult: (cycleId: number, resultId: number, data: Record<string, unknown>) =>
    http.post<number>(`/hr/appraisal-cycle/${cycleId}/results/${resultId}/appeal`, data),

  listTrainingPlans: (params?: PageQuery) =>
    http.get<PageResult<HrTrainingPlanVO>>('/hr/training/plans', { params }),
  createTrainingPlan: (data: Record<string, unknown>) =>
    http.post<number>('/hr/training/plans', data),
  listTrainingCourses: (params?: PageQuery) =>
    http.get<PageResult<HrTrainingCourseVO>>('/hr/training/courses', { params }),
  createTrainingCourse: (data: Record<string, unknown>) =>
    http.post<number>('/hr/training/courses', data),
  listTrainingSessions: (params?: PageQuery) =>
    http.get<PageResult<HrTrainingSessionVO>>('/hr/training/sessions', { params }),
  createTrainingSession: (data: Record<string, unknown>) =>
    http.post<number>('/hr/training/sessions', data),
  changeSessionStatus: (id: number, action: string) =>
    http.post<Record<string, unknown>>(`/hr/training/sessions/${id}/${action}`),
  listTrainingRecoveries: (params?: PageQuery) =>
    http.get<PageResult<HrTrainingRecoveryVO>>('/hr/training-recovery/list', { params }),
  confirmTrainingRecovery: (id: number, version: number) =>
    http.post<void>(`/hr/training-recovery/${id}/confirm`, { version }),

  listTalentReviews: (params?: PageQuery) =>
    http.get<PageResult<HrTalentReviewVO>>('/hr/talent/reviews', { params }),
  createTalentReview: (data: Record<string, unknown>) =>
    http.post<number>('/hr/talent/reviews', data),
  getNineGrid: (reviewId: number) =>
    http.get<HrTalentNineGridVO>(`/hr/talent/reviews/${reviewId}/grid`),
  publishTalentReview: (reviewId: number) =>
    http.post<string>(`/hr/talent/reviews/${reviewId}/publish`),
  listSuccessionPlans: (params?: PageQuery) =>
    http.get<PageResult<HrTalentSuccessionPlanVO>>('/hr/talent/succession-plans', { params }),
  createSuccessionPlan: (data: Record<string, unknown>) =>
    http.post<number>('/hr/talent/succession-plans', data),
  listTalentPools: (params?: PageQuery) =>
    http.get<PageResult<HrTalentPoolVO>>('/hr/talent/pools', { params }),
  createTalentPool: (data: Record<string, unknown>) =>
    http.post<number>('/hr/talent/pools', data),
};
