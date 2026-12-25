import request from '@/services/api/request';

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
    website?: string;
    province?: string;
    city?: string;
    address?: string;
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

export function getCrmCustomersPage(params: CrmCustomerQueryParams): Promise<CrmCustomerPageData> {
  return request.get<CrmCustomerPageData>('/crm/customers', { params, silent: true });
}

export function getCrmCustomerDrawer(customerId: number): Promise<CrmCustomerDrawerData> {
  return request.get<CrmCustomerDrawerData>(`/crm/customers/${customerId}/drawer`, { silent: true });
}

export function createCrmCustomer(payload: CrmCustomerCreatePayload): Promise<number> {
  return request.post<number>('/crm/customers', payload);
}

export function claimCrmCustomerFromPool(customerId: number): Promise<boolean> {
  return request.post<boolean>(`/crm/customer/pool/${customerId}/claim`, {});
}

export function releaseCrmCustomerToPool(customerId: number, reason: string): Promise<boolean> {
  return request.post<boolean>(`/crm/customer/pool/${customerId}/release`, { reason });
}
