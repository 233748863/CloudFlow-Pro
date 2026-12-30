import type { BadgeTone } from '@/components/ui/badge';

export function formatMoney(val?: number | string | null): string {
  if (val == null || val === '' || !Number.isFinite(Number(val))) return '—';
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
  ENABLED: { label: '已启用', tone: 'success' },
  DISABLED: { label: '已停用', tone: 'neutral' },
  INACTIVE: { label: '已停用', tone: 'neutral' },
  PROBATION: { label: '试用期', tone: 'info' },
  ON_LEAVE: { label: '休假中', tone: 'warning' },
  LEFT: { label: '已离职', tone: 'neutral' },
  RESIGNED: { label: '已离职', tone: 'neutral' },
  DRAFT: { label: '草稿', tone: 'neutral' },
  PLANNED: { label: '筹备中', tone: 'info' },
  PENDING: { label: '待处理', tone: 'warning' },
  PENDING_SIGN: { label: '待签署', tone: 'warning' },
  SUBMITTED: { label: '已提交', tone: 'info' },
  ACCEPTED: { label: '已受理', tone: 'info' },
  INVESTIGATING: { label: '调查中', tone: 'warning' },
  RESOLVED: { label: '已解决', tone: 'success' },
  WITHDRAWN: { label: '已撤回', tone: 'neutral' },
  APPROVING: { label: '审批中', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  ISSUED: { label: '已签发', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
  CANCELED: { label: '已取消', tone: 'neutral' },
  COMPLETED: { label: '已完成', tone: 'success' },
  CLOSED: { label: '已结案', tone: 'neutral' },
  CONFIRMED: { label: '已确认', tone: 'success' },
  LOCKED: { label: '已锁定', tone: 'purple' },
  PAID: { label: '已发放', tone: 'success' },
  COLLECTED: { label: '已追回', tone: 'success' },
  WAIVED: { label: '已豁免', tone: 'neutral' },
  CALCULATED: { label: '已核算', tone: 'info' },
  CALCULATING: { label: '核算中', tone: 'info' },
  PUBLISHED: { label: '已发布', tone: 'success' },
  ARCHIVED: { label: '已归档', tone: 'neutral' },
  ONLINE: { label: '已上线', tone: 'success' },
  OFFLINE: { label: '已下线', tone: 'neutral' },
  REGISTERING: { label: '报名中', tone: 'info' },
  ENROLLING: { label: '报名中', tone: 'info' },
  ONGOING: { label: '进行中', tone: 'info' },
  SCORING: { label: '评分中', tone: 'info' },
  CALIBRATING: { label: '校准中', tone: 'purple' },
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
  IN_PROGRESS: { label: '进行中', tone: 'info' },
  ESCALATED: { label: '已升级', tone: 'danger' },
  SHIPPED: { label: '已发货', tone: 'info' },
};

export function statusMeta(
  status?: string | null,
  overrides?: Record<string, { label: string; tone: BadgeTone }>,
): { label: string; tone: BadgeTone } {
  if (!status) return { label: '—', tone: 'neutral' };
  const key = status.toUpperCase();
  if (overrides && overrides[key]) return overrides[key];
  return STATUS_MAP[key] ?? { label: status, tone: 'neutral' };
}

const RELATIONSHIP_LABELS: Record<string, string> = {
  SPOUSE: '配偶',
  WIFE: '配偶',
  HUSBAND: '配偶',
  CHILD: '子女',
  CHILDREN: '子女',
  SON: '儿子',
  DAUGHTER: '女儿',
  PARENT: '父母',
  PARENTS: '父母',
  FATHER: '父亲',
  MOTHER: '母亲',
  SIBLING: '兄弟姐妹',
  BROTHER: '兄弟',
  SISTER: '姐妹',
  FRIEND: '朋友',
  COLLEAGUE: '同事',
  RELATIVE: '亲属',
  OTHER: '其他',
};

const DOCUMENT_TYPE_LABELS: Record<string, string> = {
  ID_CARD: '身份证',
  PASSPORT: '护照',
  DEGREE: '学历/学位证',
  CERT: '职业资格证',
  WORK_PERMIT: '工作许可',
  RESIDENCE_PERMIT: '居住证',
  DRIVER_LICENSE: '驾驶证',
  SOCIAL_SECURITY: '社保卡',
  OTHER: '其他证件',
};

const CONTRACT_TYPE_LABELS: Record<string, string> = {
  FIXED_TERM: '固定期限',
  OPEN_ENDED: '无固定期限',
  INTERNSHIP: '实习协议',
  LABOR: '劳务合同',
  PART_TIME: '非全日制',
  PROJECT: '任务期限',
};

const CERTIFICATE_TYPE_LABELS: Record<string, string> = {
  EMPLOYMENT: '在职证明',
  INCOME: '收入证明',
  RESIGNATION: '离职证明',
};

const TAX_DEDUCTION_LABELS: Record<string, string> = {
  CHILD_EDUCATION: '子女教育',
  HOUSING_RENT: '住房租金',
  HOUSING_LOAN: '住房贷款利息',
  ELDERLY_CARE: '赡养老人',
  INFANT_CARE: '3岁以下婴幼儿照护',
  CONTINUING_EDUCATION: '继续教育',
  SERIOUS_ILLNESS: '大病医疗',
};

function mapEnumLabel(map: Record<string, string>, val?: string | null): string {
  if (!val || !val.trim()) return '—';
  const trimmed = val.trim();
  return map[trimmed.toUpperCase()] ?? trimmed;
}

export function formatRelationshipLabel(val?: string | null): string {
  return mapEnumLabel(RELATIONSHIP_LABELS, val);
}

export function formatDocumentTypeLabel(val?: string | null): string {
  return mapEnumLabel(DOCUMENT_TYPE_LABELS, val);
}

export function formatContractTypeLabel(val?: string | null): string {
  return mapEnumLabel(CONTRACT_TYPE_LABELS, val);
}

export function formatCertificateTypeLabel(val?: string | null): string {
  return mapEnumLabel(CERTIFICATE_TYPE_LABELS, val);
}

export function formatTaxDeductionTypeLabel(val?: string | null): string {
  return mapEnumLabel(TAX_DEDUCTION_LABELS, val);
}

const CYCLE_TYPE_LABELS: Record<string, string> = {
  MONTHLY: '月度',
  MONTH: '月度',
  QUARTERLY: '季度',
  QUARTER: '季度',
  Q1: '第一季度',
  Q2: '第二季度',
  Q3: '第三季度',
  Q4: '第四季度',
  H1: '上半年',
  H2: '下半年',
  HALF_YEARLY: '半年度',
  SEMI_ANNUAL: '半年度',
  YEARLY: '年度',
  ANNUAL: '年度',
  YEAR: '年度',
};

const TRAINING_MODE_LABELS: Record<string, string> = {
  ONLINE: '线上课程',
  OFFLINE: '线下集中',
  BLENDED: '混合式',
  HYBRID: '混合式',
  LIVE: '线上直播',
  SELF_PACED: '自主学习',
};

const TALENT_POOL_TYPE_LABELS: Record<string, string> = {
  CORE: '核心骨干池',
  HIPO: '高潜人才池',
  HIGH_POTENTIAL: '高潜人才池',
  CRITICAL_SKILL: '关键技能池',
  EXTERNAL_BENCH: '外部对标池',
  SUCCESSOR: '继任者池',
  MANAGEMENT: '管理后备池',
  EXPERT: '专家人才池',
};

const RISK_LEVEL_META: Record<string, { label: string; tone: BadgeTone }> = {
  LOW: { label: '低风险', tone: 'success' },
  MID: { label: '中风险', tone: 'warning' },
  MEDIUM: { label: '中风险', tone: 'warning' },
  HIGH: { label: '高风险', tone: 'danger' },
  CRITICAL: { label: '极高风险', tone: 'danger' },
};

export function formatCycleTypeLabel(val?: string | null): string {
  return mapEnumLabel(CYCLE_TYPE_LABELS, val);
}

export function formatTrainingModeLabel(val?: string | null): string {
  return mapEnumLabel(TRAINING_MODE_LABELS, val);
}

export function formatTalentPoolTypeLabel(val?: string | null): string {
  return mapEnumLabel(TALENT_POOL_TYPE_LABELS, val);
}

export function riskLevelMeta(val?: string | null): { label: string; tone: BadgeTone } {
  if (!val || !val.trim()) return { label: '—', tone: 'neutral' };
  const key = val.trim().toUpperCase();
  return RISK_LEVEL_META[key] ?? { label: val.trim(), tone: 'neutral' };
}
