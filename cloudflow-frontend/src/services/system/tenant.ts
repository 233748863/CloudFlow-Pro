import request from '@/services/api/request';
import type { PageQueryParams, PageResult } from './types';

export interface SysTenantVO {
  tenantId: number;
  tenantCode: string;
  tenantName: string;
  contactName?: string;
  contactPhone?: string;
  contactEmail?: string;
  allowedEmailDomains?: string;
  domain?: string;
  status: string;
  expireTime?: string;
  userLimit?: number;
  activeUserCount?: number;
  storageLimit?: number;
  storageUsed?: number;
  packageId?: number;
  packageName?: string;
  packageVersion?: number;
  packageOverride?: string;
  version?: number;
  createBy?: string;
  createTime?: string;
  remark?: string;
}

export interface SysTenantSavePayload {
  tenantId?: number;
  tenantCode: string;
  tenantName: string;
  contactName?: string;
  contactPhone?: string;
  contactEmail?: string;
  allowedEmailDomains?: string;
  domain?: string;
  status?: string;
  expireTime?: string;
  userLimit?: number;
  storageLimit?: number;
  packageId?: number;
  remark?: string;
  version?: number;
}

export interface TenantPackageTemplateVO {
  packageId: number;
  packageCode: string;
  packageName: string;
  status: string;
  version: number;
  description?: string;
  menuIds: number[];
  featureCodes?: string[];
  tenantCount?: number;
  updateTime?: string;
}

export interface TenantPackagePageVO {
  items?: TenantPackageTemplateVO[];
  records?: TenantPackageTemplateVO[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface DataSourceVO {
  sourceId: number;
  sourceCode: string;
  sourceName: string;
  sourceType: string;
  endpoint?: string;
  host?: string;
  port?: number;
  databaseName?: string;
  username?: string;
  status: string;
  lastTestStatus?: string;
  lastTestMessage?: string;
  lastTestTime?: string;
  remark?: string;
  version?: number;
}

export function getTenantPage(params: PageQueryParams & { tenantName?: string; tenantCode?: string; status?: string }): Promise<PageResult<SysTenantVO>> {
  return request.get<PageResult<SysTenantVO>>('/auth/system/tenant/list', { params });
}

export function createTenant(payload: SysTenantSavePayload): Promise<number> {
  return request.post<number>('/auth/system/tenant', payload);
}

export function updateTenant(payload: SysTenantSavePayload): Promise<void> {
  return request.put<void>('/auth/system/tenant', payload);
}

export function deleteTenant(tenantId: number): Promise<void> {
  return request.delete<void>(`/auth/system/tenant/${tenantId}`);
}

export function getTenantPackagePage(params: PageQueryParams & { keyword?: string; status?: string }): Promise<TenantPackagePageVO> {
  return request.get<TenantPackagePageVO>('/auth/system/tenant-package/list', { params });
}

export function saveTenantPackage(payload: {
  packageId?: number;
  packageCode: string;
  packageName: string;
  status?: string;
  description?: string;
  menuIds: number[];
}, isEdit: boolean): Promise<TenantPackageTemplateVO> {
  return isEdit
    ? request.put<TenantPackageTemplateVO>('/auth/system/tenant-package', payload)
    : request.post<TenantPackageTemplateVO>('/auth/system/tenant-package', payload);
}

export function getDataSourcePage(params: PageQueryParams & { keyword?: string; status?: string }): Promise<PageResult<DataSourceVO>> {
  return request.get<PageResult<DataSourceVO>>('/auth/system/data-source/list', { params });
}

export function saveDataSource(payload: Record<string, unknown>, isEdit: boolean): Promise<DataSourceVO> {
  return isEdit
    ? request.put<DataSourceVO>('/auth/system/data-source', payload)
    : request.post<DataSourceVO>('/auth/system/data-source', payload);
}

export function testDataSource(sourceId: number): Promise<{ success?: boolean; message?: string }> {
  return request.post<{ success?: boolean; message?: string }>(`/auth/system/data-source/${sourceId}/test`);
}

export function deleteDataSource(sourceId: number): Promise<void> {
  return request.delete<void>(`/auth/system/data-source/${sourceId}`);
}
