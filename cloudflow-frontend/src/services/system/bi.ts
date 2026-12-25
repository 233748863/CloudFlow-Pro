import request from '@/services/api/request';
import type { PageQueryParams, PageResult } from './types';

export interface BiDatasetVO {
  code: string;
  name: string;
  module: string;
  permission?: string;
  available?: boolean;
  dimensions?: Array<{ code: string; label: string; type?: string }>;
  metrics?: Array<{ code: string; label: string; aggregation?: string }>;
}

export interface BiChartConfig {
  dimensions?: string[];
  metrics?: string[];
  filters?: Record<string, unknown>;
  sortBy?: string;
  sortOrder?: string;
  limit?: number;
}

export interface BiChartVO {
  id: number;
  chartCode?: string;
  chartName: string;
  datasetCode: string;
  chartType: 'BAR' | 'LINE' | 'PIE' | 'KPI' | 'TABLE' | 'AREA' | string;
  config?: BiChartConfig;
  description?: string;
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
  dashboardCode?: string;
  dashboardName: string;
  description?: string;
  isDefault?: number;
  items?: BiDashboardItemLayout[];
  version?: number;
  createBy?: string;
  createTime?: string;
  updateTime?: string;
}

export interface BiReportResultVO {
  columns?: string[];
  rows?: Array<Record<string, unknown>>;
  summary?: Record<string, unknown>;
  total?: number;
  truncated?: boolean;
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

export function getBiDatasets(): Promise<BiDatasetVO[]> {
  return request.get<BiDatasetVO[]>('/auth/system/reports/datasets');
}

export function getBiChartPage(params: PageQueryParams & { keyword?: string; datasetCode?: string }): Promise<PageResult<BiChartVO>> {
  return request.get<PageResult<BiChartVO>>('/auth/system/reports/charts', { params });
}

export function saveBiChart(payload: Record<string, unknown>, isEdit: boolean): Promise<number> {
  return isEdit
    ? request.put<number>('/auth/system/reports/charts', payload)
    : request.post<number>('/auth/system/reports/charts', payload);
}

export function deleteBiChart(id: number, version: number): Promise<void> {
  return request.delete<void>(`/auth/system/reports/charts/${id}`, { params: { version } });
}

export function getBiDashboardPage(params: PageQueryParams & { keyword?: string }): Promise<PageResult<BiDashboardVO>> {
  return request.get<PageResult<BiDashboardVO>>('/auth/system/reports/dashboards', { params });
}

export function saveBiDashboard(payload: Record<string, unknown>, isEdit: boolean): Promise<number> {
  return isEdit
    ? request.put<number>('/auth/system/reports/dashboards', payload)
    : request.post<number>('/auth/system/reports/dashboards', payload);
}

export function deleteBiDashboard(id: number, version: number): Promise<void> {
  return request.delete<void>(`/auth/system/reports/dashboards/${id}`, { params: { version } });
}

export function renderBiDashboard(
  dashboardId: number,
  params?: { startDate?: string; endDate?: string; deptId?: number },
): Promise<BiDashboardRenderVO> {
  return request.post<BiDashboardRenderVO>(`/auth/system/reports/dashboards/${dashboardId}/render`, params ?? {});
}

export function queryBiDataset(
  datasetCode: string,
  query: Record<string, unknown>,
): Promise<BiReportResultVO> {
  return request.post<BiReportResultVO>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/query`,
    query,
  );
}
