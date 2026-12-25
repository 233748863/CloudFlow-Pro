import request from '@/services/api/request';
import type { CaptchaCheckResponse, CaptchaResponse, LegalDocumentDetail, LegalRelease } from '@/services/api/auth';
import type { MenuItem } from '@/services/api/menu';

export interface AuthTenantOption {
  tenantId: number;
  tenantCode: string;
  tenantName: string;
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
  tenantCode?: string;
  tenantName?: string;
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
  return request.post<AuthSessionLoginResult>(
    '/auth/session/totp-verify',
    { tempToken, code },
    { silent: true },
  );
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
