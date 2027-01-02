import request from '@/services/http';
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
  remark?: string;
  menuIds: number[];
  enabledModules?: string[];
  maxUsers?: number;
  maxStorageMb?: number;
  price?: number;
  billingCycle?: string;
  sortNo?: number;
  featureCodes?: string[];
  tenantCount?: number;
  createTime?: string;
  updateTime?: string;
}

export interface TenantPackagePageVO {
  rows?: TenantPackageTemplateVO[];
  items?: TenantPackageTemplateVO[];
  records?: TenantPackageTemplateVO[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface DataSourceInstanceVO {
  serviceName: string;
  instanceKey: string;
  appliedVersion: number;
  status: string;
  errorCode?: string;
  checkedTime?: string;
}

export interface DataSourceVO {
  configId: number;
  configName: string;
  dsKey: string;
  url: string;
  username: string;
  passwordConfigured?: boolean;
  initSize?: number;
  maxActive?: number;
  targetServices?: string[];
  status: string;
  remark?: string;
  version: number;
  updateTime?: string;
  instances?: DataSourceInstanceVO[];
}

export interface DataSourceOverviewVO {
  configured?: boolean;
  accountVerificationReady?: boolean;
  message?: string;
  allowedServices?: string[];
  page?: PageResult<DataSourceVO>;
}

export interface DataSourceSavePayload {
  configId?: number;
  version?: number;
  configName: string;
  dsKey: string;
  url: string;
  username: string;
  password?: string;
  secretAction: 'KEEP' | 'REPLACE' | 'CLEAR';
  maxActive: number;
  targetServices: string[];
  remark?: string;
}

export interface TenantProvisionResultVO {
  tenantId: number;
  tenantCode: string;
  rootDeptId?: number;
  adminRoleId?: number;
  adminUserId?: number;
  adminUsername?: string;
  initialPasswordOneTime?: string | null;
  menusBoundCount: number;
  dictTypesCloned: number;
  dictDataCloned: number;
  alreadyProvisioned: boolean;
}

export interface FeatureFlagOverrideVO {
  id: number;
  flagKey: string;
  targetTenantId: number;
  overrideMode: 'ALLOW' | 'DENY' | string;
  remark?: string;
  updateTime?: string;
}

export interface FeatureFlagVO {
  flagId: number;
  flagKey: string;
  flagName: string;
  module: string;
  description?: string;
  defaultEnabled: boolean;
  rolloutPct: number;
  enabledPackages: string[];
  status: 'ACTIVE' | 'ARCHIVED' | string;
  version?: number;
  overrides: FeatureFlagOverrideVO[];
  updateTime?: string;
}

export interface FeatureFlagSavePayload {
  flagKey: string;
  flagName: string;
  module: string;
  description?: string;
  defaultEnabled: boolean;
  rolloutPct: number;
  enabledPackages: string[];
  status?: string;
}

export interface UsageMetricCardVO {
  metricCode: string;
  metricName: string;
  unit: string;
  usageValue: number;
  quotaLimit: number;
  utilizationPct: number;
  overagePolicy: string;
  alertState: 'NORMAL' | 'WARNING' | 'CRITICAL' | 'EXCEEDED' | string;
}

export interface QuotaAlertVO {
  alertId: number;
  tenantId: number;
  periodMonth: string;
  metricCode: string;
  thresholdLevel: number;
  usageValue: number;
  quotaLimit: number;
  actionTaken: string;
  notifiedTime: string;
}

export interface TenantUsageOverviewVO {
  tenantId: number;
  tenantName: string;
  periodMonth: string;
  metrics: UsageMetricCardVO[];
  dailyTrend: Array<{ statDate: string; values: Record<string, number> }>;
  recentAlerts: QuotaAlertVO[];
}

export function getTenantPage(params: PageQueryParams & { tenantName?: string; tenantCode?: string; status?: string }): Promise<PageResult<SysTenantVO>> {
  return request.get<PageResult<SysTenantVO>>('/auth/system/tenant/list', { params });
}

export function createTenant(payload: SysTenantSavePayload): Promise<TenantProvisionResultVO> {
  return request.post<TenantProvisionResultVO>('/auth/system/tenant', payload);
}

export function provisionTenant(tenantId: number): Promise<TenantProvisionResultVO> {
  return request.post<TenantProvisionResultVO>(`/auth/system/tenant/${tenantId}/provision`, {});
}

export function listFeatureFlags(): Promise<FeatureFlagVO[]> {
  return request.get<FeatureFlagVO[]>('/auth/system/feature-flags');
}

export function saveFeatureFlag(payload: FeatureFlagSavePayload): Promise<FeatureFlagVO> {
  return request.put<FeatureFlagVO>('/auth/system/feature-flags', payload);
}

export function setFeatureFlagOverride(
  flagKey: string,
  targetTenantId: number,
  overrideMode: 'ALLOW' | 'DENY',
  remark?: string,
): Promise<void> {
  return request.put<void>(`/auth/system/feature-flags/${flagKey}/overrides/${targetTenantId}`, {
    overrideMode,
    remark,
  });
}

export function removeFeatureFlagOverride(flagKey: string, targetTenantId: number): Promise<void> {
  return request.delete<void>(`/auth/system/feature-flags/${flagKey}/overrides/${targetTenantId}`);
}

export function getTenantUsageOverview(tenantId?: number, days = 14): Promise<TenantUsageOverviewVO> {
  return request.get<TenantUsageOverviewVO>('/auth/system/usage/overview', { params: { tenantId, days } });
}

export function refreshTenantUsage(tenantId?: number): Promise<number> {
  return request.post<number>('/auth/system/usage/refresh', null, { params: { tenantId } });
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
  version?: number;
  packageCode: string;
  packageName: string;
  status: string;
  remark?: string;
  menuIds: number[];
  enabledModules: string[];
  maxUsers: number;
  maxStorageMb: number;
  price: number;
  billingCycle: string;
  sortNo: number;
}, isEdit: boolean): Promise<TenantPackageTemplateVO> {
  return isEdit
    ? request.put<TenantPackageTemplateVO>('/auth/system/tenant-package', payload)
    : request.post<TenantPackageTemplateVO>('/auth/system/tenant-package', payload);
}

export function getDataSourceOverview(params: PageQueryParams): Promise<DataSourceOverviewVO> {
  return request.get<DataSourceOverviewVO>('/auth/system/data-source/list', { params });
}

export function saveDataSource(payload: DataSourceSavePayload, isEdit: boolean): Promise<DataSourceVO> {
  return isEdit
    ? request.put<DataSourceVO>('/auth/system/data-source', payload)
    : request.post<DataSourceVO>('/auth/system/data-source', payload);
}

export function testDataSource(configId: number, version: number): Promise<{ successful?: boolean; message?: string; elapsedMillis?: number }> {
  return request.post<{ successful?: boolean; message?: string; elapsedMillis?: number }>(
    `/auth/system/data-source/${configId}/test`,
    { version },
  );
}

export function registerDataSource(
  configId: number,
  payload: { version: number; confirmation: string; targetServices?: string[] },
): Promise<DataSourceVO> {
  return request.post<DataSourceVO>(`/auth/system/data-source/${configId}/register`, payload);
}

export function disableDataSource(
  configId: number,
  payload: { version: number; confirmation: string; targetServices?: string[] },
): Promise<DataSourceVO> {
  return request.post<DataSourceVO>(`/auth/system/data-source/${configId}/disable`, payload);
}
