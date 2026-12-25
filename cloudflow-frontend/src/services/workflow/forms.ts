import request from '@/services/api/request';
import type { PageResultData } from './definitions';

export interface FormDefinitionItem {
  id?: number;
  formId: string;
  formName: string;
  formKey?: string;
  formSchema?: string;
  status?: string;
  version?: number;
  versionLock?: number;
  isLatest?: number;
  checksum?: string;
  changeLog?: string;
  changeType?: string;
  isRollback?: number;
  rollbackFromVersion?: number;
  createTime?: string;
}

export interface FormDefinitionSavePayload {
  formId?: string;
  formName: string;
  formKey?: string;
  formSchema: string;
  status?: string;
  versionLock?: number;
  changeLog?: string;
}

export interface FormVersionDiffResult {
  fromVersion: number;
  toVersion: number;
  addedFields?: string[];
  removedFields?: string[];
  modifiedFields?: string[];
  summary?: string;
}

export function listFormDefinitions(params?: {
  pageNum?: number;
  pageSize?: number;
  keyword?: string;
  status?: string;
}): Promise<PageResultData<FormDefinitionItem>> {
  return request.get<PageResultData<FormDefinitionItem>>('/workflow/wf/forms', {
    params,
    silent: true,
  });
}

export function getFormDefinitionById(formId: string): Promise<FormDefinitionItem> {
  return request.get<FormDefinitionItem>(`/workflow/wf/form/${encodeURIComponent(formId)}`, {
    silent: true,
  });
}

export function saveFormDefinitionData(
  payload: FormDefinitionSavePayload,
): Promise<FormDefinitionItem> {
  return request.post<FormDefinitionItem>('/workflow/wf/form/save', payload);
}

export function listFormVersions(
  formId: string,
  params?: { pageNum?: number; pageSize?: number },
): Promise<PageResultData<FormDefinitionItem>> {
  return request.get<PageResultData<FormDefinitionItem>>(
    `/workflow/wf/form/${encodeURIComponent(formId)}/versions`,
    { params, silent: true },
  );
}

export function compareFormVersions(
  formId: string,
  fromVersion: number,
  toVersion: number,
): Promise<FormVersionDiffResult> {
  return request.get<FormVersionDiffResult>(
    `/workflow/wf/form/${encodeURIComponent(formId)}/versions/compare`,
    { params: { fromVersion, toVersion }, silent: true },
  );
}

export function rollbackFormVersion(
  formId: string,
  version: number,
  reason?: string,
): Promise<FormDefinitionItem> {
  return request.post<FormDefinitionItem>(
    `/workflow/wf/form/${encodeURIComponent(formId)}/rollback/${version}`,
    reason ? { reason } : {},
  );
}
