import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useParams } from 'react-router-dom';
import {
  IconActivity,
  IconAlertOctagon,
  IconPlayerPause,
  IconPlayerPlay,
  IconRefresh,
  IconSearch,
  IconShieldLock,
  IconUserShare,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { StandardChart } from '@/components/patterns/chart/StandardChart';
import { KpiBoard } from '@/components/ui/kpi-board';
import { LatencyRange } from '@/components/ui/latency-range';
import { PlanVsActual } from '@/components/ui/plan-vs-actual';
import { GuardrailFunnel } from '@/components/ui/guardrail-funnel';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { FilterMenuClean, type FilterFacet } from '@/components/ui/filter-menu-clean';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Textarea } from '@/components/ui/textarea';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Pagination } from '@/components/ui/pagination';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  getMonitorBottlenecks,
  getMonitorEfficiency,
  getMonitorLatency,
  getMonitorOverview,
  interveneInstance,
  listMonitorAuditLogs,
  listMonitorInstances,
} from '@/services/workflow';
import type { AuditLogVO, MonitorInstanceVO } from '@/services/workflow/types';
import {
  ApprovalDrawer,
  BUSINESS_MODULE_LABELS,
  formatDurationMs,
  getInstanceStatusMeta,
} from '@/components/patterns/workflow';
import { cn } from '@/lib/utils';
import { AlertDlqSlaTab } from './_components/monitor/AlertDlqSlaTab';

const INSTANCE_FACETS: FilterFacet[] = [
  {
    key: 'businessModule',
    label: '业务模块',
    options: [
      { value: 'OA', label: '协同办公 OA' },
      { value: 'HR', label: '人力资源 HR' },
      { value: 'CRM', label: '客户经营 CRM' },
      { value: 'AUTH', label: '系统认证' },
      { value: 'WORKFLOW', label: '通用流程' },
    ],
  },
  {
    key: 'status',
    label: '运行状态',
    options: [
      { value: 'RUNNING', label: '审批中' },
      { value: 'PAUSED', label: '已挂起' },
      { value: 'PASSED', label: '已通过' },
      { value: 'REJECTED', label: '已驳回' },
      { value: 'TERMINATED', label: '已终止' },
      { value: 'WITHDRAWN', label: '已撤回' },
    ],
  },
  {
    key: 'timeoutOnly',
    label: 'SLA 预警',
    options: [{ value: 'true', label: '仅看含超时任务实例' }],
  },
];

export default function WorkflowMonitorPage() {
  const { instanceId: routeInstanceId } = useParams<{ instanceId?: string }>();
  const { hasPermission } = useAuth();
  const queryClient = useQueryClient();

  const canIntervene = hasPermission('workflow:process:intervene');
  const canAudit = hasPermission('workflow:audit:list');

  const [days, setDays] = React.useState<string>('14');
  const [drawerInstanceId, setDrawerInstanceId] = React.useState<string | null>(routeInstanceId ?? null);

  // Tab 2 实例检索与干预
  const [instKeyword, setInstKeyword] = React.useState('');
  const [instFacets, setInstFacets] = React.useState<Record<string, string | undefined>>({});
  const [instPage, setInstPage] = React.useState(1);
  const [interveneTarget, setInterveneTarget] = React.useState<{
    instance: MonitorInstanceVO;
    action: 'PAUSE' | 'RESUME' | 'TERMINATE' | 'REASSIGN';
  } | null>(null);
  const [interveneReason, setInterveneReason] = React.useState('');
  const [reassignUserId, setReassignUserId] = React.useState<number | undefined>(undefined);

  // Tab 4 审计日志
  const [auditPage, setAuditPage] = React.useState(1);

  React.useEffect(() => {
    if (routeInstanceId) setDrawerInstanceId(routeInstanceId);
  }, [routeInstanceId]);

  const overviewQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'overview', days],
    queryFn: () => getMonitorOverview(Number(days)),
  });

  const latencyQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'latency', days],
    queryFn: () => getMonitorLatency({ days: Number(days) }),
  });

  const bottlenecksQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'bottlenecks', days],
    queryFn: () => getMonitorBottlenecks(Number(days), 10),
  });

  const instancesQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'instances', instKeyword, instFacets, instPage],
    queryFn: () =>
      listMonitorInstances({
        keyword: instKeyword.trim() || undefined,
        businessModule: instFacets.businessModule,
        status: instFacets.status,
        timeoutOnly: instFacets.timeoutOnly === 'true' ? true : undefined,
        pageNum: instPage,
        pageSize: 20,
      }),
  });

  const efficiencyQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'efficiency', days],
    queryFn: () => getMonitorEfficiency({ days: Number(days) }),
  });

  const auditQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'audit-logs', auditPage],
    queryFn: () => listMonitorAuditLogs({ pageNum: auditPage, pageSize: 15 }),
    enabled: canAudit,
  });

  const interveneMut = useMutation({
    mutationFn: () =>
      interveneInstance(interveneTarget!.instance.instanceId, {
        action: interveneTarget!.action,
        targetUserId: interveneTarget!.action === 'REASSIGN' ? reassignUserId : undefined,
        reason: interveneReason.trim(),
      }),
    onSuccess: () => {
      toast.success('管理员干预操作已执行并记入不可变审计日志');
      setInterveneTarget(null);
      setInterveneReason('');
      setReassignUserId(undefined);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'monitor'] });
    },
  });

  const ov = overviewQuery.data;
  const completedDelta =
    ov && ov.yesterdayCompletedCount > 0
      ? `${ov.todayCompletedCount >= ov.yesterdayCompletedCount ? '+' : ''}${Math.round(
          ((ov.todayCompletedCount - ov.yesterdayCompletedCount) / ov.yesterdayCompletedCount) * 100,
        )}% 较昨日`
      : `昨日 ${ov?.yesterdayCompletedCount ?? 0} 笔`;

  const trendRows = React.useMemo(
    () =>
      (ov?.trends ?? []).map((t) => ({
        date: t.bucketLabel,
        发起: t.startedCount,
        完结: t.completedCount,
        驳回: t.rejectedCount,
      })),
    [ov?.trends],
  );

  const instanceColumns: CrmTableColumn<MonitorInstanceVO>[] = [
    {
      key: 'title',
      title: '实例标题 / 单号',
      render: (row) => (
        <div>
          <div className="flex items-center gap-1.5">
            <span className="font-medium text-foreground">{row.title}</span>
            {row.hasTimeoutTask === 1 ? (
              <Badge tone="neutral" className="h-4 bg-red-500/15 px-1 text-[10px] text-red-700">
                超期
              </Badge>
            ) : null}
          </div>
          <div className="mt-0.5 flex items-center gap-2 text-[11px] text-muted-foreground">
            <span className="font-mono">{row.processNo || row.instanceId}</span>
            <span>{row.processName}</span>
            {row.businessModule ? (
              <Badge tone="neutral" className="h-4 px-1 text-[10px] font-normal">
                {BUSINESS_MODULE_LABELS[row.businessModule] ?? row.businessModule}
              </Badge>
            ) : null}
          </div>
        </div>
      ),
    },
    {
      key: 'node',
      title: '当前节点',
      width: 150,
      render: (row) => <span className="text-xs text-foreground">{row.currentNodeNames || '-'}</span>,
    },
    {
      key: 'starter',
      title: '发起人 / 耗时',
      width: 140,
      render: (row) => (
        <div className="text-xs">
          <div>{row.startUserName || '-'}</div>
          <div className="font-mono text-[11px] text-muted-foreground">{formatDurationMs(row.durationMs)}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getInstanceStatusMeta(row.status);
        return (
          <Badge tone="neutral" className={cn('h-5 px-1.5 text-[10px]', meta.className)}>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '干预操作',
      width: 210,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs text-primary" onClick={() => setDrawerInstanceId(row.instanceId)}>
            详情
          </Button>
          {canIntervene && row.status === 'RUNNING' ? (
            <>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="size-7"
                title="改派"
                onClick={() => setInterveneTarget({ instance: row, action: 'REASSIGN' })}
              >
                <IconUserShare className="size-3.5" />
              </Button>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="size-7"
                title="挂起"
                onClick={() => setInterveneTarget({ instance: row, action: 'PAUSE' })}
              >
                <IconPlayerPause className="size-3.5" />
              </Button>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="size-7 text-muted-foreground hover:text-destructive"
                title="强制终止"
                onClick={() => setInterveneTarget({ instance: row, action: 'TERMINATE' })}
              >
                <IconAlertOctagon className="size-3.5" />
              </Button>
            </>
          ) : null}
          {canIntervene && row.status === 'PAUSED' ? (
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className="size-7 text-emerald-600"
              title="恢复"
              onClick={() => setInterveneTarget({ instance: row, action: 'RESUME' })}
            >
              <IconPlayerPlay className="size-3.5" />
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  const auditCols: CrmTableColumn<AuditLogVO>[] = [
    {
      key: 'op',
      title: '操作类型',
      width: 140,
      render: (r) => <Badge tone="neutral" className="font-mono text-[10px]">{r.operationType}</Badge>,
    },
    {
      key: 'target',
      title: '目标对象',
      render: (r) => (
        <div className="text-xs">
          <span className="font-medium text-foreground">{r.targetName || r.targetId}</span>
          <span className="ml-1.5 font-mono text-[11px] text-muted-foreground">({r.targetType})</span>
        </div>
      ),
    },
    {
      key: 'reason',
      title: '操作原因',
      render: (r) => <span className="text-xs text-muted-foreground">{r.operationReason || '-'}</span>,
    },
    {
      key: 'operator',
      title: '操作人 / 时间',
      width: 180,
      render: (r) => (
        <div className="text-xs">
          <span>{r.operatorName || r.operatorId || '-'}</span>
          <span className="ml-2 font-mono text-[11px] text-muted-foreground">{r.createTime?.slice(5, 16)}</span>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-4">
      <PageHeader
        title="流程监控"
        subtitle="真实 P50–P95 耗时分布、慢节点瓶颈定位、告警根因诊断、死信重放与全量运行态安全干预"
        actions={
          <div className="flex items-center gap-2">
            <SegmentedControl
              value={days}
              onChange={setDays}
              options={[
                { value: '7', label: '近 7 天' },
                { value: '14', label: '近 14 天' },
                { value: '30', label: '近 30 天' },
              ]}
            />
            <Button
              type="button"
              variant="outline"
              size="icon"
              className="size-8"
              onClick={() => void queryClient.invalidateQueries({ queryKey: ['workflow', 'monitor'] })}
            >
              <IconRefresh className="size-4" />
            </Button>
          </div>
        }
      />

      <Tabs defaultValue={routeInstanceId ? 'instances' : 'overview'} className="space-y-4">
        <TabsList>
          <TabsTrigger value="overview" className="text-xs">运行总览大盘</TabsTrigger>
          <TabsTrigger value="instances" className="text-xs">全量实例与干预</TabsTrigger>
          <TabsTrigger value="ops" className="text-xs">
            告警 · 死信 · SLA ({(ov?.unresolvedAlertCount ?? 0) + (ov?.pendingDlqCount ?? 0)})
          </TabsTrigger>
          <TabsTrigger value="efficiency" className="text-xs">效能转化与不可变审计</TabsTrigger>
        </TabsList>

        <TabsContent value="overview" className="space-y-4">
          <KpiBoard
            items={[
              { id: 'running', label: '在途运行实例', value: ov?.runningCount ?? 0, tone: 'info' },
              {
                id: 'completed',
                label: '今日完结单据',
                value: ov?.todayCompletedCount ?? 0,
                delta: completedDelta,
                tone: 'success',
              },
              {
                id: 'timeout',
                label: '当前超时待办',
                value: ov?.timeoutTodoCount ?? 0,
                tone: (ov?.timeoutTodoCount ?? 0) > 0 ? 'danger' : 'success',
              },
              {
                id: 'anomaly',
                label: '未处置告警 / 死信',
                value: (ov?.unresolvedAlertCount ?? 0) + (ov?.pendingDlqCount ?? 0),
                delta: `待重放死信 ${ov?.pendingDlqCount ?? 0}`,
                tone: (ov?.pendingDlqCount ?? 0) > 0 ? 'danger' : 'warning',
              },
            ]}
          />

          <div className="grid gap-4 lg:grid-cols-2">
            <div className="rounded-[12px] border border-border bg-card p-4">
              <div className="mb-2 flex items-center gap-2 text-[13px] font-semibold text-foreground">
                <IconActivity className="size-4 text-primary" />
                <span>近 {days} 天审批发起 / 完结 / 驳回趋势</span>
              </div>
              <StandardChart
                chartType="AREA"
                rows={trendRows}
                dimensionKey="date"
                metricKeys={['发起', '完结', '驳回']}
                height={240}
              />
            </div>

            <LatencyRange
              title="真实聚合 P50 – P95 审批耗时区间"
              slaLineMs={latencyQuery.data?.slaLineMs}
              points={(latencyQuery.data?.buckets ?? []).map((b) => ({
                label: b.bucketLabel.length > 5 && b.bucketLabel.includes(' ') ? b.bucketLabel.split(' ')[0] : b.bucketLabel,
                p50Ms: b.p50Ms,
                p95Ms: b.p95Ms,
                avgMs: b.avgMs,
                sampleCount: b.sampleCount,
              }))}
            />
          </div>

          <PlanVsActual
            items={(bottlenecksQuery.data ?? []).map((b) => ({
              id: `${b.processKey}_${b.nodeKey}`,
              title: `${b.processName} · ${b.nodeName}`,
              subtitle: `样本 ${b.sampleCount}`,
              plannedMs: b.plannedSlaMs,
              actualMs: b.actualAvgMs,
              overdueRatio: b.overdueRatio,
              sampleCount: b.sampleCount,
            }))}
          />
        </TabsContent>

        <TabsContent value="instances" className="space-y-3">
          <div className="flex flex-wrap items-center gap-2.5">
            <div className="relative w-64">
              <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground" />
              <Input
                value={instKeyword}
                onChange={(e) => {
                  setInstKeyword(e.target.value);
                  setInstPage(1);
                }}
                placeholder="搜索实例单号、标题或流程名…"
                className="h-8 pl-8 text-xs"
              />
            </div>
            <FilterMenuClean
              facets={INSTANCE_FACETS}
              values={instFacets}
              onChange={(k, v) => {
                setInstFacets((prev) => ({ ...prev, [k]: v }));
                setInstPage(1);
              }}
              onReset={() => {
                setInstFacets({});
                setInstPage(1);
              }}
            />
          </div>

          <CrmTable
            columns={instanceColumns}
            data={instancesQuery.data?.items ?? []}
            loading={instancesQuery.isLoading}
            rowKey={(r) => r.instanceId}
            onRowClick={(r) => setDrawerInstanceId(r.instanceId)}
            emptyState={<div className="py-8 text-center text-xs text-muted-foreground">暂无匹配流程实例</div>}
          />

          {(instancesQuery.data?.total ?? 0) > 20 ? (
            <div className="flex justify-end">
              <Pagination
                pageNum={instPage}
                pageSize={20}
                total={instancesQuery.data?.total ?? 0}
                onPageChange={setInstPage}
              />
            </div>
          ) : null}
        </TabsContent>

        <TabsContent value="ops">
          <AlertDlqSlaTab onOpenInstance={(id) => setDrawerInstanceId(id)} />
        </TabsContent>

        <TabsContent value="efficiency" className="space-y-4">
          <GuardrailFunnel
            stages={(efficiencyQuery.data?.funnel ?? []).map((f) => ({
              key: f.stageKey,
              name: f.stageName,
              enteredCount: f.enteredCount,
              passedCount: f.passedCount,
              rejectedCount: f.rejectedCount,
              withdrawnCount: f.withdrawnCount,
              passRate: f.passRate,
            }))}
          />

          <div className="grid gap-4 lg:grid-cols-2">
            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">流程审批效能排行</div>
              <CrmTable
                columns={[
                  { key: 'name', title: '流程名称', render: (r) => <span className="font-medium">{r.targetName}</span> },
                  { key: 'cnt', title: '完结数', width: 80, render: (r) => <span className="font-mono text-xs">{r.completedCount}</span> },
                  { key: 'avg', title: '平均耗时', width: 100, render: (r) => <span className="font-mono text-xs">{formatDurationMs(r.avgMs)}</span> },
                  { key: 'p95', title: 'P95', width: 90, render: (r) => <span className="font-mono text-xs">{formatDurationMs(r.p95Ms)}</span> },
                ]}
                data={efficiencyQuery.data?.processRanks ?? []}
                rowKey={(r) => r.targetId}
                emptyState={<div className="py-8 text-center text-xs text-muted-foreground">暂无流程效能排行数据</div>}
              />
            </div>
            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">审批人处理响应排行</div>
              <CrmTable
                columns={[
                  { key: 'name', title: '审批人', render: (r) => <span className="font-medium">{r.targetName}</span> },
                  { key: 'cnt', title: '处理数', width: 80, render: (r) => <span className="font-mono text-xs">{r.completedCount}</span> },
                  { key: 'avg', title: '平均响应', width: 100, render: (r) => <span className="font-mono text-xs">{formatDurationMs(r.avgMs)}</span> },
                  {
                    key: 'rate',
                    title: '超期率',
                    width: 80,
                    render: (r) => <span className="font-mono text-xs">{Math.round(r.overdueRate * 100)}%</span>,
                  },
                ]}
                data={efficiencyQuery.data?.approverRanks ?? []}
                rowKey={(r) => r.targetId}
                emptyState={<div className="py-8 text-center text-xs text-muted-foreground">暂无审批人效能数据</div>}
              />
            </div>
          </div>

          {canAudit ? (
            <div className="space-y-2 border-t border-border pt-4">
              <div className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                <IconShieldLock className="size-4 text-primary" />
                <span>不可变治理审计日志 (wf_audit_log)</span>
              </div>
              <CrmTable
                columns={auditCols}
                data={auditQuery.data?.items ?? []}
                loading={auditQuery.isLoading}
                rowKey={(r) => r.auditId}
                emptyState={<div className="py-8 text-center text-xs text-muted-foreground">暂无审计日志</div>}
              />
              {(auditQuery.data?.total ?? 0) > 15 ? (
                <div className="flex justify-end">
                  <Pagination
                    pageNum={auditPage}
                    pageSize={15}
                    total={auditQuery.data?.total ?? 0}
                    onPageChange={setAuditPage}
                  />
                </div>
              ) : null}
            </div>
          ) : null}
        </TabsContent>
      </Tabs>

      <ApprovalDrawer
        open={Boolean(drawerInstanceId)}
        onOpenChange={(o) => !o && setDrawerInstanceId(null)}
        instanceId={drawerInstanceId}
        onActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['workflow', 'monitor'] })}
      />

      {/* 管理员运行态干预弹窗 */}
      <Dialog open={Boolean(interveneTarget)} onOpenChange={(o) => !o && setInterveneTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>
              管理员运行态干预 ·{' '}
              {interveneTarget?.action === 'PAUSE'
                ? '挂起实例'
                : interveneTarget?.action === 'RESUME'
                  ? '恢复实例'
                  : interveneTarget?.action === 'REASSIGN'
                    ? '强制改派当前待办'
                    : '强制终止实例'}
            </DialogTitle>
            <DialogDescription>
              单号：{interveneTarget?.instance.processNo || interveneTarget?.instance.instanceId} ·{' '}
              {interveneTarget?.instance.title}
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-3">
            {interveneTarget?.action === 'REASSIGN' ? (
              <div className="space-y-1">
                <label className="text-xs font-medium">
                  新处理人 <span className="text-destructive">*</span>
                </label>
                <UnifiedOrgPicker
                  mode="user"
                  multiple={false}
                  value={reassignUserId}
                  placeholder="搜索并选择新审批人…"
                  onChange={(v) => setReassignUserId(typeof v === 'number' ? v : undefined)}
                />
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="text-xs font-medium">
                干预原因（强制落不可变审计日志） <span className="text-destructive">*</span>
              </label>
              <Textarea
                rows={3}
                value={interveneReason}
                onChange={(e) => setInterveneReason(e.target.value)}
                placeholder="请说明管理员介入原因…"
              />
            </div>
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setInterveneTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant={interveneTarget?.action === 'TERMINATE' ? 'destructive' : 'default'}
              size="sm"
              disabled={
                !interveneReason.trim() ||
                (interveneTarget?.action === 'REASSIGN' && !reassignUserId) ||
                interveneMut.isPending
              }
              onClick={() => interveneMut.mutate()}
            >
              确认执行干预
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
