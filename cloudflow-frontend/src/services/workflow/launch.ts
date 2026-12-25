import request from '@/services/api/request';
import type { FieldPermissionItem, FormSchemaFieldNode } from './approvals';
import type { ProcessCategoryItem } from './definitions';

export interface LaunchCatalogItem {
  definitionId: string;
  processKey: string;
  processName: string;
  version?: number;
  formId?: string;
  categoryId?: number;
  categoryName?: string;
  category?: string;
  tags?: string;
  description?: string;
  modelValid: boolean;
  draftCount: number;
}

export interface WorkflowLaunchCatalogData {
  categories: ProcessCategoryItem[];
  definitions: LaunchCatalogItem[];
  totalDraftCount: number;
}

export interface StartAssigneeNode {
  nodeKey: string;
  nodeName: string;
  selectableScope?: Record<string, unknown>;
  multiple: boolean;
  candidates: Array<{ userId: string; userName: string }>;
}

export interface LaunchDraftDetail {
  draftId: string;
  definitionId: string;
  definitionName?: string;
  title?: string;
  lastSaveTime?: string;
  expireTime?: string;
  lockVersion?: number;
  availability?: string;
  unavailableReason?: string;
  formId?: string;
  formData?: Record<string, unknown>;
  nodeAssignees?: Record<string, string[]>;
  contextHash?: string;
}

export interface WorkflowLaunchWorkspaceData {
  definitionId: string;
  processDefKey: string;
  processName: string;
  description?: string;
  version?: number;
  formId?: string;
  formName?: string;
  formVersion?: number;
  fields?: FormSchemaFieldNode[] | { fields?: FormSchemaFieldNode[] } | null;
  fieldPermissions?: FieldPermissionItem[];
  assigneeNodes?: StartAssigneeNode[];
  contextHash?: string;
  draft?: LaunchDraftDetail | null;
}

export interface WorkflowStartCommand {
  definitionId?: string;
  processDefKey?: string;
  businessKey?: string;
  draftId?: string;
  expectedVersion?: number;
  variables?: Record<string, unknown>;
  nodeAssignees?: Record<string, number[]>;
}

export interface DraftSavePayload {
  draftId?: string;
  definitionId: string;
  expectedVersion?: number;
  loadedContextHash?: string;
  title?: string;
  formData?: Record<string, unknown>;
  nodeAssignees?: Record<string, number[]>;
}

export interface DraftSaveResultData {
  draftId: string;
  lockVersion?: number;
  lastSaveTime?: string;
}

export interface FormFileMeta {
  fileId: number;
  fileName: string;
  fileSize?: number;
  contentType?: string;
  url?: string;
}

export function getLaunchCatalog(params?: {
  categoryId?: number;
  keyword?: string;
}): Promise<WorkflowLaunchCatalogData> {
  return request.get<WorkflowLaunchCatalogData>('/workflow/launch-views/catalog', {
    params,
    silent: true,
  });
}

export function getLaunchWorkspace(
  definitionId: string,
  draftId?: string | null,
): Promise<WorkflowLaunchWorkspaceData> {
  return request.get<WorkflowLaunchWorkspaceData>(
    `/workflow/launch-views/${encodeURIComponent(definitionId)}`,
    {
      params: draftId ? { draftId } : undefined,
      silent: true,
    },
  );
}

export function startLaunchProcess(payload: WorkflowStartCommand): Promise<{
  instanceId: string;
  processNo?: string;
  status?: string;
}> {
  return request.post('/workflow/launch-views/start', payload);
}

export function saveLaunchDraft(payload: DraftSavePayload): Promise<DraftSaveResultData> {
  return request.post<DraftSaveResultData>('/workflow/launch-views/drafts', payload);
}

export function deleteLaunchDraft(draftId: string, expectedVersion?: number): Promise<void> {
  return request.delete<void>(`/workflow/launch-views/drafts/${encodeURIComponent(draftId)}`, {
    params: expectedVersion !== undefined ? { expectedVersion } : undefined,
  });
}

export function uploadWorkflowFormFile(
  file: File,
  extra?: { definitionId?: string; draftId?: string; taskId?: string; fieldId?: string },
): Promise<FormFileMeta> {
  const formData = new FormData();
  formData.append('file', file);
  if (extra?.definitionId) formData.append('definitionId', extra.definitionId);
  if (extra?.draftId) formData.append('draftId', extra.draftId);
  if (extra?.taskId) formData.append('taskId', extra.taskId);
  if (extra?.fieldId) formData.append('fieldId', extra.fieldId);
  return request.post<FormFileMeta>('/workflow/wf/form-files', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}
