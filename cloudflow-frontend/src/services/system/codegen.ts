import request from '@/services/api/request';
import type { PageQueryParams, PageResult } from './types';

export interface DbTableVO {
  tableName: string;
  tableComment?: string;
  createTime?: string;
  updateTime?: string;
}

export interface SysCodegenTableVO {
  tableId: number;
  tableName: string;
  tableComment?: string;
  className: string;
  packageName: string;
  moduleName: string;
  businessName: string;
  functionName: string;
  functionAuthor?: string;
  tplCategory?: string;
  parentMenuId?: number;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

export interface SysCodegenColumnVO {
  columnId: number;
  tableId: number;
  columnName: string;
  columnComment?: string;
  columnType?: string;
  javaType: string;
  javaField: string;
  isPk?: string;
  isRequired?: string;
  isInsert?: string;
  isEdit?: string;
  isList?: string;
  isQuery?: string;
  queryType?: string;
  htmlType?: string;
  dictType?: string;
  sort?: number;
}

export interface CodegenDetailVO {
  table: SysCodegenTableVO;
  columns: SysCodegenColumnVO[];
}

export interface CodegenPreviewFileVO {
  filePath: string;
  language: string;
  content: string;
}

export function getCodegenDbTables(params: PageQueryParams & { tableName?: string; tableComment?: string }): Promise<PageResult<DbTableVO>> {
  return request.get<PageResult<DbTableVO>>('/auth/system/codegen/db/list', { params });
}

export function getCodegenTablePage(params: PageQueryParams & { tableName?: string; tableComment?: string }): Promise<PageResult<SysCodegenTableVO>> {
  return request.get<PageResult<SysCodegenTableVO>>('/auth/system/codegen/list', { params });
}

export function getCodegenDetail(tableId: number): Promise<CodegenDetailVO> {
  return request.get<CodegenDetailVO>(`/auth/system/codegen/${tableId}`);
}

export function importCodegenTables(tableNames: string[]): Promise<void> {
  return request.post<void>('/auth/system/codegen/import', { tableNames });
}

export function saveCodegenTable(payload: CodegenDetailVO): Promise<void> {
  return request.put<void>('/auth/system/codegen', payload);
}

export function syncCodegenTable(tableId: number): Promise<void> {
  return request.post<void>(`/auth/system/codegen/${tableId}/sync`);
}

export function previewCodegenFiles(tableId: number): Promise<CodegenPreviewFileVO[]> {
  return request.get<CodegenPreviewFileVO[]>(`/auth/system/codegen/${tableId}/preview`);
}

export function deleteCodegenTables(tableIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/codegen/${tableIds.join(',')}`);
}
