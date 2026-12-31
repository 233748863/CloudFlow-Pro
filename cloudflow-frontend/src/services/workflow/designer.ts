import { http } from '@/services/http';
import type {
  DesignerLoadVO,
  NodeFieldPermissionItem,
  PublishResultVO,
  SimulationResultVO,
  ValidationResultVO,
  WorkflowGraphDsl,
} from './types';

const BASE = '/workflow/v2/designer';

export interface DesignerSavePayload {
  definitionId?: string;
  processKey?: string;
  processName: string;
  categoryId?: number;
  businessType?: string;
  icon?: string;
  description?: string;
  tags?: string[];
  startPermType?: string;
  startPermTargets?: number[];
  formId?: string;
  graph: WorkflowGraphDsl;
  fieldPermissions: NodeFieldPermissionItem[];
}

export function loadDesigner(definitionId: string, versionNo?: number): Promise<DesignerLoadVO> {
  return http.get<DesignerLoadVO>(`${BASE}/${encodeURIComponent(definitionId)}`, {
    params: versionNo ? { versionNo } : undefined,
    silent: true,
  });
}

export function saveDesignerDraft(payload: DesignerSavePayload): Promise<DesignerLoadVO> {
  return http.post<DesignerLoadVO>(`${BASE}/save`, payload);
}

export function publishDesigner(payload: {
  definitionId: string;
  semanticVersion?: string;
  changeType?: 'major' | 'minor' | 'patch';
  changeLog?: string;
  draftPayload?: DesignerSavePayload;
}): Promise<PublishResultVO> {
  return http.post<PublishResultVO>(`${BASE}/publish`, payload);
}

export function validateDesignerGraph(payload: {
  graph: WorkflowGraphDsl;
  formId?: string;
}): Promise<ValidationResultVO> {
  return http.post<ValidationResultVO>(`${BASE}/validate`, payload, { silent: true });
}

export function simulateDesignerGraph(payload: {
  definitionId?: string;
  graph: WorkflowGraphDsl;
  startUserId?: number;
  formData?: Record<string, unknown>;
  nodeAssignees?: Record<string, number[]>;
}): Promise<SimulationResultVO> {
  return http.post<SimulationResultVO>(`${BASE}/simulate`, payload, { silent: true });
}
