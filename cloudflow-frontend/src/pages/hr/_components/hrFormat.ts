import type { BadgeTone } from '@/components/ui/badge';

export function formatMoney(val?: number | null): string {
  if (val == null || !Number.isFinite(Number(val))) return '—';
  return `¥${new Intl.NumberFormat('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(Number(val))}`;
}

export function formatDateText(val?: string | null): string {
  if (!val) return '—';
  return val.length > 10 ? val.slice(0, 10) : val;
}

export function formatDateTimeText(val?: string | null): string {
  if (!val) return '—';
  return val.replace('T', ' ').slice(0, 16);
}

const STATUS_MAP: Record<string, { label: string; tone: BadgeTone }> = {
  ACTIVE: { label: '在职', tone: 'success' },
  PROBATION: { label: '试用期', tone: 'info' },
  ON_LEAVE: { label: '休假中', tone: 'warning' },
  LEFT: { label: '已离职', tone: 'neutral' },
  RESIGNED: { label: '已离职', tone: 'neutral' },
  DRAFT: { label: '草稿', tone: 'neutral' },
  PENDING: { label: '待处理', tone: 'warning' },
  APPROVING: { label: '审批中', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已撤销', tone: 'neutral' },
  COMPLETED: { label: '已完成', tone: 'success' },
  CLOSED: { label: '已结案', tone: 'neutral' },
  CONFIRMED: { label: '已确认', tone: 'success' },
  LOCKED: { label: '已锁定', tone: 'purple' },
  PAID: { label: '已发放', tone: 'success' },
  CALCULATED: { label: '已核算', tone: 'info' },
  CALCULATING: { label: '核算中', tone: 'info' },
  PUBLISHED: { label: '已发布', tone: 'success' },
  RECRUITING: { label: '招聘中', tone: 'info' },
  NEW: { label: '新投递', tone: 'info' },
  SCREENING: { label: '初筛中', tone: 'info' },
  INTERVIEWING: { label: '面试中', tone: 'purple' },
  OFFERED: { label: '已发Offer', tone: 'warning' },
  HIRED: { label: '已入职', tone: 'success' },
  NORMAL: { label: '正常', tone: 'success' },
  LATE: { label: '迟到', tone: 'warning' },
  EARLY: { label: '早退', tone: 'warning' },
  ABSENT: { label: '缺勤', tone: 'danger' },
  REGISTERED: { label: '已登记', tone: 'info' },
  MEDIATING: { label: '调解中', tone: 'warning' },
  ARBITRATING: { label: '仲裁中', tone: 'danger' },
  ON_SHELF: { label: '上架中', tone: 'success' },
  OFF_SHELF: { label: '已下架', tone: 'neutral' },
  OPEN: { label: '进行中', tone: 'info' },
  IN_PROGRESS: { label: '处理中', tone: 'info' },
  ESCALATED: { label: '已升级', tone: 'danger' },
  SHIPPED: { label: '已发货', tone: 'info' },
};

export function statusMeta(status?: string | null): { label: string; tone: BadgeTone } {
  if (!status) return { label: '—', tone: 'neutral' };
  const key = status.toUpperCase();
  return STATUS_MAP[key] ?? { label: status, tone: 'neutral' };
}
