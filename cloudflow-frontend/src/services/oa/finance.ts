import request from '@/services/http';
import { normalizePage } from './common';

export interface BudgetSubjectVO {
  subjectId: number;
  subjectCode: string;
  subjectName: string;
  parentId?: number;
  subjectType?: string;
  category?: string;
  enabled?: number;
  status?: string;
  remark?: string;
}

export interface BudgetPlanVO {
  planId: number;
  planNo?: string;
  planName: string;
  fiscalYear?: number;
  deptId?: number;
  deptName?: string;
  projectId?: number;
  subjectId?: number;
  subjectName?: string;
  budgetAmount?: number;
  reservedAmount?: number;
  usedAmount?: number;
  availableAmount?: number;
  usageRate?: number;
  controlMode?: string;
  status?: string;
  instanceId?: string;
}

export interface BudgetAdjustmentVO {
  adjustmentId: number;
  adjustmentNo?: string;
  budgetId?: number;
  budgetNo?: string;
  planId: number;
  planName?: string;
  subjectName?: string;
  adjustmentType?: string;
  adjustType?: string;
  changeAmount?: number;
  adjustAmount: number;
  reason?: string;
  status?: string;
  createTime?: string;
}

export interface BudgetLedgerVO {
  ledgerId: number;
  budgetId?: number;
  planId: number;
  businessType?: string;
  bizType?: string;
  businessNo?: string;
  bizNo?: string;
  operationType?: string;
  actionType?: string;
  amount?: number;
  availableAfter?: number;
  balanceAfter?: number;
  remark?: string;
  createTime?: string;
}

export interface BusinessTripVO {
  id?: number;
  tripId: number;
  tripNo?: string;
  userId?: number;
  userName?: string;
  applicantName?: string;
  deptName?: string;
  destination: string;
  startDate: string;
  endDate: string;
  tripDays?: number;
  days?: number;
  transportType?: string;
  transportMode?: string;
  estimatedCost?: number;
  reason?: string;
  purpose?: string;
  status?: string;
  instanceId?: string;
  version?: number;
}

export interface ExpenseClaimVO {
  id?: number;
  claimId: number;
  claimNo?: string;
  title: string;
  userName?: string;
  applicantName?: string;
  deptName?: string;
  tripId?: number;
  projectId?: number;
  budgetPlanId?: number;
  totalAmount?: number;
  description?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
  version?: number;
  createTime?: string;
  items?: Array<{
    itemId?: number;
    expenseType: string;
    expenseDate?: string;
    amount: number;
    description?: string;
  }>;
}

export interface ExpenseStandardVO {
  id: number;
  standardId?: number;
  standardCode?: string;
  standardName: string;
  category?: string;
  expenseType?: string;
  city?: string;
  cityTier?: string;
  positionLevel?: string;
  limitAmount?: number;
  maxAmount: number;
  limitType?: string;
  unit?: string;
  controlMode?: string;
  status?: string;
  remark?: string;
  version?: number;
}

export interface PaymentRequestVO {
  id?: number;
  paymentId: number;
  paymentNo?: string;
  title: string;
  payeeName: string;
  payeeAccount?: string;
  payeeBank?: string;
  contractId?: number;
  budgetPlanId?: number;
  amount: number;
  currency?: string;
  expectedDate?: string;
  paymentDate?: string;
  reason?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
  bankSerialNo?: string;
  receiptVoucherUrl?: string;
  paidTime?: string;
  version?: number;
}

export interface InvoiceVO {
  invoiceId: number;
  invoiceNo: string;
  invoiceCode?: string;
  invoiceDirection?: 'INPUT' | 'OUTPUT' | string;
  direction?: 'INPUT' | 'OUTPUT' | string;
  invoiceType?: string;
  sellerName?: string;
  buyerName?: string;
  customerName?: string;
  counterpartyName?: string;
  grossAmount?: number;
  netAmount?: number;
  amount?: number;
  taxAmount?: number;
  taxRate?: number;
  verifiedFlag?: number;
  verifyCode?: string;
  verifyTime?: string;
  purchaseId?: number;
  totalAmount?: number;
  receivedAmount?: number;
  outstandingAmount?: number;
  writtenOffAmount?: number;
  invoiceDate?: string;
  contractId?: number;
  contractNo?: string;
  paymentRequestId?: number;
  paymentId?: number;
  status?: string;
  remark?: string;
  version?: number;
}

function normalizeTrip(raw: BusinessTripVO): BusinessTripVO {
  const id = Number(raw.tripId ?? raw.id ?? 0);
  const rawTransport = (raw.transportMode ?? raw.transportType ?? '').toUpperCase();
  const transportMode = rawTransport === 'PLANE' ? 'FLIGHT' : rawTransport || undefined;
  return {
    ...raw,
    id,
    tripId: id,
    applicantName: raw.applicantName || raw.userName,
    days: raw.days ?? raw.tripDays,
    tripDays: raw.tripDays ?? raw.days,
    transportMode,
    transportType: raw.transportType ?? rawTransport,
    purpose: raw.purpose ?? raw.reason,
    reason: raw.reason ?? raw.purpose,
  };
}

function toTripBackendPayload(data: Partial<BusinessTripVO>): Record<string, unknown> {
  const rawTransport = (data.transportType ?? data.transportMode ?? 'TRAIN').toUpperCase();
  const transportType = rawTransport === 'FLIGHT' ? 'PLANE' : rawTransport;
  return {
    id: data.id ?? data.tripId,
    destination: data.destination,
    startDate: data.startDate,
    endDate: data.endDate,
    tripDays: data.tripDays ?? data.days,
    transportType,
    estimatedCost: data.estimatedCost,
    reason: (data.reason ?? data.purpose ?? '').trim(),
    version: data.version,
  };
}

function normalizeExpense(raw: ExpenseClaimVO): ExpenseClaimVO {
  const id = Number(raw.claimId ?? raw.id ?? 0);
  return {
    ...raw,
    id,
    claimId: id,
    title: raw.title || raw.description || raw.claimNo || `报销单 #${id}`,
    applicantName: raw.applicantName || raw.userName,
    remark: raw.remark ?? raw.description,
  };
}

function normalizePayment(raw: PaymentRequestVO): PaymentRequestVO {
  const id = Number(raw.paymentId ?? raw.id ?? 0);
  return {
    ...raw,
    id,
    paymentId: id,
    title: raw.title || raw.reason || raw.paymentNo || `付款单 #${id}`,
    paymentDate: raw.paymentDate || (raw.expectedDate ? raw.expectedDate.slice(0, 10) : undefined),
    remark: raw.remark ?? raw.reason,
  };
}

function normalizeInvoice(raw: InvoiceVO): InvoiceVO {
  const dirRaw = (raw.direction ?? raw.invoiceDirection ?? '').toUpperCase();
  const direction = dirRaw === 'OUT' ? 'OUTPUT' : dirRaw === 'IN' ? 'INPUT' : dirRaw || 'INPUT';
  const gross = raw.totalAmount ?? raw.grossAmount;
  const tax = raw.taxAmount ?? 0;
  const totalAmount = gross !== undefined && gross !== null ? Number(gross) : undefined;
  const amount =
    raw.netAmount !== undefined && raw.netAmount !== null && Number(raw.netAmount) > 0
      ? Number(raw.netAmount)
      : raw.amount !== undefined && raw.amount !== null
        ? Number(raw.amount)
        : totalAmount !== undefined
          ? Math.max(0, Number((totalAmount - Number(tax)).toFixed(2)))
          : undefined;
  const counterpartyName =
    raw.counterpartyName
    || (direction === 'OUTPUT'
      ? raw.buyerName || raw.customerName || raw.sellerName
      : raw.sellerName || raw.buyerName || raw.customerName);
  const statusUpper = (raw.status || '').toUpperCase();
  const rawReceived = raw.writtenOffAmount ?? raw.receivedAmount;
  let writtenOffAmount = rawReceived !== undefined && rawReceived !== null ? Number(rawReceived) : 0;
  if (writtenOffAmount === 0 && statusUpper === 'WRITEOFF_FULL' && totalAmount !== undefined) {
    writtenOffAmount = totalAmount;
  }
  return {
    ...raw,
    direction,
    invoiceDirection: raw.invoiceDirection ?? direction,
    counterpartyName,
    grossAmount: totalAmount,
    totalAmount,
    amount,
    taxAmount: Number(tax),
    writtenOffAmount,
    paymentId: raw.paymentId ?? raw.paymentRequestId,
  };
}

function toInvoiceBackendPayload(data: Partial<InvoiceVO>): Record<string, unknown> {
  const dir = (data.invoiceDirection ?? data.direction ?? 'INPUT').toUpperCase();
  const invoiceDirection = dir === 'OUTPUT' || dir === 'OUT' ? 'OUTPUT' : 'INPUT';
  const grossAmount =
    data.grossAmount ?? data.totalAmount ?? Number((Number(data.amount ?? 0) + Number(data.taxAmount ?? 0)).toFixed(2));
  const counterparty = data.counterpartyName?.trim() || undefined;
  return {
    invoiceId: data.invoiceId,
    invoiceNo: data.invoiceNo,
    invoiceCode: data.invoiceCode,
    invoiceDirection,
    invoiceType: data.invoiceType,
    invoiceDate: data.invoiceDate,
    grossAmount,
    netAmount: data.netAmount ?? data.amount,
    taxAmount: data.taxAmount ?? 0,
    taxRate: data.taxRate,
    verifyCode: data.verifyCode,
    purchaseId: data.purchaseId,
    sellerName: data.sellerName ?? (invoiceDirection === 'INPUT' ? counterparty : undefined),
    buyerName: data.buyerName ?? (invoiceDirection === 'OUTPUT' ? counterparty : undefined),
    customerName: data.customerName ?? (invoiceDirection === 'OUTPUT' ? counterparty : undefined),
    contractId: data.contractId,
    paymentRequestId: data.paymentRequestId ?? data.paymentId,
    remark: data.remark,
    version: data.version,
  };
}

const EXPENSE_CATEGORY_NAMES: Record<string, string> = {
  TRANSPORT: '交通费',
  ACCOMMODATION: '住宿费',
  HOTEL: '住宿费',
  MEAL: '餐费补贴',
  ENTERTAINMENT: '业务招待',
  OFFICE: '办公费',
  COMMUNICATION: '通讯费',
  OTHER: '其他费用',
};

function normalizeBudgetSubject(raw: BudgetSubjectVO): BudgetSubjectVO {
  const status = raw.status || (raw.enabled === 0 ? 'INACTIVE' : 'ACTIVE');
  return {
    ...raw,
    category: raw.category || raw.subjectType,
    subjectType: raw.subjectType || raw.category,
    status,
  };
}

function normalizeBudgetAdjustment(raw: BudgetAdjustmentVO): BudgetAdjustmentVO {
  const planId = Number(raw.planId ?? raw.budgetId ?? 0);
  const rawType = (raw.adjustType || raw.adjustmentType || '').toUpperCase();
  const adjustType =
    rawType === 'ADD' ? 'INCREASE' : rawType === 'REDUCE' ? 'DECREASE' : rawType || undefined;
  return {
    ...raw,
    planId,
    budgetId: planId,
    planName: raw.planName || raw.budgetNo || (planId > 0 ? `计划 #${planId}` : '-'),
    adjustType,
    adjustmentType: raw.adjustmentType || adjustType,
    adjustAmount: Number(raw.adjustAmount ?? raw.changeAmount ?? 0),
    changeAmount: Number(raw.changeAmount ?? raw.adjustAmount ?? 0),
  };
}

function normalizeBudgetLedger(raw: BudgetLedgerVO): BudgetLedgerVO {
  const planId = Number(raw.planId ?? raw.budgetId ?? 0);
  return {
    ...raw,
    planId,
    budgetId: planId,
    bizType: raw.bizType || raw.businessType,
    bizNo: raw.bizNo || raw.businessNo,
    actionType: raw.actionType || raw.operationType,
    balanceAfter: raw.balanceAfter ?? raw.availableAfter,
  };
}

function normalizeExpenseStandard(raw: ExpenseStandardVO): ExpenseStandardVO {
  const id = Number(raw.id ?? raw.standardId ?? 0);
  const expenseType = raw.expenseType || raw.category;
  const catLabel = EXPENSE_CATEGORY_NAMES[(expenseType || '').toUpperCase()] || expenseType || '通用费用';
  const cityLabel = raw.cityTier || raw.city;
  const posLabel = raw.positionLevel;
  const generatedName = [cityLabel, posLabel, `${catLabel}标准`].filter(Boolean).join(' · ');
  const rawLimitType = (raw.unit || raw.limitType || '').toUpperCase();
  const unit =
    rawLimitType === 'PER_DAY'
      ? 'DAY'
      : rawLimitType === 'PER_ITEM'
        ? 'ORDER'
        : rawLimitType === 'PER_TRIP'
          ? 'TRIP'
          : rawLimitType === 'PER_MONTH'
            ? 'MONTH'
            : raw.unit || raw.limitType || 'DAY';
  return {
    ...raw,
    id,
    standardId: id,
    standardCode: raw.standardCode || (id > 0 ? `STD-${id}` : undefined),
    standardName: raw.standardName || generatedName,
    expenseType,
    category: raw.category || expenseType,
    cityTier: cityLabel,
    city: raw.city || cityLabel,
    maxAmount: Number(raw.maxAmount ?? raw.limitAmount ?? 0),
    limitAmount: Number(raw.limitAmount ?? raw.maxAmount ?? 0),
    unit,
    limitType: raw.limitType || unit,
  };
}

function toExpenseStandardBackendPayload(data: Partial<ExpenseStandardVO>): Record<string, unknown> {
  const u = (data.limitType || data.unit || 'PER_DAY').toUpperCase();
  const limitType =
    u === 'DAY'
      ? 'PER_DAY'
      : u === 'ORDER'
        ? 'PER_ITEM'
        : u === 'TRIP'
          ? 'PER_TRIP'
          : u === 'MONTH'
            ? 'PER_MONTH'
            : u;
  return {
    standardId: data.standardId ?? data.id,
    category: data.category ?? data.expenseType,
    city: data.city ?? data.cityTier,
    positionLevel: data.positionLevel,
    limitAmount: data.limitAmount ?? data.maxAmount,
    limitType,
    status: data.status,
    remark: data.remark,
    version: data.version,
  };
}

export const oaFinanceApi = {
  listBudgetSubjects: async (params?: Record<string, unknown>) => {
    const page = normalizePage<BudgetSubjectVO>(await request.get('/oa/budget/subject/list', { params }));
    return { ...page, items: page.items.map(normalizeBudgetSubject) };
  },
  createBudgetSubject: (data: Partial<BudgetSubjectVO>) =>
    request.post('/oa/budget/subject', {
      ...data,
      subjectType: data.subjectType ?? data.category,
      enabled: data.status === 'INACTIVE' ? 0 : 1,
    }),
  updateBudgetSubject: (data: Partial<BudgetSubjectVO>) =>
    request.put('/oa/budget/subject', {
      ...data,
      subjectType: data.subjectType ?? data.category,
      enabled: data.status === 'INACTIVE' ? 0 : 1,
    }),
  deleteBudgetSubject: (id: number) => request.delete(`/oa/budget/subject/${id}`),

  listBudgetPlans: async (params?: Record<string, unknown>) =>
    normalizePage<BudgetPlanVO>(await request.get('/oa/budget/plan/list', { params })),
  createBudgetPlan: (data: Partial<BudgetPlanVO>) => request.post('/oa/budget/plan', data),
  updateBudgetPlan: (data: Partial<BudgetPlanVO>) => request.put('/oa/budget/plan', data),
  submitBudgetPlan: (id: number) => request.post(`/oa/budget/plan/submit/${id}`),
  listBudgetAdjustments: async (params?: Record<string, unknown>) => {
    const page = normalizePage<BudgetAdjustmentVO>(await request.get('/oa/budget/adjustment/list', { params }));
    return { ...page, items: page.items.map(normalizeBudgetAdjustment) };
  },
  createBudgetAdjustment: (data: Partial<BudgetAdjustmentVO>) => {
    const t = (data.adjustmentType ?? data.adjustType ?? 'INCREASE').toUpperCase();
    const adjustmentType = t === 'INCREASE' ? 'ADD' : t === 'DECREASE' ? 'REDUCE' : t;
    return request.post('/oa/budget/adjustment', {
      ...data,
      budgetId: data.budgetId ?? data.planId,
      adjustmentType,
      changeAmount: data.changeAmount ?? data.adjustAmount,
    });
  },
  listBudgetLedgers: async (params?: Record<string, unknown>) => {
    const query: Record<string, unknown> = { ...(params ?? {}) };
    if (query.planId && !query.budgetId) {
      query.budgetId = query.planId;
    }
    const page = normalizePage<BudgetLedgerVO>(await request.get('/oa/budget/ledger/list', { params: query }));
    return { ...page, items: page.items.map(normalizeBudgetLedger) };
  },

  listTrips: async (params?: Record<string, unknown>) => {
    const page = normalizePage<BusinessTripVO>(await request.get('/oa/business-trip/list', { params }));
    return { ...page, items: page.items.map(normalizeTrip) };
  },
  createTrip: (data: Partial<BusinessTripVO>) => request.post('/oa/business-trip', toTripBackendPayload(data)),
  updateTrip: (data: Partial<BusinessTripVO>) => request.put('/oa/business-trip', toTripBackendPayload(data)),
  deleteTrips: (ids: number[]) => request.delete(`/oa/business-trip/${ids.join(',')}`),
  submitTrip: (id: number) => request.post(`/oa/business-trip/submit/${id}`),
  cancelTrip: (id: number) => request.put(`/oa/business-trip/cancel/${id}`),

  listExpenses: async (params?: Record<string, unknown>) => {
    const page = normalizePage<ExpenseClaimVO>(await request.get('/oa/expense/claim/list', { params }));
    return { ...page, items: page.items.map(normalizeExpense) };
  },
  createExpense: (data: Partial<ExpenseClaimVO>) =>
    request.post('/oa/expense/claim', { ...data, id: data.id ?? data.claimId, description: data.description ?? data.remark ?? data.title }),
  updateExpense: (data: Partial<ExpenseClaimVO>) =>
    request.put('/oa/expense/claim', { ...data, id: data.id ?? data.claimId, description: data.description ?? data.remark ?? data.title }),
  deleteExpenses: (ids: number[]) => request.delete(`/oa/expense/claim/${ids.join(',')}`),
  submitExpense: (id: number) => request.post(`/oa/expense/claim/submit/${id}`),
  cancelExpense: (id: number) => request.put(`/oa/expense/claim/cancel/${id}`),

  listExpenseStandards: async (params?: Record<string, unknown>) => {
    const query: Record<string, unknown> = { ...(params ?? {}) };
    if (query.expenseType && !query.category) {
      query.category = query.expenseType;
      delete query.expenseType;
    }
    if (query.cityTier && !query.city) {
      query.city = query.cityTier;
      delete query.cityTier;
    }
    const page = normalizePage<ExpenseStandardVO>(
      await request.get('/oa/expense/standard/list', { params: query }),
    );
    return { ...page, items: page.items.map(normalizeExpenseStandard) };
  },
  createExpenseStandard: (data: Partial<ExpenseStandardVO>) =>
    request.post('/oa/expense/standard', toExpenseStandardBackendPayload(data)),
  updateExpenseStandard: (data: Partial<ExpenseStandardVO>) =>
    request.put('/oa/expense/standard', toExpenseStandardBackendPayload(data)),
  deleteExpenseStandard: (id: number) => request.delete(`/oa/expense/standard/${id}`),

  listPayments: async (params?: Record<string, unknown>) => {
    const page = normalizePage<PaymentRequestVO>(await request.get('/oa/payment/request/list', { params }));
    return { ...page, items: page.items.map(normalizePayment) };
  },
  createPayment: (data: Partial<PaymentRequestVO>) =>
    request.post('/oa/payment/request', { ...data, id: data.id ?? data.paymentId, reason: data.reason ?? data.remark ?? data.title }),
  updatePayment: (data: Partial<PaymentRequestVO>) =>
    request.put('/oa/payment/request', { ...data, id: data.id ?? data.paymentId, reason: data.reason ?? data.remark ?? data.title }),
  deletePayments: (ids: number[]) => request.delete(`/oa/payment/request/${ids.join(',')}`),
  submitPayment: (id: number) => request.post(`/oa/payment/request/submit/${id}`),
  confirmPaidPayment: (id: number, data?: { bankSerialNo?: string; receiptVoucherUrl?: string }) =>
    request.post(`/oa/payment/request/${id}/pay`, data ?? {}),
  cancelPayment: (id: number) => request.put(`/oa/payment/request/cancel/${id}`),

  listInvoices: async (params?: Record<string, unknown>) => {
    const query: Record<string, unknown> = { ...(params ?? {}) };
    if (query.direction && !query.invoiceDirection) {
      query.invoiceDirection = query.direction;
      delete query.direction;
    }
    const page = normalizePage<InvoiceVO>(await request.get('/oa/invoice/list', { params: query }));
    return { ...page, items: page.items.map(normalizeInvoice) };
  },
  createInvoice: (data: Partial<InvoiceVO>) =>
    request.post('/oa/invoice', toInvoiceBackendPayload(data)),
  updateInvoice: (data: Partial<InvoiceVO>) =>
    request.put('/oa/invoice', toInvoiceBackendPayload(data)),
  deleteInvoices: (ids: number[]) => request.delete(`/oa/invoice/${ids.join(',')}`),
  bindInvoice: (id: number, data: { contractId?: number; paymentId?: number }) =>
    request.put(`/oa/invoice/bind/${id}`, {
      contractId: data.contractId,
      paymentRequestId: data.paymentId,
    }),
  writeOffInvoice: (
    id: number,
    data: { amount: number; invoiceVersion?: number; remark?: string },
  ) =>
    request.post(`/oa/invoice/${id}/write-off`, {
      writeoffAmount: data.amount,
      invoiceVersion: data.invoiceVersion,
      remark: data.remark,
    }),
  voidInvoice: (id: number, reason: string) =>
    request.post(`/oa/invoice/${id}/void`, { reason }),
  verifyInvoice: (id: number, verifyCode?: string) =>
    request.post<InvoiceVO>(`/oa/invoice/${id}/verify`, { verifyCode }),
};
