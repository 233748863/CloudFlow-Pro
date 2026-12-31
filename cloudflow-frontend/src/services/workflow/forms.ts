import { http } from '@/services/http';
import type {
  CalcDurationVO,
  FormDetailVO,
  FormFileMetaVO,
  FormItemVO,
  FormLedgerResponseVO,
  FormSchemaDsl,
  FormSummaryStatsVO,
  FormVersionDiffVO,
  FormVersionVO,
  PageResult,
  ReferenceOptionVO,
  SubTableParseVO,
} from './types';

const BASE = '/workflow/v2/forms';

export function getFormStats(): Promise<FormSummaryStatsVO> {
  return http.get<FormSummaryStatsVO>(`${BASE}/stats`, { silent: true });
}

export function listForms(params: {
  categoryId?: number;
  status?: string;
  keyword?: string;
  pageNum?: number;
  pageSize?: number;
} = {}): Promise<PageResult<FormItemVO>> {
  return http.get<PageResult<FormItemVO>>(BASE, { params, silent: true });
}

export function getFormDetail(formId: string, versionNo?: number): Promise<FormDetailVO> {
  return http.get<FormDetailVO>(`${BASE}/${encodeURIComponent(formId)}`, {
    params: versionNo ? { versionNo } : undefined,
    silent: true,
  });
}

export function createForm(payload: {
  formKey?: string;
  formName: string;
  categoryId?: number;
  description?: string;
  status?: string;
  schema: FormSchemaDsl;
  changeLog?: string;
}): Promise<FormDetailVO> {
  return http.post<FormDetailVO>(BASE, payload);
}

export function updateForm(
  formId: string,
  payload: {
    formKey?: string;
    formName: string;
    categoryId?: number;
    description?: string;
    status?: string;
    schema: FormSchemaDsl;
    changeLog?: string;
  },
): Promise<FormDetailVO> {
  return http.put<FormDetailVO>(`${BASE}/${encodeURIComponent(formId)}`, payload);
}

export function cloneForm(
  formId: string,
  payload: { formKey?: string; formName?: string; categoryId?: number } = {},
): Promise<FormDetailVO> {
  return http.post<FormDetailVO>(`${BASE}/${encodeURIComponent(formId)}/clone`, payload);
}

export function deleteForm(formId: string): Promise<void> {
  return http.delete<void>(`${BASE}/${encodeURIComponent(formId)}`);
}

export function listFormVersions(formId: string): Promise<FormVersionVO[]> {
  return http.get<FormVersionVO[]>(`${BASE}/${encodeURIComponent(formId)}/versions`, { silent: true });
}

export function compareFormVersions(
  formId: string,
  fromVersionNo: number,
  toVersionNo: number,
): Promise<FormVersionDiffVO> {
  return http.get<FormVersionDiffVO>(`${BASE}/${encodeURIComponent(formId)}/versions/compare`, {
    params: { fromVersionNo, toVersionNo },
    silent: true,
  });
}

export function rollbackFormVersion(
  formId: string,
  targetVersionNo: number,
  changeLog?: string,
): Promise<FormDetailVO> {
  return http.post<FormDetailVO>(`${BASE}/${encodeURIComponent(formId)}/versions/rollback`, {
    targetVersionNo,
    changeLog,
  });
}

export function getFormReferences(
  type: 'DICT' | 'REGION' | 'POST' | 'LINKED_PROCESS' | 'ENTITY' | string,
  params: {
    dictType?: string;
    processKeys?: string;
    sourceProcessKey?: string;
    keyword?: string;
  } = {},
): Promise<ReferenceOptionVO[]> {
  return http.get<ReferenceOptionVO[]>(`${BASE}/references/${encodeURIComponent(type)}`, {
    params,
    silent: true,
  });
}

export function calcFormDuration(payload: {
  startTime: string;
  endTime: string;
  granularity?: 'HALF_DAY' | 'FULL_DAY' | 'HOUR';
  useHolidayCalendar?: boolean;
}): Promise<CalcDurationVO> {
  return http.post<CalcDurationVO>(`${BASE}/calc-duration`, payload, { silent: true });
}

export function resolveFormLinkage(payload: {
  sourceType: 'USER' | 'DEPT' | 'LINKED_PROCESS' | 'HR_EMPLOYEE' | 'DICT' | string;
  sourceValue: string;
  requestedProps: string[];
}): Promise<{ resolvedValues: Record<string, unknown> }> {
  return http.post<{ resolvedValues: Record<string, unknown> }>(`${BASE}/linkage-resolve`, payload, {
    silent: true,
  });
}

export function getSubTableTemplateUrl(formId: string, fieldId: string): string {
  return `/api${BASE}/${encodeURIComponent(formId)}/subtable/${encodeURIComponent(fieldId)}/template`;
}

export async function downloadSubTableTemplate(formId: string, fieldId: string, fileName = 'subtable-template.xlsx') {
  const blob = await http.get<Blob>(
    `${BASE}/${encodeURIComponent(formId)}/subtable/${encodeURIComponent(fieldId)}/template`,
    { responseType: 'blob' },
  );
  triggerBlobDownload(blob, fileName);
}

export function parseSubTableExcel(formId: string, fieldId: string, file: File): Promise<SubTableParseVO> {
  const fd = new FormData();
  fd.append('file', file);
  return http.post<SubTableParseVO>(
    `${BASE}/${encodeURIComponent(formId)}/subtable/${encodeURIComponent(fieldId)}/import-parse`,
    fd,
    { headers: { 'Content-Type': 'multipart/form-data' } },
  );
}

export function queryFormRecords(
  formId: string,
  query: {
    keyword?: string;
    status?: string;
    startDateFrom?: string;
    startDateTo?: string;
    fieldFilters?: Record<string, string>;
    pageNum?: number;
    pageSize?: number;
  } = {},
): Promise<FormLedgerResponseVO> {
  return http.post<FormLedgerResponseVO>(`${BASE}/${encodeURIComponent(formId)}/records/query`, query, {
    silent: true,
  });
}

export async function exportFormRecordsExcel(
  formId: string,
  query: {
    keyword?: string;
    status?: string;
    startDateFrom?: string;
    startDateTo?: string;
    fieldFilters?: Record<string, string>;
    exportFieldIds?: string[];
  } = {},
  fileName = 'form-records.xlsx',
): Promise<void> {
  const blob = await http.post<Blob>(`${BASE}/${encodeURIComponent(formId)}/records/export`, query, {
    responseType: 'blob',
  });
  triggerBlobDownload(blob, fileName);
}

export function uploadFormFile(
  file: File,
  meta: { definitionId?: string; instanceId?: string; fieldPath?: string } = {},
): Promise<FormFileMetaVO> {
  const fd = new FormData();
  fd.append('file', file);
  if (meta.definitionId) fd.append('definitionId', meta.definitionId);
  if (meta.instanceId) fd.append('instanceId', meta.instanceId);
  if (meta.fieldPath) fd.append('fieldPath', meta.fieldPath);
  return http.post<FormFileMetaVO>(`${BASE}/files`, fd, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

export function getFormFileDownloadUrl(fileId: string | number): string {
  return `/api${BASE}/files/${encodeURIComponent(String(fileId))}/download`;
}

function triggerBlobDownload(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
