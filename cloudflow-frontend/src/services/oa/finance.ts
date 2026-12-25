import request from '@/services/api/request';
import { normalizePage } from './common';

export interface BudgetSubjectVO {
  subjectId: number;
  subjectCode: string;
  subjectName: string;
  parentId?: number;
  category?: string;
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
  planId: number;
  planName?: string;
  adjustType?: string;
  adjustAmount: number;
  reason?: string;
  status?: string;
  createTime?: string;
}

export interface BudgetLedgerVO {
  ledgerId: number;
  planId: number;
  bizType?: string;
  bizNo?: string;
  actionType?: string;
  amount?: number;
  balanceAfter?: number;
  remark?: string;
  createTime?: string;
}

export interface BusinessTripVO {
  tripId: number;
  tripNo?: string;
  applicantName?: string;
  deptName?: string;
  destination: string;
  startDate: string;
  endDate: string;
  days?: number;
  transportMode?: string;
  estimatedCost?: number;
  purpose?: string;
  status?: string;
  instanceId?: string;
}

export interface ExpenseClaimVO {
  claimId: number;
  claimNo?: string;
  title: string;
  applicantName?: string;
  deptName?: string;
  tripId?: number;
  projectId?: number;
  budgetPlanId?: number;
  totalAmount?: number;
  status?: string;
  instanceId?: string;
  remark?: string;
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
  standardCode?: string;
  standardName: string;
  expenseType?: string;
  cityTier?: string;
  positionLevel?: string;
  maxAmount: number;
  unit?: string;
  controlMode?: string;
  status?: string;
  remark?: string;
}

export interface PaymentRequestVO {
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
  paymentDate?: string;
  status?: string;
  instanceId?: string;
  remark?: string;
}

export interface InvoiceVO {
  invoiceId: number;
  invoiceNo: string;
  invoiceCode?: string;
  direction?: 'INPUT' | 'OUTPUT' | string;
  invoiceType?: string;
  counterpartyName?: string;
  amount?: number;
  taxAmount?: number;
  totalAmount?: number;
  writtenOffAmount?: number;
  invoiceDate?: string;
  contractId?: number;
  paymentId?: number;
  status?: string;
  remark?: string;
}

export const oaFinanceApi = {
  listBudgetSubjects: async (params?: Record<string, unknown>) =>
    normalizePage<BudgetSubjectVO>(await request.get('/oa/budget/subject/list', { params })),
  createBudgetSubject: (data: Partial<BudgetSubjectVO>) => request.post('/oa/budget/subject', data),
  updateBudgetSubject: (data: Partial<BudgetSubjectVO>) => request.put('/oa/budget/subject', data),
  deleteBudgetSubject: (id: number) => request.delete(`/oa/budget/subject/${id}`),

  listBudgetPlans: async (params?: Record<string, unknown>) =>
    normalizePage<BudgetPlanVO>(await request.get('/oa/budget/plan/list', { params })),
  createBudgetPlan: (data: Partial<BudgetPlanVO>) => request.post('/oa/budget/plan', data),
  updateBudgetPlan: (data: Partial<BudgetPlanVO>) => request.put('/oa/budget/plan', data),
  submitBudgetPlan: (id: number) => request.post(`/oa/budget/plan/submit/${id}`),
  listBudgetAdjustments: async (params?: Record<string, unknown>) =>
    normalizePage<BudgetAdjustmentVO>(await request.get('/oa/budget/adjustment/list', { params })),
  createBudgetAdjustment: (data: Partial<BudgetAdjustmentVO>) => request.post('/oa/budget/adjustment', data),
  listBudgetLedgers: async (params?: Record<string, unknown>) =>
    normalizePage<BudgetLedgerVO>(await request.get('/oa/budget/ledger/list', { params })),

  listTrips: async (params?: Record<string, unknown>) =>
    normalizePage<BusinessTripVO>(await request.get('/oa/business-trip/list', { params })),
  createTrip: (data: Partial<BusinessTripVO>) => request.post('/oa/business-trip', data),
  updateTrip: (data: Partial<BusinessTripVO>) => request.put('/oa/business-trip', data),
  deleteTrips: (ids: number[]) => request.delete(`/oa/business-trip/${ids.join(',')}`),
  submitTrip: (id: number) => request.post(`/oa/business-trip/submit/${id}`),
  cancelTrip: (id: number) => request.put(`/oa/business-trip/cancel/${id}`),

  listExpenses: async (params?: Record<string, unknown>) =>
    normalizePage<ExpenseClaimVO>(await request.get('/oa/expense/claim/list', { params })),
  createExpense: (data: Partial<ExpenseClaimVO>) => request.post('/oa/expense/claim', data),
  updateExpense: (data: Partial<ExpenseClaimVO>) => request.put('/oa/expense/claim', data),
  deleteExpenses: (ids: number[]) => request.delete(`/oa/expense/claim/${ids.join(',')}`),
  submitExpense: (id: number) => request.post(`/oa/expense/claim/submit/${id}`),
  cancelExpense: (id: number) => request.put(`/oa/expense/claim/cancel/${id}`),

  listExpenseStandards: async (params?: Record<string, unknown>) =>
    normalizePage<ExpenseStandardVO>(await request.get('/oa/expense/standard/list', { params })),
  createExpenseStandard: (data: Partial<ExpenseStandardVO>) => request.post('/oa/expense/standard', data),
  updateExpenseStandard: (data: Partial<ExpenseStandardVO>) => request.put('/oa/expense/standard', data),
  deleteExpenseStandard: (id: number) => request.delete(`/oa/expense/standard/${id}`),

  listPayments: async (params?: Record<string, unknown>) =>
    normalizePage<PaymentRequestVO>(await request.get('/oa/payment/request/list', { params })),
  createPayment: (data: Partial<PaymentRequestVO>) => request.post('/oa/payment/request', data),
  updatePayment: (data: Partial<PaymentRequestVO>) => request.put('/oa/payment/request', data),
  deletePayments: (ids: number[]) => request.delete(`/oa/payment/request/${ids.join(',')}`),
  submitPayment: (id: number) => request.post(`/oa/payment/request/submit/${id}`),
  cancelPayment: (id: number) => request.put(`/oa/payment/request/cancel/${id}`),

  listInvoices: async (params?: Record<string, unknown>) =>
    normalizePage<InvoiceVO>(await request.get('/oa/invoice/list', { params })),
  createInvoice: (data: Partial<InvoiceVO>) => request.post('/oa/invoice', data),
  updateInvoice: (data: Partial<InvoiceVO>) => request.put('/oa/invoice', data),
  deleteInvoices: (ids: number[]) => request.delete(`/oa/invoice/${ids.join(',')}`),
  bindInvoice: (id: number, data: { contractId?: number; paymentId?: number }) =>
    request.put(`/oa/invoice/bind/${id}`, data),
  writeOffInvoice: (id: number, data: { amount: number; remark?: string }) =>
    request.post(`/oa/invoice/${id}/write-off`, data),
  voidInvoice: (id: number, reason: string) =>
    request.post(`/oa/invoice/${id}/void`, { reason }),
};
