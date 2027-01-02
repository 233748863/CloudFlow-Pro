import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAdjustmentsHorizontal,
  IconArrowDown,
  IconArrowUp,
  IconChartBar,
  IconEdit,
  IconLayoutDashboard,
  IconPlus,
  IconRefresh,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { StandardChart, type StandardChartType } from '@/components/patterns/chart/StandardChart';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import {
  deleteBiChart,
  deleteBiDashboard,
  getBiChartPage,
  getBiDashboardPage,
  getBiDatasets,
  queryBiDataset,
  renderBiDashboard,
  saveBiChart,
  saveBiDashboard,
  type BiChartVO,
  type BiDashboardItemLayout,
  type BiDashboardVO,
  type BiReportResultVO,
} from '@/services/system/bi';
import { getErrorMessage } from '@/utils/errorMessage';
import { BIZ_MODULE_LABELS, labelOf } from '@/lib/enum-labels';
import { BiSemanticDrawer } from './BiSemanticDrawer';

interface ChartFormState {
  id?: number;
  version?: number;
  chartName: string;
  datasetCode: string;
  chartType: string;
  dimension: string;
  metric: string;
  aggregate: string;
  limit: string;
  description: string;
}

const DEFAULT_CHART_FORM: ChartFormState = {
  chartName: '',
  datasetCode: '',
  chartType: 'BAR',
  dimension: '',
  metric: '',
  aggregate: 'SUM',
  limit: '12',
  description: '',
};

interface DashboardFormState {
  id?: number;
  version?: number;
  dashboardName: string;
  description: string;
  selectedChartIds: number[];
}

const DEFAULT_DASHBOARD_FORM: DashboardFormState = {
  dashboardName: '',
  description: '',
  selectedChartIds: [],
};

const CHART_TYPES: Array<{ value: string; label: string }> = [
  { value: 'BAR', label: '柱状图' },
  { value: 'LINE', label: '折线图' },
  { value: 'PIE', label: '环形/饼图' },
  { value: 'FUNNEL', label: '漏斗图' },
  { value: 'METRIC', label: '指标卡' },
  { value: 'TABLE', label: '明细表' },
];

const CHART_TYPE_LABELS: Record<string, string> = {
  BAR: '柱状图',
  LINE: '折线图',
  AREA: '面积图',
  PIE: '环形图',
  FUNNEL: '漏斗图',
  METRIC: '指标卡',
  KPI: '指标卡',
  TABLE: '明细表',
};

export default function BiDashboardPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('dashboards');
  const [selectedDashboardId, setSelectedDashboardId] = React.useState<number | null>(null);

  const [chartDialogOpen, setChartDialogOpen] = React.useState(false);
  const [isChartEdit, setIsChartEdit] = React.useState(false);
  const [chartForm, setChartForm] = React.useState<ChartFormState>(DEFAULT_CHART_FORM);

  const [dashboardDialogOpen, setDashboardDialogOpen] = React.useState(false);
  const [isDashboardEdit, setIsDashboardEdit] = React.useState(false);
  const [dashboardForm, setDashboardForm] = React.useState<DashboardFormState>(DEFAULT_DASHBOARD_FORM);
  const [semanticDrawerOpen, setSemanticDrawerOpen] = React.useState(false);
  const [semanticDatasetCode, setSemanticDatasetCode] = React.useState<string | undefined>(undefined);
  const [drillOverrides, setDrillOverrides] = React.useState<
    Record<number, { dimension: string; hierarchyName: string; levels: string[]; levelIndex: number; result: BiReportResultVO }>
  >({});
  const [drillingChartId, setDrillingChartId] = React.useState<number | null>(null);

  const formatSemanticMetricValue = (rawVal: string, formatPattern?: string) => {
    const num = Number(rawVal);
    if (!Number.isFinite(num)) return rawVal;
    switch ((formatPattern || '').toUpperCase()) {
      case 'CURRENCY_CNY':
        return `¥${num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
      case 'PERCENT_2':
        return `${(num * 100).toFixed(2)}%`;
      case 'INTEGER':
        return Math.round(num).toLocaleString('zh-CN');
      case 'HOURS':
        return `${num.toFixed(1)}h`;
      default:
        return num.toLocaleString('zh-CN', { maximumFractionDigits: 2 });
    }
  };

  const handleChartDrill = async (
    chart: BiChartVO,
    hierarchyName: string,
    levels: string[],
    targetIndex: number,
  ) => {
    if (targetIndex <= 0) {
      setDrillOverrides((prev) => {
        const next = { ...prev };
        delete next[chart.id];
        return next;
      });
      return;
    }
    const targetDimension = levels[targetIndex];
    if (!targetDimension) return;
    setDrillingChartId(chart.id);
    try {
      const result = await queryBiDataset(chart.datasetCode, {
        dimensions: [targetDimension],
        measures: chart.config?.measures ?? [],
        filters: chart.config?.filters ?? null,
        sorts: [],
        limitRows: chart.config?.limit ?? 12,
        startDate: null,
        endDate: null,
      });
      setDrillOverrides((prev) => ({
        ...prev,
        [chart.id]: {
          dimension: targetDimension,
          hierarchyName,
          levels,
          levelIndex: targetIndex,
          result,
        },
      }));
    } catch (err) {
      toast.error(getErrorMessage(err, '维度下钻查询失败'));
    } finally {
      setDrillingChartId(null);
    }
  };

  const datasetsQuery = useQuery({
    queryKey: ['bi', 'datasets'],
    queryFn: getBiDatasets,
  });

  const dashboardsQuery = useQuery({
    queryKey: ['bi', 'dashboards'],
    queryFn: () => getBiDashboardPage({ pageNum: 1, pageSize: 50 }),
  });

  const chartsQuery = useQuery({
    queryKey: ['bi', 'charts'],
    queryFn: () => getBiChartPage({ pageNum: 1, pageSize: 50 }),
  });

  const activeDashboardId = selectedDashboardId ?? dashboardsQuery.data?.items?.[0]?.id ?? null;

  const renderQuery = useQuery({
    queryKey: ['bi', 'render', activeDashboardId],
    queryFn: () => renderBiDashboard(activeDashboardId!),
    enabled: Boolean(activeDashboardId && activeTab === 'dashboards'),
  });

  const selectedDataset = React.useMemo(
    () => (datasetsQuery.data ?? []).find((d) => d.code === chartForm.datasetCode),
    [datasetsQuery.data, chartForm.datasetCode],
  );

  const saveChartMutation = useMutation({
    mutationFn: () => {
      if (!chartForm.chartName.trim() || !chartForm.datasetCode) {
        throw new Error('请填写图表名称并选择数据集');
      }
      if (!chartForm.metric) {
        throw new Error('请选择聚合指标');
      }
      const metricDef = selectedDataset?.metrics?.find((m) => m.code === chartForm.metric);
      const aggregate = chartForm.aggregate || metricDef?.aggregation || metricDef?.aggregates?.[0] || 'COUNT';
      return saveBiChart(
        {
          id: isChartEdit ? chartForm.id : undefined,
          version: isChartEdit ? (chartForm.version ?? 0) : 0,
          chartName: chartForm.chartName.trim(),
          datasetCode: chartForm.datasetCode,
          chartType: chartForm.chartType,
          dimensions: chartForm.chartType === 'METRIC' ? [] : (chartForm.dimension ? [chartForm.dimension] : []),
          measures: [{ field: chartForm.metric, aggregate }],
          limit: Number(chartForm.limit) || 12,
        },
        isChartEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isChartEdit ? '图表已更新' : '图表已创建');
      setChartDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['bi'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存图表失败')),
  });

  const [deleteTarget, setDeleteTarget] = React.useState<
    | { kind: 'chart'; chart: BiChartVO }
    | { kind: 'dashboard'; dashboard: BiDashboardVO }
    | null
  >(null);

  const deleteChartMutation = useMutation({
    mutationFn: (chart: BiChartVO) => deleteBiChart(chart.id, chart.version ?? 0),
    onSuccess: async () => {
      toast.success('图表已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['bi'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除图表失败')),
  });

  const saveDashboardMutation = useMutation({
    mutationFn: () => {
      if (!dashboardForm.dashboardName.trim()) {
        throw new Error('请填写看板名称');
      }
      const items: BiDashboardItemLayout[] = dashboardForm.selectedChartIds.map((chartId, idx) => ({
        chartId,
        gridX: (idx % 2) * 6,
        gridY: Math.floor(idx / 2) * 4,
        gridW: 6,
        gridH: 4,
      }));
      return saveBiDashboard(
        {
          id: isDashboardEdit ? dashboardForm.id : undefined,
          version: isDashboardEdit ? (dashboardForm.version ?? 0) : 0,
          dashboardName: dashboardForm.dashboardName.trim(),
          description: dashboardForm.description.trim() || undefined,
          items,
        },
        isDashboardEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isDashboardEdit ? 'BI 看板布局已更新' : 'BI 看板已创建');
      setDashboardDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['bi'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存看板失败')),
  });

  const deleteDashboardMutation = useMutation({
    mutationFn: (dash: BiDashboardVO) => deleteBiDashboard(dash.id, dash.version ?? 0),
    onSuccess: async () => {
      toast.success('看板已删除');
      setDeleteTarget(null);
      setSelectedDashboardId(null);
      await queryClient.invalidateQueries({ queryKey: ['bi'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除看板失败')),
  });

  const openCreateChart = () => {
    const firstDs = datasetsQuery.data?.[0];
    const firstMetric = firstDs?.metrics?.[0];
    setIsChartEdit(false);
    setChartForm({
      ...DEFAULT_CHART_FORM,
      datasetCode: firstDs?.code || '',
      dimension: firstDs?.dimensions?.[0]?.code || '',
      metric: firstMetric?.code || '',
      aggregate: firstMetric?.aggregation || firstMetric?.aggregates?.[0] || 'COUNT',
    });
    setChartDialogOpen(true);
  };

  const openEditChart = (chart: BiChartVO) => {
    const ds = (datasetsQuery.data ?? []).find((d) => d.code === chart.datasetCode);
    const existingMeasure = chart.config?.measures?.[0];
    const metricCode = existingMeasure?.field || chart.config?.metrics?.[0] || '';
    const metricDef = ds?.metrics?.find((m) => m.code === metricCode);
    setIsChartEdit(true);
    setChartForm({
      id: chart.id,
      version: chart.version ?? 0,
      chartName: chart.chartName,
      datasetCode: chart.datasetCode,
      chartType: chart.chartType || 'BAR',
      dimension: chart.config?.dimensions?.[0] || '',
      metric: metricCode,
      aggregate: existingMeasure?.aggregate || metricDef?.aggregation || metricDef?.aggregates?.[0] || 'COUNT',
      limit: String(chart.config?.limit ?? 12),
      description: chart.description || '',
    });
    setChartDialogOpen(true);
  };

  const openCreateDashboard = () => {
    setIsDashboardEdit(false);
    setDashboardForm(DEFAULT_DASHBOARD_FORM);
    setDashboardDialogOpen(true);
  };

  const openEditDashboard = (dash: BiDashboardVO) => {
    const renderedItems = renderQuery.data?.dashboard?.id === dash.id ? renderQuery.data.items : undefined;
    const existingIds = (dash.items ?? renderedItems ?? []).map((item) => item.chartId);
    setIsDashboardEdit(true);
    setDashboardForm({
      id: dash.id,
      version: dash.version ?? 0,
      dashboardName: dash.dashboardName,
      description: dash.description || '',
      selectedChartIds: existingIds,
    });
    setDashboardDialogOpen(true);
  };

  const toggleDashboardChart = (chartId: number) => {
    setDashboardForm((prev) => ({
      ...prev,
      selectedChartIds: prev.selectedChartIds.includes(chartId)
        ? prev.selectedChartIds.filter((id) => id !== chartId)
        : [...prev.selectedChartIds, chartId],
    }));
  };

  const moveDashboardChart = (index: number, delta: -1 | 1) => {
    setDashboardForm((prev) => {
      const next = [...prev.selectedChartIds];
      const target = index + delta;
      if (target < 0 || target >= next.length) return prev;
      [next[index], next[target]] = [next[target], next[index]];
      return { ...prev, selectedChartIds: next };
    });
  };

  const datasetByCode = React.useMemo(() => {
    const map = new Map<string, { name: string; dimLabels: Record<string, string>; metricLabels: Record<string, string> }>();
    for (const ds of datasetsQuery.data ?? []) {
      const dimLabels: Record<string, string> = {};
      const metricLabels: Record<string, string> = {};
      for (const d of ds.dimensions ?? []) dimLabels[d.code] = d.label;
      for (const m of ds.metrics ?? []) metricLabels[m.code] = m.label;
      map.set(ds.code, { name: ds.name, dimLabels, metricLabels });
    }
    return map;
  }, [datasetsQuery.data]);

  const chartColumns: DataTableColumn<BiChartVO>[] = [
    { key: 'chartName', title: '图表名称', render: (row) => <span className="font-medium">{row.chartName}</span> },
    {
      key: 'datasetCode',
      title: '数据集',
      width: 190,
      render: (row) => <span className="text-xs">{datasetByCode.get(row.datasetCode)?.name || row.datasetCode}</span>,
    },
    {
      key: 'chartType',
      title: '类型',
      width: 95,
      render: (row) => <Badge tone="info">{CHART_TYPE_LABELS[row.chartType] || row.chartType}</Badge>,
    },
    {
      key: 'config',
      title: '维度 / 指标',
      render: (row) => {
        const meta = datasetByCode.get(row.datasetCode);
        const dims = (row.config?.dimensions ?? []).map((c) => meta?.dimLabels[c] || c);
        const mets = (row.config?.metrics ?? []).map((c) => meta?.metricLabels[c] || c);
        return (
          <span className="text-xs text-muted-foreground">
            维度: {dims.join('、') || '无'} · 指标: {mets.join('、') || '无'}
          </span>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEditChart(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget({ kind: 'chart', chart: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const activeDashboard = (dashboardsQuery.data?.items ?? []).find((d) => d.id === activeDashboardId) ?? null;

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="BI 经营看板与自助报表"
        subtitle="基于语义指标集灵活编排多维经营看板、自助可视化图表与可复用分析数据集"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['bi'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button
              size="sm"
              variant="outline"
              onClick={() => {
                setSemanticDatasetCode(datasetsQuery.data?.[0]?.code);
                setSemanticDrawerOpen(true);
              }}
            >
              <IconAdjustmentsHorizontal className="size-3.5" />
              语义指标治理
            </Button>
            <Button size="sm" variant="outline" onClick={openCreateChart}>
              <IconChartBar className="size-3.5" />
              新建图表
            </Button>
            <Button size="sm" onClick={openCreateDashboard}>
              <IconPlus className="size-3.5" />
              新建看板
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="dashboards">经营看板</TabsTrigger>
            <TabsTrigger value="charts">图表组件库</TabsTrigger>
            <TabsTrigger value="datasets">可用数据集</TabsTrigger>
          </TabsList>

          <TabsContent value="dashboards" className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                {(dashboardsQuery.data?.items ?? []).map((dash) => (
                  <Button
                    key={dash.id}
                    size="xs"
                    variant={dash.id === activeDashboardId ? 'default' : 'outline'}
                    onClick={() => setSelectedDashboardId(dash.id)}
                  >
                    <IconLayoutDashboard className="size-3.5" />
                    {dash.dashboardName}
                  </Button>
                ))}
              </div>
              {activeDashboard ? (
                <div className="flex items-center gap-1.5">
                  <Button size="xs" variant="outline" onClick={() => openEditDashboard(activeDashboard)}>
                    <IconEdit className="size-3.5" />
                    编排图表
                  </Button>
                  <Button size="xs" variant="ghost" title="删除看板" onClick={() => setDeleteTarget({ kind: 'dashboard', dashboard: activeDashboard })}>
                    <IconTrash className="size-3.5 text-destructive" />
                  </Button>
                </div>
              ) : null}
            </div>

            {renderQuery.isLoading ? (
              <Card className="p-8 text-center text-xs text-muted-foreground">
                正在加载看板图表数据…
              </Card>
            ) : renderQuery.data?.items?.length ? (
              <div className="grid grid-cols-1 gap-3 lg:grid-cols-2">
                {renderQuery.data.items.map((item) => {
                  const drillState = drillOverrides[item.chartId];
                  const activeResult = drillState?.result ?? item.result;
                  const rows = activeResult?.rows ?? [];
                  const chartType = (item.chart?.chartType || 'BAR').toUpperCase();
                  const dimKey = activeResult?.dimensionKey;
                  const metricKeys = activeResult?.metricKeys;
                  const computedMetrics = activeResult?.computedMetrics ?? [];
                  const currentDimCode = drillState?.dimension ?? item.chart?.config?.dimensions?.[0];
                  const matchedHierarchy = (item.result?.drillHierarchies ?? []).find(
                    (h) => currentDimCode && h.levelColumns.includes(currentDimCode),
                  );
                  const currentLevelIdx = matchedHierarchy && currentDimCode
                    ? matchedHierarchy.levelColumns.indexOf(currentDimCode)
                    : -1;
                  const canDrillDown = Boolean(
                    item.chart && matchedHierarchy && currentLevelIdx >= 0 && currentLevelIdx < matchedHierarchy.levelColumns.length - 1,
                  );
                  const canDrillUp = Boolean(item.chart && drillState && drillState.levelIndex > 0);
                  const meta = item.chart ? datasetByCode.get(item.chart.datasetCode) : undefined;
                  return (
                    <Card key={item.chartId}>
                      <CardHeader className="pb-2">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <CardTitle className="text-sm">{item.chart?.chartName || `图表 #${item.chartId}`}</CardTitle>
                            {drillState ? (
                              <Badge tone="info">
                                已下钻：{meta?.dimLabels[drillState.dimension] || drillState.dimension}
                              </Badge>
                            ) : null}
                          </div>
                          <div className="flex items-center gap-1.5">
                            {canDrillUp && item.chart && matchedHierarchy ? (
                              <Button
                                size="xs"
                                variant="ghost"
                                disabled={drillingChartId === item.chartId}
                                onClick={() =>
                                  void handleChartDrill(
                                    item.chart!,
                                    matchedHierarchy.hierarchyName,
                                    matchedHierarchy.levelColumns,
                                    (drillState?.levelIndex ?? 1) - 1,
                                  )
                                }
                              >
                                <IconArrowUp className="size-3" />
                                上卷
                              </Button>
                            ) : null}
                            {canDrillDown && item.chart && matchedHierarchy ? (
                              <Button
                                size="xs"
                                variant="outline"
                                disabled={drillingChartId === item.chartId}
                                onClick={() =>
                                  void handleChartDrill(
                                    item.chart!,
                                    matchedHierarchy.hierarchyName,
                                    matchedHierarchy.levelColumns,
                                    currentLevelIdx + 1,
                                  )
                                }
                              >
                                <IconArrowDown className="size-3" />
                                下钻至 {meta?.dimLabels[matchedHierarchy.levelColumns[currentLevelIdx + 1]] || matchedHierarchy.levelColumns[currentLevelIdx + 1]}
                              </Button>
                            ) : null}
                            <Badge tone="neutral">{CHART_TYPE_LABELS[chartType] || chartType}</Badge>
                          </div>
                        </div>
                        {computedMetrics.length > 0 ? (
                          <div className="mt-1.5 flex flex-wrap gap-1.5">
                            {computedMetrics.map((cm) => (
                              <span
                                key={cm.metricCode}
                                title={cm.exprDisplay || cm.metricCode}
                                className="inline-flex items-center gap-1 rounded border border-border bg-muted/40 px-2 py-0.5 text-[11px] text-foreground"
                              >
                                <span className="text-muted-foreground">{cm.metricName}</span>
                                <span className="font-semibold tabular-nums">
                                  {formatSemanticMetricValue(cm.value, cm.formatPattern)}
                                </span>
                              </span>
                            ))}
                          </div>
                        ) : null}
                      </CardHeader>
                      <CardContent>
                        {item.error ? (
                          <div className="text-xs text-destructive">{item.error}</div>
                        ) : rows.length === 0 ? (
                          <div className="py-12 text-center text-xs text-muted-foreground">暂无统计数据</div>
                        ) : chartType === 'KPI' || chartType === 'METRIC' ? (
                          <div className="grid grid-cols-2 gap-3 py-4">
                            {Object.entries(rows[0]).map(([k, v]) => (
                              <div key={k} className="rounded border border-border bg-muted/25 p-3">
                                <div className="text-xs text-muted-foreground">{k}</div>
                                <div className="mt-1 text-xl font-semibold tabular-nums">{String(v ?? 0)}</div>
                              </div>
                            ))}
                          </div>
                        ) : chartType === 'TABLE' ? (
                          <div className="max-h-60 overflow-auto rounded border border-border text-xs">
                            <Table className="w-full border-collapse text-left">
                              <TableHeader className="bg-muted/40">
                                <TableRow>
                                  {Object.keys(rows[0]).map((col, colIdx) => (
                                    <TableHead
                                      key={col}
                                      className={cn(
                                        'border-b border-border px-2.5 py-1.5 font-medium whitespace-nowrap',
                                        colIdx === 0 && 'sticky left-0 z-10 bg-muted/95 shadow-[1px_0_0_0_var(--border)]',
                                      )}
                                    >
                                      {col}
                                    </TableHead>
                                  ))}
                                </TableRow>
                              </TableHeader>
                              <TableBody>
                                {rows.slice(0, 12).map((r, i) => (
                                  <TableRow key={i} className="border-b border-border/60 last:border-0">
                                    {Object.keys(rows[0]).map((col, colIdx) => (
                                      <TableCell
                                        key={col}
                                        className={cn(
                                          'px-2.5 py-1.5 tabular-nums whitespace-nowrap',
                                          colIdx === 0 && 'sticky left-0 z-10 bg-card font-medium shadow-[1px_0_0_0_var(--border)]',
                                        )}
                                      >
                                        {String(r[col] ?? '-')}
                                      </TableCell>
                                    ))}
                                  </TableRow>
                                ))}
                              </TableBody>
                            </Table>
                          </div>
                        ) : (
                          <StandardChart
                            chartType={(['BAR', 'LINE', 'AREA', 'PIE', 'FUNNEL', 'GAUGE'].includes(chartType)
                              ? chartType
                              : 'BAR') as StandardChartType}
                            rows={rows}
                            dimensionKey={dimKey}
                            metricKeys={metricKeys}
                            height={260}
                          />
                        )}
                      </CardContent>
                    </Card>
                  );
                })}
              </div>
            ) : (
              <Card className="p-8 text-center text-xs text-muted-foreground">
                当前看板尚未编排图表，请点击右上角「编排图表」添加图表组件。
              </Card>
            )}
          </TabsContent>

          <TabsContent value="charts" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={chartColumns}
              data={chartsQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={chartsQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="datasets" className="overflow-y-auto">
            <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
              {(datasetsQuery.data ?? []).map((ds) => (
                <Card key={ds.code}>
                  <CardHeader className="pb-2">
                    <div className="flex items-center justify-between">
                      <CardTitle className="text-sm">{ds.name}</CardTitle>
                      <Badge tone="info">{labelOf(ds.module, BIZ_MODULE_LABELS)}</Badge>
                    </div>
                  </CardHeader>
                  <CardContent className="space-y-1 text-xs text-muted-foreground">
                    <div className="font-mono">{ds.code}</div>
                    <div>维度：{ds.dimensions?.map((d) => d.label).join('、') || '-'}</div>
                    <div>指标：{ds.metrics?.map((m) => m.label).join('、') || '-'}</div>
                  </CardContent>
                </Card>
              ))}
            </div>
          </TabsContent>
        </Tabs>
      </div>

      <Dialog open={chartDialogOpen} onOpenChange={setChartDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader><DialogTitle>{isChartEdit ? '编辑 BI 图表' : '新建 BI 图表'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">图表名称 *</label>
              <Input value={chartForm.chartName} onChange={(e) => setChartForm((p) => ({ ...p, chartName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">数据集 *</label>
              <Select
                value={chartForm.datasetCode}
                onValueChange={(v) => {
                  const code = String(v ?? '');
                  const ds = (datasetsQuery.data ?? []).find((d) => d.code === code);
                  const firstMetric = ds?.metrics?.[0];
                  setChartForm((p) => ({
                    ...p,
                    datasetCode: code,
                    dimension: ds?.dimensions?.[0]?.code || '',
                    metric: firstMetric?.code || '',
                    aggregate: firstMetric?.aggregation || firstMetric?.aggregates?.[0] || 'COUNT',
                  }));
                }}
              >
                <SelectTrigger><SelectValue placeholder="选择数据集" /></SelectTrigger>
                <SelectContent>
                  {(datasetsQuery.data ?? []).map((ds) => (
                    <SelectItem key={ds.code} value={ds.code}>{ds.name}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">图表类型</label>
              <Select value={chartForm.chartType} onValueChange={(v) => setChartForm((p) => ({ ...p, chartType: String(v ?? 'BAR') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  {CHART_TYPES.map((t) => (
                    <SelectItem key={t.value} value={t.value}>{t.label}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">统计维度</label>
              <Select value={chartForm.dimension} onValueChange={(v) => setChartForm((p) => ({ ...p, dimension: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择维度" /></SelectTrigger>
                <SelectContent>
                  {(selectedDataset?.dimensions ?? []).map((d) => (
                    <SelectItem key={d.code} value={d.code}>{d.label} ({d.code})</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">聚合指标</label>
              <Select
                value={chartForm.metric}
                onValueChange={(v) => {
                  const mCode = String(v ?? '');
                  const mDef = selectedDataset?.metrics?.find((m) => m.code === mCode);
                  setChartForm((p) => ({
                    ...p,
                    metric: mCode,
                    aggregate: mDef?.aggregation || mDef?.aggregates?.[0] || 'COUNT',
                  }));
                }}
              >
                <SelectTrigger><SelectValue placeholder="选择指标" /></SelectTrigger>
                <SelectContent>
                  {(selectedDataset?.metrics ?? []).map((m) => (
                    <SelectItem key={m.code} value={m.code}>{m.label}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">最大返回条数</label>
              <Input type="number" min={1} max={100} value={chartForm.limit} onChange={(e) => setChartForm((p) => ({ ...p, limit: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">说明</label>
              <Input value={chartForm.description} onChange={(e) => setChartForm((p) => ({ ...p, description: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setChartDialogOpen(false)}>取消</Button>
            <Button disabled={saveChartMutation.isPending} onClick={() => saveChartMutation.mutate()}>保存图表</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={dashboardDialogOpen} onOpenChange={setDashboardDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader><DialogTitle>{isDashboardEdit ? '编排 BI 看板' : '新建 BI 看板'}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">看板名称 *</label>
                <Input value={dashboardForm.dashboardName} onChange={(e) => setDashboardForm((p) => ({ ...p, dashboardName: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">看板说明</label>
                <Input value={dashboardForm.description} onChange={(e) => setDashboardForm((p) => ({ ...p, description: e.target.value }))} />
              </div>
            </div>

            <div className="space-y-1.5">
              <div className="font-medium text-foreground">已选图表与展示顺序（{dashboardForm.selectedChartIds.length}）</div>
              {dashboardForm.selectedChartIds.length === 0 ? (
                <div className="rounded border border-dashed border-border p-3 text-center text-muted-foreground">请从下方图表库勾选要展示的图表</div>
              ) : (
                <div className="space-y-1">
                  {dashboardForm.selectedChartIds.map((cid, idx) => {
                    const chart = (chartsQuery.data?.items ?? []).find((c) => c.id === cid);
                    return (
                      <div key={cid} className="flex items-center justify-between rounded border border-border px-2.5 py-1.5">
                        <span className="font-medium">{idx + 1}. {chart?.chartName || `图表 #${cid}`}</span>
                        <div className="flex items-center gap-1">
                          <Button type="button" size="icon-xs" variant="ghost" disabled={idx === 0} onClick={() => moveDashboardChart(idx, -1)}>
                            <IconArrowUp className="size-3.5" />
                          </Button>
                          <Button type="button" size="icon-xs" variant="ghost" disabled={idx === dashboardForm.selectedChartIds.length - 1} onClick={() => moveDashboardChart(idx, 1)}>
                            <IconArrowDown className="size-3.5" />
                          </Button>
                          <Button type="button" size="icon-xs" variant="ghost" onClick={() => toggleDashboardChart(cid)}>
                            <IconTrash className="size-3.5 text-destructive" />
                          </Button>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>

            <div className="space-y-1.5">
              <div className="font-medium text-foreground">可选图表库</div>
              <div className="flex max-h-40 flex-wrap gap-1.5 overflow-y-auto rounded border border-border p-2">
                {(chartsQuery.data?.items ?? []).map((chart) => {
                  const selected = dashboardForm.selectedChartIds.includes(chart.id);
                  return (
                    <Button
                      key={chart.id}
                      type="button"
                      size="xs"
                      variant={selected ? 'default' : 'outline'}
                      onClick={() => toggleDashboardChart(chart.id)}
                    >
                      {chart.chartName}（{CHART_TYPE_LABELS[chart.chartType] || chart.chartType}）
                    </Button>
                  );
                })}
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDashboardDialogOpen(false)}>取消</Button>
            <Button disabled={saveDashboardMutation.isPending} onClick={() => saveDashboardMutation.mutate()}>保存看板</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
      <BiSemanticDrawer
        open={semanticDrawerOpen}
        onOpenChange={setSemanticDrawerOpen}
        datasets={datasetsQuery.data ?? []}
        initialDatasetCode={semanticDatasetCode}
      />

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title={deleteTarget?.kind === 'dashboard' ? '删除 BI 看板' : '删除图表组件'}
        description={
          deleteTarget?.kind === 'dashboard'
            ? `确定删除经营看板「${deleteTarget.dashboard.dashboardName}」吗？`
            : `确定删除图表「${deleteTarget?.chart.chartName ?? ''}」吗？引用该图表的看板将同步移除。`
        }
        destructive
        confirmLabel="确认删除"
        loading={deleteChartMutation.isPending || deleteDashboardMutation.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          if (deleteTarget.kind === 'dashboard') deleteDashboardMutation.mutate(deleteTarget.dashboard);
          else deleteChartMutation.mutate(deleteTarget.chart);
        }}
      />
    </div>
  );
}
