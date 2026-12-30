import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface SysJobVO {
  jobId: number;
  jobName: string;
  jobGroup?: string;
  serviceName: string;
  handlerName: string;
  jobParams?: string;
  triggerType?: string;
  intervalMs?: number;
  cronExpression?: string | null;
  criticalFlag?: number;
  misfirePolicy?: string;
  concurrent?: string;
  status: string;
  timeoutSec?: number;
  retryCount?: number;
  lastExecuteTime?: string;
  lastExecuteStatus?: string;
  nextExecuteTime?: string;
  version?: number;
  remark?: string;
}

export interface SysJobHandlerVO {
  serviceName: string;
  handlerName: string;
  description?: string;
}

export interface SysJobLogVO {
  logId: number;
  jobId: number;
  jobName: string;
  serviceName?: string;
  handlerName?: string;
  triggerType?: string;
  status: string;
  startTime?: string;
  endTime?: string;
  durationMs?: number;
  resultMsg?: string;
  errorStack?: string;
}

export interface CronValidateVO {
  valid: boolean;
  message?: string;
  nextFireTimes?: string[];
}

export function getJobPage(params: PageQueryParams & { jobName?: string; serviceName?: string; status?: string }): Promise<PageResult<SysJobVO>> {
  return request.get<PageResult<SysJobVO>>('/auth/system/jobs', { params });
}

export function getJobHandlers(serviceName?: string): Promise<SysJobHandlerVO[]> {
  return request.get<SysJobHandlerVO[]>('/auth/system/jobs/handlers', {
    params: serviceName ? { serviceName } : undefined,
  });
}

export function saveJob(payload: Partial<SysJobVO>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/jobs', payload)
    : request.post<void>('/auth/system/jobs', payload);
}

export function deleteJobs(jobIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/jobs/${jobIds.join(',')}`);
}

export function triggerJob(jobId: number, params?: string): Promise<{ logId?: number; message?: string }> {
  return request.post<{ logId?: number; message?: string }>(`/auth/system/jobs/${jobId}/trigger`, params ? { params } : {});
}

export function toggleJob(jobId: number, status: string, confirmCritical?: boolean): Promise<void> {
  return request.put<void>(`/auth/system/jobs/${jobId}/toggle`, { status, confirmCritical });
}

export function validateCron(cronExpression: string): Promise<CronValidateVO> {
  return request.post<CronValidateVO>('/auth/system/jobs/cron/validate', { cronExpression });
}

export function getJobLogPage(params: PageQueryParams & { jobId?: number; status?: string }): Promise<PageResult<SysJobLogVO>> {
  return request.get<PageResult<SysJobLogVO>>('/auth/system/jobs/logs', { params });
}
