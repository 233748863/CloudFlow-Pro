import request from '@/services/api/request';
import type { FieldPermissionItem } from './approvals';
import type { ProcessCategoryItem, ProcessDefinitionItem, ProcessDefinitionSavePayload } from './definitions';
import type { FormDefinitionItem } from './forms';

export interface WorkflowDesignerViewData {
  definition: ProcessDefinitionItem | null;
  boundForm: FormDefinitionItem | null;
  fieldPermissions: FieldPermissionItem[];
  categories: ProcessCategoryItem[];
  availableForms: FormDefinitionItem[];
}

export interface WorkflowDesignerSavePayload {
  definition: ProcessDefinitionSavePayload;
  fieldPermissions: FieldPermissionItem[];
  deployImmediately: boolean;
}

export interface WorkflowDesignerSaveResult {
  definitionId: string;
  processKey: string;
  version?: number;
  deployed: boolean;
  savedPermissionCount: number;
}

export interface SimulationPreviewPayload {
  modelJson: string;
  variables?: Record<string, unknown>;
  simulateAllBranches?: boolean;
  maxDepth?: number;
}

export interface SimulationPathData {
  nodeIds: string[];
  nodeTitles: string[];
  terminationType?: string;
}

export interface SimulationNodeDetail {
  nodeId: string;
  nodeTitle?: string;
  nodeType?: string;
  status?: string;
  message?: string;
  resolvedAssignees?: string[];
}

export interface SimulationResultData {
  success: boolean;
  paths: SimulationPathData[];
  warnings: string[];
  errors: string[];
  nodeDetails?: SimulationNodeDetail[];
  totalNodes: number;
  reachableNodes: number;
  unreachableNodes: string[];
}

export function getDesignerView(
  definitionId: string,
  formId?: string | null,
): Promise<WorkflowDesignerViewData> {
  return request.get<WorkflowDesignerViewData>(
    `/workflow/designer-views/${encodeURIComponent(definitionId || 'new')}`,
    {
      params: formId ? { formId } : undefined,
      silent: true,
    },
  );
}

export function saveDesigner(
  payload: WorkflowDesignerSavePayload,
): Promise<WorkflowDesignerSaveResult> {
  return request.post<WorkflowDesignerSaveResult>('/workflow/designer-views/save', payload);
}

export function previewSimulation(
  payload: SimulationPreviewPayload,
): Promise<SimulationResultData> {
  return request.post<SimulationResultData>('/workflow/simulation/preview', payload);
}
