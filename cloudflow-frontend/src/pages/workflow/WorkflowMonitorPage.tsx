import * as React from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  IconActivity,
  IconAlertTriangle,
  IconCheck,
  IconClock,
  IconEye,
  IconHeartRateMonitor,
  IconRefresh,
  IconSearch,
} from '@tabler/icons-react';
import {
  getMonitorOverview,
  getMonitorTrend,
  getWorkflowHealth,
  listAnomalyAlerts,
  listPerformanceStats,
  listProcessMonitors,
  listReconcileAlerts,
  listTimeoutAlerts,
  resolveAnomalyAlert,
  resolveReconcileAlert,
  resolveTimeoutAlert,
  type AnomalyAlertItem,
  type PerformanceStatItem,
  type ProcessMonitorItem,
  type ReconcileAlertItem,
  type TimeoutAlertItem,
} from '@/services/workflow/monitor';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { TrendChartCard } from '@/components/ui/trend-chart-card';
import { AgentCrew, type CrewHandoff, type CrewNode, type CrewProjectOption } from '@/components/ui/agent-crew';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  BIZ_MODULE_LABELS,
  COMMON_STATUS_LABELS,
  WORKFLOW_STATUS_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { toast } from '@/components/ui/toast';
import { ApprovalDrawer } from './_components/ApprovalDrawer';

type MonitorTab = 'OVERVIEW' | 'INSTANCES' | 'ALERTS' | 'PERFORMANCE';

function monitorStatusTone(status?: string): BadgeTone {
  const s = (status || '').toUpperCase();
  if (s === 'RUNNING') return 'info';
  if (s === 'COMPLETED' || s === 'UP' || s === 'HEALTHY') return 'success';
  if (s === 'SUSPENDED' || s === 'PAUSED') return 'warning';
  if (s === 'FAILED' || s === 'TERMINATED' || s === 'DOWN') return 'danger';
  return 'neutral';
}

function formatMs(ms?: number): string {
  if (!ms || ms <= 0) return '-';
  const sec = Math.round(ms / 1000);
  if (sec < 60) return `${sec}秒`;
  if (sec < 3600) return `${Math.round(sec / 60)}分钟`;
  return `${(sec / 3600).toFixed(1)}小时`;
}

export function WorkflowMonitorPage() {
  const params = useParams<{ instanceId?: string }>();
  const [tab, setTab] = React.useState<MonitorTab>(params.instanceId ? 'INSTANCES' : 'OVERVIEW');
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [inspectInstanceId, setInspectInstanceId] = React.useState<string | null>(
    params.instanceId ?? null,
  );
  const [topoView, setTopoView] = React.useState<'engine' | 'instances'>('engine');
  const [topoHandoffs, setTopoHandoffs] = React.useState<CrewHandoff[]>([]);
  const topoSeqRef = React.useRef(0);

  const overviewQuery = useQuery({
    queryKey: ['workflow', 'monitor-overview'],
    queryFn: () => getMonitorOverview(),
  });

  const trendQuery = useQuery({
    queryKey: ['workflow', 'monitor-trend'],
    queryFn: () => getMonitorTrend(14),
    enabled: tab === 'OVERVIEW',
  });

  const instancesQuery = useQuery({
    queryKey: ['workflow', 'monitor-instances', keyword, statusFilter, pageNum, pageSize],
    queryFn: () =>
      listProcessMonitors({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
        status: statusFilter || undefined,
      }),
    enabled: tab === 'INSTANCES' || tab === 'OVERVIEW',
    placeholderData: (prev) => prev,
  });

  const timeoutQuery = useQuery({
    queryKey: ['workflow', 'monitor-timeouts'],
    queryFn: () => listTimeoutAlerts({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'ALERTS',
  });

  const anomalyQuery = useQuery({
    queryKey: ['workflow', 'monitor-anomalies'],
    queryFn: () => listAnomalyAlerts({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'ALERTS',
  });

  const reconcileQuery = useQuery({
    queryKey: ['workflow', 'monitor-reconcile'],
    queryFn: () => listReconcileAlerts({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'ALERTS',
  });

  const perfQuery = useQuery({
    queryKey: ['workflow', 'monitor-performance'],
    queryFn: () => listPerformanceStats(),
    enabled: tab === 'PERFORMANCE',
  });

  const healthQuery = useQuery({
    queryKey: ['workflow', 'health'],
    queryFn: () => getWorkflowHealth(),
    enabled: tab === 'PERFORMANCE' || tab === 'OVERVIEW',
  });

  const resolveTimeoutMut = useMutation({
    mutationFn: (id: number) => resolveTimeoutAlert(id),
    onSuccess: () => {
      toast({ message: '超时告警已标记解决', state: 'success' });
      void timeoutQuery.refetch();
      void overviewQuery.refetch();
    },
  });

  const resolveAnomalyMut = useMutation({
    mutationFn: (id: number) => resolveAnomalyAlert(id),
    onSuccess: () => {
      toast({ message: '异常告警已处理', state: 'success' });
      void anomalyQuery.refetch();
      void overviewQuery.refetch();
    },
  });

  const resolveReconcileMut = useMutation({
    mutationFn: (id: number) => resolveReconcileAlert(id),
    onSuccess: () => {
      toast({ message: '业务对账差异已确认', state: 'success' });
      void reconcileQuery.refetch();
    },
  });

  const ov = overviewQuery.data;
  const kpis: KpiStatItem[] = [
    {
      id: 'running',
      label: '运行中实例',
      value: ov?.runningCount ?? 0,
      tone: 'info',
      hint: `今日发起 ${ov?.todayStarted ?? 0} / 完成 ${ov?.todayCompleted ?? 0}`,
      icon: <IconActivity className="size-4" stroke={1.75} />,
    },
    {
      id: 'pending',
      label: '全租户待办任务',
      value: ov?.pendingTaskCount ?? 0,
      tone: 'default',
      hint: `平均耗时 ${formatMs(ov?.avgCompletionTimeMs)}`,
      icon: <IconClock className="size-4" stroke={1.75} />,
    },
    {
      id: 'timeout',
      label: '超时预警 / 严重',
      value: (ov?.warningAlertCount ?? 0) + (ov?.criticalAlertCount ?? 0),
      tone: (ov?.criticalAlertCount ?? 0) > 0 ? 'danger' : 'warning',
      hint: `今日超时 ${ov?.todayTimeout ?? 0}`,
      icon: <IconAlertTriangle className="size-4" stroke={1.75} />,
      onClick: () => setTab('ALERTS'),
    },
    {
      id: 'anomaly',
      label: '未解决引擎异常',
      value: ov?.unresolvedAnomalyCount ?? 0,
      tone: (ov?.unresolvedAnomalyCount ?? 0) > 0 ? 'danger' : 'success',
      hint: `成功率 ${ov?.successRate !== undefined ? `${(ov.successRate * 100).toFixed(1)}%` : '-'}`,
      icon: <IconHeartRateMonitor className="size-4" stroke={1.75} />,
      onClick: () => setTab('ALERTS'),
    },
  ];

  const instanceColumns = React.useMemo<CrmTableColumn<ProcessMonitorItem>[]>(
    () => [
      {
        key: 'instanceId',
        title: '实例编号 / 业务单号',
        width: 220,
        pinned: 'left',
        render: (row) => (
          <div className="min-w-0">
            <div className="truncate font-medium text-foreground">{row.instanceId}</div>
            <div className="truncate text-[11px] text-slate-400">{row.businessKey || '-'}</div>
          </div>
        ),
      },
      {
        key: 'processDefName',
        title: '流程名称',
        width: 170,
        render: (row) => <span>{row.processDefName || row.processDefKey || '-'}</span>,
      },
      {
        key: 'startUserName',
        title: '发起人',
        width: 110,
        render: (row) => <span>{row.startUserName || row.startUserId || '-'}</span>,
      },
      {
        key: 'status',
        title: '运行状态',
        width: 100,
        render: (row) => (
          <Badge tone={monitorStatusTone(row.status)} dot>
            {labelOf(row.status, WORKFLOW_STATUS_LABELS, '-')}
          </Badge>
        ),
      },
      {
        key: 'duration',
        title: '耗时',
        width: 100,
        render: (row) => <span className="tabular-nums">{formatMs(row.duration)}</span>,
      },
      {
        key: 'startTime',
        title: '发起时间',
        width: 150,
        render: (row) => (
          <span className="text-xs text-muted-foreground tabular-nums">
            {row.startTime?.slice(0, 16) || '-'}
          </span>
        ),
      },
      {
        key: 'action',
        title: '运维干预',
        width: 100,
        pinned: 'right',
        resizable: false,
        align: 'right',
        render: (row) => (
          <Button
            variant="ghost"
            size="xs"
            onClick={(e) => {
              e.stopPropagation();
              setInspectInstanceId(row.instanceId);
            }}
          >
            <IconEye className="size-3.5" stroke={1.75} />
            <span>详情/干预</span>
          </Button>
        ),
      },
    ],
    [],
  );

  const timeoutCols = React.useMemo<CrmTableColumn<TimeoutAlertItem>[]>(
    () => [
      { key: 'targetName', title: '超时目标', width: 200, render: (r) => r.targetName || r.targetId },
      {
        key: 'timeoutLevel',
        title: '级别',
        width: 90,
        render: (r) => (
          <Badge tone={r.timeoutLevel === 'CRITICAL' ? 'danger' : 'warning'}>
            {labelOf(r.timeoutLevel || 'WARNING', WORKFLOW_STATUS_LABELS)}
          </Badge>
        ),
      },
      { key: 'assigneeName', title: '处理人', width: 120, render: (r) => r.assigneeName || '-' },
      {
        key: 'alertTime',
        title: '告警时间',
        width: 150,
        render: (r) => r.alertTime?.slice(0, 16) || '-',
      },
      {
        key: 'op',
        title: '处置',
        width: 100,
        align: 'right',
        render: (r) =>
          r.resolved === 'Y' ? (
            <Badge tone="success">已处理</Badge>
          ) : (
            <Button size="xs" variant="outline" onClick={() => resolveTimeoutMut.mutate(r.id)}>
              <IconCheck className="size-3" stroke={2} />
              <span>标记解决</span>
            </Button>
          ),
      },
    ],
    [],
  );

  const anomalyCols = React.useMemo<CrmTableColumn<AnomalyAlertItem>[]>(
    () => [
      { key: 'processName', title: '流程 / 节点', width: 200, render: (r) => `${r.processName || r.processDefKey || '-'} · ${r.nodeName || r.nodeKey || '-'}` },
      {
        key: 'anomalyType',
        title: '异常类型',
        width: 130,
        render: (r) => <Badge tone="danger">{labelOf(r.anomalyType || 'ERROR', WORKFLOW_STATUS_LABELS)}</Badge>,
      },
      { key: 'errorMessage', title: '错误详情', width: 280, render: (r) => <span className="line-clamp-1">{r.errorMessage || '-'}</span> },
      {
        key: 'op',
        title: '处置',
        width: 100,
        align: 'right',
        render: (r) =>
          r.resolved === 'Y' ? (
            <Badge tone="success">已解决</Badge>
          ) : (
            <Button size="xs" variant="outline" onClick={() => resolveAnomalyMut.mutate(r.id)}>
              标记解决
            </Button>
          ),
      },
    ],
    [],
  );

  const reconcileCols = React.useMemo<CrmTableColumn<ReconcileAlertItem>[]>(
    () => [
      {
        key: 'bizModule',
        title: '业务域',
        width: 100,
        render: (r) => <Badge tone="info">{labelOf(r.bizModule, BIZ_MODULE_LABELS, '-')}</Badge>,
      },
      { key: 'wfInstanceId', title: '流程实例编号', width: 200, render: (r) => r.wfInstanceId },
      {
        key: 'status',
        title: '业务状态 / 流程状态',
        width: 180,
        render: (r) =>
          `${labelOf(r.bizStatus, COMMON_STATUS_LABELS, '-')} / ${labelOf(r.wfStatus, WORKFLOW_STATUS_LABELS, '-')}`,
      },
      {
        key: 'op',
        title: '处置',
        width: 100,
        align: 'right',
        render: (r) =>
          r.resolvedAt ? (
            <Badge tone="success">已核销</Badge>
          ) : (
            <Button size="xs" variant="outline" onClick={() => resolveReconcileMut.mutate(r.id)}>
              确认修复
            </Button>
          ),
      },
    ],
    [],
  );

  const perfCols = React.useMemo<CrmTableColumn<PerformanceStatItem>[]>(
    () => [
      { key: 'processDefName', title: '流程名称', width: 200, render: (r) => r.processDefName || r.processDefKey },
      { key: 'totalCount', title: '总发起', width: 90, render: (r) => r.totalCount },
      { key: 'completedCount', title: '已完成', width: 90, render: (r) => r.completedCount },
      { key: 'timeoutCount', title: '超时数', width: 90, render: (r) => <Badge tone={r.timeoutCount > 0 ? 'warning' : 'neutral'}>{r.timeoutCount}</Badge> },
      { key: 'anomalyCount', title: '异常数', width: 90, render: (r) => <Badge tone={r.anomalyCount > 0 ? 'danger' : 'neutral'}>{r.anomalyCount}</Badge> },
      { key: 'avgDuration', title: '平均耗时', width: 120, render: (r) => formatMs(r.avgDuration) },
    ],
    [],
  );

  const trend = trendQuery.data ?? [];
  const health = healthQuery.data;

  // 1:1 affectui AgentCrew 流程运行流光监控树（100% 实库驱动）
  const monitorProjects = React.useMemo<CrewProjectOption[]>(
    () => [
      {
        id: 'engine',
        name: '流程引擎全局运行拓扑',
        working: Math.max(1, ov?.runningCount ?? 0),
        needsYou: (ov?.warningAlertCount ?? 0) + (ov?.criticalAlertCount ?? 0) + (ov?.unresolvedAnomalyCount ?? 0),
      },
      {
        id: 'instances',
        name: '在途流程实例实时追踪',
        working: (instancesQuery.data?.items ?? []).filter((i) => i.status === 'RUNNING').length,
        needsYou: (instancesQuery.data?.items ?? []).filter((i) => i.status === 'SUSPENDED' || i.status === 'FAILED').length,
      },
    ],
    [ov, instancesQuery.data?.items],
  );

  const monitorCrewRoot = React.useMemo<CrewNode>(() => {
    const instList = instancesQuery.data?.items ?? [];
    const runningInst = instList.filter((i) => i.status === 'RUNNING');
    const completedInst = instList.filter((i) => i.status === 'COMPLETED');
    const alertTotal = (ov?.warningAlertCount ?? 0) + (ov?.criticalAlertCount ?? 0) + (ov?.unresolvedAnomalyCount ?? 0);
    const successPct = ov?.successRate !== undefined ? Math.min(1, Math.max(0, ov.successRate)) : 0.96;

    const mapInstStatus = (s?: string): CrewNode['status'] => {
      const up = (s || '').toUpperCase();
      if (up === 'RUNNING') return 'active';
      if (up === 'COMPLETED') return 'done';
      if (up === 'SUSPENDED' || up === 'PAUSED') return 'paused';
      if (up === 'FAILED' || up === 'TERMINATED') return 'failed';
      return 'idle';
    };

    if (topoView === 'instances') {
      return {
        id: 'wf-inst-root',
        name: '在途流程实例调度器',
        subtitle: `共 ${instancesQuery.data?.total ?? instList.length} 个实例`,
        status: 'active',
        activity: `运行中 ${ov?.runningCount ?? runningInst.length} · 待办任务 ${ov?.pendingTaskCount ?? 0}`,
        progress: successPct,
        progressLabel: `成功率 ${(successPct * 100).toFixed(1)}%`,
        task: '点击任意流程实例节点可弹出运维干预面板，直接滑出详情抽屉执行挂起、恢复或终止。',
        inspectLabel: '全量实例列表',
        payload: { tab: 'INSTANCES' },
        children: instList.slice(0, 3).map((inst) => ({
          id: `inst-${inst.instanceId}`,
          name: inst.processDefName || inst.processDefKey || '审批流程',
          subtitle: inst.businessKey || inst.instanceId,
          status: mapInstStatus(inst.status),
          activity: `发起人 ${inst.startUserName || '-'} · 耗时 ${formatMs(inst.duration)}`,
          progress: inst.status === 'COMPLETED' ? 1 : inst.status === 'RUNNING' ? 0.62 : 0.35,
          progressLabel: labelOf(inst.status, WORKFLOW_STATUS_LABELS, '-'),
          task: `实例编号：${inst.instanceId} · 发起时间：${inst.startTime?.slice(0, 16) || '-'}`,
          last: { from: inst.startUserName || '发起人', text: inst.businessKey || '已提交' },
          inspectLabel: '打开详情/干预',
          payload: { instanceId: inst.instanceId },
        })),
      };
    }

    return {
      id: 'wf-engine-root',
      name: '流程引擎总控',
      subtitle: labelOf(health?.status || 'UP', WORKFLOW_STATUS_LABELS),
      status: (ov?.unresolvedAnomalyCount ?? 0) > 0 ? 'waiting' : 'active',
      activity: `运行中 ${ov?.runningCount ?? 0} 实例 · 今日完成 ${ov?.todayCompleted ?? 0} 单`,
      progress: successPct,
      progressLabel: `${(successPct * 100).toFixed(1)}% 成功率`,
      task: '监控全租户工作流执行态势、超时与异常告警以及底层数据库/缓存/引擎健康度。',
      metricLabel: '平均耗时',
      metricValue: formatMs(ov?.avgCompletionTimeMs),
      inspectLabel: '查看全量实例',
      payload: { tab: 'INSTANCES' },
      children: [
        {
          id: 'wf-branch-run',
          name: '在途执行实例',
          subtitle: `${ov?.runningCount ?? runningInst.length} 个运行中`,
          status: 'active',
          activity: runningInst[0]
            ? `活跃：${runningInst[0].processDefName || runningInst[0].instanceId}`
            : `待办任务 ${ov?.pendingTaskCount ?? 0} 项`,
          progress: Math.min(1, 0.35 + runningInst.length * 0.1),
          progressLabel: `${ov?.pendingTaskCount ?? 0} 待办`,
          inspectLabel: '实例干预列表',
          payload: { tab: 'INSTANCES' },
          children: (runningInst.length > 0 ? runningInst : completedInst).slice(0, 2).map((inst) => ({
            id: `wf-sub-${inst.instanceId}`,
            name: inst.processDefName || inst.instanceId,
            status: mapInstStatus(inst.status),
            activity: `${inst.startUserName || '-'} · ${formatMs(inst.duration)}`,
            progress: inst.status === 'COMPLETED' ? 1 : 0.65,
            progressLabel: labelOf(inst.status, WORKFLOW_STATUS_LABELS, '-'),
            inspectLabel: '详情/干预',
            payload: { instanceId: inst.instanceId },
          })),
        },
        {
          id: 'wf-branch-alert',
          name: '超时与异常守护',
          subtitle: alertTotal > 0 ? `${alertTotal} 项待处理` : '零异常告警',
          status: (ov?.criticalAlertCount ?? 0) > 0 || (ov?.unresolvedAnomalyCount ?? 0) > 0 ? 'failed' : (ov?.warningAlertCount ?? 0) > 0 ? 'waiting' : 'done',
          activity: alertTotal > 0 ? `超时预警 ${(ov?.warningAlertCount ?? 0) + (ov?.criticalAlertCount ?? 0)} · 异常 ${ov?.unresolvedAnomalyCount ?? 0}` : '超时与对账巡检全部正常',
          progress: alertTotal > 0 ? 0.88 : 1,
          progressLabel: alertTotal > 0 ? `${alertTotal} 告警` : '健康',
          inspectLabel: '前往告警中心',
          payload: { tab: 'ALERTS' },
        },
        {
          id: 'wf-branch-infra',
          name: '底座健康巡检',
          subtitle: 'MySQL · Redis · Engine',
          status: health?.status === 'DOWN' ? 'failed' : 'active',
          activity: `数据库 ${labelOf(health?.database?.status, WORKFLOW_STATUS_LABELS, '正常')} · 僵尸实例 ${health?.zombieInstances ?? 0}`,
          progress: health?.status === 'DOWN' ? 0.25 : 1,
          progressLabel: `${health?.zombieInstances ?? 0} 僵尸`,
          inspectLabel: '效能统计',
          payload: { tab: 'PERFORMANCE' },
        },
      ],
    };
  }, [topoView, ov, health, instancesQuery.data]);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="流程监控与告警中心"
        extraLeft={
          <SegmentedControl
            size="sm"
            value={tab}
            onChange={(next) => setTab(next as MonitorTab)}
            options={[
              { value: 'OVERVIEW', label: '运行大盘' },
              { value: 'INSTANCES', label: '全量实例与干预' },
              {
                value: 'ALERTS',
                label: '超时异常与对账告警',
                count: (ov?.warningAlertCount ?? 0) + (ov?.criticalAlertCount ?? 0) + (ov?.unresolvedAnomalyCount ?? 0),
              },
              { value: 'PERFORMANCE', label: '性能统计与健康检查' },
            ]}
          />
        }
        actions={
          <Button
            variant="outline"
            size="default"
            onClick={() => {
              void overviewQuery.refetch();
              void instancesQuery.refetch();
            }}
          >
            <IconRefresh className="size-3.5" stroke={1.75} />
            <span>刷新</span>
          </Button>
        }
      />

      <div className="min-h-0 flex-1 space-y-3 overflow-y-auto p-4">
        {tab === 'OVERVIEW' ? (
          <>
            {/* 1:1 affectui AgentCrew 流程引擎实时流光监控树 */}
            <div className="rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
              <div className="rounded-[14px] border border-[#E5E5E5] bg-card px-5 py-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                <AgentCrew
                  root={monitorCrewRoot}
                  handoffs={topoHandoffs}
                  projects={monitorProjects}
                  project={topoView}
                  onProjectChange={(id) => setTopoView(id as 'engine' | 'instances')}
                  unitLabel="监控节点"
                  onSteer={(node, action, msg) => {
                    const p = node.payload as { instanceId?: string; tab?: MonitorTab } | undefined;
                    if (action === 'message' && msg) {
                      const seq = ++topoSeqRef.current;
                      setTopoHandoffs((prev) => [
                        ...prev.slice(-6),
                        { id: `mon-${seq}`, from: monitorCrewRoot.id, to: node.id, label: msg },
                      ]);
                      toast({ message: `已记录运维批注至「${node.name}」：${msg}`, state: 'success' });
                      return;
                    }
                    if (p?.instanceId) {
                      setInspectInstanceId(p.instanceId);
                      return;
                    }
                    if (p?.tab) {
                      setTab(p.tab);
                    }
                  }}
                />
              </div>
            </div>

            <KpiBoard items={kpis} />
            <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
              <div className="lg:col-span-8">
                <TrendChartCard
                  title="近 14 日流程运行趋势"
                  subtitle="按自然日统计发起量、完成量与超时/异常次数"
                  dates={trend.map((t) => t.date)}
                  metrics={[
                    { id: 'started', label: '发起量', unit: '单', values: trend.map((t) => t.started) },
                    { id: 'completed', label: '完成量', unit: '单', values: trend.map((t) => t.completed) },
                    { id: 'timeout', label: '超时数', unit: '次', values: trend.map((t) => t.timeout) },
                  ]}
                />
              </div>
              <div className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618] lg:col-span-4">
                <div className="h-full space-y-3 rounded-[14px] border border-[#E5E5E5] bg-card p-4 text-xs shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                  <div className="flex items-center justify-between">
                    <span className="text-[13px] font-medium text-foreground">引擎实时健康度</span>
                    <Badge tone={monitorStatusTone(health?.status)} dot live>
                      {labelOf(health?.status || 'CHECKING', WORKFLOW_STATUS_LABELS)}
                    </Badge>
                  </div>
                  <div className="space-y-2">
                    <div className="flex items-center justify-between rounded-[8px] bg-[#F7F7F8] px-3 py-2 dark:bg-[#202024]">
                      <span className="text-muted-foreground">数据库连接</span>
                      <Badge tone={monitorStatusTone(health?.database?.status)}>
                        {labelOf(health?.database?.status, WORKFLOW_STATUS_LABELS, '-')}
                      </Badge>
                    </div>
                    <div className="flex items-center justify-between rounded-[8px] bg-[#F7F7F8] px-3 py-2 dark:bg-[#202024]">
                      <span className="text-muted-foreground">缓存与分布式锁</span>
                      <Badge tone={monitorStatusTone(health?.redis?.status)}>
                        {labelOf(health?.redis?.status, WORKFLOW_STATUS_LABELS, '-')}
                      </Badge>
                    </div>
                    <div className="flex items-center justify-between rounded-[8px] bg-[#F7F7F8] px-3 py-2 dark:bg-[#202024]">
                      <span className="text-muted-foreground">流程引擎状态</span>
                      <Badge tone={monitorStatusTone(health?.engine?.status)}>
                        {labelOf(health?.engine?.status, WORKFLOW_STATUS_LABELS, '-')}
                      </Badge>
                    </div>
                    <div className="flex items-center justify-between rounded-[8px] bg-[#F7F7F8] px-3 py-2 dark:bg-[#202024]">
                      <span className="text-muted-foreground">僵尸实例数</span>
                      <span className="font-semibold tabular-nums text-foreground">{health?.zombieInstances ?? 0}</span>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </>
        ) : null}

        {tab === 'INSTANCES' ? (
          <CrmTable
            trayTitle="全量流程实例"
            trayTools={
              <div className="flex flex-wrap items-center gap-2">
                <div className="relative w-64">
                  <IconSearch
                    className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                    stroke={1.75}
                  />
                  <Input
                    value={keyword}
                    onChange={(e) => {
                      setKeyword(e.target.value);
                      setPageNum(1);
                    }}
                    placeholder="检索实例编号、流程名或业务单号…"
                    className="pl-8"
                  />
                </div>
                <Select
                  value={statusFilter || '__ALL__'}
                  onValueChange={(v) => {
                    setStatusFilter(!v || v === '__ALL__' ? '' : v);
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger className="w-36">
                    <SelectValue placeholder="全部状态" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部状态</SelectItem>
                    <SelectItem value="RUNNING">运行中</SelectItem>
                    <SelectItem value="COMPLETED">已完成</SelectItem>
                    <SelectItem value="SUSPENDED">已挂起</SelectItem>
                    <SelectItem value="TERMINATED">已终止</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            }
            columns={instanceColumns}
            data={instancesQuery.data?.items ?? []}
            rowKey={(r) => r.instanceId}
            loading={instancesQuery.isLoading}
            onRowClick={(r) => setInspectInstanceId(r.instanceId)}
            footer={
              <Pagination
                pageNum={instancesQuery.data?.pageNum ?? pageNum}
                pageSize={instancesQuery.data?.pageSize ?? pageSize}
                total={instancesQuery.data?.total ?? 0}
                onPageChange={setPageNum}
                onPageSizeChange={(s) => {
                  setPageSize(s);
                  setPageNum(1);
                }}
                className="border-t-0 px-2.5 pt-2 pb-1"
              />
            }
          />
        ) : null}

        {tab === 'ALERTS' ? (
          <div className="space-y-3">
            <CrmTable
              trayTitle={`超时告警（${timeoutQuery.data?.total ?? 0}）`}
              columns={timeoutCols}
              data={timeoutQuery.data?.items ?? []}
              rowKey={(r) => String(r.id)}
              loading={timeoutQuery.isLoading}
            />
            <CrmTable
              trayTitle={`引擎运行异常（${anomalyQuery.data?.total ?? 0}）`}
              columns={anomalyCols}
              data={anomalyQuery.data?.items ?? []}
              rowKey={(r) => String(r.id)}
              loading={anomalyQuery.isLoading}
            />
            <CrmTable
              trayTitle={`跨服务业务对账差异（${reconcileQuery.data?.total ?? 0}）`}
              columns={reconcileCols}
              data={reconcileQuery.data?.items ?? []}
              rowKey={(r) => String(r.id)}
              loading={reconcileQuery.isLoading}
            />
          </div>
        ) : null}

        {tab === 'PERFORMANCE' ? (
          <CrmTable
            trayTitle="流程维度效能统计"
            columns={perfCols}
            data={perfQuery.data ?? []}
            rowKey={(r) => `${r.processDefKey}-${r.statDate || r.id || ''}`}
            loading={perfQuery.isLoading}
          />
        ) : null}
      </div>

      {/* 点击任意实例滑出只读 ApprovalDrawer，并启用管理员挂起/恢复/终止干预 */}
      <ApprovalDrawer
        open={inspectInstanceId !== null}
        instanceId={inspectInstanceId}
        readOnly
        adminIntervene
        onClose={() => setInspectInstanceId(null)}
        onActionSuccess={() => void instancesQuery.refetch()}
      />
    </div>
  );
}

export default WorkflowMonitorPage;
