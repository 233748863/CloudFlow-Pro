import request from '@/services/http';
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
  salesTargetId?: number;
  targetNo?: string;
  targetName: string;
  targetType?: string;
  dimensionType?: string;
  periodType?: string;
  targetYear?: number;
  targetPeriod?: number;
  periodLabel?: string;
  periodValue?: string;
  ownerName?: string;
  deptName?: string;
  targetAmount: number;
  achievedAmount?: number;
  completionRate?: number;
  achievementRate?: number;
  calculationBasis: string;
  status?: string;
  version?: number;
}

export interface CrmCommissionRecordVO {
  allocationId?: number;
  recordId?: number;
  eventId?: number;
  eventType?: string;
  bizType?: string;
  bizId?: number;
  customerName?: string;
  businessName?: string;
  occurredTime?: string;
  ruleName?: string;
  salesUserId?: number;
  salesUserName?: string;
  ownerName?: string;
  deptName?: string;
  roleType?: string;
  receivableNo?: string;
  allocatedPercentage?: number;
  allocatedAmount?: number;
  baseAmount?: number;
  commissionRate?: number;
  commissionAmount?: number;
  commissionStatus?: string;
  status?: string;
  payrollPeriodId?: number;
  payrollPeriodName?: string;
  payrollState?: string;
  settleMonth?: string;
}

export interface CrmCommissionOptionsVO {
  periods: Array<{ id: number; name: string }>;
  components: Array<{ id: number; name: string }>;
}

export interface CrmRefundSourceReceiptVO {
  receiptEventId?: number;
  eventId?: number;
  receiptNo?: string;
  receiptAmount?: number;
  refundableAmount?: number;
  occurredTime?: string;
  version?: number;
}

export interface CrmRefundSourcesVO {
  receivableId?: number;
  version?: number;
  items?: CrmRefundSourceReceiptVO[];
  receipts?: CrmRefundSourceReceiptVO[];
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

export function writeoffCrmReceivable(
  receivableId: number,
  payload: { amount: number; writeoffDate?: string; remark?: string; version?: number },
): Promise<void> {
  return request.post<void>(`/crm/receivable/${receivableId}/writeoff`, payload);
}

export function bindCrmReceivableInvoice(receivableId: number, invoiceId: number): Promise<void> {
  return request.post<void>(`/crm/receivable/${receivableId}/bind-invoice/${invoiceId}`, {});
}

export function listCrmRefundReceipts(receivableId: number): Promise<CrmRefundSourcesVO> {
  return request.get<CrmRefundSourcesVO>(`/crm/approval/refund/${receivableId}/receipts`, { silent: true });
}

export function submitCrmRefundApproval(payload: {
  receivableId: number;
  receiptEventId: number;
  version?: number;
  refundAmount: number;
  reason: string;
}): Promise<number> {
  return request.post<number>('/crm/approval/refund', payload);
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

function normalizeSalesTarget(raw: CrmSalesTargetVO): CrmSalesTargetVO {
  const id = Number(raw.targetId ?? raw.salesTargetId ?? 0);
  let periodValue = raw.periodValue || raw.periodLabel;
  if (!periodValue && raw.targetYear) {
    const pt = (raw.periodType || '').toUpperCase();
    if (pt === 'QUARTER' && raw.targetPeriod) {
      periodValue = `${raw.targetYear}-Q${raw.targetPeriod}`;
    } else if (pt === 'MONTH' && raw.targetPeriod) {
      periodValue = `${raw.targetYear}-${String(raw.targetPeriod).padStart(2, '0')}`;
    } else if (raw.targetPeriod) {
      periodValue = `${raw.targetYear}-${raw.targetPeriod}`;
    } else {
      periodValue = `${raw.targetYear}年`;
    }
  }
  const achievementRate =
    raw.achievementRate ?? raw.completionRate ?? (
      raw.targetAmount && Number(raw.targetAmount) > 0 && raw.achievedAmount != null
        ? Number(((Number(raw.achievedAmount) / Number(raw.targetAmount)) * 100).toFixed(1))
        : 0
    );
  return {
    ...raw,
    targetId: id,
    salesTargetId: id,
    periodValue,
    achievementRate,
  };
}

export async function listCrmSalesTargets(params?: {
  periodValue?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmSalesTargetVO>> {
  const res = await request.get<PageResult<CrmSalesTargetVO>>('/crm/sales-target/list', { params, silent: true });
  return {
    ...res,
    items: (res?.items ?? []).map(normalizeSalesTarget),
  };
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

export function getCrmCommissionOptions(): Promise<CrmCommissionOptionsVO> {
  return request.get<CrmCommissionOptionsVO>('/crm/commission/options', { silent: true });
}

export function confirmCrmCommissions(payload: {
  allocationIds: number[];
  commissionRate?: number;
  approvalBasis?: string;
}): Promise<void> {
  return request.post<void>('/crm/commission/confirm', payload);
}

export function postCrmCommissionsToHr(payload: {
  allocationIds: number[];
  payrollPeriodId: number;
  salaryComponentId: number;
}): Promise<{ sources: number; synchronizedSources: number; pending: boolean }> {
  return request.post<{ sources: number; synchronizedSources: number; pending: boolean }>('/crm/commission/post', payload);
}
