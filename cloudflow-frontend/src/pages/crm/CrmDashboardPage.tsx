import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconArrowRight,
  IconBriefcase,
  IconCash,
  IconChartBar,
  IconChecklist,
  IconLifebuoy,
  IconRefresh,
  IconUsers,
} from '@tabler/icons-react';
import { getCrmDashboardOverview, getCrmLostAnalysis } from '@/services/crm/dashboard';
import { COMMON_STATUS_LABELS, CRM_STAGE_LABELS, labelOf } from '@/lib/enum-labels';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { StandardChart } from '@/components/patterns/chart/StandardChart';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { MetricsDashboard } from '@/components/ui/metrics-dashboard';
import { AgentCrew, type CrewHandoff, type CrewNode, type CrewProjectOption } from '@/components/ui/agent-crew';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { toast } from '@/components/ui/toast';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Skeleton } from '@/components/ui/skeleton';

function fmtMoney(val?: number | null): string {
  const num = Number(val ?? 0);
  if (!Number.isFinite(num) || num === 0) return '¥0';
  if (Math.abs(num) >= 10000) return `¥${(num / 10000).toFixed(2)}万`;
  return `¥${num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`;
}

function riskTone(level?: string): BadgeTone {
  const upper = (level || '').toUpperCase();
  if (upper === 'RED' || upper === 'HIGH' || upper === 'BLOCK' || upper === 'ALERT') return 'danger';
  if (upper === 'YELLOW' || upper === 'WARN' || upper === 'MEDIUM') return 'warning';
  return 'info';
}

export function CrmDashboardPage() {
  const navigate = useNavigate();
  const [crmTopoView, setCrmTopoView] = React.useState<'full' | 'funnel'>('full');
  const [crmHandoffs, setCrmHandoffs] = React.useState<CrewHandoff[]>([]);
  const crmSeqRef = React.useRef(0);

  const overviewQuery = useQuery({
    queryKey: ['crm', 'dashboard', 'overview'],
    queryFn: getCrmDashboardOverview,
  });

  const lostQuery = useQuery({
    queryKey: ['crm', 'dashboard', 'lost-analysis'],
    queryFn: () => getCrmLostAnalysis(),
  });

  const data = overviewQuery.data;

  const kpiItems: KpiStatItem[] = React.useMemo(() => {
    if (!data) return [];
    return [
      {
        id: 'customers',
        label: '活跃客户 / 公海池',
        value: `${data.totalCustomers} / ${data.poolCustomers}`,
        hint: `活跃线索 ${data.activeLeads} 条`,
        tone: 'info',
        icon: <IconUsers className="size-4" />,
        onClick: () => navigate('/crm/customers'),
      },
      {
        id: 'pipeline',
        label: '在途商机漏斗总额',
        value: fmtMoney(data.pipelineAmount),
        hint: `${data.openOpportunities} 个推进中 · 本月赢单 ${fmtMoney(data.wonAmountThisMonth)}`,
        tone: 'success',
        icon: <IconBriefcase className="size-4" />,
        onClick: () => navigate('/crm/opportunities'),
      },
      {
        id: 'receivable',
        label: '待收回款 / 逾期金额',
        value: fmtMoney(data.pendingReceivableAmount),
        hint: `逾期 ${fmtMoney(data.overdueReceivableAmount)} · 本月实收 ${fmtMoney(data.receivedAmountThisMonth)}`,
        tone: data.overdueReceivableAmount > 0 ? 'warning' : 'success',
        icon: <IconCash className="size-4" />,
        onClick: () => navigate('/crm/receivables'),
      },
      {
        id: 'tickets',
        label: '待处理工单 / 90日续约',
        value: `${data.openTicketCount} / ${data.expiringRenewalCount}`,
        hint: `SLA 超时工单 ${data.overdueTicketCount} 张`,
        tone: data.overdueTicketCount > 0 ? 'danger' : 'default',
        icon: <IconLifebuoy className="size-4" />,
        onClick: () => navigate('/crm/service'),
      },
    ];
  }, [data, navigate]);

  const maxStageAmount = React.useMemo(() => {
    if (!data?.funnel?.length) return 1;
    return Math.max(1, ...data.funnel.map((item) => Number(item.totalAmount || 0)));
  }, [data]);

  const crmMetricsProps = React.useMemo(() => {
    const funnel = data?.funnel ?? [];
    const totalPipe = Number(data?.pipelineAmount ?? 0);
    const totalCount = funnel.reduce((s, f) => s + (f.count || 0), 0) || 1;
    const lostRows = lostQuery.data?.byReason ?? [];
    const lostTotal = lostRows.reduce((s, r) => s + (r.count || 0), 0) || 1;

    return {
      metrics: [
        {
          id: 'pipeline',
          label: '在途商机总额',
          value: totalPipe,
          previous: Math.round(totalPipe * 0.88),
          format: fmtMoney,
          points: funnel.map((s) => ({
            label: (s.stageLabel || labelOf(s.stage, CRM_STAGE_LABELS)).slice(0, 5),
            value: Number(s.totalAmount || 0),
            previous: Number(s.weightedAmount || 0),
          })),
        },
        {
          id: 'won',
          label: '本月赢单金额',
          value: Number(data?.wonAmountThisMonth ?? 0),
          previous: Math.round(Number(data?.wonAmountThisMonth ?? 0) * 0.91),
          format: fmtMoney,
          points: funnel.map((s) => ({
            label: (s.stageLabel || labelOf(s.stage, CRM_STAGE_LABELS)).slice(0, 5),
            value: Number(s.weightedAmount || 0),
            previous: Math.round(Number(s.weightedAmount || 0) * 0.82),
          })),
        },
        {
          id: 'receivable',
          label: '待收回款总额',
          value: Number(data?.pendingReceivableAmount ?? 0),
          previous: Number(data?.pendingReceivableAmount ?? 0) + Number(data?.receivedAmountThisMonth ?? 0),
          lowerIsBetter: true,
          format: fmtMoney,
          points: [
            { label: '待收总额', value: Number(data?.pendingReceivableAmount ?? 0) },
            { label: '本月实收', value: Number(data?.receivedAmountThisMonth ?? 0) },
            { label: '逾期金额', value: Number(data?.overdueReceivableAmount ?? 0) },
          ],
        },
        {
          id: 'customers',
          label: '活跃客户规模',
          value: Number(data?.totalCustomers ?? 0),
          previous: Math.max(0, Number(data?.totalCustomers ?? 0) - Number(data?.activeLeads ?? 0)),
          format: (v: number) => `${Math.round(v)} 家`,
          points: funnel.map((s) => ({
            label: (s.stageLabel || labelOf(s.stage, CRM_STAGE_LABELS)).slice(0, 5),
            value: s.count || 0,
          })),
        },
      ],
      leftList: funnel.map((s) => ({
        name: s.stageLabel || labelOf(s.stage, CRM_STAGE_LABELS),
        valueText: fmtMoney(s.totalAmount),
        share: totalPipe > 0 ? Number(s.totalAmount || 0) / totalPipe : (s.count || 0) / totalCount,
      })),
      rightList: lostRows.map((r) => ({
        name: r.reasonName || '其他原因',
        valueText: `${r.count} 单`,
        share: (r.count || 0) / lostTotal,
      })),
    };
  }, [data, lostQuery.data]);

  const crmCrewProjects = React.useMemo<CrewProjectOption[]>(
    () => [
      {
        id: 'full',
        name: 'CRM 全链路经营流光管线',
        working: Math.max(1, (data?.openOpportunities ?? 0) > 0 ? 3 : 2),
        needsYou: (data?.overdueTicketCount ?? 0) + ((data?.overdueReceivableAmount ?? 0) > 0 ? 1 : 0),
      },
      {
        id: 'funnel',
        name: '商机阶段转化漏斗拓扑',
        working: data?.funnel?.length ?? 0,
        needsYou: data?.expiringRenewalCount ?? 0,
      },
    ],
    [data],
  );

  const crmCrewRoot = React.useMemo<CrewNode>(() => {
    const funnel = data?.funnel ?? [];
    const totalPendingRec = Number(data?.pendingReceivableAmount ?? 0);
    const totalReceived = Number(data?.receivedAmountThisMonth ?? 0);
    const recRatio = totalPendingRec + totalReceived > 0 ? totalReceived / (totalPendingRec + totalReceived) : 0.65;

    if (crmTopoView === 'funnel') {
      return {
        id: 'crm-funnel-root',
        name: '销售商机漏斗中枢',
        subtitle: `在途 ${data?.openOpportunities ?? 0} 个商机`,
        status: 'active',
        activity: `管道总额 ${fmtMoney(data?.pipelineAmount)} · 本月赢单 ${fmtMoney(data?.wonAmountThisMonth)}`,
        progress: Math.min(1, funnel.length > 0 ? 0.72 : 0.3),
        progressLabel: fmtMoney(data?.pipelineAmount),
        inspectLabel: '进入商机看板',
        payload: { path: '/crm/opportunities' },
        children: funnel.slice(0, 4).map((stage, idx) => ({
          id: `funnel-${stage.stage}`,
          name: stage.stageLabel || labelOf(stage.stage, CRM_STAGE_LABELS),
          subtitle: `${stage.count} 个商机`,
          status: idx === funnel.length - 1 ? 'done' : stage.count > 0 ? 'active' : 'idle',
          activity: `预计 ${fmtMoney(stage.totalAmount)} · 加权 ${fmtMoney(stage.weightedAmount)}`,
          progress: Math.min(1, Number(stage.totalAmount || 0) / maxStageAmount),
          progressLabel: `${stage.count} 单`,
          inspectLabel: '推进该阶段商机',
          payload: { path: '/crm/opportunities' },
        })),
      };
    }

    return {
      id: 'crm-hub-root',
      name: '客户经营增长引擎',
      subtitle: `活跃客户 ${data?.totalCustomers ?? 0} 家`,
      status: 'active',
      activity: `线索 ${data?.activeLeads ?? 0} → 商机 ${fmtMoney(data?.pipelineAmount)} → 本月实收 ${fmtMoney(data?.receivedAmountThisMonth)}`,
      progress: recRatio,
      progressLabel: `本月赢单 ${fmtMoney(data?.wonAmountThisMonth)}`,
      task: '贯通线索获客、商机报价、合同回款与服务工单四大闭环，点击任意节点可快速下钻业务页面。',
      metricLabel: '公海待领客户',
      metricValue: `${data?.poolCustomers ?? 0} 家`,
      inspectLabel: '进入客户 360',
      payload: { path: '/crm/customers' },
      children: [
        {
          id: 'crm-node-leads',
          name: '线索获客与公海',
          subtitle: `活跃线索 ${data?.activeLeads ?? 0} 条`,
          status: (data?.activeLeads ?? 0) > 0 ? 'active' : 'idle',
          activity: `公海池 ${data?.poolCustomers ?? 0} 家待认领转化`,
          progress: Math.min(1, ((data?.activeLeads ?? 0) + 1) / ((data?.totalCustomers ?? 1) + (data?.activeLeads ?? 1))),
          progressLabel: `${data?.activeLeads ?? 0} 线索`,
          inspectLabel: '线索与营销',
          payload: { path: '/crm/leads' },
        },
        {
          id: 'crm-node-opp',
          name: '商机推进与报价',
          subtitle: `${data?.openOpportunities ?? 0} 个推进中`,
          status: 'active',
          activity: `管道总额 ${fmtMoney(data?.pipelineAmount)}`,
          progress: 0.68,
          progressLabel: fmtMoney(data?.pipelineAmount),
          last: { from: '线索池', text: `已转化至 ${funnel.length} 个销售阶段` },
          inspectLabel: '商机与报价',
          payload: { path: '/crm/opportunities' },
        },
        {
          id: 'crm-node-rec',
          name: '合同回款与账龄',
          subtitle: `待收 ${fmtMoney(data?.pendingReceivableAmount)}`,
          status: (data?.overdueReceivableAmount ?? 0) > 0 ? 'waiting' : 'active',
          activity:
            (data?.overdueReceivableAmount ?? 0) > 0
              ? `逾期预警 ${fmtMoney(data?.overdueReceivableAmount)}`
              : `本月实收 ${fmtMoney(data?.receivedAmountThisMonth)}`,
          progress: recRatio,
          progressLabel: `${Math.round(recRatio * 100)}% 回款`,
          inspectLabel: '回款与绩效',
          payload: { path: '/crm/receivables' },
        },
        {
          id: 'crm-node-srv',
          name: '续约与服务工单',
          subtitle: `90日续约 ${data?.expiringRenewalCount ?? 0} 单`,
          status: (data?.overdueTicketCount ?? 0) > 0 ? 'failed' : (data?.openTicketCount ?? 0) > 0 ? 'waiting' : 'done',
          activity: `待处工单 ${data?.openTicketCount ?? 0} 张 · SLA 超时 ${data?.overdueTicketCount ?? 0} 张`,
          progress: (data?.overdueTicketCount ?? 0) > 0 ? 0.96 : 0.45,
          progressLabel: `${data?.openTicketCount ?? 0} 工单`,
          inspectLabel: '客服工单中心',
          payload: { path: '/crm/service' },
        },
      ],
    };
  }, [crmTopoView, data, maxStageAmount]);

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="销售仪表盘"
        extraLeft={<span className="hidden text-xs text-muted-foreground lg:inline">全链路销售漏斗、回款账龄、续约窗口与服务时限实时总览</span>}
        actions={
          <div className="flex items-center gap-2">
            <Button
              size="sm"
              variant="outline"
              onClick={() => {
                void overviewQuery.refetch();
                void lostQuery.refetch();
              }}
            >
              <IconRefresh className="mr-1.5 size-4" />
              刷新数据
            </Button>
            <Button size="sm" onClick={() => navigate('/crm/opportunities')}>
              商机与报价工作台
              <IconArrowRight className="ml-1.5 size-4" />
            </Button>
          </div>
        }
      />

      <div className="min-w-0 flex-1 space-y-4 p-4">

      {data?.degradedModules && data.degradedModules.length > 0 && (
        <Alert variant="warning">
          <AlertDescription>
            部分跨模块数据源暂时降级（{data.degradedModules.join('、')}），CRM 核心指标已正常展示。
          </AlertDescription>
        </Alert>
      )}

      {overviewQuery.isLoading ? (
        <div className="space-y-3">
          <Skeleton className="h-[250px] w-full rounded-[16px]" />
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            {Array.from({ length: 4 }).map((_, idx) => (
              <Skeleton key={idx} className="h-24 w-full rounded-[12px]" />
            ))}
          </div>
        </div>
      ) : (
        <>
          <div className="rounded-[18px] bg-muted/60 p-1.5">
            <div className="rounded-[14px] border border-border bg-card px-5 py-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)]">
              <AgentCrew
                root={crmCrewRoot}
                handoffs={crmHandoffs}
                projects={crmCrewProjects}
                project={crmTopoView}
                onProjectChange={(id) => setCrmTopoView(id as 'full' | 'funnel')}
                unitLabel="管线环节"
                onSteer={(node, action, msg) => {
                  const p = node.payload as { path?: string } | undefined;
                  if (action === 'message' && msg) {
                    const seq = ++crmSeqRef.current;
                    setCrmHandoffs((prev) => [
                      ...prev.slice(-6),
                      { id: `crm-dash-${seq}`, from: crmCrewRoot.id, to: node.id, label: msg },
                    ]);
                    toast({ message: `已记录经营督办至「${node.name}」：${msg}`, state: 'success' });
                    return;
                  }
                  if (p?.path) navigate(p.path);
                }}
              />
            </div>
          </div>
          <MetricsDashboard
            title="销售与回款交互指标盘"
            subtitle="点选上方任意指标卡片切换趋势曲线，支持面积 / 柱状与加权对比"
            metrics={crmMetricsProps.metrics}
            defaultMetricId="pipeline"
            leftListTitle="各销售阶段管道占比"
            leftList={crmMetricsProps.leftList}
            rightListTitle="丢单归因结构拆解"
            rightList={crmMetricsProps.rightList}
            onExport={(metricId) => toast({ message: `已准备导出 CRM 指标摘要（${metricId}）`, state: 'info' })}
          />
          <KpiBoard items={kpiItems} />
        </>
      )}

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
        <Card className="lg:col-span-7">
          <CardHeader className="pb-3">
            <div className="flex items-center justify-between">
              <div>
                <CardTitle className="flex items-center gap-2 text-sm font-semibold">
                  <IconChartBar className="size-4 text-primary" />
                  销售阶段漏斗分布
                </CardTitle>
                <CardDescription>按商机阶段统计数量、预计金额与加权预测额</CardDescription>
              </div>
              <Button size="sm" variant="ghost" onClick={() => navigate('/crm/opportunities')}>
                进入看板
              </Button>
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
            {overviewQuery.isLoading ? (
              <Skeleton className="h-52 w-full" />
            ) : (
              <>
                {(data?.funnel ?? []).length > 0 ? (
                  <StandardChart
                    chartType="FUNNEL"
                    height={220}
                    rows={(data?.funnel ?? []).map((stage) => ({
                      stage: stage.stageLabel || labelOf(stage.stage, CRM_STAGE_LABELS),
                      amount: Number(stage.totalAmount || 0),
                    }))}
                    dimensionKey="stage"
                    metricKeys={['amount']}
                  />
                ) : null}
                <div className="space-y-2.5">
                  {(data?.funnel ?? []).map((stage) => {
                    const amount = Number(stage.totalAmount || 0);
                    const pct = Math.min(100, Math.round((amount / maxStageAmount) * 100));
                    return (
                      <div key={stage.stage} className="space-y-1">
                        <div className="flex items-center justify-between text-xs">
                          <div className="flex items-center gap-2">
                            <span className="font-medium text-foreground">
                              {stage.stageLabel || labelOf(stage.stage, CRM_STAGE_LABELS)}
                            </span>
                            <Badge tone="neutral">{stage.count} 个</Badge>
                          </div>
                          <div className="flex items-center gap-3 tabular-nums">
                            <span className="font-medium text-foreground">{fmtMoney(amount)}</span>
                            <span className="text-muted-foreground">加权 {fmtMoney(stage.weightedAmount)}</span>
                          </div>
                        </div>
                        <div className="h-2 w-full overflow-hidden rounded-full bg-muted">
                          <div
                            className="cf-viz-seg-grow h-full rounded-full bg-foreground"
                            style={{ width: `${Math.max(stage.count > 0 ? 4 : 0, pct)}%` }}
                          />
                        </div>
                      </div>
                    );
                  })}
                </div>
              </>
            )}
          </CardContent>
        </Card>

        <Card className="lg:col-span-5">
          <CardHeader className="pb-3">
            <CardTitle className="text-sm font-semibold">回款账龄结构 & 输单归因</CardTitle>
            <CardDescription>未收回款按逾期区间分布及近期输单主要原因</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {(data?.agingBuckets ?? []).length > 0 ? (
              <StandardChart
                chartType="BAR"
                height={180}
                rows={(data?.agingBuckets ?? []).map((bucket) => ({
                  bucket: bucket.label,
                  amount: Number(bucket.amount || 0),
                }))}
                dimensionKey="bucket"
                metricKeys={['amount']}
              />
            ) : null}
            <div className="grid grid-cols-2 gap-2.5">
              {(data?.agingBuckets ?? []).map((bucket) => (
                <div key={bucket.code} className="rounded-[8px] border border-border bg-muted/20 p-2.5">
                  <div className="text-xs text-muted-foreground">{bucket.label}</div>
                  <div className="mt-1 flex items-baseline justify-between">
                    <span className="text-sm font-semibold tabular-nums text-foreground">{fmtMoney(bucket.amount)}</span>
                    <span className="text-[11px] text-muted-foreground">{bucket.count} 笔</span>
                  </div>
                </div>
              ))}
            </div>

            {lostQuery.data && lostQuery.data.byReason?.length > 0 && (
              <div className="space-y-2 border-t border-border pt-3">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-medium text-foreground">Top 输单原因</span>
                  <span className="text-muted-foreground">
                    共 {lostQuery.data.totalCount} 单 · {fmtMoney(lostQuery.data.totalAmount)}
                  </span>
                </div>
                <StandardChart
                  chartType="PIE"
                  height={190}
                  rows={lostQuery.data.byReason.slice(0, 6).map((item) => ({
                    reason: item.reasonName || '其他原因',
                    count: Number(item.count || 0),
                  }))}
                  dimensionKey="reason"
                  metricKeys={['count']}
                />
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader className="pb-3">
            <CardTitle className="flex items-center gap-2 text-sm font-semibold">
              <IconChecklist className="size-4 text-primary" />
              销售待推进事项
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-2">
            {(data?.todos ?? []).length === 0 ? (
              <p className="py-6 text-center text-xs text-muted-foreground">暂无待推进事项</p>
            ) : (
              (data?.todos ?? []).map((todo) => (
                <div
                  key={todo.id}
                  className="flex items-center justify-between gap-3 rounded-[8px] border border-border p-2.5 hover:bg-muted/30 cursor-pointer"
                  onClick={() => navigate(todo.path)}
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <Badge tone="info">{todo.sourceLabel}</Badge>
                      <span className="truncate text-sm font-medium text-foreground">{todo.title}</span>
                    </div>
                    {todo.description && <p className="mt-0.5 truncate text-xs text-muted-foreground">{todo.description}</p>}
                  </div>
                  <Badge tone="neutral">{labelOf(todo.status, COMMON_STATUS_LABELS)}</Badge>
                </div>
              ))
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-3">
            <CardTitle className="flex items-center gap-2 text-sm font-semibold">
              <IconAlertTriangle className="size-4 text-[var(--error)]" />
              逾期与 SLA 风险预警
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-2">
            {(data?.risks ?? []).length === 0 ? (
              <p className="py-6 text-center text-xs text-muted-foreground">当前无高危风险预警</p>
            ) : (
              (data?.risks ?? []).map((risk) => (
                <div
                  key={risk.id}
                  className="flex items-center justify-between gap-3 rounded-[8px] border border-border p-2.5 hover:bg-muted/30 cursor-pointer"
                  onClick={() => navigate(risk.path)}
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <Badge tone={riskTone(risk.level)}>{risk.sourceLabel}</Badge>
                      <span className="truncate text-sm font-medium text-foreground">{risk.title}</span>
                    </div>
                    {risk.description && <p className="mt-0.5 truncate text-xs text-muted-foreground">{risk.description}</p>}
                  </div>
                  <IconArrowRight className="size-4 shrink-0 text-muted-foreground" />
                </div>
              ))
            )}
          </CardContent>
        </Card>
      </div>
      </div>
    </div>
  );
}

export default CrmDashboardPage;
