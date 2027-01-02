import request from '@/services/http';

export interface FinAccountVO {
  accountId: number;
  accountCode: string;
  accountName: string;
  accountType: 'ASSET' | 'LIABILITY' | 'EQUITY' | 'REVENUE' | 'EXPENSE' | string;
  balanceDirection: 'DEBIT' | 'CREDIT' | string;
  parentCode?: string;
  levelNo?: number;
  auxiliaryType?: string;
  isLeaf: boolean;
  status: string;
}

export interface FinVoucherLineVO {
  lineId?: number;
  lineNo?: number;
  accountCode: string;
  accountName?: string;
  summary: string;
  debitAmount: number;
  creditAmount: number;
  auxType?: string;
  auxId?: number;
  auxName?: string;
}

export interface FinVoucherVO {
  voucherId: number;
  voucherNo: string;
  periodMonth: string;
  voucherDate: string;
  voucherWord: string;
  summary: string;
  sourceType: string;
  sourceId?: number;
  sourceNo?: string;
  totalDebit: number;
  totalCredit: number;
  status: 'DRAFT' | 'POSTED' | 'REVERSED' | string;
  postedBy?: string;
  postedTime?: string;
  reversedVoucherId?: number;
  lines: FinVoucherLineVO[];
}

export interface TrialBalanceItemVO {
  accountCode: string;
  accountName: string;
  accountType: string;
  balanceDirection: string;
  periodDebit: number;
  periodCredit: number;
  endingBalance: number;
}

export interface TrialBalanceVO {
  periodMonth: string;
  totalDebit: number;
  totalCredit: number;
  balanced: boolean;
  items: TrialBalanceItemVO[];
}

export interface FinApVO {
  apId: number;
  apNo: string;
  supplierId?: number;
  supplierName: string;
  sourceType: string;
  sourceId?: number;
  sourceNo?: string;
  billDate: string;
  dueDate: string;
  totalAmount: number;
  paidAmount: number;
  unpaidAmount: number;
  currency: string;
  status: 'OPEN' | 'PARTIAL' | 'PAID' | 'VOID' | string;
  overdueDays: number;
  remark?: string;
}

export interface ApAgingSummaryVO {
  totalUnpaid: number;
  notDue: number;
  days1To30: number;
  days31To60: number;
  days61To90: number;
  over90Days: number;
  openCount: number;
}

export interface FinBankStatementVO {
  statementId: number;
  bankAccountNo: string;
  bankName?: string;
  txDate: string;
  serialNo: string;
  direction: 'IN' | 'OUT' | string;
  amount: number;
  counterpartyName?: string;
  counterpartyAccount?: string;
  purpose?: string;
  matchStatus: 'UNMATCHED' | 'MATCHED' | 'IGNORED' | string;
  matchedBizType?: string;
  matchedBizId?: number;
  matchedBizNo?: string;
  matchedVoucherId?: number;
  matchedBy?: string;
  matchedTime?: string;
}

export const oaAccountingApi = {
  listAccounts: (accountType?: string) =>
    request.get<FinAccountVO[]>('/oa/finance/accounting/accounts', { params: { accountType } }),
  saveAccount: (data: {
    accountCode: string;
    accountName: string;
    accountType: string;
    balanceDirection?: string;
    parentCode?: string;
    auxiliaryType?: string;
  }) => request.post<FinAccountVO>('/oa/finance/accounting/accounts', data),

  listVouchers: (params?: { periodMonth?: string; status?: string; sourceType?: string }) =>
    request.get<FinVoucherVO[]>('/oa/finance/accounting/vouchers', { params }),
  createVoucher: (data: {
    voucherDate?: string;
    voucherWord?: string;
    summary: string;
    autoPost?: boolean;
    lines: Array<{ accountCode: string; summary?: string; debitAmount: number; creditAmount: number; auxName?: string }>;
  }) => request.post<FinVoucherVO>('/oa/finance/accounting/vouchers', data),
  postVoucher: (id: number) => request.post<void>(`/oa/finance/accounting/vouchers/${id}/post`, {}),
  reverseVoucher: (id: number, reason?: string) =>
    request.post<FinVoucherVO>(`/oa/finance/accounting/vouchers/${id}/reverse`, { reason }),
  getTrialBalance: (periodMonth?: string) =>
    request.get<TrialBalanceVO>('/oa/finance/accounting/trial-balance', { params: { periodMonth } }),

  listAp: (params?: { status?: string; supplierName?: string }) =>
    request.get<FinApVO[]>('/oa/finance/accounting/ap', { params }),
  createAp: (data: {
    supplierName: string;
    sourceNo?: string;
    billDate?: string;
    dueDate?: string;
    totalAmount: number;
    remark?: string;
  }) => request.post<FinApVO>('/oa/finance/accounting/ap', data),
  settleAp: (id: number, payAmount: number, remark?: string) =>
    request.post<FinApVO>(`/oa/finance/accounting/ap/${id}/settle`, { payAmount, remark }),
  getApAging: () => request.get<ApAgingSummaryVO>('/oa/finance/accounting/ap/aging'),

  listBankStatements: (params?: { matchStatus?: string; direction?: string }) =>
    request.get<FinBankStatementVO[]>('/oa/finance/accounting/bank-statements', { params }),
  importBankStatements: (rows: Array<{
    bankAccountNo: string;
    bankName?: string;
    txDate?: string;
    serialNo: string;
    direction: 'IN' | 'OUT';
    amount: number;
    counterpartyName?: string;
    purpose?: string;
  }>) => request.post<{ importedCount: number; skippedDuplicates: number }>('/oa/finance/accounting/bank-statements/import', rows),
  autoMatchStatements: () =>
    request.post<{ matchedCount: number; remainingUnmatched: number }>('/oa/finance/accounting/bank-statements/auto-match', {}),
  claimStatement: (id: number, data: { bizType: string; bizNo?: string; generateVoucher?: boolean; accountCode?: string }) =>
    request.post<FinBankStatementVO>(`/oa/finance/accounting/bank-statements/${id}/claim`, data),
};
