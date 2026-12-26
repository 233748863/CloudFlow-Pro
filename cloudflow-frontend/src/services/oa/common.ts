import request from '@/services/http';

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
  PENDING: { label: '待审批', tone: 'info' },
  SUBMITTED: { label: '已提交', tone: 'info' },
  APPROVAL_FAILED: { label: '审批失败', tone: 'danger' },
  PLAN_APPROVING: { label: '计划审批中', tone: 'info' },
  PLAN_APPROVED: { label: '计划已通过', tone: 'success' },
  RESULT_APPROVING: { label: '结果审批中', tone: 'info' },
  RESULT_APPROVED: { label: '结果已通过', tone: 'success' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
  WITHDRAWN: { label: '已撤回', tone: 'neutral' },
  REVOKED: { label: '已撤销', tone: 'neutral' },
  PUBLISHED: { label: '已发布', tone: 'success' },
  ACTIVE: { label: '生效中', tone: 'success' },
  ENABLED: { label: '已启用', tone: 'success' },
  NORMAL: { label: '正常', tone: 'success' },
  VALID: { label: '有效', tone: 'success' },
  INACTIVE: { label: '已停用', tone: 'neutral' },
  DISABLED: { label: '已停用', tone: 'neutral' },
  SUSPENDED: { label: '已挂起', tone: 'warning' },
  ARCHIVED: { label: '已归档', tone: 'neutral' },
  SUPERSEDED: { label: '已替代', tone: 'neutral' },
  REMOVED: { label: '已移除', tone: 'neutral' },
  PLANNED: { label: '已计划', tone: 'info' },
  SCHEDULED: { label: '已排期', tone: 'info' },
  NOT_STARTED: { label: '未开始', tone: 'neutral' },
  TODO: { label: '待开始', tone: 'neutral' },
  IN_PROGRESS: { label: '进行中', tone: 'brand' },
  DOING: { label: '进行中', tone: 'brand' },
  ONGOING: { label: '进行中', tone: 'brand' },
  PROCESSING: { label: '处理中', tone: 'info' },
  HANDLING: { label: '处置中', tone: 'info' },
  COMPLETED: { label: '已完成', tone: 'success' },
  DONE: { label: '已完成', tone: 'success' },
  CONFIRMED: { label: '已确认', tone: 'success' },
  RESOLVED: { label: '已解决', tone: 'success' },
  CLOSED: { label: '已关闭', tone: 'neutral' },
  SKIPPED: { label: '已跳过', tone: 'neutral' },
  IGNORED: { label: '已忽略', tone: 'neutral' },
  NOT_REQUIRED: { label: '无需审批', tone: 'neutral' },
  NONE: { label: '无', tone: 'neutral' },
  SIGNED: { label: '已签署', tone: 'success' },
  SEALING: { label: '用印中', tone: 'info' },
  SEALED: { label: '已用印', tone: 'success' },
  EXPIRING: { label: '即将到期', tone: 'warning' },
  EXPIRED: { label: '已过期', tone: 'danger' },
  TERMINATED: { label: '已终止', tone: 'danger' },
  REGISTERED: { label: '已登记', tone: 'info' },
  REGISTERING: { label: '登记中', tone: 'info' },
  BOUND: { label: '已绑定', tone: 'brand' },
  WRITEOFF_PARTIAL: { label: '部分核销', tone: 'warning' },
  WRITEOFF_FULL: { label: '已全额核销', tone: 'success' },
  RECONCILED: { label: '已对账', tone: 'success' },
  PAID: { label: '已支付', tone: 'success' },
  RECEIVED: { label: '已收款', tone: 'success' },
  PARTIAL_RECEIVED: { label: '部分收款', tone: 'warning' },
  REVERSED: { label: '已冲销', tone: 'neutral' },
  VOID: { label: '已作废', tone: 'danger' },
  VOIDED: { label: '已作废', tone: 'danger' },
  AVAILABLE: { label: '可用', tone: 'success' },
  IDLE: { label: '闲置', tone: 'neutral' },
  IN_USE: { label: '使用中', tone: 'brand' },
  BORROWED: { label: '借出中', tone: 'warning' },
  MAINTENANCE: { label: '维护中', tone: 'warning' },
  CALIBRATING: { label: '校准中', tone: 'info' },
  OFFLINE: { label: '已下线', tone: 'neutral' },
  ON_SHELF: { label: '已上架', tone: 'success' },
  OFF_SHELF: { label: '已下架', tone: 'neutral' },
  OVERDUE: { label: '已逾期', tone: 'danger' },
  RETURNED: { label: '已归还', tone: 'success' },
  UNABLE_RETURN: { label: '无法归还', tone: 'danger' },
  ISSUED: { label: '已签发', tone: 'success' },
  SENT: { label: '已发送', tone: 'info' },
  SHIPPED: { label: '已发货', tone: 'info' },
  ARRIVED: { label: '已到场', tone: 'success' },
  APPLIED: { label: '已申请', tone: 'info' },
  APPLYING: { label: '申请中', tone: 'info' },
  RELEASED: { label: '已释放', tone: 'neutral' },
  REASSIGNED: { label: '已改派', tone: 'info' },
  SWAPPED: { label: '已调班', tone: 'info' },
  CHECKED_IN: { label: '已签到', tone: 'success' },
  NOT_CHECKED: { label: '未签到', tone: 'neutral' },
  ABSENT: { label: '缺席', tone: 'danger' },
  LATE: { label: '迟到', tone: 'warning' },
  LEAVE: { label: '请假', tone: 'info' },
  ATTEND: { label: '已出席', tone: 'success' },
  ACCEPTED: { label: '已接受', tone: 'success' },
  DECLINED: { label: '已谢绝', tone: 'danger' },
  TENTATIVE: { label: '待定', tone: 'warning' },
  OPEN: { label: '待处理', tone: 'info' },
  NEW: { label: '新建', tone: 'info' },
  FOLLOWING: { label: '跟进中', tone: 'info' },
  NEGOTIATING: { label: '洽谈中', tone: 'info' },
  QUALIFIED: { label: '已合格', tone: 'success' },
  AWARDED: { label: '已中标', tone: 'success' },
  GRADED: { label: '已评分', tone: 'success' },
  WON: { label: '已赢单', tone: 'success' },
  LOST: { label: '已输单', tone: 'danger' },
  WAITING_CUSTOMER: { label: '待客户反馈', tone: 'warning' },
  REPORTED: { label: '已上报', tone: 'info' },
  INVESTIGATING: { label: '调查中', tone: 'warning' },
  DETERMINING: { label: '认定中', tone: 'info' },
  DETERMINED: { label: '已认定', tone: 'success' },
  MEDIATING: { label: '调解中', tone: 'warning' },
  MEDIATED: { label: '已调解', tone: 'success' },
  ARBITRATING: { label: '仲裁中', tone: 'danger' },
  COMPENSATING: { label: '理赔中', tone: 'warning' },
  REHABILITATING: { label: '康复中', tone: 'info' },
  IN_REHAB: { label: '康复期', tone: 'info' },
  RECRUITING: { label: '招聘中', tone: 'info' },
  SCREENING: { label: '简历筛选', tone: 'info' },
  INTERVIEW: { label: '面试中', tone: 'brand' },
  OFFER: { label: '已发 Offer', tone: 'warning' },
  HIRED: { label: '已入职', tone: 'success' },
  IN: { label: '入库', tone: 'success' },
  OUT: { label: '出库', tone: 'warning' },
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
