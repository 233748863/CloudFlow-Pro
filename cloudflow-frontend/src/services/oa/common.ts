import request from '@/services/api/request';

export interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
  pages?: number;
}

export interface LegacyPage<T> {
  records?: T[];
  items?: T[];
  list?: T[];
  total?: number;
  current?: number;
  pageNum?: number;
  size?: number;
  pageSize?: number;
}

export function normalizePage<T>(data?: PageResult<T> | LegacyPage<T> | T[] | null): PageResult<T> {
  if (!data) {
    return { items: [], total: 0, pageNum: 1, pageSize: 20 };
  }
  if (Array.isArray(data)) {
    return { items: data, total: data.length, pageNum: 1, pageSize: data.length || 20 };
  }
  const anyData = data as LegacyPage<T>;
  const items = Array.isArray(anyData.items)
    ? anyData.items
    : Array.isArray(anyData.records)
      ? anyData.records
      : Array.isArray(anyData.list)
        ? anyData.list
        : [];
  return {
    items,
    total: Number(anyData.total ?? items.length),
    pageNum: Number(anyData.pageNum ?? anyData.current ?? 1),
    pageSize: Number(anyData.pageSize ?? anyData.size ?? 20),
  };
}

export type BadgeTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger' | 'brand';

export interface StatusMeta {
  label: string;
  tone: BadgeTone;
}

export const OA_APPROVAL_STATUS_META: Record<string, StatusMeta> = {
  DRAFT: { label: '草稿', tone: 'neutral' },
  APPROVING: { label: '审批中', tone: 'info' },
  PENDING: { label: '审批中', tone: 'info' },
  SUBMITTED: { label: '审批中', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
  PUBLISHED: { label: '已发布', tone: 'success' },
  ACTIVE: { label: '生效中', tone: 'success' },
  COMPLETED: { label: '已完成', tone: 'success' },
  IN_USE: { label: '使用中', tone: 'brand' },
  BORROWED: { label: '借出中', tone: 'warning' },
  OVERDUE: { label: '已逾期', tone: 'danger' },
  RETURNED: { label: '已归还', tone: 'success' },
  CLOSED: { label: '已关闭', tone: 'neutral' },
  VOIDED: { label: '已作废', tone: 'danger' },
};

export function getStatusMeta(status?: string | null, fallback?: Record<string, StatusMeta>): StatusMeta {
  const key = (status || '').toUpperCase();
  if (fallback && fallback[key]) {
    return fallback[key];
  }
  return OA_APPROVAL_STATUS_META[key] ?? { label: status || '-', tone: 'neutral' };
}

export function formatMoney(value?: number | string | null, currency = '¥'): string {
  if (value === null || value === undefined || value === '') {
    return `${currency}0.00`;
  }
  const num = Number(value);
  if (Number.isNaN(num)) {
    return `${currency}${value}`;
  }
  return `${currency}${num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function createOperationKey(prefix: string): string {
  const rand = Math.random().toString(36).slice(2, 10);
  return `${prefix}-${Date.now()}-${rand}`;
}

export interface RiskAlertVO {
  id: number;
  businessType?: string;
  businessId?: number;
  riskCode?: string;
  riskName?: string;
  riskLevel?: string;
  riskStatus?: string;
  riskSource?: string;
  ownerId?: number;
  ownerName?: string;
  detectedTime?: string;
  handledTime?: string;
  handlerName?: string;
  handleRemark?: string;
}

export interface RiskStatsVO {
  total?: number;
  openCount?: number;
  handlingCount?: number;
  highCount?: number;
  closedCount?: number;
}

export const oaRiskApi = {
  list: async (params?: Record<string, unknown>) =>
    normalizePage<RiskAlertVO>(await request.get('/oa/risk/list', { params })),
  stats: () => request.get<RiskStatsVO>('/oa/risk/stats'),
  createManual: (data: Partial<RiskAlertVO>) => request.post('/oa/risk/manual', data),
  updateStatus: (id: number, data: { riskStatus: string; handleRemark?: string }) =>
    request.put(`/oa/risk/${id}/status`, data),
  assign: (id: number, data: { ownerId: number; ownerName?: string; remark?: string }) =>
    request.put(`/oa/risk/${id}/assign`, data),
};
