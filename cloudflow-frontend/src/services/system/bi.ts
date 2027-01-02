import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface BiDatasetFieldVO {
  code: string;
  label: string;
  type?: string;
  aggregation?: string;
  aggregates?: string[];
  unit?: string;
}

export interface BiDatasetVO {
  datasetId?: number;
  code: string;
  name: string;
  module: string;
  permission?: string;
  description?: string;
  availability?: string;
  message?: string;
  available?: boolean;
  dimensions: BiDatasetFieldVO[];
  metrics: BiDatasetFieldVO[];
}

export interface BiChartMeasure {
  field: string;
  aggregate: string;
}

export interface BiChartConfig {
  dimensions?: string[];
  metrics?: string[];
  measures?: BiChartMeasure[];
  filters?: Record<string, unknown> | null;
  sortBy?: string;
  sortOrder?: string;
  limit?: number;
}

export interface BiChartVO {
  id: number;
  chartId?: number;
  chartCode?: string;
  chartName: string;
  datasetCode: string;
  chartType: 'BAR' | 'LINE' | 'PIE' | 'FUNNEL' | 'METRIC' | 'TABLE' | string;
  config?: BiChartConfig;
  description?: string;
  shareScope?: string;
  editable?: boolean;
  availability?: string;
  version?: number;
  createBy?: string;
  createTime?: string;
  updateTime?: string;
}

export interface BiDashboardItemLayout {
  chartId: number;
  gridX: number;
  gridY: number;
  gridW: number;
  gridH: number;
}

export interface BiDashboardVO {
  id: number;
  dashboardId?: number;
  dashboardCode?: string;
  dashboardName: string;
  description?: string;
  shareScope?: string;
  editable?: boolean;
  isDefault?: number;
  items?: BiDashboardItemLayout[];
  version?: number;
  createBy?: string;
  createTime?: string;
  updateTime?: string;
}

export interface BiReportColumnVO {
  key: string;
  field: string;
  title: string;
  aggregate?: string | null;
  unit?: string | null;
}

export interface BiComputedMetricVO {
  metricCode: string;
  metricName: string;
  exprDisplay?: string;
  formatPattern?: string;
  value: string;
}

export interface BiDrillHierarchyVO {
  hierarchyId: number;
  hierarchyName: string;
  levelColumns: string[];
}

export interface BiReportResultVO {
  datasetCode?: string;
  columns: BiReportColumnVO[];
  rows: Array<Record<string, unknown>>;
  dimensionKey?: string;
  metricKeys?: string[];
  summary?: Record<string, unknown>;
  total?: number;
  truncated?: boolean;
  computedMetrics?: BiComputedMetricVO[];
  drillHierarchies?: BiDrillHierarchyVO[];
}

export interface BiDashboardChartRenderVO {
  chartId: number;
  gridX: number;
  gridY: number;
  gridW: number;
  gridH: number;
  chart?: BiChartVO;
  availability?: string;
  result?: BiReportResultVO;
  error?: string;
}

export interface BiDashboardRenderVO {
  dashboard: BiDashboardVO;
  items: BiDashboardChartRenderVO[];
}

/* ===== 后端原始契约类型（ReportDefinitionView / ReportResult） ===== */
interface RawDatasetField {
  code: string;
  name: string;
  type?: string;
  dimension?: boolean;
  aggregates?: string[];
  unit?: string;
}

interface RawDatasetEnvelope {
  datasetId?: number;
  definition?: {
    code: string;
    name: string;
    module: string;
    permission?: string;
    description?: string;
    fields?: RawDatasetField[];
  };
  code?: string;
  name?: string;
  module?: string;
  dimensions?: BiDatasetFieldVO[];
  metrics?: BiDatasetFieldVO[];
  availability?: string;
  message?: string;
}

interface RawChart {
  chartId?: number;
  id?: number;
  version?: number;
  name?: string;
  chartName?: string;
  type?: string;
  chartType?: string;
  datasetCode: string;
  query?: {
    dimensions?: string[];
    measures?: BiChartMeasure[];
    filters?: Record<string, unknown> | null;
    limitRows?: number;
  };
  config?: BiChartConfig;
  description?: string;
  shareScope?: string;
  editable?: boolean;
  availability?: string;
}

interface RawDashboardItem {
  chartId: number;
  gridX: number;
  gridY: number;
  gridW: number;
  gridH: number;
  chart?: RawChart;
  availability?: string;
  result?: RawReportResult;
  error?: string;
}

interface RawDashboard {
  dashboardId?: number;
  id?: number;
  version?: number;
  name?: string;
  dashboardName?: string;
  remark?: string;
  description?: string;
  shareScope?: string;
  editable?: boolean;
  items?: RawDashboardItem[];
}

interface RawReportResult {
  datasetCode?: string;
  columns?: Array<BiReportColumnVO | string>;
  rows?: Array<Record<string, unknown>>;
  truncated?: boolean;
  computedMetrics?: BiComputedMetricVO[];
  drillHierarchies?: BiDrillHierarchyVO[];
}

function adaptDataset(raw: RawDatasetEnvelope): BiDatasetVO {
  const def = raw.definition;
  if (def) {
    const fields = Array.isArray(def.fields) ? def.fields : [];
    const dimensions: BiDatasetFieldVO[] = fields
      .filter((f) => f.dimension)
      .map((f) => ({ code: f.code, label: f.name || f.code, type: f.type, unit: f.unit }));
    const metrics: BiDatasetFieldVO[] = fields
      .filter((f) => Array.isArray(f.aggregates) && f.aggregates.length > 0)
      .map((f) => ({
        code: f.code,
        label: f.name || f.code,
        type: f.type,
        aggregation: f.aggregates?.[0] || 'COUNT',
        aggregates: f.aggregates,
        unit: f.unit,
      }));
    return {
      datasetId: raw.datasetId,
      code: def.code,
      name: def.name,
      module: def.module,
      permission: def.permission,
      description: def.description,
      availability: raw.availability,
      message: raw.message,
      available: raw.availability !== 'UNAVAILABLE' && raw.availability !== 'NO_PERMISSION',
      dimensions,
      metrics,
    };
  }
  return {
    datasetId: raw.datasetId,
    code: raw.code || '',
    name: raw.name || raw.code || '',
    module: raw.module || 'SYSTEM',
    availability: raw.availability,
    message: raw.message,
    available: true,
    dimensions: raw.dimensions ?? [],
    metrics: raw.metrics ?? [],
  };
}

function adaptChart(raw: RawChart): BiChartVO {
  const id = Number(raw.chartId ?? raw.id ?? 0);
  const measures = raw.query?.measures ?? raw.config?.measures ?? [];
  const metrics = raw.config?.metrics ?? measures.map((m) => m.field);
  return {
    id,
    chartId: id,
    chartName: raw.name ?? raw.chartName ?? `图表 #${id}`,
    datasetCode: raw.datasetCode,
    chartType: (raw.type ?? raw.chartType ?? 'BAR').toUpperCase(),
    config: {
      dimensions: raw.query?.dimensions ?? raw.config?.dimensions ?? [],
      metrics,
      measures,
      filters: raw.query?.filters ?? raw.config?.filters ?? null,
      limit: raw.query?.limitRows ?? raw.config?.limit ?? 12,
    },
    description: raw.description,
    shareScope: raw.shareScope,
    editable: raw.editable,
    availability: raw.availability,
    version: raw.version ?? 0,
  };
}

function adaptDashboard(raw: RawDashboard): BiDashboardVO {
  const id = Number(raw.dashboardId ?? raw.id ?? 0);
  return {
    id,
    dashboardId: id,
    dashboardName: raw.name ?? raw.dashboardName ?? `看板 #${id}`,
    description: raw.remark ?? raw.description,
    shareScope: raw.shareScope,
    editable: raw.editable,
    version: raw.version ?? 0,
    items: (raw.items ?? []).map((it) => ({
      chartId: Number(it.chartId),
      gridX: it.gridX ?? 0,
      gridY: it.gridY ?? 0,
      gridW: it.gridW ?? 6,
      gridH: it.gridH ?? 4,
    })),
  };
}

function adaptReportResult(raw?: RawReportResult): BiReportResultVO | undefined {
  if (!raw) return undefined;
  const rawCols = Array.isArray(raw.columns) ? raw.columns : [];
  const columns: BiReportColumnVO[] = rawCols.map((c, idx) =>
    typeof c === 'string'
      ? { key: c, field: c, title: c }
      : {
          key: c.key || `col_${idx}`,
          field: c.field || c.key,
          title: c.title || c.field || c.key,
          aggregate: c.aggregate,
          unit: c.unit,
        },
  );
  const rawRows = Array.isArray(raw.rows) ? raw.rows : [];
  if (columns.length === 0) {
    return { datasetCode: raw.datasetCode, columns: [], rows: rawRows, truncated: raw.truncated };
  }
  const dimCols = columns.filter((c) => c.key.startsWith('dimension'));
  const measureCols = columns.filter((c) => c.key.startsWith('measure'));
  const rows: Array<Record<string, unknown>> = rawRows.map((r) => {
    const out: Record<string, unknown> = {};
    for (const col of columns) {
      if (col.key.startsWith('dimension')) {
        const idx = col.key.slice('dimension'.length);
        const labelVal = r[`label${idx}`];
        const dimVal = r[col.key];
        out[col.title] = (labelVal !== undefined && labelVal !== null && String(labelVal).trim() !== '')
          ? labelVal
          : (dimVal ?? '未分类');
      } else {
        const v = r[col.key];
        const num = typeof v === 'string' && v.trim() !== '' && !Number.isNaN(Number(v)) ? Number(v) : v;
        out[col.title] = num ?? 0;
      }
    }
    return out;
  });
  return {
    datasetCode: raw.datasetCode,
    columns,
    rows,
    dimensionKey: dimCols[0]?.title,
    metricKeys: measureCols.map((c) => c.title),
    total: rows.length,
    truncated: raw.truncated,
    computedMetrics: Array.isArray(raw.computedMetrics) ? raw.computedMetrics : [],
    drillHierarchies: Array.isArray(raw.drillHierarchies) ? raw.drillHierarchies : [],
  };
}

export async function getBiDatasets(): Promise<BiDatasetVO[]> {
  const list = await request.get<RawDatasetEnvelope[]>('/auth/system/reports/datasets');
  return (Array.isArray(list) ? list : []).map(adaptDataset);
}

export async function getBiChartPage(params: PageQueryParams & { keyword?: string; datasetCode?: string }): Promise<PageResult<BiChartVO>> {
  const res = await request.get<PageResult<RawChart>>('/auth/system/reports/charts', { params });
  return {
    ...res,
    items: (res?.items ?? []).map(adaptChart),
  };
}

export interface BiChartSavePayload {
  id?: number;
  version?: number;
  chartName: string;
  datasetCode: string;
  chartType: string;
  dimensions: string[];
  measures: BiChartMeasure[];
  limit?: number;
}

export function saveBiChart(payload: BiChartSavePayload, isEdit: boolean): Promise<number> {
  const body = {
    chartId: isEdit && payload.id ? String(payload.id) : null,
    version: isEdit ? (payload.version ?? 0) : 0,
    name: payload.chartName,
    type: payload.chartType,
    datasetCode: payload.datasetCode,
    query: {
      dimensions: payload.chartType === 'METRIC' ? [] : payload.dimensions,
      measures: payload.measures,
      filters: null,
      sorts: [],
      limitRows: payload.limit ?? 12,
      startDate: null,
      endDate: null,
    },
    style: {
      palette: 'PRIMARY',
      showLegend: true,
      showValues: false,
    },
  };
  return isEdit
    ? request.put<number>('/auth/system/reports/charts', body)
    : request.post<number>('/auth/system/reports/charts', body);
}

export function deleteBiChart(id: number, version: number): Promise<void> {
  return request.delete<void>(`/auth/system/reports/charts/${id}`, { params: { version } });
}

export async function getBiDashboardPage(params: PageQueryParams & { keyword?: string }): Promise<PageResult<BiDashboardVO>> {
  const res = await request.get<PageResult<RawDashboard>>('/auth/system/reports/dashboards', { params });
  return {
    ...res,
    items: (res?.items ?? []).map(adaptDashboard),
  };
}

export interface BiDashboardSavePayload {
  id?: number;
  version?: number;
  dashboardName: string;
  description?: string;
  items: BiDashboardItemLayout[];
}

export function saveBiDashboard(payload: BiDashboardSavePayload, isEdit: boolean): Promise<number> {
  const body = {
    dashboardId: isEdit && payload.id ? String(payload.id) : null,
    version: isEdit ? (payload.version ?? 0) : 0,
    name: payload.dashboardName,
    remark: payload.description ?? null,
    items: (payload.items ?? []).map((it) => ({
      chartId: String(it.chartId),
      gridX: it.gridX,
      gridY: it.gridY,
      gridW: it.gridW,
      gridH: it.gridH,
    })),
  };
  return isEdit
    ? request.put<number>('/auth/system/reports/dashboards', body)
    : request.post<number>('/auth/system/reports/dashboards', body);
}

export function deleteBiDashboard(id: number, version: number): Promise<void> {
  return request.delete<void>(`/auth/system/reports/dashboards/${id}`, { params: { version } });
}

export async function renderBiDashboard(
  dashboardId: number,
  params?: { startDate?: string; endDate?: string; deptId?: number },
): Promise<BiDashboardRenderVO> {
  const raw = await request.post<{ dashboard: RawDashboard; items: RawDashboardItem[] }>(
    `/auth/system/reports/dashboards/${dashboardId}/render`,
    params ?? {},
  );
  return {
    dashboard: adaptDashboard(raw?.dashboard ?? { dashboardId }),
    items: (raw?.items ?? []).map((it) => ({
      chartId: Number(it.chartId),
      gridX: it.gridX ?? 0,
      gridY: it.gridY ?? 0,
      gridW: it.gridW ?? 6,
      gridH: it.gridH ?? 4,
      chart: it.chart ? adaptChart(it.chart) : undefined,
      availability: it.availability,
      result: adaptReportResult(it.result),
      error: it.error,
    })),
  };
}

export async function queryBiDataset(
  datasetCode: string,
  query: Record<string, unknown>,
): Promise<BiReportResultVO> {
  const raw = await request.post<RawReportResult>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/query`,
    query,
  );
  return adaptReportResult(raw) ?? { columns: [], rows: [] };
}
