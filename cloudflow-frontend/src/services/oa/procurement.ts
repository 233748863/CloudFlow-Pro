import request from '@/services/http';
import { normalizePage } from './common';

export interface SupplierVO {
  supplierId: number;
  supplierCode?: string;
  supplierName: string;
  supplierType?: string;
  categoryId?: number;
  category?: string;
  contactName?: string;
  contactPhone?: string;
  contactEmail?: string;
  bankAccount?: string;
  address?: string;
  levelCode?: string;
  creditLevel?: string;
  status?: string;
  blacklistFlag?: number;
  remark?: string;
  version?: number;
  canViewPlaintext?: boolean;
}

export interface SupplierSensitiveVO {
  supplierId: number;
  contactPhone?: string;
  contactEmail?: string;
  bankAccount?: string;
  address?: string;
}

export interface SupplierCategoryVO {
  categoryId: number;
  parentId?: number;
  categoryCode?: string;
  categoryName: string;
}

export interface SupplierDrawerVO {
  supplier: SupplierVO;
  qualifications?: Array<Record<string, unknown>>;
  evaluations?: Array<Record<string, unknown>>;
  decisions?: Array<Record<string, unknown>>;
}

export interface PurchaseRequestVO {
  id: number;
  purchaseNo?: string;
  title: string;
  applicantName?: string;
  deptName?: string;
  supplierId?: number;
  supplierName?: string;
  projectId?: number;
  budgetPlanId?: number;
  totalAmount?: number;
  expectedDate?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
  items?: Array<{
    id?: number;
    itemName: string;
    specification?: string;
    unit?: string;
    quantity: number;
    unitPrice: number;
    amount?: number;
  }>;
}

export interface RfqVO {
  rfqId: number;
  rfqNo?: string;
  title: string;
  purchaseRequestId?: number;
  deadlineTime?: string;
  status?: string;
  awardedSupplierName?: string;
  awardedAmount?: number;
  createTime?: string;
}

function normalizeSupplier(raw: SupplierVO): SupplierVO {
  return {
    ...raw,
    category: raw.category || raw.supplierType,
    creditLevel: raw.creditLevel || raw.levelCode,
  };
}

export const oaProcurementApi = {
  listSupplierCategories: () => request.get<SupplierCategoryVO[]>('/oa/supplier/categories'),
  listSuppliers: async (params?: Record<string, unknown>) => {
    const page = normalizePage<SupplierVO>(await request.get('/oa/supplier/list', { params }));
    return { ...page, items: page.items.map(normalizeSupplier) };
  },
  getSupplierDrawer: async (id: number): Promise<SupplierDrawerVO> => {
    const raw = await request.get<SupplierDrawerVO>(`/oa/supplier/${id}/drawer`);
    return {
      ...raw,
      supplier: raw.supplier ? normalizeSupplier(raw.supplier) : raw.supplier,
    };
  },
  getSupplierSensitive: (id: number) =>
    request.get<SupplierSensitiveVO>(`/oa/supplier/${id}/sensitive`),
  createSupplier: (data: Partial<SupplierVO>) =>
    request.post('/oa/supplier', {
      ...data,
      supplierType: data.supplierType ?? data.category,
      levelCode: data.levelCode ?? data.creditLevel,
    }),
  updateSupplier: (data: Partial<SupplierVO>) =>
    request.put('/oa/supplier', {
      ...data,
      supplierType: data.supplierType ?? data.category,
      levelCode: data.levelCode ?? data.creditLevel,
    }),
  deleteSuppliers: (ids: number[]) => request.delete(`/oa/supplier/${ids.join(',')}`),
  createSupplierDecision: (id: number, data: Record<string, unknown>) =>
    request.post(`/oa/supplier/${id}/decisions`, data),

  listPurchases: async (params?: Record<string, unknown>) =>
    normalizePage<PurchaseRequestVO>(await request.get('/oa/purchase/request/list', { params })),
  getPurchaseDetail: (id: number) => request.get<PurchaseRequestVO>(`/oa/purchase/request/${id}`),
  createPurchase: (data: Partial<PurchaseRequestVO>) => request.post('/oa/purchase/request', data),
  updatePurchase: (data: Partial<PurchaseRequestVO>) => request.put('/oa/purchase/request', data),
  deletePurchases: (ids: number[]) => request.delete(`/oa/purchase/request/${ids.join(',')}`),
  submitPurchase: (id: number) => request.post(`/oa/purchase/request/submit/${id}`),
  cancelPurchase: (id: number) => request.put(`/oa/purchase/request/cancel/${id}`),

  listRfqs: async (params?: Record<string, unknown>) =>
    normalizePage<RfqVO>(await request.get('/oa/rfq/list', { params })),
  getRfqDetail: (id: number) => request.get<Record<string, unknown>>(`/oa/rfq/${id}`),
  createRfq: (data: Record<string, unknown>) => request.post('/oa/rfq', data),
  publishRfq: (id: number) => request.post(`/oa/rfq/${id}/publish`),
  getRfqComparison: (id: number) => request.get<Record<string, unknown>>(`/oa/rfq/${id}/comparison`),
  awardRfq: (id: number, data: Record<string, unknown>) => request.post(`/oa/rfq/${id}/award`, data),
};
