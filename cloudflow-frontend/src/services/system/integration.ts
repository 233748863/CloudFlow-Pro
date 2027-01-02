import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface ImConfigVO {
  configId: number;
  imType?: string;
  platform?: string;
  configName?: string;
  corpId?: string;
  agentId?: string;
  appKeyConfigured?: boolean;
  appSecretConfigured?: boolean;
  tokenConfigured?: boolean;
  aesKeyConfigured?: boolean;
  callbackUrl?: string;
  expectedCallbackUrl?: string;
  syncEnabled?: boolean;
  syncCron?: string;
  loginEnabled?: boolean;
  messageEnabled?: boolean;
  todoEnabled?: boolean;
  enabled?: boolean | number;
  status?: string;
  version?: number;
  lastTestStatus?: string;
  lastTestTime?: string;
  lastSyncTime?: string;
  updateTime?: string;
  remark?: string;
}

export interface ImConfigSavePayload {
  configId?: number;
  version?: number;
  imType: string;
  corpId: string;
  agentId: string;
  appKey: { action: 'KEEP' | 'REPLACE' | 'CLEAR'; value?: string };
  appSecret: { action: 'KEEP' | 'REPLACE' | 'CLEAR'; value?: string };
  token: { action: 'KEEP' | 'REPLACE' | 'CLEAR'; value?: string };
  aesKey: { action: 'KEEP' | 'REPLACE' | 'CLEAR'; value?: string };
  callbackUrl?: string;
  syncEnabled: boolean;
  syncCron?: string;
  loginEnabled: boolean;
  messageEnabled: boolean;
  todoEnabled: boolean;
  status: string;
}

export interface ImProviderVO {
  type: string;
  name: string;
  implemented: boolean;
}

export interface ImConfigOverviewVO {
  deploymentEnabled?: boolean;
  canConfigure?: boolean;
  reason?: string;
  providers?: ImProviderVO[];
  items?: ImConfigVO[];
  records?: ImConfigVO[];
  page?: PageResult<ImConfigVO>;
  total?: number;
}

export interface ImSyncRunVO {
  syncRunId: number;
  configId: number;
  configVersion?: number;
  status: string;
  mode?: string;
  fullSnapshot?: boolean;
  requestedBy?: number;
  triggerType?: string;
  createdCount?: number;
  updatedCount?: number;
  skippedCount?: number;
  createdAt?: string;
  createTime?: string;
  finishTime?: string;
}

export interface ImSyncReportVO {
  header: ImSyncRunVO;
  hash?: string;
  configurationChanged?: boolean;
  failureCode?: string;
  summary?: Record<string, number>;
  entries?: PageResult<{
    kind: string;
    externalId: string;
    localId?: number;
    action: string;
    processed?: boolean;
  }>;
}

export interface ImBindingEntryVO {
  mappingId?: number;
  bindingId?: number;
  configId?: number;
  userId: number;
  account?: string;
  name?: string;
  userName?: string;
  nickName?: string;
  platform?: string;
  externalAccount?: string;
  externalUserId?: string;
  bindType?: string;
  displayName?: string;
  status: string;
  bindTime?: string;
  lastSyncTime?: string;
  canUnbind?: boolean;
  canResume?: boolean;
  version?: number;
}

export interface MyImBindingOverviewVO {
  binding?: {
    mappingId: number;
    configId: number;
    externalAccount: string;
    bindType: string;
    status: string;
    version: number;
    bindTime?: string;
  } | null;
  canBind: boolean;
  reasonCode?: string | null;
  message?: string | null;
  canUnbind?: boolean;
  unbindMessage?: string | null;
}

export interface ImBindingIdentityStateVO {
  verified: boolean;
  totpRequired?: boolean;
  expiresAt?: string;
}

export interface OAuthClientVO {
  clientId: number;
  clientKey: string;
  clientName: string;
  redirectUris?: string[];
  scopes?: string[];
  grantTypes?: string[];
  accessTokenValiditySeconds?: number;
  refreshTokenValiditySeconds?: number;
  autoApprove?: boolean;
  status: string;
  version: number;
  createTime?: string;
  updateTime?: string;
}

export interface OAuthClientCreatedVO {
  client: OAuthClientVO;
  clientSecret: string;
}

export interface OAuthClientOverviewVO {
  items?: OAuthClientVO[];
  records?: OAuthClientVO[];
  page?: PageResult<OAuthClientVO>;
  total?: number;
}

export interface OAuthGrantVO {
  approveId: number;
  clientId: number;
  clientKey?: string;
  clientName?: string;
  scopes?: string[];
  approvedAt?: string;
  expiresAt?: string;
  status?: string;
  version: number;
}

export interface PortalUserVO {
  portalUserId: number;
  contactId?: number;
  customerId?: number;
  loginAccount: string;
  emailMask?: string;
  status: string;
  version: number;
  deliveryStatus?: string;
  pendingReason?: string;
  activateExpireTime?: string;
  lockedUntil?: string;
  lastLoginTime?: string;
}

export interface PortalContactChoiceVO {
  contactId: number;
  customerId: number;
  contactName: string;
  customerName?: string;
  emailMask?: string;
}

export interface PortalReadinessVO {
  available: boolean;
  reason?: string | null;
}

export function getImConfigOverview(params: PageQueryParams): Promise<ImConfigOverviewVO> {
  return request.get<ImConfigOverviewVO>('/auth/system/im/config/list', { params });
}

export function saveImConfig(payload: ImConfigSavePayload, isEdit: boolean): Promise<ImConfigVO> {
  return isEdit
    ? request.put<ImConfigVO>('/auth/system/im/config', payload)
    : request.post<ImConfigVO>('/auth/system/im/config', payload);
}

export function testImConfig(configId: number, version: number): Promise<{ successful?: boolean; success?: boolean; message?: string }> {
  return request.post<{ successful?: boolean; success?: boolean; message?: string }>(`/auth/system/im/config/${configId}/test`, { version });
}

export function getImSyncList(params: PageQueryParams & { configId: number }): Promise<PageResult<ImSyncRunVO>> {
  return request.get<PageResult<ImSyncRunVO>>('/auth/system/im/sync/list', { params });
}

export function triggerImSyncPreview(configId: number, version: number): Promise<ImSyncReportVO> {
  return request.post<ImSyncReportVO>(`/auth/system/im/config/${configId}/sync-preview`, { version });
}

export function getImSyncReport(syncRunId: number, pageNum = 1, pageSize = 50): Promise<ImSyncReportVO> {
  return request.get<ImSyncReportVO>(`/auth/system/im/sync/${syncRunId}`, { params: { pageNum, pageSize } });
}

export function applyImSyncRun(runId: number, payload: { version: number; hash: string }): Promise<unknown> {
  return request.post<unknown>(`/auth/system/im/sync/${runId}/apply`, payload);
}

export function getImBindingPage(params: PageQueryParams): Promise<PageResult<ImBindingEntryVO>> {
  return request.get<PageResult<ImBindingEntryVO>>('/auth/system/im/binding/list', { params });
}

export function getAdminImManageIdentityStatus(action: 'unbind' | 'resume'): Promise<ImBindingIdentityStateVO> {
  return request.get<ImBindingIdentityStateVO>(`/auth/system/im/binding/manage/${action}/identity`);
}

export function verifyAdminImManageIdentity(
  action: 'unbind' | 'resume',
  payload: { password: string; totpCode?: string },
): Promise<ImBindingIdentityStateVO> {
  return request.post<ImBindingIdentityStateVO>(`/auth/system/im/binding/manage/${action}/identity`, payload);
}

export function executeAdminImBindingAction(
  action: 'unbind' | 'resume',
  payload: { mappingId: number; version: number },
): Promise<void> {
  return request.post<void>(`/auth/system/im/binding/manage/${action}`, payload);
}

export function getMyImBindingOverview(): Promise<MyImBindingOverviewVO> {
  return request.get<MyImBindingOverviewVO>('/auth/system/im/binding/mine');
}

export function getMyImBindIdentityStatus(): Promise<ImBindingIdentityStateVO> {
  return request.get<ImBindingIdentityStateVO>('/auth/system/im/binding/mine/identity');
}

export function verifyMyImBindIdentity(payload: { password: string; totpCode?: string }): Promise<ImBindingIdentityStateVO> {
  return request.post<ImBindingIdentityStateVO>('/auth/system/im/binding/mine/identity', payload);
}

export function beginMyImBindAuthorization(): Promise<{ authorizeUrl?: string; url?: string }> {
  return request.post<{ authorizeUrl?: string; url?: string }>('/auth/system/im/binding/mine/authorization', {});
}

export function getMyImPendingBinding(): Promise<{ externalAccount?: string; name?: string } | null> {
  return request.get<{ externalAccount?: string; name?: string } | null>('/auth/system/im/binding/mine/pending', { silent: true });
}

export function confirmMyImBinding(): Promise<unknown> {
  return request.post<unknown>('/auth/system/im/binding/mine/confirm', {});
}

export function getMyImUnbindIdentityStatus(): Promise<ImBindingIdentityStateVO> {
  return request.get<ImBindingIdentityStateVO>('/auth/system/im/binding/mine/unbind/identity');
}

export function verifyMyImUnbindIdentity(payload: { password: string; totpCode?: string }): Promise<ImBindingIdentityStateVO> {
  return request.post<ImBindingIdentityStateVO>('/auth/system/im/binding/mine/unbind/identity', payload);
}

export function executeMyImUnbind(payload: { mappingId: number; version: number }): Promise<void> {
  return request.post<void>('/auth/system/im/binding/mine/unbind', payload);
}

export function getOAuthClientOverview(params: PageQueryParams & { keyword?: string; status?: string }): Promise<OAuthClientOverviewVO> {
  return request.get<OAuthClientOverviewVO>('/auth/system/oauth2/client/list', { params });
}

export function createOAuthClient(payload: Record<string, unknown>): Promise<OAuthClientCreatedVO> {
  return request.post<OAuthClientCreatedVO>('/auth/system/oauth2/client', payload);
}

export function updateOAuthClient(payload: Record<string, unknown>): Promise<OAuthClientVO> {
  return request.put<OAuthClientVO>('/auth/system/oauth2/client', payload);
}

export function disableOAuthClient(clientId: number, version: number): Promise<OAuthClientVO> {
  return request.post<OAuthClientVO>(`/auth/system/oauth2/client/${clientId}/disable`, { version });
}

export interface OAuthClientUsageRowVO {
  clientId: number;
  statDate: string;
  scopeCode: string;
  httpMethod: string;
  callCount: number;
  errorCount: number;
}

export interface OAuthClientUsageSummaryVO {
  clientId: number;
  windowDays: number;
  totalCalls: number;
  totalErrors: number;
  dailyBreakdown: OAuthClientUsageRowVO[];
}

export interface OpenApiEndpointSpecVO {
  module: string;
  method: string;
  path: string;
  scope: string;
  description: string;
  rateLimitPerMin: number;
  samplePayload: string;
}

export function rotateOAuthClientSecret(clientId: number, version: number): Promise<OAuthClientCreatedVO> {
  return request.post<OAuthClientCreatedVO>(`/auth/system/oauth2/client/${clientId}/rotate-secret`, { version });
}

export function getOAuthClientUsage(clientId: number, days = 14): Promise<OAuthClientUsageSummaryVO> {
  return request.get<OAuthClientUsageSummaryVO>(`/auth/system/oauth2/client/${clientId}/usage`, { params: { days } });
}

export function getOpenApiCatalog(): Promise<OpenApiEndpointSpecVO[]> {
  return request.get<OpenApiEndpointSpecVO[]>('/auth/system/oauth2/client/openapi-catalog');
}

export function getMyOAuthGrants(params: PageQueryParams): Promise<PageResult<OAuthGrantVO>> {
  return request.get<PageResult<OAuthGrantVO>>('/auth/system/oauth2/grant/mine', { params });
}

export function revokeMyOAuthGrant(approveId: number, version: number): Promise<void> {
  return request.post<void>(`/auth/system/oauth2/grant/${approveId}/revoke`, { version });
}

export function getPortalUserPage(params: PageQueryParams & { keyword?: string; status?: string }): Promise<PageResult<PortalUserVO>> {
  return request.get<PageResult<PortalUserVO>>('/auth/system/portal-user/list', { params });
}

export function getPortalReadiness(): Promise<PortalReadinessVO> {
  return request.get<PortalReadinessVO>('/auth/system/portal-user/readiness', { silent: true });
}

export function getPortalContactChoices(params: PageQueryParams & { keyword?: string }): Promise<PageResult<PortalContactChoiceVO>> {
  return request.get<PageResult<PortalContactChoiceVO>>('/auth/system/portal-user/contacts', { params, silent: true });
}

export function invitePortalUser(payload: { contactId: number; loginAccount: string }): Promise<PortalUserVO> {
  return request.post<PortalUserVO>('/auth/system/portal-user/invite', {
    contactId: payload.contactId,
    loginAccount: payload.loginAccount,
  });
}

export function resendPortalUserInvite(id: number, version: number): Promise<PortalUserVO> {
  return request.post<PortalUserVO>(`/auth/system/portal-user/${id}/resend`, { version });
}

export function disablePortalUser(id: number, version: number): Promise<PortalUserVO> {
  return request.post<PortalUserVO>(`/auth/system/portal-user/${id}/disable`, { version });
}

export function resetPortalUserPassword(id: number, version: number): Promise<PortalUserVO> {
  return request.post<PortalUserVO>(`/auth/system/portal-user/${id}/reset-password`, { version });
}
