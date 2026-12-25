import request from '@/services/api/request';
import type { PageResultData, ProcessDefinitionItem } from './definitions';

export interface WorkflowTemplateItem {
  id: string;
  name: string;
  description?: string;
  categoryId?: string;
  categoryName?: string;
  tags?: string[];
  definition?: unknown;
  previewImage?: string;
  createdBy?: string;
  createdByName?: string;
  createdAt?: string;
  updatedAt?: string;
  usageCount?: number;
  isSystem?: boolean;
  status?: string;
}

export interface WorkflowTemplateSavePayload {
  name: string;
  description?: string;
  categoryId?: string;
  tags?: string[];
  definition?: unknown;
  status?: string;
}

export function listWorkflowTemplates(params?: {
  categoryId?: string;
  keyword?: string;
  tags?: string;
  page?: number;
  size?: number;
}): Promise<PageResultData<WorkflowTemplateItem>> {
  return request.get<PageResultData<WorkflowTemplateItem>>('/workflow/templates', {
    params,
    silent: true,
  });
}

export function listTemplateTags(limit = 16): Promise<string[]> {
  return request.get<string[]>('/workflow/templates/tags', { params: { limit }, silent: true });
}

export function createWorkflowTemplate(
  payload: WorkflowTemplateSavePayload,
): Promise<WorkflowTemplateItem> {
  return request.post<WorkflowTemplateItem>('/workflow/templates', payload);
}

export function updateWorkflowTemplate(
  id: string,
  payload: WorkflowTemplateSavePayload,
): Promise<WorkflowTemplateItem> {
  return request.put<WorkflowTemplateItem>(`/workflow/templates/${encodeURIComponent(id)}`, payload);
}

export function deleteWorkflowTemplate(id: string): Promise<void> {
  return request.delete<void>(`/workflow/templates/${encodeURIComponent(id)}`);
}

export function createWorkflowFromTemplate(
  id: string,
  payload: { processName: string; processKey?: string; description?: string; categoryId?: number },
): Promise<ProcessDefinitionItem> {
  return request.post<ProcessDefinitionItem>(
    `/workflow/templates/${encodeURIComponent(id)}/create-workflow`,
    payload,
  );
}
