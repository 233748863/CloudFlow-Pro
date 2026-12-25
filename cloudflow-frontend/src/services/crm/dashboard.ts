import request from '@/services/api/request';

export interface CrmStageFunnelItem {
  stage: string;
  stageLabel: string;
  count: number;
  totalAmount: number;
  weightedAmount: number;
}

export interface CrmAgingBucket {
  code: string;
  label: string;
  count: number;
  amount: number;
}

export interface CrmWorkspaceTodoItem {
  id: string;
  module: string;
  sourceLabel: string;
  title: string;
  description?: string;
  status?: string;
  path: string;
  businessId?: number;
  businessType?: string;
}

export interface CrmWorkspaceRiskItem {
  id: string;
  module: string;
  sourceLabel: string;
  title: string;
  description?: string;
  level?: string;
  status?: string;
  path: string;
  businessId?: number;
  businessType?: string;
}

export interface CrmDashboardOverview {
  totalCustomers: number;
  poolCustomers: number;
  activeLeads: number;
  openOpportunities: number;
  pipelineAmount: number;
  wonAmountThisMonth: number;
  pendingReceivableAmount: number;
  overdueReceivableAmount: number;
  receivedAmountThisMonth: number;
  openTicketCount: number;
  overdueTicketCount: number;
  expiringRenewalCount: number;
  funnel: CrmStageFunnelItem[];
  agingBuckets: CrmAgingBucket[];
  todos: CrmWorkspaceTodoItem[];
  risks: CrmWorkspaceRiskItem[];
  degradedModules: string[];
}

export interface CrmLostAnalysisItem {
  reasonId?: number;
  reasonName: string;
  count: number;
  amount: number;
  ratio: number;
}

export interface CrmLostAnalysisReport {
  totalCount: number;
  totalAmount: number;
  byReason: CrmLostAnalysisItem[];
  byCompetitor: Array<{ competitorName: string; count: number; amount: number }>;
}

export function getCrmDashboardOverview(): Promise<CrmDashboardOverview> {
  return request.get<CrmDashboardOverview>('/crm/dashboard/overview', { silent: true });
}

export function getCrmLostAnalysis(params?: { startDate?: string; endDate?: string }): Promise<CrmLostAnalysisReport> {
  return request.get<CrmLostAnalysisReport>('/crm/lost-analysis/report', { params, silent: true });
}
