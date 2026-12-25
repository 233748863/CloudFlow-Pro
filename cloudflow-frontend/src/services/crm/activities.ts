import request from '@/services/api/request';
import type { PageResult } from './leads';

export interface CrmActivityVO {
  activityId: number;
  activityNo?: string;
  activityType: string;
  subject: string;
  description?: string;
  status: string;
  priority?: string;
  bizType?: string;
  bizId?: number;
  customerId?: number;
  customerName?: string;
  ownerId?: number;
  ownerName?: string;
  startTime?: string;
  endTime?: string;
  location?: string;
  resultSummary?: string;
  nextAction?: string;
  overdueFlag?: number;
  version?: number;
}

export interface CrmEmailRecordVO {
  emailId: number;
  subject: string;
  toAddress: string;
  ccAddress?: string;
  customerId?: number;
  customerName?: string;
  sendStatus: string;
  sentTime?: string;
  openCount?: number;
  clickCount?: number;
  senderName?: string;
}

export function listCrmActivities(params?: {
  keyword?: string;
  activityType?: string;
  status?: string;
  customerId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmActivityVO>> {
  return request.get<PageResult<CrmActivityVO>>('/crm/activity/list', { params, silent: true });
}

export function createCrmActivity(payload: Partial<CrmActivityVO>): Promise<CrmActivityVO> {
  return request.post<CrmActivityVO>('/crm/activity', payload);
}

export function completeCrmActivity(activityId: number, payload: { resultSummary: string; nextAction?: string; version?: number }): Promise<boolean> {
  return request.post<boolean>(`/crm/activity/${activityId}/complete`, payload);
}

export function listCrmEmails(params?: {
  keyword?: string;
  customerId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmEmailRecordVO>> {
  return request.get<PageResult<CrmEmailRecordVO>>('/crm/email/list', { params, silent: true });
}

export function sendCrmEmail(payload: {
  customerId?: number;
  toAddresses: string[];
  ccAddresses?: string[];
  subject: string;
  bodyHtml: string;
}): Promise<boolean> {
  return request.post<boolean>('/crm/email/send', payload);
}
