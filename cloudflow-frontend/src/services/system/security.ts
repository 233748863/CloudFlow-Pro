import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface SysOperationLogVO {
  logId: number;
  traceId?: string;
  serviceName?: string;
  requestMethod?: string;
  requestUrl?: string;
  durationMs?: number;
  resultCode?: number;
  clientIp?: string;
  slowFlag?: number;
  logType?: string;
  title?: string;
  method?: string;
  params?: string;
  time?: number;
  exception?: string;
  createBy?: string;
  createTime?: string;
}

export interface SysLoginLogVO {
  id: number;
  userId?: number;
  username: string;
  nickName?: string;
  loginIp?: string;
  networkSegment?: string;
  locationLabel?: string;
  loginTime?: string;
  createTime?: string;
}

export interface SysAuditLogVO {
  auditId: number;
  bizModule?: string;
  auditName?: string;
  auditField?: string;
  beforeVal?: string;
  afterVal?: string;
  beforeJson?: string;
  afterJson?: string;
  diffJson?: string;
  highRisk?: number;
  riskLevel?: string;
  createBy?: string;
  createTime?: string;
}

export interface LogTrendPointVO {
  date: string;
  success: number;
  fail: number;
}

export interface OnlineUserVO {
  sessionId: string;
  tokenMask: string;
  userId: number;
  username: string;
  nickName?: string;
  deptName?: string;
  tenantId?: number;
  roles?: string[];
  loginTime?: number;
  expireTime?: number;
  remainingSeconds?: number;
  currentLogin?: boolean;
}

export interface SysIpAclVO {
  id: number;
  ruleCode: string;
  ruleName: string;
  ipPattern: string;
  ruleType: string;
  mode?: string;
  priority?: number;
  status: string;
  expireAt?: string;
  reason?: string;
  version?: number;
  createTime?: string;
}

export interface SysApiRatelimitRuleVO {
  id: number;
  ruleCode: string;
  ruleName: string;
  serviceName?: string;
  pathPattern: string;
  httpMethod?: string;
  dimension: string;
  rps: number;
  burst: number;
  windowSeconds?: number;
  status: string;
  priority?: number;
  rejectStrategy?: string;
  remark?: string;
  version?: number;
}

export interface SysUserBlacklistVO {
  id: number;
  userId: number;
  userName?: string;
  status: string;
  expireAt?: string;
  reason?: string;
  opUserName?: string;
  version?: number;
  createTime?: string;
}

export interface SysApiErrorLogVO {
  errorId: number;
  traceId?: string;
  serviceName?: string;
  userName?: string;
  requestMethod?: string;
  requestUrl?: string;
  requestParams?: string;
  exceptionClass?: string;
  exceptionMessage?: string;
  exceptionStack?: string;
  clientIp?: string;
  occurTime?: string;
  processStatus: string;
  processBy?: string;
  processTime?: string;
  processRemark?: string;
}

export interface SlowEndpointVO {
  serviceName: string;
  requestMethod?: string;
  requestUrl: string;
  avgDurationMs?: number;
  maxDurationMs?: number;
  slowCount?: number;
}

export interface TraceBundleVO {
  traceId: string;
  operations?: SysOperationLogVO[];
  errors?: SysApiErrorLogVO[];
}

export interface CacheCommandStatVO {
  name: string;
  calls: number;
}

export interface CacheKeyGroupVO {
  prefix: string;
  count: number;
}

export interface CacheMonitorInfoVO {
  redisVersion?: string;
  redisMode?: string;
  usedMemoryHuman?: string;
  usedMemoryPeakHuman?: string;
  connectedClients?: string;
  uptimeInSeconds?: string;
  keyspaceHits?: string;
  keyspaceMisses?: string;
  dbSize?: number;
  tenantScopePrefix?: string;
  commandStats?: CacheCommandStatVO[];
  keyGroups?: CacheKeyGroupVO[];
}

export interface CacheKeyDetailVO {
  key: string;
  type: string;
  ttl: number;
  size: number;
  value?: string;
  masked?: boolean;
}

export function getOperationLogPage(params: PageQueryParams & { title?: string; createBy?: string; logType?: string; traceId?: string }): Promise<PageResult<SysOperationLogVO>> {
  return request.get<PageResult<SysOperationLogVO>>('/auth/system/logs/operations/page', { params });
}

export function getOperationLogTrend(): Promise<LogTrendPointVO[]> {
  return request.get<LogTrendPointVO[]>('/auth/system/logs/operations/trend');
}

export function getLoginLogPage(params: PageQueryParams & { username?: string; loginIp?: string }): Promise<PageResult<SysLoginLogVO>> {
  return request.get<PageResult<SysLoginLogVO>>('/auth/system/logs/logins/page', { params });
}

export function getLoginLogTrend(): Promise<LogTrendPointVO[]> {
  return request.get<LogTrendPointVO[]>('/auth/system/logs/logins/trend');
}

export function getAuditLogPage(params: PageQueryParams & { bizModule?: string; auditField?: string; createBy?: string; highRisk?: number }): Promise<PageResult<SysAuditLogVO>> {
  return request.get<PageResult<SysAuditLogVO>>('/auth/system/logs/audits/page', { params });
}

export function getOnlineUserPage(params: PageQueryParams & { username?: string; nickName?: string }): Promise<PageResult<OnlineUserVO>> {
  return request.get<PageResult<OnlineUserVO>>('/auth/system/online/page', { params });
}

export function forceLogoutSessions(sessionIds: string[]): Promise<string> {
  return request.delete<string>('/auth/system/online', { data: sessionIds });
}

export function getIpAclPage(params: PageQueryParams & { keyword?: string; ruleType?: string; status?: string }): Promise<PageResult<SysIpAclVO>> {
  return request.get<PageResult<SysIpAclVO>>('/auth/system/ipAcl/page', { params });
}

export function saveIpAcl(payload: Partial<SysIpAclVO>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/ipAcl', payload)
    : request.post<void>('/auth/system/ipAcl', payload);
}

export function toggleIpAcl(id: number, status: string): Promise<void> {
  return request.post<void>(`/auth/system/ipAcl/${id}/status`, undefined, { params: { status } });
}

export function deleteIpAcl(id: number): Promise<void> {
  return request.delete<void>(`/auth/system/ipAcl/${id}`);
}

export function getApiRatelimitPage(params: PageQueryParams & { keyword?: string; status?: string }): Promise<PageResult<SysApiRatelimitRuleVO>> {
  return request.get<PageResult<SysApiRatelimitRuleVO>>('/auth/system/api-ratelimit/page', { params });
}

export function saveApiRatelimit(payload: Partial<SysApiRatelimitRuleVO>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/api-ratelimit', payload)
    : request.post<void>('/auth/system/api-ratelimit', payload);
}

export function toggleApiRatelimit(id: number, status: string): Promise<void> {
  return request.post<void>(`/auth/system/api-ratelimit/${id}/status`, undefined, { params: { status } });
}

export function deleteApiRatelimit(id: number): Promise<void> {
  return request.delete<void>(`/auth/system/api-ratelimit/${id}`);
}

export function getUserBlacklistPage(params: PageQueryParams & { keyword?: string; status?: string }): Promise<PageResult<SysUserBlacklistVO>> {
  return request.get<PageResult<SysUserBlacklistVO>>('/auth/system/userBlacklist/page', { params });
}

export function banUser(payload: Partial<SysUserBlacklistVO>): Promise<void> {
  return request.post<void>('/auth/system/userBlacklist', payload);
}

export function unbanUser(id: number): Promise<void> {
  return request.post<void>(`/auth/system/userBlacklist/${id}/unban`);
}

export function deleteUserBlacklist(id: number): Promise<void> {
  return request.delete<void>(`/auth/system/userBlacklist/${id}`);
}

export function getApiErrorPage(params: PageQueryParams & { serviceName?: string; processStatus?: string; traceId?: string }): Promise<PageResult<SysApiErrorLogVO>> {
  return request.get<PageResult<SysApiErrorLogVO>>('/auth/system/observability/error/list', { params });
}

export function getApiErrorDetail(errorId: number): Promise<SysApiErrorLogVO> {
  return request.get<SysApiErrorLogVO>(`/auth/system/observability/error/${errorId}`);
}

export function processApiError(
  errorId: number,
  expectedStatus: string,
  status: 'TODO' | 'PROCESSING' | 'DONE' | 'IGNORED',
  remark?: string,
): Promise<void> {
  return request.post<void>(`/auth/system/observability/error/${errorId}/process`, {
    expectedStatus,
    status,
    remark,
  });
}

export function getTraceBundle(traceId: string): Promise<TraceBundleVO> {
  return request.get<TraceBundleVO>(`/auth/system/observability/trace/${encodeURIComponent(traceId)}`);
}

export function getSlowEndpoints(): Promise<SlowEndpointVO[]> {
  return request.get<SlowEndpointVO[]>('/auth/system/observability/slow/top');
}

export function getCacheMonitorInfo(): Promise<CacheMonitorInfoVO> {
  return request.get<CacheMonitorInfoVO>('/auth/system/cache/info');
}

export function getCacheKeysPage(params: PageQueryParams & { pattern?: string }): Promise<PageResult<string>> {
  return request.get<PageResult<string>>('/auth/system/cache/keys', { params });
}

export function getCacheKeyDetail(key: string): Promise<CacheKeyDetailVO> {
  return request.get<CacheKeyDetailVO>('/auth/system/cache/value', { params: { key } });
}

export function deleteCacheKey(key: string): Promise<boolean> {
  return request.delete<boolean>('/auth/system/cache/key', { params: { key } });
}
