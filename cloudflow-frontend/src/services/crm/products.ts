import request from '@/services/api/request';
import type { PageResult } from './leads';

export interface CrmProductVO {
  productId: number;
  productCode: string;
  productName: string;
  category?: string;
  unit?: string;
  standardPrice: number;
  costPrice?: number;
  currency?: string;
  status: string;
  description?: string;
  version?: number;
}

export interface CrmPriceBookVO {
  priceBookId: number;
  bookCode?: string;
  bookName: string;
  currency?: string;
  effectiveStart?: string;
  effectiveEnd?: string;
  defaultFlag?: number;
  status: string;
  remark?: string;
  version?: number;
}

export interface CrmPriceBookEntryVO {
  entryId?: number;
  priceBookId: number;
  productId: number;
  productCode?: string;
  productName?: string;
  listPrice: number;
  minDiscountRate?: number;
  currency?: string;
  status?: string;
  remark?: string;
}

export function listCrmProducts(params?: {
  productName?: string;
  category?: string;
  status?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmProductVO>> {
  return request.get<PageResult<CrmProductVO>>('/crm/product/list', { params, silent: true });
}

export function saveCrmProduct(payload: Partial<CrmProductVO>): Promise<boolean> {
  return payload.productId
    ? request.put<boolean>('/crm/product', payload)
    : request.post<boolean>('/crm/product', payload);
}

export function listCrmPriceBooks(params?: {
  bookName?: string;
  status?: string;
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResult<CrmPriceBookVO>> {
  return request.get<PageResult<CrmPriceBookVO>>('/crm/price-book/list', { params, silent: true });
}

export function saveCrmPriceBook(payload: Partial<CrmPriceBookVO>): Promise<boolean> {
  return payload.priceBookId
    ? request.put<boolean>('/crm/price-book', payload)
    : request.post<boolean>('/crm/price-book', payload);
}

export async function listCrmPriceBookEntries(priceBookId: number): Promise<CrmPriceBookEntryVO[]> {
  const res = await request.get<CrmPriceBookEntryVO[] | PageResult<CrmPriceBookEntryVO>>(
    `/crm/price-book/${priceBookId}/entries`,
    { silent: true },
  );
  return Array.isArray(res) ? res : (res?.items ?? []);
}

export function saveCrmPriceBookEntry(priceBookId: number, payload: Partial<CrmPriceBookEntryVO>): Promise<CrmPriceBookEntryVO> {
  return request.post<CrmPriceBookEntryVO>(`/crm/price-book/${priceBookId}/entries`, payload);
}

export function deleteCrmPriceBookEntry(priceBookId: number, entryId: number): Promise<boolean> {
  return request.delete<boolean>(`/crm/price-book/${priceBookId}/entries/${entryId}`);
}
