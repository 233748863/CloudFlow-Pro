import request from '@/services/api/request';
import type { PageResult } from './leads';

export interface CrmReceivableVO {
  receivableId: number;
  receivableNo?: string;
  receivableName: string;
  customerId: number;
  customerName?: string;
  contractId?: number;
  contractNo?: string;
  plannedAmount: number;
  receivedAmount: number;
  outstandingAmount: number;
  currency?: string;
  dueDate?: string;
  receivedDate?: string;
  invoiceStatus?: string;
  status: string;
  ownerName?: string;
  remark?: string;
  version?: number;
}

export interface CrmReceiptRecordVO {
  receiptRecordId: number;
  receivableId: number;
  receiptNo?: string;
  receiptAmount: number;
  receiptDate: string;
  paymentMethod?: string;
  bankAccount?: string;
  voucherNo?: string;
  remark?: string;
  createBy?: string;
  createTime?: string;
}

export interface CrmRenewalVO {
  renewalId: number;
  renewalNo?: string;
  renewalName: string;
  customerId: number;
  customerName?: string;
  contractId?: number;
  currentExpireDate?: string;
  nextExpireDate?: string;
  expectedAmount?: number;
  riskLevel?: string;
  status: string;
  renewedOpportunityId?: number;
  renewedContractId?: number;
  ownerName?: string;
  version?: number;
}

export interface CrmSalesTargetVO {
  targetId: number;
  targetName: string;
  targetType?: string;
  periodType?: string;
  periodValue?: string;
  ownerName?: string;
  deptName?: string;
  targetAmount: number;
  achievedAmount?: number;
  achievementRate?: number;
  calculationBasis: string;
  status?: string;
  version?: number;
}

export interface CrmCommissionRecordVO {
  recordId: number;
  ruleName?: string;
  ownerName?: string;
  receivableNo?: string;
  baseAmount: number;
  commissionRate?: number;
  commissionAmount: number;
  status: string;
  settleMonth?: string;
}

export function listCrmReceivables(params?: {
  receivableName?: string;
  status?: string;
  customerId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmReceivableVO>> {
  return request.get<PageResult<CrmReceivableVO>>('/crm/receivable/list', { params, silent: true });
}

export function createCrmReceivable(payload: Partial<CrmReceivableVO>): Promise<boolean> {
  return request.post<boolean>('/crm/receivable', payload);
}

export async function listCrmReceiptRecords(receivableId: number): Promise<CrmReceiptRecordVO[]> {
  const res = await request.get<CrmReceiptRecordVO[] | PageResult<CrmReceiptRecordVO>>(
    `/crm/receivable/${receivableId}/receipt-records`,
    { silent: true },
  );
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function addCrmReceiptRecord(
  receivableId: number,
  payload: { receiptAmount: number; receiptDate?: string; paymentMethod?: string; bankAccount?: string; voucherNo?: string; remark?: string; version?: number },
): Promise<CrmReceiptRecordVO> {
  return request.post<CrmReceiptRecordVO>(`/crm/receivable/${receivableId}/receipt-records`, payload);
}

export function confirmCrmReceivableFull(receivableId: number, version?: number): Promise<boolean> {
  return request.post<boolean>(`/crm/receivable/${receivableId}/confirm-receipt`, { version });
}

export function listCrmRenewals(params?: {
  renewalName?: string;
  status?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmRenewalVO>> {
  return request.get<PageResult<CrmRenewalVO>>('/crm/renewal/list', { params, silent: true });
}

export function createCrmRenewal(payload: Partial<CrmRenewalVO>): Promise<boolean> {
  return request.post<boolean>('/crm/renewal', payload);
}

export function listCrmSalesTargets(params?: {
  periodValue?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmSalesTargetVO>> {
  return request.get<PageResult<CrmSalesTargetVO>>('/crm/sales-target/list', { params, silent: true });
}

export function createCrmSalesTarget(payload: Partial<CrmSalesTargetVO>): Promise<boolean> {
  return request.post<boolean>('/crm/sales-target', payload);
}

export function listCrmCommissions(params?: {
  status?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmCommissionRecordVO>> {
  return request.get<PageResult<CrmCommissionRecordVO>>('/crm/commission/records', { params, silent: true });
}
