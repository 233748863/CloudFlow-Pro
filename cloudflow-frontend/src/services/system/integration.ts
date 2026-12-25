import request from '@/services/api/request';
import type { PageQueryParams, PageResult } from './types';

export interface ImConfigVO {
  configId: number;
  platform: string;
  configName?: string;
  corpId?: string;
  agentId?: string;
  enabled: boolean | number;
  status?: string;
  version?: number;
  lastTestStatus?: string;
  lastTestTime?: string;
  remark?: string;
}

export interface ImConfigOverviewVO {
  items?: ImConfigVO[];
  records?: ImConfigVO[];
  page?: PageResult<ImConfigVO>;
  total?: number;
}

export interface ImSyncRunVO {
  syncRunId: number;
  configId: number;
  status: string;
  triggerType?: string;
  createdCount?: number;
  updatedCount?: number;
  skippedCount?: number;
  createTime?: string;
  finishTime?: string;
}

export interface ImBindingEntryVO {
  bindingId: number;
  userId: number;
  userName?: string;
  nickName?: string;
  platform: string;
  externalUserId: string;
  displayName?: string;
  status: string;
  bindTime?: string;
  version?: number;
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
  id: number;
  customerId?: number;
  customerName?: string;
  contactId?: number;
  contactName?: string;
  email: string;
  phone?: string;
  status: string;
  lastLoginTime?: string;
  inviteSentAt?: string;
  version: number;
}

export function getImConfigOverview(params: PageQueryParams): Promise<ImConfigOverviewVO> {
  return request.get<ImConfigOverviewVO>('/auth/system/im/config/list', { params });
}

export function testImConfig(configId: number, version: number): Promise<{ success?: boolean; message?: string }> {
  return request.post<{ success?: boolean; message?: string }>(`/auth/system/im/config/${configId}/test`, { version });
}

export function getImSyncList(params: PageQueryParams & { configId: number }): Promise<PageResult<ImSyncRunVO>> {
  return request.get<PageResult<ImSyncRunVO>>('/auth/system/im/sync/list', { params });
}

export function triggerImSyncPreview(configId: number, version: number): Promise<unknown> {
  return request.post<unknown>(`/auth/system/im/config/${configId}/sync-preview`, { version });
}

export function getImBindingPage(params: PageQueryParams & { keyword?: string; status?: string }): Promise<PageResult<ImBindingEntryVO>> {
  return request.get<PageResult<ImBindingEntryVO>>('/auth/system/im/binding/list', { params });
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

export function rotateOAuthClientSecret(clientId: number, version: number): Promise<OAuthClientCreatedVO> {
  return request.post<OAuthClientCreatedVO>(`/auth/system/oauth2/client/${clientId}/rotate-secret`, { version });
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

export function invitePortalUser(payload: { contactId?: number; email: string; displayName?: string }): Promise<PortalUserVO> {
  return request.post<PortalUserVO>('/auth/system/portal-user/invite', payload);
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
