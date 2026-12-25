import request from '@/services/api/request';
import { normalizePage } from './common';

export interface ContractVO {
  contractId: number;
  contractNo?: string;
  contractName: string;
  contractType?: string;
  counterpartyName?: string;
  customerId?: number;
  customerName?: string;
  projectId?: number;
  projectName?: string;
  amount?: number;
  currency?: string;
  startDate?: string;
  endDate?: string;
  ownerId?: number;
  ownerName?: string;
  deptName?: string;
  status?: string;
  riskLevel?: string;
  invoiceStatus?: string;
  signedAt?: string;
  signedIp?: string;
  instanceId?: string;
  remark?: string;
  version?: number;
}

export interface ContractFulfilmentTermVO {
  termId?: number;
  id?: number;
  contractId: number;
  termKind?: 'MILESTONE' | 'PAYMENT' | 'BOTH' | string;
  termName: string;
  plannedDate?: string;
  actualDate?: string;
  plannedAmount?: number;
  actualAmount?: number;
  paymentRatio?: number;
  status?: string;
  remark?: string;
}

export interface ContractTemplateVO {
  templateId?: number;
  id?: number;
  templateCode?: string;
  templateName: string;
  contractType?: string;
  content?: string;
  status?: string;
}

export interface ContractThresholdVO {
  id: number;
  contractType?: string;
  minAmount?: number;
  maxAmount?: number;
  approvalLevel?: string;
  processKey?: string;
  status?: string;
  remark?: string;
}

export interface ContractDrawerVO {
  contract: ContractVO;
  fulfilmentTerms?: ContractFulfilmentTermVO[];
  portalPublication?: Record<string, unknown>;
}

export const oaContractApi = {
  list: async (params?: Record<string, unknown>) =>
    normalizePage<ContractVO>(await request.get('/oa/contract/list', { params })),
  getDrawer: (id: number) => request.get<ContractDrawerVO>(`/oa/contract/${id}/drawer`),
  create: (data: Partial<ContractVO>) => request.post<number>('/oa/contract', data),
  update: (data: Partial<ContractVO>) => request.put('/oa/contract', data),
  remove: (ids: number[]) => request.delete(`/oa/contract/${ids.join(',')}`),
  submit: (id: number) => request.post(`/oa/contract/submit/${id}`),
  sign: (id: number, data?: Record<string, unknown>) => request.post(`/oa/contract/${id}/sign`, data ?? {}),
  cancel: (id: number) => request.put(`/oa/contract/cancel/${id}`),

  listFulfilmentTerms: (contractId: number) =>
    request.get<ContractFulfilmentTermVO[]>(`/oa/contract/${contractId}/fulfilment/terms`),
  createFulfilmentTerm: (contractId: number, data: Partial<ContractFulfilmentTermVO>) =>
    request.post(`/oa/contract/${contractId}/fulfilment/terms`, data),
  completeFulfilmentTerm: (contractId: number, termId: number, data?: Record<string, unknown>) =>
    request.post(`/oa/contract/${contractId}/fulfilment/terms/${termId}/complete`, data ?? {}),

  listTemplates: async (params?: Record<string, unknown>) =>
    normalizePage<ContractTemplateVO>(await request.get('/oa/contract/template/list', { params })),
  createTemplate: (data: Partial<ContractTemplateVO>) => request.post('/oa/contract/template', data),
  updateTemplate: (data: Partial<ContractTemplateVO>) => request.put('/oa/contract/template', data),
  deleteTemplate: (id: number) => request.delete(`/oa/contract/template/${id}`),

  listThresholds: async (params?: Record<string, unknown>) =>
    normalizePage<ContractThresholdVO>(await request.get('/oa/contract/threshold/list', { params })),
  createThreshold: (data: Partial<ContractThresholdVO>) => request.post('/oa/contract/threshold', data),
  updateThreshold: (data: Partial<ContractThresholdVO>) => request.put('/oa/contract/threshold', data),
  deleteThreshold: (id: number) => request.delete(`/oa/contract/threshold/${id}`),
};
