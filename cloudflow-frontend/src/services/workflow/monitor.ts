import request from '@/services/api/request';
import type { PageResultData } from './definitions';

export interface MonitorOverviewData {
  todayStarted: number;
  todayCompleted: number;
  todayTimeout: number;
  todayAnomaly: number;
  runningCount: number;
  pendingTaskCount: number;
  warningAlertCount: number;
  criticalAlertCount: number;
  unresolvedAnomalyCount: number;
  avgCompletionTimeMs?: number;
  successRate?: number;
}

export interface ProcessTrendPoint {
  date: string;
  started: number;
  completed: number;
  running: number;
  timeout: number;
  anomaly: number;
}

export interface ProcessMonitorItem {
  id: number;
  instanceId: string;
  processDefId?: string;
  processDefKey?: string;
  processDefName?: string;
  businessKey?: string;
  status: string;
  startTime?: string;
  endTime?: string;
  duration?: number;
  nodeCount?: number;
  taskCount?: number;
  startUserId?: number;
  startUserName?: string;
  errorMessage?: string;
}

export interface TimeoutAlertItem {
  id: number;
  alertType?: string;
  targetId: string;
  targetName?: string;
  timeoutLevel?: string;
  timeoutDuration?: number;
  threshold?: number;
  assigneeId?: number;
  assigneeName?: string;
  alertTime?: string;
  escalated?: string;
  escalatedToName?: string;
  resolved?: string;
  resolveNote?: string;
}

export interface AnomalyAlertItem {
  id: number;
  instanceId: string;
  taskId?: string;
  processDefKey?: string;
  processName?: string;
  nodeKey?: string;
  nodeName?: string;
  anomalyType?: string;
  severity?: string;
  errorMessage?: string;
  resolved?: string;
  resolveNote?: string;
  alertTime?: string;
}

export interface ReconcileAlertItem {
  id: number;
  bizModule?: string;
  bizId?: number;
  wfInstanceId: string;
  bizStatus?: string;
  wfStatus?: string;
  detectedAt?: string;
  resolvedAt?: string;
}

export interface PerformanceStatItem {
  id?: number;
  statDate?: string;
  processDefKey: string;
  processDefName?: string;
  totalCount: number;
  completedCount: number;
  failedCount: number;
  timeoutCount: number;
  anomalyCount: number;
  avgDuration?: number;
  minDuration?: number;
  maxDuration?: number;
}

export interface WorkflowHealthData {
  status: string;
  timestamp?: number;
  zombieInstances?: number;
  database?: { status: string; instanceCount?: number; error?: string };
  redis?: { status: string; error?: string };
  distributedLock?: { status: string; error?: string };
  engine?: { status: string; runningInstances?: number; pendingTasks?: number; error?: string };
}

export function getMonitorOverview(): Promise<MonitorOverviewData> {
  return request.get<MonitorOverviewData>('/workflow/monitor/overview', { silent: true });
}

export function getMonitorTrend(days = 14): Promise<ProcessTrendPoint[]> {
  return request.get<ProcessTrendPoint[]>('/workflow/monitor/trend', {
    params: { days },
    silent: true,
  });
}

export function listProcessMonitors(params?: {
  pageNum?: number;
  pageSize?: number;
  status?: string;
  processDefKey?: string;
  keyword?: string;
}): Promise<PageResultData<ProcessMonitorItem>> {
  return request.get<PageResultData<ProcessMonitorItem>>('/workflow/monitor/process/list', {
    params,
    silent: true,
  });
}

export function listTimeoutAlerts(params?: {
  pageNum?: number;
  pageSize?: number;
  resolved?: string;
  timeoutLevel?: string;
}): Promise<PageResultData<TimeoutAlertItem>> {
  return request.get<PageResultData<TimeoutAlertItem>>('/workflow/monitor/timeout/list', {
    params,
    silent: true,
  });
}

export function resolveTimeoutAlert(alertId: number, note?: string): Promise<TimeoutAlertItem> {
  return request.post<TimeoutAlertItem>(`/workflow/monitor/timeout/${alertId}/resolve`, {
    resolveNote: note || '管理员已确认处理',
  });
}

export function handleTimeoutAlert(alertId: number, action: string): Promise<unknown> {
  return request.post(`/workflow/monitor/timeout/${alertId}/handle`, { action });
}

export function listAnomalyAlerts(params?: {
  pageNum?: number;
  pageSize?: number;
  resolved?: string;
}): Promise<PageResultData<AnomalyAlertItem>> {
  return request.get<PageResultData<AnomalyAlertItem>>('/workflow/monitor/anomaly/list', {
    params,
    silent: true,
  });
}

export function resolveAnomalyAlert(alertId: number, note?: string): Promise<void> {
  return request.post<void>(`/workflow/monitor/anomaly/${alertId}/resolve`, {
    resolveNote: note || '已人工排查处理',
  });
}

export function listReconcileAlerts(params?: {
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResultData<ReconcileAlertItem>> {
  return request.get<PageResultData<ReconcileAlertItem>>('/workflow/monitor/reconcile/list', {
    params,
    silent: true,
  });
}

export function resolveReconcileAlert(alertId: number): Promise<ReconcileAlertItem> {
  return request.post<ReconcileAlertItem>(`/workflow/monitor/reconcile/${alertId}/resolve`);
}

export function listPerformanceStats(params?: {
  startDate?: string;
  endDate?: string;
  processDefKey?: string;
}): Promise<PerformanceStatItem[]> {
  return request.get<PerformanceStatItem[]>('/workflow/monitor/performance/stats', {
    params,
    silent: true,
  });
}

export function getWorkflowHealth(): Promise<WorkflowHealthData> {
  return request.get<WorkflowHealthData>('/workflow/wf/health', { silent: true });
}

export function pauseProcessInstance(instanceId: string): Promise<void> {
  return request.post<void>('/workflow/wf/pause', { instanceId });
}

export function resumeProcessInstance(instanceId: string): Promise<void> {
  return request.post<void>('/workflow/wf/resume', { instanceId });
}
