import { http } from '@/services/http';
import type {
  DraftDetailVO,
  LaunchCatalogVO,
  LaunchWorkspaceVO,
  ProcessStartResult,
  RoutePreviewVO,
} from './types';

const BASE = '/workflow/v2/launch';

export function getLaunchCatalog(): Promise<LaunchCatalogVO> {
  return http.get<LaunchCatalogVO>(`${BASE}/catalog`, { silent: true });
}

export function toggleLaunchFavorite(definitionId: string): Promise<boolean> {
  return http.post<boolean>(`${BASE}/favorites/${encodeURIComponent(definitionId)}`);
}

export function getLaunchWorkspace(definitionId: string, draftId?: string | null): Promise<LaunchWorkspaceVO> {
  return http.get<LaunchWorkspaceVO>(`${BASE}/workspace/${encodeURIComponent(definitionId)}`, {
    params: draftId ? { draftId } : undefined,
    silent: true,
  });
}

export function previewLaunchRoute(payload: {
  definitionId: string;
  definitionVersionId?: string;
  formData?: Record<string, unknown>;
  nodeAssignees?: Record<string, number[]>;
  startUserId?: number;
}): Promise<RoutePreviewVO> {
  return http.post<RoutePreviewVO>(`${BASE}/preview-route`, payload, { silent: true });
}

export function submitLaunchProcess(payload: {
  definitionId: string;
  draftId?: string;
  title?: string;
  priority?: 'NORMAL' | 'HIGH' | 'URGENT';
  formData: Record<string, unknown>;
  nodeAssignees?: Record<string, number[]>;
  extraCcUserIds?: number[];
}): Promise<ProcessStartResult> {
  return http.post<ProcessStartResult>(`${BASE}/submit`, payload);
}

export function saveLaunchDraft(payload: {
  draftId?: string;
  definitionId: string;
  title?: string;
  formData: Record<string, unknown>;
  nodeAssignees?: Record<string, number[]>;
}): Promise<DraftDetailVO> {
  return http.post<DraftDetailVO>(`${BASE}/drafts`, payload, { silent: true });
}

export function deleteLaunchDraft(draftId: string): Promise<void> {
  return http.delete<void>(`${BASE}/drafts/${encodeURIComponent(draftId)}`);
}
