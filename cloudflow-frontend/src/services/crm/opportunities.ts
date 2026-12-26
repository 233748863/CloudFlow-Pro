import request from '@/services/http';
import type { PageResult } from './leads';

export interface CrmOpportunityVO {
  opportunityId: number;
  opportunityNo?: string;
  opportunityName: string;
  customerId: number;
  customerName?: string;
  stage: string;
  status?: string;
  expectedAmount?: number;
  winRate?: number;
  weightedAmount?: number;
  expectedSignDate?: string;
  ownerId?: number;
  ownerName?: string;
  deptName?: string;
  stageDurationDays?: number;
  remark?: string;
  version?: number;
  updateTime?: string;
}

export interface CrmOpportunityBoardCard {
  opportunityId: number;
  customerId: number;
  customerName?: string;
  opportunityName: string;
  expectedAmount?: number;
  winRate?: number;
  weightedAmount?: number;
  ownerName?: string;
  expectedSignDate?: string;
  stageStayDays?: number;
  version?: number;
}

export interface CrmOpportunityBoardColumn {
  stage: string;
  stageLabel: string;
  sortNo?: number;
  enabled?: boolean;
  allowSkipFlag?: number;
  overdueDays?: number;
  count: number;
  totalAmount: number;
  items: CrmOpportunityBoardCard[];
}

export interface CrmOpportunityItemVO {
  itemId: number;
  opportunityId: number;
  productId?: number;
  productCode?: string;
  productName: string;
  unit?: string;
  quantity: number;
  listPrice?: number;
  unitPrice: number;
  discountRate?: number;
  lineAmount: number;
  remark?: string;
}

export interface CrmSalesStageVO {
  stageId: number;
  stageCode: string;
  stageName: string;
  sortNo: number;
  defaultWinRate?: number;
  overdueDays?: number;
  allowSkipFlag?: number;
  status: string;
}

export interface CrmDealMemberVO {
  memberId?: number;
  userId: number;
  userName?: string;
  deptName?: string;
  memberRole: string;
  splitRatio: number;
  remark?: string;
}

export function getCrmOpportunityBoard(): Promise<CrmOpportunityBoardColumn[]> {
  return request.get<CrmOpportunityBoardColumn[]>('/crm/opportunity/board', { silent: true });
}

export function listCrmOpportunities(params?: {
  opportunityName?: string;
  stage?: string;
  customerId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmOpportunityVO>> {
  return request.get<PageResult<CrmOpportunityVO>>('/crm/opportunity/list', { params, silent: true });
}

export function createCrmOpportunity(payload: Partial<CrmOpportunityVO>): Promise<boolean> {
  return request.post<boolean>('/crm/opportunity', payload);
}

export function updateCrmOpportunity(payload: Partial<CrmOpportunityVO>): Promise<boolean> {
  return request.put<boolean>('/crm/opportunity', payload);
}

export function advanceCrmOpportunityStage(opportunityId: number, stage: string, version?: number): Promise<boolean> {
  return request.put<boolean>(`/crm/opportunity/${opportunityId}/stage`, { stage, version });
}

export function winCrmOpportunity(opportunityId: number, payload: { competitorId?: number; version?: number }): Promise<boolean> {
  return request.post<boolean>(`/crm/opportunity/${opportunityId}/win`, payload);
}

export interface CrmOpportunityItemsViewVO {
  opportunityId: number;
  version?: number;
  items: CrmOpportunityItemVO[];
  subtotal?: number;
  taxAmount?: number;
  totalAmount?: number;
  expectedAmount?: number;
  weightedAmount?: number;
}

export interface CrmOpportunityItemSaveRow {
  productId?: number;
  productNo?: string;
  productName: string;
  spec?: string;
  unit?: string;
  quantity: number;
  unitPrice: number;
  discountRate?: number;
  taxRate?: number;
  remark?: string;
}

export interface CrmDealTeamViewVO {
  bizType: string;
  bizId: number;
  businessVersion?: number;
  teamVersion?: number;
  members: CrmDealMemberVO[];
}

export async function getCrmOpportunityItemsView(opportunityId: number): Promise<CrmOpportunityItemsViewVO> {
  const res = await request.get<CrmOpportunityItemsViewVO | CrmOpportunityItemVO[]>(
    `/crm/opportunity/${opportunityId}/items`,
    { silent: true },
  );
  if (Array.isArray(res)) {
    return { opportunityId, items: res };
  }
  return {
    opportunityId: res?.opportunityId ?? opportunityId,
    version: res?.version,
    items: Array.isArray(res?.items) ? res.items : [],
    subtotal: res?.subtotal,
    taxAmount: res?.taxAmount,
    totalAmount: res?.totalAmount,
    expectedAmount: res?.expectedAmount,
    weightedAmount: res?.weightedAmount,
  };
}

export async function listCrmOpportunityItems(opportunityId: number): Promise<CrmOpportunityItemVO[]> {
  const view = await getCrmOpportunityItemsView(opportunityId);
  return view.items;
}

export function saveCrmOpportunityItems(
  opportunityId: number,
  items: CrmOpportunityItemSaveRow[],
  version?: number,
): Promise<CrmOpportunityItemsViewVO> {
  return request.put<CrmOpportunityItemsViewVO>(`/crm/opportunity/${opportunityId}/items`, {
    version,
    items,
  });
}

export async function listCrmSalesStages(): Promise<CrmSalesStageVO[]> {
  const res = await request.get<CrmSalesStageVO[] | PageResult<CrmSalesStageVO>>('/crm/sales-stage/list', {
    silent: true,
  });
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function saveCrmSalesStage(payload: Partial<CrmSalesStageVO>): Promise<boolean> {
  return payload.stageId
    ? request.put<boolean>('/crm/sales-stage', payload)
    : request.post<boolean>('/crm/sales-stage', payload);
}

export async function getCrmDealTeamView(
  bizType: 'OPPORTUNITY' | 'QUOTE' | 'RECEIVABLE',
  bizId: number,
): Promise<CrmDealTeamViewVO> {
  const res = await request.get<
    | CrmDealMemberVO[]
    | {
        bizType?: string;
        bizId?: number;
        businessVersion?: number;
        teamVersion?: number;
        members?: Array<
          Partial<CrmDealMemberVO> & {
            salesUserId?: number;
            salesUserName?: string;
            roleType?: string;
            allocatedPercentage?: number;
          }
        >;
      }
  >(`/crm/deal-team/${bizType}/${bizId}`, { silent: true });
  const rawList = Array.isArray(res) ? res : (res?.members ?? []);
  return {
    bizType,
    bizId,
    businessVersion: Array.isArray(res) ? undefined : res?.businessVersion,
    teamVersion: Array.isArray(res) ? undefined : res?.teamVersion,
    members: rawList.map((m) => ({
      memberId: m.memberId,
      userId: m.userId ?? m.salesUserId ?? 0,
      userName: m.userName ?? m.salesUserName,
      deptName: m.deptName,
      memberRole: m.memberRole ?? m.roleType ?? 'MEMBER',
      splitRatio: Number(m.splitRatio ?? m.allocatedPercentage ?? 0),
      remark: m.remark,
    })),
  };
}

export async function listCrmDealTeam(
  bizType: 'OPPORTUNITY' | 'QUOTE' | 'RECEIVABLE',
  bizId: number,
): Promise<CrmDealMemberVO[]> {
  const view = await getCrmDealTeamView(bizType, bizId);
  return view.members;
}

export function saveCrmDealTeam(
  bizType: 'OPPORTUNITY' | 'QUOTE' | 'RECEIVABLE',
  bizId: number,
  payload: {
    teamVersion?: number;
    businessVersion?: number;
    members: Array<{ salesUserId: number; roleType: string; allocatedPercentage: number }>;
    remark?: string;
  },
): Promise<CrmDealTeamViewVO> {
  return request.put<CrmDealTeamViewVO>(`/crm/deal-team/${bizType}/${bizId}`, payload);
}
