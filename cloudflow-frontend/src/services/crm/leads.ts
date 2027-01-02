import request from '@/services/http';

export interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface CrmLeadVO {
  leadId: number;
  leadNo?: string;
  leadName: string;
  companyName?: string;
  contactName?: string;
  mobile?: string;
  phone?: string;
  email?: string;
  source?: string;
  industry?: string;
  status: string;
  score?: number;
  ownerId?: number;
  ownerName?: string;
  deptId?: number;
  deptName?: string;
  campaignId?: number;
  territoryId?: number;
  estimatedAmount?: number;
  disqualifyReason?: string;
  convertedCustomerId?: number;
  convertedOpportunityId?: number;
  remark?: string;
  version?: number;
  canViewPlaintext?: boolean;
  createTime?: string;
  updateTime?: string;
}

export interface CrmLeadSensitiveData {
  leadId: number;
  mobile?: string;
  phone?: string;
  email?: string;
  version?: number;
}

export interface CrmLeadPayload {
  leadId?: number;
  leadName: string;
  companyName?: string;
  contactName?: string;
  phone?: string;
  email?: string;
  source?: string;
  industry?: string;
  campaignId?: number;
  territoryId?: number;
  estimatedAmount?: number;
  ownerId?: number;
  remark?: string;
  version?: number;
}

export interface CrmCampaignVO {
  campaignId: number;
  campaignNo?: string;
  campaignName: string;
  campaignType?: string;
  channel?: string;
  status: string;
  budgetAmount?: number;
  actualCost?: number;
  expectedRevenue?: number;
  startDate?: string;
  endDate?: string;
  ownerName?: string;
  remark?: string;
  version?: number;
}

export interface CrmAssignmentRuleVO {
  ruleId: number;
  ruleName: string;
  targetType: string;
  matchSource?: string;
  matchIndustry?: string;
  territoryId?: number;
  assignMode: string;
  assigneeUserIds?: string;
  priority: number;
  enabledFlag: number;
  remark?: string;
}

export interface CrmLeadScoreRuleVO {
  ruleId: number;
  ruleName: string;
  fieldName: string;
  operator: string;
  matchValue?: string;
  scoreDelta: number;
  enabledFlag: number;
}

export function listCrmLeads(params: {
  leadName?: string;
  companyName?: string;
  status?: string;
  source?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmLeadVO>> {
  return request.get<PageResult<CrmLeadVO>>('/crm/lead/list', { params, silent: true });
}

export function revealCrmLeadSensitive(
  leadId: number,
  scene: 'VIEW' | 'EDIT' = 'VIEW',
): Promise<CrmLeadSensitiveData> {
  return request.get<CrmLeadSensitiveData>(`/crm/lead/${leadId}/sensitive`, {
    params: { scene },
  });
}

export function createCrmLead(payload: CrmLeadPayload): Promise<boolean> {
  return request.post<boolean>('/crm/lead', payload);
}

export function updateCrmLead(payload: CrmLeadPayload): Promise<boolean> {
  return request.put<boolean>('/crm/lead', payload);
}

export function deleteCrmLeads(ids: number[]): Promise<boolean> {
  return request.delete<boolean>(`/crm/lead/${ids.join(',')}`);
}

export function qualifyCrmLead(leadId: number, payload: { action: 'QUALIFY' | 'DISQUALIFY'; reason?: string; version?: number }): Promise<boolean> {
  return request.post<boolean>(`/crm/lead/${leadId}/qualify`, payload);
}

export interface CrmDuplicateCheckRequest {
  name?: string;
  companyName?: string;
  phone?: string;
  mobile?: string;
  email?: string;
  creditCode?: string;
  excludeId?: number;
}

export interface CrmDuplicateMatchItem {
  entityType: 'CUSTOMER' | 'LEAD' | string;
  id: number;
  code?: string;
  name: string;
  ownerName?: string;
  matchType: 'EXACT' | 'FUZZY' | string;
  matchedFields: string[];
}

export interface CrmDuplicateCheckResult {
  hasExactDuplicate: boolean;
  hasFuzzyDuplicate: boolean;
  customerMatches: CrmDuplicateMatchItem[];
  leadMatches: CrmDuplicateMatchItem[];
}

export function checkCrmLeadDuplicate(payload: CrmDuplicateCheckRequest): Promise<CrmDuplicateCheckResult> {
  return request.post<CrmDuplicateCheckResult>('/crm/lead/duplicate-check', payload);
}

export function convertCrmLead(
  leadId: number,
  payload: { existingCustomerId?: number; createOpportunity?: boolean; opportunityName?: string; expectedAmount?: number; version?: number },
): Promise<{ customerId: number; contactId?: number; opportunityId?: number }> {
  return request.post(`/crm/lead/${leadId}/convert`, payload);
}

export function listCrmCampaigns(params?: { campaignName?: string; status?: string; pageNum?: number; pageSize?: number }): Promise<PageResult<CrmCampaignVO>> {
  return request.get<PageResult<CrmCampaignVO>>('/crm/campaign/list', { params, silent: true });
}

export function createCrmCampaign(payload: Partial<CrmCampaignVO>): Promise<boolean> {
  return request.post<boolean>('/crm/campaign', payload);
}

export function updateCrmCampaign(payload: Partial<CrmCampaignVO>): Promise<boolean> {
  return request.put<boolean>('/crm/campaign', payload);
}

export async function listCrmAssignmentRules(): Promise<CrmAssignmentRuleVO[]> {
  const res = await request.get<CrmAssignmentRuleVO[] | PageResult<CrmAssignmentRuleVO>>(
    '/crm/assignment-rule/list',
    { silent: true },
  );
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function saveCrmAssignmentRule(payload: Partial<CrmAssignmentRuleVO>): Promise<boolean> {
  return payload.ruleId
    ? request.put<boolean>('/crm/assignment-rule', payload)
    : request.post<boolean>('/crm/assignment-rule', payload);
}

export async function listCrmLeadScoreRules(): Promise<CrmLeadScoreRuleVO[]> {
  const res = await request.get<CrmLeadScoreRuleVO[] | PageResult<CrmLeadScoreRuleVO>>(
    '/crm/lead-score/rules',
    { silent: true },
  );
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function saveCrmLeadScoreRule(payload: Partial<CrmLeadScoreRuleVO>): Promise<boolean> {
  return payload.ruleId
    ? request.put<boolean>('/crm/lead-score/rules', payload)
    : request.post<boolean>('/crm/lead-score/rules', payload);
}
