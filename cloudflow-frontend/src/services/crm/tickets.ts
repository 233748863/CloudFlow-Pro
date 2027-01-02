import request from '@/services/http';
import type { PageResult } from './leads';

export interface CrmServiceTicketVO {
  ticketId: number;
  ticketNo?: string;
  ticketTitle: string;
  customerId: number;
  customerName?: string;
  severity: string;
  issueType?: string;
  sourceChannel?: string;
  status: string;
  slaStatus?: string;
  ownerId?: number;
  ownerName?: string;
  dueTime?: string;
  firstResponseTime?: string;
  resolvedTime?: string;
  description?: string;
  solution?: string;
  portalVisibleFlag?: number;
  csatScore?: number;
  csatComment?: string;
  csatTime?: string;
  version?: number;
  createTime?: string;
}

export interface CrmSlaPolicyVO {
  policyId: number;
  policyCode?: string;
  policyName: string;
  severity?: string;
  firstResponseMinutes?: number;
  resolutionMinutes?: number;
  warningThresholdPercent?: number;
  enabledFlag?: number;
  status?: string;
  priorities?: Array<{
    priorityId?: number;
    priorityCode: string;
    priorityName?: string;
    firstResponseMinutes?: number;
    resolutionMinutes?: number;
  }>;
}

export function listCrmServiceTickets(params?: {
  ticketTitle?: string;
  severity?: string;
  status?: string;
  customerId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmServiceTicketVO>> {
  return request.get<PageResult<CrmServiceTicketVO>>('/crm/service-ticket/list', { params, silent: true });
}

export function createCrmServiceTicket(payload: Partial<CrmServiceTicketVO>): Promise<boolean> {
  return request.post<boolean>('/crm/service-ticket', payload);
}

export function updateCrmServiceTicket(payload: Partial<CrmServiceTicketVO>): Promise<boolean> {
  return request.put<boolean>('/crm/service-ticket', payload);
}

export function assignCrmServiceTicket(ticketId: number, payload: { ownerId: number; version?: number }): Promise<boolean> {
  return request.post<boolean>(`/crm/service-ticket/${ticketId}/assign`, payload);
}

export function resolveCrmServiceTicket(
  ticketId: number,
  payload: { solution: string; publishToPortal?: boolean; version?: number },
): Promise<boolean> {
  return request.post<boolean>(`/crm/service-ticket/${ticketId}/resolve`, payload);
}

export function closeCrmServiceTicket(ticketId: number, version?: number): Promise<boolean> {
  return request.post<boolean>(`/crm/service-ticket/${ticketId}/close`, { version });
}

export async function listCrmSlaPolicies(): Promise<CrmSlaPolicyVO[]> {
  const res = await request.get<CrmSlaPolicyVO[] | PageResult<CrmSlaPolicyVO>>('/crm/sla/policies', { silent: true });
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function saveCrmSlaPolicy(payload: Partial<CrmSlaPolicyVO>): Promise<boolean> {
  return payload.policyId
    ? request.put<boolean>('/crm/sla/policies', payload)
    : request.post<boolean>('/crm/sla/policies', payload);
}

export function listCrmTicketNotes(ticketId: number): Promise<Array<{
  activityId: number;
  subject?: string;
  description?: string;
  internalOnly?: number;
  ownerName?: string;
  createBy?: string;
  createTime?: string;
}>> {
  return request.get(`/crm/service-ticket/${ticketId}/notes`, { silent: true });
}

export function addCrmTicketNote(ticketId: number, payload: { content: string; internalOnly?: boolean }): Promise<unknown> {
  return request.post(`/crm/service-ticket/${ticketId}/notes`, payload);
}

export function recordCrmTicketCsat(ticketId: number, payload: { score: number; comment?: string }): Promise<CrmServiceTicketVO> {
  return request.post<CrmServiceTicketVO>(`/crm/service-ticket/${ticketId}/csat`, payload);
}

export function listCrmTicketMacros(): Promise<Array<{ code: string; title: string; content: string }>> {
  return request.get('/crm/service-ticket/macros', { silent: true });
}
