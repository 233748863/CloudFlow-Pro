import { http } from '@/services/http';
import type {
  ActionResultVO,
  AlertItemVO,
  AuditLogVO,
  BottleneckItemVO,
  DlqItemVO,
  EfficiencyVO,
  LatencySeriesVO,
  MonitorInstanceVO,
  OverviewVO,
  PageResult,
  SlaRuleVO,
} from './types';

const BASE = '/workflow/v2/monitor';

export function getMonitorOverview(days = 14): Promise<OverviewVO> {
  return http.get<OverviewVO>(`${BASE}/overview`, { params: { days }, silent: true });
}

export function getMonitorLatency(params: { processKey?: string; days?: number } = {}): Promise<LatencySeriesVO> {
  return http.get<LatencySeriesVO>(`${BASE}/latency`, { params, silent: true });
}

export function getMonitorBottlenecks(days = 30, limit = 10): Promise<BottleneckItemVO[]> {
  return http.get<BottleneckItemVO[]>(`${BASE}/bottlenecks`, { params: { days, limit }, silent: true });
}

export function listMonitorInstances(params: {
  businessModule?: string;
  processKey?: string;
  status?: string;
  startUserId?: number;
  timeoutOnly?: boolean;
  keyword?: string;
  startDateFrom?: string;
  startDateTo?: string;
  pageNum?: number;
  pageSize?: number;
} = {}): Promise<PageResult<MonitorInstanceVO>> {
  return http.get<PageResult<MonitorInstanceVO>>(`${BASE}/instances`, { params, silent: true });
}

export function interveneInstance(
  instanceId: string,
  payload: {
    action: 'PAUSE' | 'RESUME' | 'TERMINATE' | 'REASSIGN' | 'COMPLETE_TIMER' | 'RETRY_NODE';
    taskId?: string;
    nodeKey?: string;
    targetUserId?: number;
    reason: string;
  },
): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/instances/${encodeURIComponent(instanceId)}/intervene`, payload);
}

export function listMonitorAlerts(params: {
  alertCategory?: string;
  severity?: string;
  resolvedFlag?: number;
  keyword?: string;
  pageNum?: number;
  pageSize?: number;
} = {}): Promise<PageResult<AlertItemVO>> {
  return http.get<PageResult<AlertItemVO>>(`${BASE}/alerts`, { params, silent: true });
}

export function handleMonitorAlert(
  alertId: number,
  payload: {
    action: 'URGE' | 'ESCALATE' | 'REASSIGN' | 'RETRY' | 'MANUAL_CLOSE';
    targetUserId?: number;
    note?: string;
  },
): Promise<void> {
  return http.post<void>(`${BASE}/alerts/${alertId}/handle`, payload);
}

export function listMonitorDlq(params: {
  sourceType?: string;
  status?: string;
  keyword?: string;
  pageNum?: number;
  pageSize?: number;
} = {}): Promise<PageResult<DlqItemVO>> {
  return http.get<PageResult<DlqItemVO>>(`${BASE}/dlq`, { params, silent: true });
}

export function replayDlqItem(id: number): Promise<void> {
  return http.post<void>(`${BASE}/dlq/${id}/replay`);
}

export function batchReplayDlq(ids: number[]): Promise<number> {
  return http.post<number>(`${BASE}/dlq/batch-replay`, { ids });
}

export function ignoreDlqItem(id: number, note?: string): Promise<void> {
  return http.post<void>(`${BASE}/dlq/${id}/ignore`, { note });
}

export function listSlaRules(): Promise<SlaRuleVO[]> {
  return http.get<SlaRuleVO[]>(`${BASE}/sla-rules`, { silent: true });
}

export function saveSlaRules(rules: SlaRuleVO[]): Promise<SlaRuleVO[]> {
  return http.put<SlaRuleVO[]>(`${BASE}/sla-rules`, { rules });
}

export function getMonitorEfficiency(params: { processKey?: string; days?: number } = {}): Promise<EfficiencyVO> {
  return http.get<EfficiencyVO>(`${BASE}/efficiency`, { params, silent: true });
}

export function listMonitorAuditLogs(params: {
  targetType?: string;
  targetId?: string;
  operationType?: string;
  keyword?: string;
  pageNum?: number;
  pageSize?: number;
} = {}): Promise<PageResult<AuditLogVO>> {
  return http.get<PageResult<AuditLogVO>>(`${BASE}/audit-logs`, { params, silent: true });
}
