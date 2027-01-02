import request from '@/services/http';

export type CustomerFilterView = 'ALL' | 'MINE' | 'KEY' | 'POOL_RISK' | 'CREDIT_WARN' | 'POOL';

export interface CrmCustomerQueryParams {
  filterView?: CustomerFilterView;
  keyword?: string;
  levelCode?: string;
  healthLevel?: string;
  territoryId?: number;
  industry?: string;
  orderBy?: string;
  orderDirection?: 'ASC' | 'DESC';
  customFilterJson?: string;
  pageNum?: number;
  pageSize?: number;
}

export interface CrmCustomerListItem {
  customerId: number;
  customerCode?: string;
  customerName: string;
  customerType?: string;
  industry?: string;
  levelCode?: string;
  source?: string;
  customerTags?: string;
  ownerId?: number;
  ownerName?: string;
  deptName?: string;
  territoryId?: number;
  territoryName?: string;
  phone?: string;
  province?: string;
  city?: string;
  healthLevel?: string;
  healthReason?: string;
  status?: string;
  poolFlag?: string;
  pooledTime?: string;
  lastFollowUpTime?: string;
  nextFollowUpTime?: string;
  contactCount: number;
  openOpportunityCount: number;
  openOpportunityAmount?: string;
  outstandingReceivableAmount?: string;
  overdueReceivableCount: number;
  creditLimit?: string;
  creditStatus?: string;
  updateTime?: string;
}

export interface CrmCustomerFilterCounts {
  allCount: number;
  mineCount: number;
  keyCount: number;
  poolRiskCount: number;
  creditWarnCount: number;
  poolCount: number;
}

export interface CrmTerritoryOption {
  territoryId: number;
  territoryCode?: string;
  territoryName: string;
}

export interface CrmCustomerPageData {
  items: CrmCustomerListItem[];
  total: number;
  pageNum: number;
  pageSize: number;
  counts: CrmCustomerFilterCounts;
  territories: CrmTerritoryOption[];
}

export interface CrmCustomerDrawerData {
  overview: {
    customerId: number;
    customerCode?: string;
    customerName: string;
    customerType?: string;
    industry?: string;
    levelCode?: string;
    source?: string;
    customerTags?: string;
    ownerId?: number;
    ownerName?: string;
    deptName?: string;
    territoryId?: number;
    territoryName?: string;
    phone?: string;
    email?: string;
    website?: string;
    province?: string;
    city?: string;
    address?: string;
    creditCode?: string;
    canViewPlaintext?: boolean;
    canViewContactPlaintext?: boolean;
    marketSegment?: string;
    employeeScale?: string;
    annualRevenue?: string;
    healthLevel?: string;
    healthReason?: string;
    status?: string;
    poolFlag?: string;
    lastFollowUpTime?: string;
    nextFollowUpTime?: string;
    remark?: string;
    version?: number;
    createTime?: string;
    updateTime?: string;
  };
  metrics: {
    contactCount: number;
    activityCount: number;
    openOpportunityCount: number;
    openOpportunityAmount?: string;
    quoteCount: number;
    contractCount: number;
    totalReceivablePlanned?: string;
    totalReceivableReceived?: string;
    totalReceivableOutstanding?: string;
  };
  contacts: Array<{
    contactId: number;
    contactName: string;
    position?: string;
    department?: string;
    mobile?: string;
    phone?: string;
    email?: string;
    primaryFlag?: number;
    status?: string;
    version?: number;
  }>;
  activities: Array<{
    activityId: number;
    activityNo?: string;
    activityType?: string;
    subject: string;
    description?: string;
    status?: string;
    priority?: string;
    ownerName?: string;
    location?: string;
    resultSummary?: string;
    nextAction?: string;
    overdueFlag?: number;
    startTime?: string;
    completeTime?: string;
  }>;
  opportunities: Array<{
    opportunityId: number;
    opportunityName: string;
    stage?: string;
    expectedAmount?: string;
    winRate?: string;
    expectedSignDate?: string;
    ownerName?: string;
    status?: string;
    updateTime?: string;
  }>;
  quotes: Array<{
    quoteId: number;
    quoteNo?: string;
    quoteName: string;
    opportunityName?: string;
    totalAmount?: string;
    currency?: string;
    validUntil?: string;
    ownerName?: string;
    contractNo?: string;
    status?: string;
    updateTime?: string;
  }>;
  contracts: Array<{
    contractId: number;
    contractNo?: string;
    contractName: string;
    amount?: string;
    currency?: string;
    status?: string;
    ownerName?: string;
    signDate?: string;
  }>;
  receivables: Array<{
    receivableId: number;
    receivableNo?: string;
    receivableName: string;
    contractNo?: string;
    plannedAmount?: string;
    receivedAmount?: string;
    outstandingAmount?: string;
    dueDate?: string;
    receivedDate?: string;
    invoiceStatus?: string;
    status?: string;
  }>;
  credit: {
    creditId?: number;
    creditLimit?: string;
    overdueThreshold?: string;
    usedAmount?: string;
    availableAmount?: string;
    currency?: string;
    status?: string;
    bypassFlag?: number;
    effectiveStart?: string;
    effectiveEnd?: string;
    remark?: string;
  } | null;
  degradedModules: string[];
}

export interface CrmCustomerCreatePayload {
  customerName: string;
  customerType?: string;
  industry?: string;
  levelCode?: string;
  source?: string;
  customerTags?: string;
  territoryId?: number;
  phone?: string;
  email?: string;
  province?: string;
  city?: string;
  address?: string;
  remark?: string;
}

export interface CrmCustomerUpdatePayload extends CrmCustomerCreatePayload {
  customerId: number;
  version?: number;
}

export interface CrmContactSavePayload {
  contactId?: number;
  customerId: number;
  contactName: string;
  gender?: string;
  mobile?: string;
  phone?: string;
  email?: string;
  position?: string;
  department?: string;
  primaryFlag?: number;
  wechat?: string;
  remark?: string;
  version?: number;
}

export interface CrmCreditSubmitPayload {
  creditId?: number;
  customerId: number;
  creditLimit: number;
  overdueThreshold?: number;
  currency?: string;
  effectiveStart?: string;
  effectiveEnd?: string;
  remark?: string;
  version?: number;
}

export interface CrmTerritoryVO {
  territoryId: number;
  territoryCode?: string;
  territoryName: string;
  parentId?: number;
  sortNo?: number;
  ownerId?: number;
  ownerName?: string;
  status?: string;
  remark?: string;
  version?: number;
  children?: CrmTerritoryVO[];
}

export interface CrmCustomerPoolLogVO {
  logId?: number;
  id?: number;
  customerId?: number;
  customerName?: string;
  actionType?: string;
  fromOwnerName?: string;
  toOwnerName?: string;
  reason?: string;
  operatorName?: string;
  createBy?: string;
  createTime?: string;
}

export function getCrmCustomersPage(params: CrmCustomerQueryParams): Promise<CrmCustomerPageData> {
  return request.get<CrmCustomerPageData>('/crm/customers', { params, silent: true });
}

export interface CrmCustomerSensitiveData {
  customerId: number;
  phone?: string;
  email?: string;
  address?: string;
  creditCode?: string;
  version?: number;
}

export interface CrmContactSensitiveData {
  contactId: number;
  customerId: number;
  mobile?: string;
  phone?: string;
  email?: string;
  version?: number;
}

export function getCrmCustomerDrawer(customerId: number): Promise<CrmCustomerDrawerData> {
  return request.get<CrmCustomerDrawerData>(`/crm/customers/${customerId}/drawer`, { silent: true });
}

export function revealCrmCustomerSensitive(
  customerId: number,
  scene: 'VIEW' | 'EDIT' = 'VIEW',
): Promise<CrmCustomerSensitiveData> {
  return request.get<CrmCustomerSensitiveData>(`/crm/customer/${customerId}/sensitive`, {
    params: { scene },
  });
}

export function revealCrmContactSensitive(
  contactId: number,
  scene: 'VIEW' | 'EDIT' = 'VIEW',
): Promise<CrmContactSensitiveData> {
  return request.get<CrmContactSensitiveData>(`/crm/contact/${contactId}/sensitive`, {
    params: { scene },
  });
}

export function createCrmCustomer(payload: CrmCustomerCreatePayload): Promise<number> {
  return request.post<number>('/crm/customers', payload);
}

export function checkCrmCustomerDuplicate(payload: {
  name?: string;
  companyName?: string;
  phone?: string;
  email?: string;
  creditCode?: string;
  excludeId?: number;
}): Promise<{
  hasExactDuplicate: boolean;
  hasFuzzyDuplicate: boolean;
  customerMatches: Array<{ id: number; code?: string; name: string; ownerName?: string; matchType: string; matchedFields: string[] }>;
  leadMatches: Array<{ id: number; code?: string; name: string; ownerName?: string; matchType: string; matchedFields: string[] }>;
}> {
  return request.post('/crm/customer/duplicate-check', payload);
}

export function updateCrmCustomer(payload: CrmCustomerUpdatePayload): Promise<void> {
  return request.put<void>('/crm/customer', payload);
}

export function deleteCrmCustomers(ids: number[]): Promise<void> {
  return request.delete<void>(`/crm/customer/${ids.join(',')}`);
}

export function claimCrmCustomerFromPool(customerId: number): Promise<boolean> {
  return request.post<boolean>(`/crm/customer/pool/${customerId}/claim`, {});
}

export function releaseCrmCustomerToPool(customerId: number, reason: string): Promise<boolean> {
  return request.post<boolean>(`/crm/customer/pool/${customerId}/release`, { reason });
}

export function assignCrmCustomerOwner(payload: {
  customerId: number;
  ownerId: number;
  ownerName?: string;
  reason?: string;
}): Promise<void> {
  return request.post<void>('/crm/customer-pool/assign', payload);
}

export function listCrmCustomerPoolLogs(params?: {
  customerId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<{ items: CrmCustomerPoolLogVO[]; total: number }> {
  return request.get<{ items: CrmCustomerPoolLogVO[]; total: number }>('/crm/customer-pool/logs', {
    params,
    silent: true,
  });
}

export function saveCrmContact(payload: CrmContactSavePayload): Promise<void> {
  return payload.contactId
    ? request.put<void>('/crm/contact', payload)
    : request.post<void>('/crm/contact', payload);
}

export function deleteCrmContacts(ids: number[]): Promise<void> {
  return request.delete<void>(`/crm/contact/${ids.join(',')}`);
}

export function submitCrmCustomerCredit(customerId: number, payload: CrmCreditSubmitPayload): Promise<number> {
  return request.post<number>(`/crm/credit/customer/${customerId}/submit`, payload);
}

export function listCrmTerritoryTree(): Promise<CrmTerritoryVO[]> {
  return request.get<CrmTerritoryVO[]>('/crm/territory/tree', { silent: true });
}

export function saveCrmTerritory(payload: Partial<CrmTerritoryVO>): Promise<CrmTerritoryVO> {
  return request.post<CrmTerritoryVO>('/crm/territory', payload);
}

export function deleteCrmTerritory(id: number): Promise<void> {
  return request.delete<void>(`/crm/territory/${id}`);
}
