export interface StatusBadgeStyle {
  label: string;
  className: string;
}

export const INSTANCE_STATUS_MAP: Record<string, StatusBadgeStyle> = {
  RUNNING: { label: '审批中', className: 'bg-blue-500/12 text-blue-700 dark:text-blue-400' },
  PAUSED: { label: '已挂起', className: 'bg-amber-500/12 text-amber-700 dark:text-amber-400' },
  PASSED: { label: '已通过', className: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-400' },
  APPROVED: { label: '已通过', className: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-400' },
  AUTO_PASSED: { label: '自动通过', className: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-400' },
  AUTO_APPROVED: { label: '自动通过', className: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-400' },
  REJECTED: { label: '已驳回', className: 'bg-red-500/12 text-red-700 dark:text-red-400' },
  WITHDRAWN: { label: '已撤回', className: 'bg-muted text-muted-foreground' },
  TERMINATED: { label: '已终止', className: 'bg-red-500/12 text-red-700 dark:text-red-400' },
  INVALIDATED: { label: '已作废', className: 'bg-muted text-muted-foreground' },
  CANCELLED: { label: '已取消', className: 'bg-muted text-muted-foreground' },
  DRAFT: { label: '草稿', className: 'bg-muted text-muted-foreground' },
  PENDING: { label: '待提交', className: 'bg-muted text-muted-foreground' },
  IN_PROGRESS: { label: '审批中', className: 'bg-blue-500/12 text-blue-700 dark:text-blue-400' },
};

export const PRIORITY_MAP: Record<string, StatusBadgeStyle> = {
  URGENT: { label: '特急', className: 'bg-red-500/15 text-red-700 dark:text-red-400' },
  HIGH: { label: '紧急', className: 'bg-amber-500/15 text-amber-700 dark:text-amber-400' },
  NORMAL: { label: '普通', className: 'bg-muted text-muted-foreground' },
};

export const BUSINESS_MODULE_LABELS: Record<string, string> = {
  OA: '协同办公 OA',
  HR: '人力资源 HR',
  CRM: '客户经营 CRM',
  AUTH: '系统认证',
  WORKFLOW: '通用流程',
};

export const REJECT_STRATEGY_LABELS: Record<string, { label: string; desc: string }> = {
  TO_INITIATOR: { label: '退回发起人修改', desc: '流程退回至发起节点，发起人修改后按新数据重走审批' },
  TO_PREVIOUS_NODE: { label: '退回上一节点', desc: '退回至最近经过的上一个审批节点重新审核' },
  TO_SPECIFIED_NODE: { label: '退回指定历史节点', desc: '选择一个已经过节点退回重审' },
  RETURN_TO_CURRENT: { label: '退回重审直返当前节点', desc: '发起人修改后直返当前节点（路由字段变化自动重算分支）' },
  TERMINATE: { label: '驳回并直接终止', desc: '直接结束审批并向业务侧回写驳回终态，不可继续流转' },
};

export function getInstanceStatusMeta(status?: string | null): StatusBadgeStyle {
  if (!status) return { label: '未发起', className: 'bg-muted text-muted-foreground' };
  const key = status.toUpperCase();
  return INSTANCE_STATUS_MAP[key] ?? { label: status, className: 'bg-muted text-muted-foreground' };
}

export function getPriorityMeta(priority?: string | null): StatusBadgeStyle {
  const key = (priority ?? 'NORMAL').toUpperCase();
  return PRIORITY_MAP[key] ?? PRIORITY_MAP.NORMAL;
}

export function formatDurationMs(ms?: number | null): string {
  if (ms === undefined || ms === null || !Number.isFinite(ms) || ms <= 0) return '-';
  const sec = Math.floor(ms / 1000);
  if (sec < 60) return `${sec}秒`;
  const min = Math.floor(sec / 60);
  if (min < 60) return `${min}分钟`;
  const hr = Math.floor(min / 60);
  const remMin = min % 60;
  if (hr < 24) return remMin > 0 ? `${hr}小时${remMin}分` : `${hr}小时`;
  const day = Math.floor(hr / 24);
  const remHr = hr % 24;
  return remHr > 0 ? `${day}天${remHr}小时` : `${day}天`;
}

export function formatStayMinutes(minutes?: number | null): string {
  if (minutes === undefined || minutes === null || minutes < 0) return '-';
  if (minutes < 60) return `${minutes}分`;
  const hr = Math.floor(minutes / 60);
  const rem = minutes % 60;
  if (hr < 24) return rem > 0 ? `${hr}时${rem}分` : `${hr}小时`;
  return `${Math.floor(hr / 24)}天${hr % 24}时`;
}

export function numberToChineseCurrency(input: number | string | null | undefined): string {
  if (input === null || input === undefined || input === '') return '';
  const num = typeof input === 'number' ? input : Number(String(input).replace(/,/g, ''));
  if (!Number.isFinite(num)) return '';
  if (num === 0) return '零元整';
  const negative = num < 0;
  const abs = Math.abs(num);
  if (abs >= 1e12) return '金额过大';

  const digits = ['零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖'];
  const radices = ['', '拾', '佰', '仟'];
  const bigRadices = ['', '万', '亿'];
  const fixed = abs.toFixed(2);
  const [intPart, decPart] = fixed.split('.');

  let result = '';
  if (Number(intPart) > 0) {
    let zeroCount = 0;
    const len = intPart.length;
    for (let i = 0; i < len; i++) {
      const n = Number(intPart[i]);
      const p = len - 1 - i;
      const q = Math.floor(p / 4);
      const r = p % 4;
      if (n === 0) {
        zeroCount++;
      } else {
        if (zeroCount > 0) result += '零';
        zeroCount = 0;
        result += digits[n] + radices[r];
      }
      if (r === 0 && zeroCount < 4) {
        result += bigRadices[q];
      }
    }
    result += '元';
  }

  const jiao = Number(decPart[0]);
  const fen = Number(decPart[1]);
  if (jiao === 0 && fen === 0) {
    result += '整';
  } else {
    if (jiao > 0) result += `${digits[jiao]}角`;
    else if (result) result += '零';
    if (fen > 0) result += `${digits[fen]}分`;
  }
  return negative ? `负${result}` : result;
}
