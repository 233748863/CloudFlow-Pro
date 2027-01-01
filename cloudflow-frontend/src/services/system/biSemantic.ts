import request from '@/services/http';

export type BiSemanticType =
  | 'DIMENSION'
  | 'TIME'
  | 'MEASURE_RAW'
  | 'ORG_DEPT'
  | 'ORG_USER'
  | 'DICT';

export type BiFormatPattern =
  | 'NONE'
  | 'CURRENCY_CNY'
  | 'PERCENT_2'
  | 'INTEGER'
  | 'HOURS'
  | 'NUMBER_2';

export interface MetricExprNode {
  nodeType: 'AGG' | 'FUNC' | 'BINARY' | 'FIELD' | 'NUMBER' | string;
  func?: string;
  op?: string;
  field?: string;
  numberValue?: number;
  left?: MetricExprNode;
  right?: MetricExprNode;
  args?: MetricExprNode[];
}

export interface ReportSemanticFieldVO {
  fieldId?: number | null;
  datasetCode: string;
  columnCode: string;
  displayName: string;
  physicalType: string;
  dimension: boolean;
  allowedAggregates: string[];
  semanticType: BiSemanticType | string;
  dictType?: string | null;
  formatPattern: BiFormatPattern | string;
  timeGrains: string[];
  businessDefinition: string;
  filterable: boolean;
  drillable: boolean;
  sortNo: number;
}

export interface ReportSemanticFieldSaveItem {
  columnCode: string;
  displayName: string;
  semanticType: BiSemanticType | string;
  dictType?: string;
  formatPattern: BiFormatPattern | string;
  timeGrains?: string[];
  businessDefinition?: string;
  filterable: boolean;
  drillable: boolean;
  sortNo?: number;
}

export interface ReportMetricVO {
  metricId: number;
  datasetCode: string;
  metricCode: string;
  metricName: string;
  exprAst?: MetricExprNode | null;
  exprDisplay: string;
  compiledExpression: string;
  referencedFields: string[];
  formatPattern: BiFormatPattern | string;
  supportYoyMom: boolean;
  businessDefinition?: string;
  status: 'ACTIVE' | 'DISABLED' | string;
  version: number;
  updateTime?: string;
}

export interface ReportMetricSavePayload {
  metricId?: number;
  metricCode: string;
  metricName: string;
  formula?: string;
  exprAst?: MetricExprNode;
  formatPattern: BiFormatPattern | string;
  supportYoyMom: boolean;
  businessDefinition?: string;
  status?: 'ACTIVE' | 'DISABLED';
  version?: number;
}

export interface ReportMetricValidateVO {
  valid: boolean;
  exprAst?: MetricExprNode | null;
  exprDisplay?: string | null;
  compiledExpression?: string | null;
  referencedFields?: string[];
  errorMessage?: string | null;
}

export interface ReportDrillHierarchyVO {
  hierarchyId: number;
  datasetCode: string;
  hierarchyName: string;
  levelColumns: string[];
  status: 'ACTIVE' | 'DISABLED' | string;
  version: number;
  updateTime?: string;
}

export interface ReportDrillHierarchySavePayload {
  hierarchyId?: number;
  hierarchyName: string;
  levelColumns: string[];
  status?: 'ACTIVE' | 'DISABLED';
  version?: number;
}

export interface ReportSemanticOverviewVO {
  datasetId: number;
  datasetCode: string;
  datasetName: string;
  module: string;
  description?: string;
  allowedFunctions: string[];
  fields: ReportSemanticFieldVO[];
  metrics: ReportMetricVO[];
  hierarchies: ReportDrillHierarchyVO[];
}

export function getBiSemanticOverview(datasetCode: string): Promise<ReportSemanticOverviewVO> {
  return request.get<ReportSemanticOverviewVO>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic`,
  );
}

export function saveBiSemanticFields(
  datasetCode: string,
  fields: ReportSemanticFieldSaveItem[],
): Promise<ReportSemanticFieldVO[]> {
  return request.put<ReportSemanticFieldVO[]>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic/fields`,
    { fields },
  );
}

export function validateBiSemanticMetric(
  datasetCode: string,
  formula: string,
): Promise<ReportMetricValidateVO> {
  return request.post<ReportMetricValidateVO>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic/metrics/validate`,
    { formula },
  );
}

export function saveBiSemanticMetric(
  datasetCode: string,
  payload: ReportMetricSavePayload,
): Promise<ReportMetricVO> {
  return request.post<ReportMetricVO>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic/metrics`,
    payload,
  );
}

export function deleteBiSemanticMetric(datasetCode: string, metricId: number): Promise<void> {
  return request.delete<void>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic/metrics/${metricId}`,
  );
}

export function saveBiDrillHierarchy(
  datasetCode: string,
  payload: ReportDrillHierarchySavePayload,
): Promise<ReportDrillHierarchyVO> {
  return request.post<ReportDrillHierarchyVO>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic/hierarchies`,
    payload,
  );
}

export function deleteBiDrillHierarchy(datasetCode: string, hierarchyId: number): Promise<void> {
  return request.delete<void>(
    `/auth/system/reports/datasets/${encodeURIComponent(datasetCode)}/semantic/hierarchies/${hierarchyId}`,
  );
}
