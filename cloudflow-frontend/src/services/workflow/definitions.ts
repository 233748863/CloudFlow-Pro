import { http } from '@/services/http';
import type {
  CategoryTreeVO,
  DefinitionItemVO,
  DefinitionVersionVO,
  HotMigrateAnalyzeVO,
  HotMigrationLogVO,
  PageResult,
  VersionDiffVO,
} from './types';

const BASE = '/workflow/v2';

export function getCategoryTree(): Promise<CategoryTreeVO[]> {
  return http.get<CategoryTreeVO[]>(`${BASE}/categories/tree`, { silent: true });
}

export function createCategory(payload: {
  parentId?: number;
  categoryCode: string;
  categoryName: string;
  icon?: string;
  sortOrder?: number;
  status?: string;
  remark?: string;
}): Promise<CategoryTreeVO> {
  return http.post<CategoryTreeVO>(`${BASE}/categories`, payload);
}

export function updateCategory(
  categoryId: number,
  payload: {
    parentId?: number;
    categoryCode?: string;
    categoryName: string;
    icon?: string;
    sortOrder?: number;
    status?: string;
    remark?: string;
  },
): Promise<CategoryTreeVO> {
  return http.put<CategoryTreeVO>(`${BASE}/categories/${categoryId}`, payload);
}

export function deleteCategory(categoryId: number): Promise<void> {
  return http.delete<void>(`${BASE}/categories/${categoryId}`);
}

export interface DefinitionQueryParams {
  categoryId?: number;
  status?: string;
  businessType?: string;
  keyword?: string;
  archivedOnly?: boolean;
  pageNum?: number;
  pageSize?: number;
}

export function listDefinitions(params: DefinitionQueryParams = {}): Promise<PageResult<DefinitionItemVO>> {
  return http.get<PageResult<DefinitionItemVO>>(`${BASE}/definitions`, { params, silent: true });
}

export function createDefinition(payload: {
  processKey: string;
  processName: string;
  categoryId?: number;
  businessType?: string;
  icon?: string;
  description?: string;
  tags?: string[];
  startPermType?: string;
  startPermTargets?: number[];
  formId?: string;
}): Promise<DefinitionItemVO> {
  return http.post<DefinitionItemVO>(`${BASE}/definitions`, payload);
}

export function updateDefinitionStatus(definitionId: string, status: 'ACTIVE' | 'DISABLED'): Promise<void> {
  return http.put<void>(`${BASE}/definitions/${encodeURIComponent(definitionId)}/status`, { status });
}

export function archiveDefinition(definitionId: string): Promise<void> {
  return http.post<void>(`${BASE}/definitions/${encodeURIComponent(definitionId)}/archive`);
}

export function restoreDefinition(definitionId: string): Promise<void> {
  return http.post<void>(`${BASE}/definitions/${encodeURIComponent(definitionId)}/restore`);
}

export function deleteDefinition(definitionId: string): Promise<void> {
  return http.delete<void>(`${BASE}/definitions/${encodeURIComponent(definitionId)}`);
}

export function listDefinitionVersions(definitionId: string): Promise<DefinitionVersionVO[]> {
  return http.get<DefinitionVersionVO[]>(`${BASE}/definitions/${encodeURIComponent(definitionId)}/versions`, {
    silent: true,
  });
}

export function compareDefinitionVersions(
  definitionId: string,
  fromVersionNo: number,
  toVersionNo: number,
): Promise<VersionDiffVO> {
  return http.get<VersionDiffVO>(`${BASE}/definitions/${encodeURIComponent(definitionId)}/versions/compare`, {
    params: { fromVersionNo, toVersionNo },
    silent: true,
  });
}

export function rollbackDefinitionVersion(
  definitionId: string,
  targetVersionNo: number,
  changeLog?: string,
): Promise<DefinitionVersionVO> {
  return http.post<DefinitionVersionVO>(
    `${BASE}/definitions/${encodeURIComponent(definitionId)}/versions/rollback`,
    { targetVersionNo, changeLog },
  );
}

export function analyzeHotMigration(
  definitionId: string,
  fromVersionNo: number,
  toVersionNo: number,
): Promise<HotMigrateAnalyzeVO> {
  return http.post<HotMigrateAnalyzeVO>(
    `${BASE}/definitions/${encodeURIComponent(definitionId)}/hot-migrate/analyze`,
    { fromVersionNo, toVersionNo },
    { silent: true },
  );
}

export function executeHotMigration(
  definitionId: string,
  payload: {
    fromVersionNo: number;
    toVersionNo: number;
    migrationMode: 'COMPATIBLE' | 'FORCE_REMAP' | 'RESTART';
    nodeMapping?: Record<string, string>;
    instanceIds?: string[];
  },
): Promise<HotMigrationLogVO> {
  return http.post<HotMigrationLogVO>(
    `${BASE}/definitions/${encodeURIComponent(definitionId)}/hot-migrate/execute`,
    payload,
  );
}

export function listHotMigrationHistory(definitionId: string): Promise<HotMigrationLogVO[]> {
  return http.get<HotMigrationLogVO[]>(
    `${BASE}/definitions/${encodeURIComponent(definitionId)}/hot-migrate/history`,
    { silent: true },
  );
}

export function exportDefinitionPackage(definitionIds: string[]): Promise<{
  formatVersion: string;
  exportedAt: string;
  packageJson: string;
  definitionCount: number;
  formCount: number;
}> {
  return http.get(`${BASE}/definitions/export`, {
    params: { definitionIds: definitionIds.join(',') },
  });
}

export function validateDefinitionImport(payload: {
  packageJson: string;
  conflictStrategy?: 'SKIP' | 'OVERWRITE' | 'RENAME';
  targetCategoryId?: number;
}): Promise<{
  valid: boolean;
  definitionCount: number;
  formCount: number;
  importedCount: number;
  skippedCount: number;
  conflicts: string[];
  errors: string[];
}> {
  return http.post(`${BASE}/definitions/import/validate`, payload, { silent: true });
}

export function applyDefinitionImport(payload: {
  packageJson: string;
  conflictStrategy?: 'SKIP' | 'OVERWRITE' | 'RENAME';
  targetCategoryId?: number;
}): Promise<{
  valid: boolean;
  definitionCount: number;
  formCount: number;
  importedCount: number;
  skippedCount: number;
  conflicts: string[];
  errors: string[];
}> {
  return http.post(`${BASE}/definitions/import/apply`, payload);
}
