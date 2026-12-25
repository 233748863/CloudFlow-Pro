import request from '@/services/api/request';

export interface PageResultData<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface ProcessCategoryItem {
  categoryId: number;
  parentId?: number;
  parentName?: string;
  categoryName: string;
  categoryCode: string;
  icon?: string;
  sortOrder?: number;
  status?: string;
  version?: number;
  remark?: string;
  createTime?: string;
  children?: ProcessCategoryItem[];
}

export interface ProcessCategorySavePayload {
  categoryId?: number;
  parentId?: number;
  categoryName: string;
  categoryCode: string;
  icon?: string;
  sortOrder?: number;
  status?: string;
  remark?: string;
}

export interface ProcessDefinitionItem {
  definitionId: string;
  processName: string;
  processKey: string;
  version?: number;
  formId?: string;
  modelJson?: string;
  status?: string;
  createTime?: string;
  updateTime?: string;
  startPermissionType?: string;
  startPermissionValue?: string;
  categoryId?: number;
  category?: string;
  tags?: string;
  versionLock?: number;
  isLatest?: number;
  templateId?: string;
  currentVersion?: string;
  changeLog?: string;
  changeType?: string;
  isRollback?: number;
  rollbackFromVersion?: string;
  isArchived?: number;
  description?: string;
  createBy?: string;
}

export interface ProcessDefinitionSavePayload {
  definitionId?: string;
  processName: string;
  processKey: string;
  version?: number;
  formId?: string;
  modelJson: string;
  status?: string;
  startPermissionType?: string;
  startPermissionValue?: string;
  categoryId?: number;
  category?: string;
  tags?: string;
  versionLock?: number;
  templateId?: string;
  changeLog?: string;
  changeType?: string;
  description?: string;
}

export interface WorkflowVersionItem {
  id: string;
  workflowId: string;
  versionNumber: string;
  changeLog?: string;
  changeType?: string;
  createdBy?: string;
  createdByName?: string;
  createdAt?: string;
  isRollback?: boolean;
  rollbackFromVersion?: string;
}

export interface WorkflowVersionComparison {
  fromVersion: string;
  toVersion: string;
  addedNodes?: Array<{ nodeId: string; nodeName?: string; nodeType?: string }>;
  removedNodes?: Array<{ nodeId: string; nodeName?: string; nodeType?: string }>;
  modifiedNodes?: Array<{
    nodeId: string;
    nodeName?: string;
    nodeType?: string;
    changes?: Array<{ path: string; oldValue?: unknown; newValue?: unknown }>;
  }>;
  addedEdges?: Array<{ edgeId?: string; sourceId: string; targetId: string }>;
  removedEdges?: Array<{ edgeId?: string; sourceId: string; targetId: string }>;
  configChanges?: Array<{ path: string; oldValue?: unknown; newValue?: unknown }>;
}

export interface HotUpdateRequestPayload {
  processKey: string;
  fromVersion: number;
  toVersion: number;
  migrationMode: 'COMPATIBLE_ONLY' | 'FORCE_MIGRATE' | 'SKIP_INCOMPATIBLE';
  confirmToken?: string;
}

export interface HotUpdateResultData {
  success: boolean;
  totalInstances: number;
  migratedCount: number;
  skippedCount: number;
  failedCount: number;
  fromVersion: number;
  toVersion: number;
  confirmToken?: string;
  confirmExpireSeconds?: number;
  message?: string;
  details?: Array<{
    instanceId?: string;
    currentNodeKey?: string;
    status?: string;
    reason?: string;
  }>;
}

export interface HotUpdateHistoryItem {
  id: number;
  processKey: string;
  fromVersion: number;
  toVersion: number;
  migrationMode: string;
  totalInstances: number;
  migratedCount: number;
  skippedCount: number;
  failedCount: number;
  executedBy?: string;
  executedAt?: string;
}

export interface ArchivedWorkflowItem {
  id?: string;
  definitionId?: string;
  workflowId?: string;
  processName?: string;
  processKey?: string;
  version?: number;
  archivedBy?: string;
  archivedAt?: string;
  reason?: string;
}

export function listProcessDefinitions(params?: {
  pageNum?: number;
  pageSize?: number;
  keyword?: string;
  status?: string;
  category?: string;
}): Promise<PageResultData<ProcessDefinitionItem>> {
  return request.get<PageResultData<ProcessDefinitionItem>>('/workflow/wf/definitions', {
    params,
    silent: true,
  });
}

export function getProcessDefinitionDetail(definitionId: string): Promise<ProcessDefinitionItem> {
  return request.get<ProcessDefinitionItem>(
    `/workflow/wf/definition/${encodeURIComponent(definitionId)}`,
    { silent: true },
  );
}

export function deployProcessDefinitionById(definitionId: string): Promise<void> {
  return request.post<void>(`/workflow/wf/definition/deploy/${encodeURIComponent(definitionId)}`);
}

export function deleteProcessDefinitionById(definitionId: string): Promise<string> {
  return request.delete<string>(`/workflow/wf/definition/${encodeURIComponent(definitionId)}`);
}

export function listProcessCategoryTree(): Promise<ProcessCategoryItem[]> {
  return request.get<ProcessCategoryItem[]>('/workflow/category/tree', { silent: true });
}

export function listProcessCategories(): Promise<ProcessCategoryItem[]> {
  return request.get<ProcessCategoryItem[]>('/workflow/category/list', { silent: true });
}

export function createProcessCategory(payload: ProcessCategorySavePayload): Promise<void> {
  return request.post<void>('/workflow/category', payload);
}

export function updateProcessCategory(payload: ProcessCategorySavePayload): Promise<void> {
  return request.put<void>('/workflow/category', payload);
}

export function deleteProcessCategory(categoryId: number): Promise<void> {
  return request.delete<void>(`/workflow/category/${categoryId}`);
}

export function listWorkflowVersions(workflowId: string): Promise<WorkflowVersionItem[]> {
  return request.get<WorkflowVersionItem[]>(
    `/workflow/versions/workflow/${encodeURIComponent(workflowId)}`,
    { silent: true },
  );
}

export function compareWorkflowVersions(
  fromVersionId: string,
  toVersionId: string,
): Promise<WorkflowVersionComparison> {
  return request.get<WorkflowVersionComparison>('/workflow/versions/compare', {
    params: { fromVersionId, toVersionId },
    silent: true,
  });
}

export function checkWorkflowRunningInstances(workflowId: string): Promise<{
  workflowId: string;
  runningCount: number;
  hasRunningInstances: boolean;
}> {
  return request.get(`/workflow/versions/check-running/${encodeURIComponent(workflowId)}`, {
    silent: true,
  });
}

export function rollbackWorkflowVersion(payload: {
  workflowId: string;
  targetVersionId: string;
  reason?: string;
}): Promise<{ newVersionId?: string; versionNumber?: string }> {
  return request.post('/workflow/versions/rollback', payload);
}

export function analyzeWorkflowHotUpdate(
  payload: HotUpdateRequestPayload,
): Promise<HotUpdateResultData> {
  return request.post<HotUpdateResultData>('/workflow/hot-update/analyze', payload);
}

export function prepareWorkflowHotUpdate(
  payload: HotUpdateRequestPayload,
): Promise<HotUpdateResultData> {
  return request.post<HotUpdateResultData>('/workflow/hot-update/prepare', payload);
}

export function executeWorkflowHotUpdate(
  payload: HotUpdateRequestPayload,
): Promise<HotUpdateResultData> {
  return request.post<HotUpdateResultData>('/workflow/hot-update/execute', payload);
}

export function listWorkflowHotUpdateHistory(processKey: string): Promise<HotUpdateHistoryItem[]> {
  return request.get<HotUpdateHistoryItem[]>('/workflow/hot-update/history', {
    params: { processKey },
    silent: true,
  });
}

export function exportWorkflowDefinitionFile(workflowId: string): Promise<Blob> {
  return request.get(`/workflow/import-export/export/${encodeURIComponent(workflowId)}`, {
    responseType: 'blob',
  }) as unknown as Promise<Blob>;
}

export function importWorkflowDefinitionFile(
  file: File,
  conflictStrategy: 'SKIP' | 'OVERWRITE' | 'RENAME' = 'RENAME',
): Promise<{ success: boolean; workflowId?: string; message?: string }> {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('conflictStrategy', conflictStrategy);
  return request.post('/workflow/import-export/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

export function listArchivedDefinitions(params?: {
  pageNum?: number;
  pageSize?: number;
}): Promise<{ records?: ArchivedWorkflowItem[]; items?: ArchivedWorkflowItem[]; total: number }> {
  return request.get('/workflow/batch/archived', { params, silent: true });
}

export function archiveWorkflowDefinitions(
  workflowIds: string[],
  reason?: string,
): Promise<{ successCount: number; failedCount: number }> {
  return request.post('/workflow/batch/archive', { workflowIds, reason });
}

export function restoreArchivedDefinitions(
  workflowIds: string[],
): Promise<{ successCount: number; failedCount: number }> {
  return request.post('/workflow/batch/restore', { workflowIds });
}
