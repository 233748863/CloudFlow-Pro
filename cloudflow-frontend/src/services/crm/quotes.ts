import request from '@/services/api/request';
import type { PageResult } from './leads';

export interface CrmQuoteLineVO {
  lineId?: number;
  productId?: number;
  productCode?: string;
  productName: string;
  unit?: string;
  quantity: number;
  listPrice?: number;
  unitPrice: number;
  discountRate?: number;
  taxRate?: number;
  lineAmount?: number;
  remark?: string;
}

export interface CrmQuoteVO {
  quoteId: number;
  quoteNo?: string;
  quoteName: string;
  customerId: number;
  customerName?: string;
  opportunityId?: number;
  opportunityName?: string;
  priceBookId?: number;
  currency?: string;
  totalAmount?: number;
  discountAmount?: number;
  validUntil?: string;
  status: string;
  approvalStatus?: string;
  contractId?: number;
  contractNo?: string;
  ownerName?: string;
  remark?: string;
  version?: number;
  updateTime?: string;
  lines?: CrmQuoteLineVO[];
}

export function listCrmQuotes(params?: {
  quoteName?: string;
  status?: string;
  customerId?: number;
  opportunityId?: number;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmQuoteVO>> {
  return request.get<PageResult<CrmQuoteVO>>('/crm/quote/list', { params, silent: true });
}

export function getCrmQuoteDetail(quoteId: number): Promise<CrmQuoteVO> {
  return request.get<CrmQuoteVO>(`/crm/quote/${quoteId}`, { silent: true });
}

export function createCrmQuoteFromOpportunity(opportunityId: number, priceBookId?: number): Promise<CrmQuoteVO> {
  return request.post<CrmQuoteVO>(`/crm/quote/from-opportunity/${opportunityId}`, { priceBookId });
}

export function createCrmQuote(payload: Partial<CrmQuoteVO>): Promise<boolean> {
  return request.post<boolean>('/crm/quote', payload);
}

export function submitCrmQuoteApproval(quoteId: number, version?: number): Promise<boolean> {
  return request.post<boolean>(`/crm/quote/${quoteId}/submit-approval`, { version });
}

export function sendCrmQuote(quoteId: number, version?: number): Promise<boolean> {
  return request.post<boolean>(`/crm/quote/${quoteId}/send`, { version });
}

export function acceptCrmQuote(quoteId: number, version?: number): Promise<boolean> {
  return request.post<boolean>(`/crm/quote/${quoteId}/accept`, { version });
}

export function createContractFromQuote(quoteId: number, version?: number): Promise<number> {
  return request.post<number>(`/crm/quote/${quoteId}/contract-draft`, { version });
}
