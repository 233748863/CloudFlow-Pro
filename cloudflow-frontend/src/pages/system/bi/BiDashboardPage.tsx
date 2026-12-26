import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconChartBar,
  IconLayoutDashboard,
  IconPlus,
  IconRefresh,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { MetricsDashboard, type MetricsKpiSeries, type MetricsRankItem } from '@/components/ui/metrics-dashboard';
import { toast } from '@/components/ui/toast';
import {
  deleteBiChart,
  getBiChartPage,
  getBiDashboardPage,
  getBiDatasets,
  renderBiDashboard,
  saveBiChart,
  saveBiDashboard,
  type BiChartVO,
  type BiDashboardChartRenderVO,
} from '@/services/system/bi';
import { getErrorMessage } from '@/utils/errorMessage';

function ChartCardBody({ item }: { item: BiDashboardChartRenderVO }) {
  if (item.error) {
    return (
      <div className="rounded-[6px] border border-red-200 bg-red-50/70 p-3 text-xs text-red-700">
        {item.error}
      </div>
    );
  }
  const rows = item.result?.rows ?? [];
  const columns = item.result?.columns ?? (rows[0] ? Object.keys(rows[0]) : []);
  if (rows.length === 0) {
    return <div className="py-8 text-center text-xs text-muted-foreground">暂无统计数据</div>;
  }

  if (item.chart?.chartType === 'KPI') {
    const first = rows[0];
    const entries = Object.entries(first).slice(0, 4);
    return (
      <div className="grid grid-cols-2 gap-3">
        {entries.map(([k, v]) => (
          <div key={k} className="rounded-[6px] border border-border bg-muted/30 p-3">
            <div className="truncate text-xs text-muted-foreground">{k}</div>
            <div className="mt-1 text-xl font-semibold tabular-nums text-foreground">
              {String(v ?? '-')}
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (item.chart?.chartType === 'BAR' || item.chart?.chartType === 'LINE' || item.chart?.chartType === 'AREA') {
    const labelKey = columns[0];
    const valueKey = columns[1] ?? columns[0];
    const numericVals = rows.map((r) => Number(r[valueKey]) || 0);
    const maxVal = Math.max(1, ...numericVals);
    return (
      <div className="space-y-2">
        {rows.slice(0, 8).map((row, idx) => {
          const val = Number(row[valueKey]) || 0;
          const pct = Math.max(2, Math.round((val / maxVal) * 100));
          return (
            <div key={idx} className="space-y-0.5 text-xs">
              <div className="flex items-center justify-between">
                <span className="truncate text-foreground">{String(row[labelKey] ?? '-')}</span>
                <span className="font-medium tabular-nums text-muted-foreground">{val}</span>
              </div>
              <div className="h-2 w-full overflow-hidden rounded-full bg-muted">
                <div className="h-full rounded-full bg-primary" style={{ width: `${pct}%` }} />
              </div>
            </div>
          );
        })}
      </div>
    );
  }

  return (
    <div className="max-h-56 overflow-auto rounded-[6px] border border-border">
      <table className="w-full text-left text-xs">
        <thead className="bg-muted/60 text-muted-foreground">
          <tr>
            {columns.slice(0, 6).map((col) => (
              <th key={col} className="px-2.5 py-1.5 font-medium">{col}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.slice(0, 10).map((row, idx) => (
            <tr key={idx} className="border-t border-border/60">
              {columns.slice(0, 6).map((col) => (
                <td key={col} className="px-2.5 py-1.5 tabular-nums">{String(row[col] ?? '-')}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export default function BiDashboardPage() {
  const queryClient = useQueryClient();
  const [selectedDashboardId, setSelectedDashboardId] = React.useState<number | null>(null);
  const [chartDrawerOpen, setChartDrawerOpen] = React.useState(false);
  const [createDashOpen, setCreateDashOpen] = React.useState(false);
  const [dashForm, setDashForm] = React.useState({ dashboardName: '', description: '' });
  const [createChartOpen, setCreateChartOpen] = React.useState(false);
  const [chartForm, setChartForm] = React.useState({ chartName: '', datasetCode: '', chartType: 'BAR', description: '' });

  const dashboardsQuery = useQuery({
    queryKey: ['bi', 'dashboards'],
    queryFn: () => getBiDashboardPage({ pageNum: 1, pageSize: 50 }),
  });

  const dashboards = dashboardsQuery.data?.items ?? [];

  React.useEffect(() => {
    if (!selectedDashboardId && dashboards.length > 0) {
      setSelectedDashboardId(dashboards[0].id);
    }
  }, [dashboards, selectedDashboardId]);

  // 单次聚合请求并发渲染整页仪表盘（彻底消除 61 请求风暴）
  const renderQuery = useQuery({
    queryKey: ['bi', 'dashboard-render', selectedDashboardId],
    queryFn: () => renderBiDashboard(selectedDashboardId!),
    enabled: Boolean(selectedDashboardId),
  });

  const chartsQuery = useQuery({
    queryKey: ['bi', 'charts'],
    queryFn: () => getBiChartPage({ pageNum: 1, pageSize: 100 }),
    enabled: chartDrawerOpen,
  });

  const datasetsQuery = useQuery({
    queryKey: ['bi', 'datasets'],
    queryFn: getBiDatasets,
    enabled: createChartOpen,
  });

  const createDashMutation = useMutation({
    mutationFn: () => saveBiDashboard({ ...dashForm, items: [] }, false),
    onSuccess: async () => {
      toast.success('仪表盘已创建');
      setCreateDashOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['bi', 'dashboards'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建仪表盘失败')),
  });

  const createChartMutation = useMutation({
    mutationFn: () => saveBiChart({ ...chartForm, config: {} }, false),
    onSuccess: async () => {
      toast.success('图表已创建');
      setCreateChartOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['bi', 'charts'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建图表失败')),
  });

  const deleteChartMutation = useMutation({
    mutationFn: (chart: BiChartVO) => deleteBiChart(chart.id, chart.version ?? 0),
    onSuccess: async () => {
      toast.success('图表已删除');
      await queryClient.invalidateQueries({ queryKey: ['bi', 'charts'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除图表失败')),
  });

  const chartColumns: DataTableColumn<BiChartVO>[] = [
    { key: 'chartName', title: '图表名称', render: (row) => <span className="font-medium">{row.chartName}</span> },
    { key: 'datasetCode', title: '数据集', render: (row) => <span className="font-mono text-xs">{row.datasetCode}</span> },
    { key: 'chartType', title: '类型', width: 85, render: (row) => <Badge tone="info">{row.chartType}</Badge> },
    {
      key: 'actions',
      title: '操作',
      width: 70,
      align: 'right',
      render: (row) => (
        <Button size="icon-xs" variant="ghost" onClick={() => deleteChartMutation.mutate(row)}>
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  const renderedItems = renderQuery.data?.items ?? [];

  const biMetricsSummary = React.useMemo(() => {
    const kpiSeries: MetricsKpiSeries[] = [];
    const ranks: MetricsRankItem[] = [];
    for (const item of renderedItems) {
      const rows = item.result?.rows ?? [];
      if (rows.length === 0 || item.error) continue;
      const cols = item.result?.columns ?? Object.keys(rows[0] || {});
      const labelKey = cols[0];
      const valKey = cols[1] ?? cols[0];
      const pts = rows.slice(0, 14).map((r, i) => ({
        label: String(r[labelKey] ?? `#${i + 1}`).slice(0, 8),
        value: Number(r[valKey]) || 0,
      }));
      const total = pts.reduce((s, p) => s + p.value, 0);
      kpiSeries.push({
        id: String(item.chart?.id ?? kpiSeries.length),
        label: item.chart?.chartName || `指标组 ${kpiSeries.length + 1}`,
        value: total,
        points: pts,
      });
      if (ranks.length === 0) {
        const sumPos = Math.max(1, pts.reduce((s, p) => s + Math.max(0, p.value), 0));
        for (const p of pts.slice(0, 5)) {
          ranks.push({ name: p.label, valueText: String(p.value), share: Math.max(0, p.value) / sumPos });
        }
      }
    }
    return { kpiSeries: kpiSeries.slice(0, 4), ranks };
  }, [renderedItems]);

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="BI 经营分析仪表盘"
        extraLeft={
          dashboards.length > 0 ? (
            <Select
              value={selectedDashboardId ? String(selectedDashboardId) : ''}
              onValueChange={(v) => setSelectedDashboardId(v ? Number(v) : null)}
            >
              <SelectTrigger className="w-56"><SelectValue placeholder="切换仪表盘" /></SelectTrigger>
              <SelectContent>
                {dashboards.map((d) => (
                  <SelectItem key={d.id} value={String(d.id)}>{d.dashboardName}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          ) : null
        }
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => setChartDrawerOpen(true)}>
              <IconChartBar className="size-3.5" />
              图表库
            </Button>
            <Button size="sm" variant="outline" onClick={() => void renderQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新数据
            </Button>
            <Button size="sm" onClick={() => { setDashForm({ dashboardName: '', description: '' }); setCreateDashOpen(true); }}>
              <IconPlus className="size-3.5" />
              新建仪表盘
            </Button>
          </>
        }
      />

      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4">
        {!renderQuery.isLoading && biMetricsSummary.kpiSeries.length > 0 ? (
          <MetricsDashboard
            title={dashboards.find((d) => d.id === selectedDashboardId)?.dashboardName || 'BI 交互式指标总览'}
            subtitle="实时聚合当前仪表盘图表数据，点选卡片切换面积 / 柱状视图"
            metrics={biMetricsSummary.kpiSeries}
            leftListTitle="首表维度占比排行"
            leftList={biMetricsSummary.ranks}
            rightListTitle="已装配图表清单"
            rightList={renderedItems.slice(0, 5).map((it) => ({
              name: it.chart?.chartName || '未命名图表',
              valueText: `${it.result?.rows?.length ?? 0} 行`,
              share: Math.min(1, Math.max(0.12, (it.result?.rows?.length ?? 1) / 20)),
            }))}
          />
        ) : null}
        {renderQuery.isLoading ? (
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            {Array.from({ length: 4 }).map((_, i) => (
              <Card key={i}>
                <CardHeader><Skeleton className="h-4 w-36" /></CardHeader>
                <CardContent><Skeleton className="h-36 w-full" /></CardContent>
              </Card>
            ))}
          </div>
        ) : (renderQuery.data?.items ?? []).length === 0 ? (
          <Card>
            <CardContent className="flex flex-col items-center justify-center py-14 text-center">
              <IconLayoutDashboard className="mb-2 size-8 text-slate-300" stroke={1.5} />
              <div className="text-sm font-medium text-foreground">当前仪表盘暂无图表组件</div>
              <div className="mt-1 text-xs text-muted-foreground">可通过右上角「图表库」维护指标图表并绑定到仪表盘</div>
            </CardContent>
          </Card>
        ) : (
          <div className="grid grid-cols-1 gap-3 lg:grid-cols-2">
            {(renderQuery.data?.items ?? []).map((item) => (
              <Card key={item.chartId}>
                <CardHeader>
                  <div>
                    <CardTitle>{item.chart?.chartName || `图表 #${item.chartId}`}</CardTitle>
                    <CardDescription>{item.chart?.datasetCode || ''}</CardDescription>
                  </div>
                  <Badge tone="info">{item.chart?.chartType || 'CHART'}</Badge>
                </CardHeader>
                <CardContent>
                  <ChartCardBody item={item} />
                </CardContent>
              </Card>
            ))}
          </div>
        )}
      </div>

      <DetailDrawer
        open={chartDrawerOpen}
        onOpenChange={setChartDrawerOpen}
        title="BI 图表组件库"
        description="基于白名单数据集动态查询，按权限实时隔离"
        headerExtra={
          <Button size="xs" onClick={() => { setChartForm({ chartName: '', datasetCode: '', chartType: 'BAR', description: '' }); setCreateChartOpen(true); }}>
            <IconPlus className="size-3.5" />
            新建图表
          </Button>
        }
        size="lg"
      >
        <DataTablePro
          columns={chartColumns}
          data={chartsQuery.data?.items ?? []}
          rowKey={(row) => row.id}
          loading={chartsQuery.isLoading}
        />
      </DetailDrawer>

      <Dialog open={createDashOpen} onOpenChange={setCreateDashOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建 BI 仪表盘</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">仪表盘名称</label>
              <Input value={dashForm.dashboardName} onChange={(e) => setDashForm((p) => ({ ...p, dashboardName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">说明</label>
              <Input value={dashForm.description} onChange={(e) => setDashForm((p) => ({ ...p, description: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreateDashOpen(false)}>取消</Button>
            <Button disabled={createDashMutation.isPending} onClick={() => createDashMutation.mutate()}>创建</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={createChartOpen} onOpenChange={setCreateChartOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建 BI 图表</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">图表名称</label>
              <Input value={chartForm.chartName} onChange={(e) => setChartForm((p) => ({ ...p, chartName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">数据集</label>
              <Select value={chartForm.datasetCode} onValueChange={(v) => setChartForm((p) => ({ ...p, datasetCode: v || '' }))}>
                <SelectTrigger><SelectValue placeholder="选择数据集" /></SelectTrigger>
                <SelectContent>
                  {(datasetsQuery.data ?? []).map((ds) => (
                    <SelectItem key={ds.code} value={ds.code}>{ds.name} ({ds.code})</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">图表类型</label>
              <Select value={chartForm.chartType} onValueChange={(v) => setChartForm((p) => ({ ...p, chartType: v || 'BAR' }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="KPI">指标卡 (KPI)</SelectItem>
                  <SelectItem value="BAR">柱状图 (BAR)</SelectItem>
                  <SelectItem value="LINE">折线图 (LINE)</SelectItem>
                  <SelectItem value="TABLE">明细表 (TABLE)</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreateChartOpen(false)}>取消</Button>
            <Button disabled={createChartMutation.isPending} onClick={() => createChartMutation.mutate()}>创建</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
