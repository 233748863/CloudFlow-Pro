import request from '@/services/http';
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
  esignProvider?: string;
  esignTransactionId?: string;
  esignDocHash?: string;
  signedFileUrl?: string;
  instanceId?: string;
  remark?: string;
  version?: number;
}

export interface ContractEsignOtpDispatchVO {
  bizKey: string;
  maskedContact: string;
  expiresAt: string;
}

export interface ContractEsignPayload {
  counterpartySignee: string;
  otpCode: string;
  sealLabel?: string;
  page?: number;
  coordX?: number;
  coordY?: number;
  signPlace?: string;
  signRemark?: string;
}

export interface ContractEsignSummaryVO {
  contractId: number;
  contractNo?: string;
  esignProvider: string;
  esignTransactionId: string;
  esignDocHash: string;
  signedFileUrl: string;
  stampedPage: number;
  signedAt: string;
}

export interface EsignVerificationVO {
  valid: boolean;
  expectedSha256?: string;
  actualSha256?: string;
  transactionId?: string;
  signerName?: string;
  signedAt?: string;
  message?: string;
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
  category?: string;
  contractType?: string;
  content?: string;
  status?: string;
  version?: number;
}

export interface ContractThresholdVO {
  id: number;
  businessUnit?: string;
  contractType?: string;
  thresholdMin?: number;
  thresholdMax?: number;
  minAmount?: number;
  maxAmount?: number;
  amountTier?: string;
  approvalLevel?: string;
  approverRole?: string;
  processKey?: string;
  status?: string;
  remark?: string;
  version?: number;
}

export interface ContractDrawerVO {
  contract: ContractVO;
  fulfilmentTerms?: ContractFulfilmentTermVO[];
  portalPublication?: Record<string, unknown>;
}

function normalizeTemplate(raw: ContractTemplateVO): ContractTemplateVO {
  const id = raw.id ?? raw.templateId;
  const contractType = raw.contractType || raw.category;
  return {
    ...raw,
    id,
    templateId: id,
    category: raw.category || contractType,
    contractType,
  };
}

function toTemplateBackendPayload(data: Partial<ContractTemplateVO>): Record<string, unknown> {
  return {
    id: data.id ?? data.templateId,
    templateCode: data.templateCode,
    templateName: data.templateName,
    category: data.category ?? data.contractType,
    content: data.content,
    status: data.status,
    version: data.version,
  };
}

function normalizeThreshold(raw: ContractThresholdVO): ContractThresholdVO {
  return {
    ...raw,
    contractType: raw.contractType || raw.businessUnit,
    minAmount: raw.minAmount ?? raw.thresholdMin,
    maxAmount: raw.maxAmount ?? raw.thresholdMax,
    approvalLevel: raw.approvalLevel || raw.amountTier,
    processKey: raw.processKey || raw.approverRole,
  };
}

function toThresholdBackendPayload(data: Partial<ContractThresholdVO>): Record<string, unknown> {
  return {
    id: data.id,
    businessUnit: data.businessUnit ?? data.contractType,
    thresholdMin: data.thresholdMin ?? data.minAmount,
    thresholdMax: data.thresholdMax ?? data.maxAmount,
    amountTier: data.amountTier ?? data.approvalLevel,
    approverRole: data.approverRole ?? data.processKey,
    status: data.status,
    remark: data.remark,
    version: data.version,
  };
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
  sendEsignOtp: (id: number, contact: string) =>
    request.post<ContractEsignOtpDispatchVO>(`/oa/contract/${id}/esign/send-otp`, { contact }),
  executeEsign: (id: number, data: ContractEsignPayload) =>
    request.post<ContractEsignSummaryVO>(`/oa/contract/${id}/esign/sign`, data),
  verifyEsign: (id: number) =>
    request.get<EsignVerificationVO>(`/oa/contract/${id}/esign/verify`),
  cancel: (id: number) => request.put(`/oa/contract/cancel/${id}`),

  listFulfilmentTerms: (contractId: number) =>
    request.get<ContractFulfilmentTermVO[]>(`/oa/contract/${contractId}/fulfilment/terms`),
  createFulfilmentTerm: (contractId: number, data: Partial<ContractFulfilmentTermVO>) =>
    request.post(`/oa/contract/${contractId}/fulfilment/terms`, data),
  completeFulfilmentTerm: (contractId: number, termId: number, data?: Record<string, unknown>) =>
    request.post(`/oa/contract/${contractId}/fulfilment/terms/${termId}/complete`, data ?? {}),

  listTemplates: async (params?: Record<string, unknown>) => {
    const query: Record<string, unknown> = { ...(params ?? {}) };
    if (query.contractType && !query.category) {
      query.category = query.contractType;
      delete query.contractType;
    }
    const page = normalizePage<ContractTemplateVO>(
      await request.get('/oa/contract/template/list', { params: query }),
    );
    return { ...page, items: page.items.map(normalizeTemplate) };
  },
  createTemplate: (data: Partial<ContractTemplateVO>) =>
    request.post('/oa/contract/template', toTemplateBackendPayload(data)),
  updateTemplate: (data: Partial<ContractTemplateVO>) =>
    request.put('/oa/contract/template', toTemplateBackendPayload(data)),
  deleteTemplate: (id: number) => request.delete(`/oa/contract/template/${id}`),

  listThresholds: async (params?: Record<string, unknown>) => {
    const query: Record<string, unknown> = { ...(params ?? {}) };
    if (query.contractType && !query.businessUnit) {
      query.businessUnit = query.contractType;
      delete query.contractType;
    }
    const page = normalizePage<ContractThresholdVO>(
      await request.get('/oa/contract/threshold/list', { params: query }),
    );
    return { ...page, items: page.items.map(normalizeThreshold) };
  },
  createThreshold: (data: Partial<ContractThresholdVO>) =>
    request.post('/oa/contract/threshold', toThresholdBackendPayload(data)),
  updateThreshold: (data: Partial<ContractThresholdVO>) =>
    request.put('/oa/contract/threshold', toThresholdBackendPayload(data)),
  deleteThreshold: (id: number) => request.delete(`/oa/contract/threshold/${id}`),
};
