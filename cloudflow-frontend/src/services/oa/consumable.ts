import request from '@/services/api/request';
import { createOperationKey, normalizePage } from './common';

export interface ConsumableMaterialVO {
  consumableId: number;
  name: string;
  model?: string;
  unit?: string;
  categoryId?: number;
  brand?: string;
  quantity?: number;
  lowStockThreshold?: number;
  targetStock?: number;
  maxStock?: number;
  avgCost?: string | number;
  stockAmount?: string | number;
  storageLocation?: string;
  status?: string;
  version?: number;
}

export interface ConsumableCategoryVO {
  categoryId: string;
  label: string;
  value: string;
}

export interface ConsumableLedgerVO {
  ledgerId: number;
  consumableId: number;
  consumableName?: string;
  model?: string;
  unit?: string;
  transactionType?: string;
  quantity?: number;
  balanceAfter?: number;
  unitPrice?: string | number;
  amount?: string | number;
  sourceBizType?: string;
  beneficiaryName?: string;
  deptName?: string;
  operatorName?: string;
  operateTime?: string;
  remark?: string;
  reversed?: boolean;
}

export interface ConsumableRequestVO {
  requestId: number;
  requestNo?: string;
  applicantName?: string;
  deptName?: string;
  purpose?: string;
  applyDate?: string;
  expectDate?: string;
  totalAmount?: string | number;
  status?: string;
  version?: number;
  items?: Array<{
    itemId: number;
    consumableId: number;
    consumableName?: string;
    unit?: string;
    applyQuantity: number;
    approvedQuantity?: number;
    issuedQuantity?: number;
  }>;
}

export interface ConsumableReportRowVO {
  consumableId?: string;
  name?: string;
  unit?: string;
  deptName?: string;
  beneficiaryName?: string;
  openingQuantity?: number | string;
  inboundQuantity?: number | string;
  outboundQuantity?: number | string;
  closingQuantity?: number | string;
  issuedQuantity?: number | string;
  returnedQuantity?: number | string;
  netQuantity?: number | string;
  closingAmount?: string;
  netAmount?: string;
}

export const oaConsumableApi = {
  listMaterials: async (params?: Record<string, unknown>) =>
    normalizePage<ConsumableMaterialVO>(await request.get('/oa/consumable/list', { params })),
  listLowStock: () => request.get<ConsumableMaterialVO[]>('/oa/consumable/low-stock'),
  listCategories: () => request.get<ConsumableCategoryVO[]>('/oa/consumable/request/categories'),
  createMaterial: (data: Record<string, unknown>) => request.post('/oa/consumable', data),
  updateMaterial: (data: Record<string, unknown>) => request.put('/oa/consumable', data),
  deleteMaterials: (ids: number[]) => request.delete(`/oa/consumable/${ids.join(',')}`),
  addStock: (id: number, data: { quantity: number; unitPrice: string; remark: string }) =>
    request.post(`/oa/consumable/${id}/add-stock`, { ...data, operationKey: createOperationKey('IN') }),
  adjustStock: (id: number, data: { direction: 'IN' | 'OUT'; quantity: number; unitPrice?: string; remark: string }) =>
    request.post(`/oa/consumable/${id}/adjust`, { ...data, operationKey: createOperationKey('ADJ') }),
  scrapStock: (id: number, data: { quantity: number; remark: string }) =>
    request.post(`/oa/consumable/${id}/scrap`, { ...data, operationKey: createOperationKey('SCRAP') }),

  listLedgers: async (params?: Record<string, unknown>) =>
    normalizePage<ConsumableLedgerVO>(await request.get('/oa/consumable/ledger/list', { params })),
  reverseLedger: (ledgerId: number, remark: string) =>
    request.post(`/oa/consumable/ledger/${ledgerId}/reverse`, { remark, operationKey: createOperationKey('REV') }),

  listRequests: async (mode: 'self' | 'department' | 'dispatch', params?: Record<string, unknown>) => {
    const path =
      mode === 'department'
        ? '/oa/consumable/request/department-list'
        : mode === 'dispatch'
          ? '/oa/consumable/request/dispatch-list'
          : '/oa/consumable/request/list';
    return normalizePage<ConsumableRequestVO>(await request.get(path, { params }));
  },
  getRequestDetail: (id: number) => request.get<ConsumableRequestVO>(`/oa/consumable/request/${id}`),
  createRequest: (data: {
    purpose: string;
    applyDate: string;
    expectDate?: string;
    items: Array<{ consumableId: number; applyQuantity: number; remark?: string }>;
  }) => request.post('/oa/consumable/request', { ...data, operationKey: createOperationKey('REQ') }),
  submitRequest: (id: number, version: number) =>
    request.post(`/oa/consumable/request/${id}/submit`, { version, operationKey: createOperationKey('SUB') }),
  cancelRequest: (id: number, version: number, reason: string) =>
    request.post(`/oa/consumable/request/${id}/cancel`, { version, reason }),
  issueRequest: (
    id: number,
    data: { version: number; remark: string; allowPartial?: boolean; items: Array<{ itemId: number; quantity: number }> },
  ) => request.post(`/oa/consumable/request/${id}/issue`, { ...data, operationKey: createOperationKey('ISS') }),

  stockReport: async (params?: Record<string, unknown>) =>
    normalizePage<ConsumableReportRowVO>(await request.get('/oa/consumable/reports/stock', { params })),
  usageReport: async (params?: Record<string, unknown>) =>
    normalizePage<ConsumableReportRowVO>(await request.get('/oa/consumable/reports/usage', { params })),
};
