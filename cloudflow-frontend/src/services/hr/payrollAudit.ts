import { http } from '@/services/http';

export type PayrollVarianceAuditStatus = 'BLOCKED' | 'PENDING_CONFIRM' | 'PASSED';
export type PayrollVarianceSeverity = 'BLOCKER' | 'WARNING' | 'INFO';
export type PayrollVarianceChangeCategory =
  | 'BLOCKER'
  | 'NEW_HIRE'
  | 'OFFBOARD'
  | 'SPIKE'
  | 'DROP'
  | 'NORMAL';
export type PayrollAttributionDirection = 'INCREASE' | 'DECREASE' | 'NEUTRAL';

export interface PayrollAttributionLineVO {
  itemKey: string;
  itemName: string;
  direction: PayrollAttributionDirection;
  prevAmount: number;
  currAmount: number;
  netImpact: number;
  formulaNote?: string;
}

export interface PayrollVarianceItemVO {
  itemId: number;
  auditId: number;
  batchId: number;
  employeeId: number;
  employeeName: string;
  deptName?: string;
  salarySlipId?: number | null;
  prevSalarySlipId?: number | null;
  changeCategory: PayrollVarianceChangeCategory;
  severity: PayrollVarianceSeverity;
  reasonSummary: string;
  prevGross: number;
  currGross: number;
  grossDelta: number;
  prevTax: number;
  currTax: number;
  taxDelta: number;
  prevNet: number;
  currNet: number;
  netDelta: number;
  netDeltaPct: number;
  attributions: PayrollAttributionLineVO[];
  attributionSum: number;
  balanced: boolean;
  confirmed: boolean;
  confirmRemark?: string | null;
  confirmedBy?: string | null;
  confirmedTime?: string | null;
}

export interface PayrollVarianceAuditVO {
  auditId: number;
  batchId: number;
  batchNo?: string | null;
  batchStatus?: string | null;
  baselineBatchId?: number | null;
  baselineBatchNo?: string | null;
  warnPctThreshold: number;
  warnAbsThreshold: number;
  blockerCount: number;
  warningCount: number;
  confirmedWarningCount: number;
  unconfirmedWarningCount: number;
  infoCount: number;
  totalEmployeeCount: number;
  prevTotalGross: number;
  currTotalGross: number;
  totalGrossDelta: number;
  prevTotalNet: number;
  currTotalNet: number;
  totalNetDelta: number;
  totalNetDeltaPct: number;
  auditStatus: PayrollVarianceAuditStatus;
  canSubmit: boolean;
  auditedTime?: string | null;
  items: PayrollVarianceItemVO[];
}

export interface PayrollVarianceAuditQuery {
  severity?: PayrollVarianceSeverity;
  unconfirmedOnly?: boolean;
}

export interface PayrollVarianceRegeneratePayload {
  warnPctThreshold?: number;
  warnAbsThreshold?: number;
}

export interface PayrollVarianceConfirmPayload {
  remark: string;
}

export interface PayrollVarianceBatchConfirmPayload {
  itemIds: number[];
  remark: string;
}

export const hrPayrollAuditApi = {
  getAudit: (batchId: number, params?: PayrollVarianceAuditQuery) =>
    http.get<PayrollVarianceAuditVO>(
      `/hr/compensation/payroll/batches/${batchId}/variance-audit`,
      { params },
    ),

  regenerate: (batchId: number, data?: PayrollVarianceRegeneratePayload) =>
    http.post<PayrollVarianceAuditVO>(
      `/hr/compensation/payroll/batches/${batchId}/variance-audit/regenerate`,
      data ?? {},
    ),

  confirmItem: (batchId: number, itemId: number, data: PayrollVarianceConfirmPayload) =>
    http.post<PayrollVarianceAuditVO>(
      `/hr/compensation/payroll/batches/${batchId}/variance-audit/items/${itemId}/confirm`,
      data,
    ),

  batchConfirm: (batchId: number, data: PayrollVarianceBatchConfirmPayload) =>
    http.post<PayrollVarianceAuditVO>(
      `/hr/compensation/payroll/batches/${batchId}/variance-audit/items/batch-confirm`,
      data,
    ),
};
