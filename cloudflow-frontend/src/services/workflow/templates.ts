import { http } from '@/services/http';
import type {
  DefinitionItemVO,
  FormSchemaDsl,
  PageResult,
  TemplateItemVO,
  TemplatePreviewVO,
  WorkflowGraphDsl,
} from './types';

const BASE = '/workflow/v2/templates';

export interface TemplateListParams {
  categoryId?: number;
  keyword?: string;
  source?: string;
  sortBy?: 'POPULAR' | 'LATEST' | string;
  pageNum?: number;
  pageSize?: number;
}

export function listTemplates(params: TemplateListParams = {}): Promise<PageResult<TemplateItemVO>> {
  return http.get<PageResult<TemplateItemVO>>(BASE, { params, silent: true });
}

export function previewTemplate(templateId: string): Promise<TemplatePreviewVO> {
  return http.get<TemplatePreviewVO>(`${BASE}/${encodeURIComponent(templateId)}/preview`, { silent: true });
}

export function installTemplate(
  templateId: string,
  payload: {
    processName?: string;
    processKey?: string;
    categoryId?: number;
    businessType?: string;
    cloneForm?: boolean;
  } = {},
): Promise<DefinitionItemVO> {
  return http.post<DefinitionItemVO>(`${BASE}/${encodeURIComponent(templateId)}/install`, payload);
}

export function saveDefinitionAsTemplate(
  definitionId: string,
  payload: {
    name?: string;
    description?: string;
    categoryId?: number;
    icon?: string;
    tags?: string[];
  } = {},
): Promise<TemplateItemVO> {
  return http.post<TemplateItemVO>(`${BASE}/from-definition/${encodeURIComponent(definitionId)}`, payload);
}

export function createTemplate(payload: {
  categoryId?: number;
  name: string;
  description?: string;
  icon?: string;
  tags?: string[];
  graph?: WorkflowGraphDsl;
  formSchema?: FormSchemaDsl;
  status?: string;
}): Promise<TemplateItemVO> {
  return http.post<TemplateItemVO>(BASE, payload);
}

export function updateTemplate(
  templateId: string,
  payload: {
    categoryId?: number;
    name: string;
    description?: string;
    icon?: string;
    tags?: string[];
    graph?: WorkflowGraphDsl;
    formSchema?: FormSchemaDsl;
    status?: string;
  },
): Promise<TemplateItemVO> {
  return http.put<TemplateItemVO>(`${BASE}/${encodeURIComponent(templateId)}`, payload);
}

export function deleteTemplate(templateId: string): Promise<void> {
  return http.delete<void>(`${BASE}/${encodeURIComponent(templateId)}`);
}
