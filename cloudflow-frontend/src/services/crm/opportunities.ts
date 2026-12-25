import request from '@/services/api/request';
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

export async function listCrmOpportunityItems(opportunityId: number): Promise<CrmOpportunityItemVO[]> {
  const res = await request.get<CrmOpportunityItemVO[] | { items?: CrmOpportunityItemVO[] }>(
    `/crm/opportunity/${opportunityId}/items`,
    { silent: true },
  );
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function saveCrmOpportunityItems(opportunityId: number, items: Partial<CrmOpportunityItemVO>[]): Promise<boolean> {
  return request.put<boolean>(`/crm/opportunity/${opportunityId}/items`, { items });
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

export async function listCrmDealTeam(
  bizType: 'OPPORTUNITY' | 'QUOTE' | 'RECEIVABLE',
  bizId: number,
): Promise<CrmDealMemberVO[]> {
  const res = await request.get<
    | CrmDealMemberVO[]
    | {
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
  return rawList.map((m) => ({
    memberId: m.memberId,
    userId: m.userId ?? m.salesUserId ?? 0,
    userName: m.userName ?? m.salesUserName,
    deptName: m.deptName,
    memberRole: m.memberRole ?? m.roleType ?? 'MEMBER',
    splitRatio: Number(m.splitRatio ?? m.allocatedPercentage ?? 0),
    remark: m.remark,
  }));
}
