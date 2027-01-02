import request from '@/services/http';
import { CanceledError } from 'axios';
import type { Role } from '@/types';
import { getAuthSessionVersion } from '@/utils/authStorage';
import type { MenuItem } from '@/services/system/menu';

export interface AuthTenantOption {
  tenantId: number;
  tenantCode: string;
  tenantName: string;
  platform?: boolean;
}

export interface LegalDocumentSummary {
  docType: string;
  title: string;
  version?: string;
  required?: boolean;
  sortOrder?: number;
  hasContent?: boolean;
  hasExternalUrl?: boolean;
}

export interface LegalRelease {
  releaseCode: string;
  title: string;
  effectiveDate: string;
  description?: string;
  documents: LegalDocumentSummary[];
}

export interface LegalDocumentDetail {
  releaseCode: string;
  docType: string;
  title: string;
  version?: string;
  content?: string;
  externalUrl?: string;
  required?: boolean;
}

export interface CaptchaResponse {
  uuid: string;
  bgImage: string;
  sliderImage: string;
  y: number;
  sliderWidth: number;
  sliderHeight: number;
}

export interface CaptchaCheckResponse {
  passToken: string;
}

export interface UserInfo {
  userId: number;
  userName: string;
  nickName: string;
  email: string;
  role: Role;
  avatar: string;
  deptId?: string;
  deptName?: string;
  tenantId?: number;
  ownerTenantId?: number;
  tenantName?: string;
  platformAdmin?: boolean;
  impersonatingTenant?: boolean;
  platformTenantId?: number;
  platformTenantName?: string;
  position?: string;
  phone?: string;
  status?: string;
  createTime?: string;
  permissions?: string[];
  forcePasswordChange?: boolean;
}

export interface SwitchTenantOption {
  tenantId: number;
  tenantCode: string;
  tenantName: string;
  platform?: boolean;
}

export interface SwitchTenantPage {
  items: SwitchTenantOption[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface AuthBootstrapData {
  tenants: AuthTenantOption[];
  defaultTenantCode: string | null;
  legalRelease: LegalRelease | null;
  captchaEnabled: boolean;
  totpFeatureEnabled: boolean;
  passwordMinLength: number;
}

export interface AuthUserProfile {
  userId: number;
  userName: string;
  nickName: string;
  email?: string;
  phone?: string;
  avatar?: string;
  role: string;
  deptId?: number;
  deptName?: string;
  tenantId: number;
  ownerTenantId?: number;
  tenantCode?: string;
  tenantName?: string;
  platformAdmin?: boolean;
  impersonatingTenant?: boolean;
  platformTenantId?: number;
  platformTenantName?: string;
  status?: string;
  forcePasswordChange: boolean;
  totpEnabled: boolean;
  createTime?: string;
}

export interface AuthSessionLoginResult {
  requiresTotp: boolean;
  tempToken?: string;
  userEmailMasked?: string;
  token?: string;
  forcePasswordChange: boolean;
  user?: AuthUserProfile;
  roles?: string[];
  permissions?: string[];
  menus?: MenuItem[];
}

export interface AuthSessionLoginPayload {
  tenantCode: string;
  username: string;
  password: string;
  captchaToken: string;
  legalReleaseCode?: string;
}

export interface AuthRegisterPayload {
  tenantCode: string;
  username: string;
  password: string;
  confirmPassword: string;
  email?: string;
  captchaToken: string;
  legalReleaseCode?: string;
}

export interface ProfileWorkspaceData {
  profile: AuthUserProfile;
  totp?: {
    enabled: boolean;
    featureEnabled?: boolean;
    boundTime?: string;
  };
  imConfigured?: boolean;
  imBound?: boolean;
  imExternalUserId?: string;
  imDisplayName?: string;
  activeOauthGrantCount?: number;
}

interface AuthInfoResponse {
  user?: Record<string, unknown> & { dept?: { deptName?: string } };
  roles?: string[];
  permissions?: string[];
  [key: string]: unknown;
}

let pendingUserInfo: { version: number; promise: Promise<UserInfo> } | null = null;

export const getInfo = (options?: { silent?: boolean }): Promise<UserInfo> => {
  const version = getAuthSessionVersion();
  if (pendingUserInfo?.version === version) return pendingUserInfo.promise;
  const promise = loadUserInfo(options)
    .then((user) => {
      if (version !== getAuthSessionVersion()) throw new CanceledError('登录身份已变化，请重新读取');
      return user;
    })
    .finally(() => {
      if (pendingUserInfo?.promise === promise) pendingUserInfo = null;
    });
  pendingUserInfo = { version, promise };
  return promise;
};

const loadUserInfo = async (options?: { silent?: boolean }): Promise<UserInfo> => {
  const data = await request.get<AuthInfoResponse>('/auth/info', { silent: options?.silent });
  const user = (data?.user || data) as Record<string, unknown> & { dept?: { deptName?: string } };
  if (!user || !/^[1-9]\d*$/.test(String(user.userId ?? '')) || typeof user.userName !== 'string' || !user.userName.trim()) {
    throw new Error('登录信息不完整，请重新验证');
  }
  const toBooleanFlag = (value: unknown): boolean => {
    if (typeof value === 'boolean') return value;
    if (typeof value === 'number') return value === 1;
    if (typeof value === 'string') {
      const normalized = value.trim().toLowerCase();
      return normalized === '1' || normalized === 'true' || normalized === 'y' || normalized === 'yes';
    }
    return false;
  };
  return {
    userId: user.userId,
    userName: user.userName,
    nickName: user.nickName,
    email: user.email,
    role: user.role || (Array.isArray(data?.roles) && data.roles.length > 0 ? data.roles[0].toUpperCase() : 'USER'),
    avatar: user.avatar,
    deptId: user.deptId,
    deptName: user.deptName || user.dept?.deptName,
    tenantId: user.tenantId,
    ownerTenantId: user.ownerTenantId,
    tenantName: user.tenantName,
    platformAdmin: toBooleanFlag(user.platformAdmin),
    impersonatingTenant: toBooleanFlag(user.impersonatingTenant),
    platformTenantId: typeof user.platformTenantId === 'number' ? user.platformTenantId : undefined,
    platformTenantName: typeof user.platformTenantName === 'string' ? user.platformTenantName : undefined,
    position: user.position,
    phone: user.phone || user.phonenumber,
    status: user.status,
    createTime: user.createTime,
    permissions: Array.isArray(data?.permissions) ? data.permissions : [],
    forcePasswordChange: toBooleanFlag(data?.forcePasswordChange ?? user.forcePasswordChange),
  } as UserInfo;
};

export const getTenantSwitchOptions = (
  params: { pageNum: number; pageSize: number; keyword: string },
  signal?: AbortSignal,
): Promise<SwitchTenantPage> =>
  request.get('/auth/tenant/switch-options', { params, signal, silent: true });

export const switchTenant = async (tenantId: number): Promise<{ token: string; tenantId: number; message: string }> =>
  request.post('/auth/switchTenant', { tenantId });

export const changeProfilePassword = async (oldPassword: string, newPassword: string): Promise<void> =>
  request.put('/auth/profile/password', { oldPassword, newPassword });

export function getAuthBootstrap(tenantCode?: string): Promise<AuthBootstrapData> {
  return request.get<AuthBootstrapData>('/auth/bootstrap', {
    params: tenantCode ? { tenantCode } : undefined,
    silent: true,
  });
}

export function loginSession(payload: AuthSessionLoginPayload): Promise<AuthSessionLoginResult> {
  return request.post<AuthSessionLoginResult>('/auth/session/login', payload, { silent: true });
}

export function registerAccount(payload: AuthRegisterPayload): Promise<void> {
  return request.post<void>('/auth/register', payload, { silent: true });
}

export function verifySessionTotp(tempToken: string, code: string): Promise<AuthSessionLoginResult> {
  return request.post<AuthSessionLoginResult>('/auth/session/totp-verify', { tempToken, code }, { silent: true });
}

export function getCurrentSession(silent = true): Promise<AuthSessionLoginResult> {
  return request.get<AuthSessionLoginResult>('/auth/session/me', { silent });
}

export function logoutSession(): Promise<void> {
  return request.post<void>('/auth/session/logout', undefined, { silent: true });
}

export function getProfileWorkspace(): Promise<ProfileWorkspaceData> {
  return request.get<ProfileWorkspaceData>('/auth/profile/workspace');
}

export function updateMyProfile(payload: { nickName?: string; email?: string; phone?: string; avatar?: string }): Promise<string> {
  return request.put<string>('/auth/profile', payload);
}

export function changeMyPassword(payload: { oldPassword: string; newPassword: string }): Promise<string> {
  return request.put<string>('/auth/profile/password', payload);
}

export function fetchSliderCaptcha(): Promise<CaptchaResponse> {
  return request.get<CaptchaResponse>('/auth/captcha/slider', { silent: true });
}

export function verifySliderCaptcha(uuid: string, x: number): Promise<CaptchaCheckResponse> {
  return request.post<CaptchaCheckResponse>('/auth/captcha/check', { uuid, x }, { silent: true });
}

export function fetchLegalDocument(
  tenantCode: string,
  releaseCode: string,
  docType: string,
): Promise<LegalDocumentDetail> {
  return request.get<LegalDocumentDetail>(`/auth/legal/public/document/${encodeURIComponent(docType)}`, {
    params: { tenantCode, releaseCode },
    silent: true,
  });
}
