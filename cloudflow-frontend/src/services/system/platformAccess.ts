import request from '@/services/http';

export interface PlatformAccessStateVO {
  configured: boolean;
  verified: boolean;
  totpRequired: boolean;
  verifiedUntil?: number | null;
  message?: string;
}

export function getPlatformAccessState(): Promise<PlatformAccessStateVO> {
  return request.get<PlatformAccessStateVO>('/auth/system/platform/access');
}

export function reauthenticatePlatformAccess(payload: {
  password: string;
  totpCode?: string;
}): Promise<PlatformAccessStateVO> {
  return request.post<PlatformAccessStateVO>('/auth/system/platform/access/reauthenticate', payload);
}
