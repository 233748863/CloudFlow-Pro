import { http } from '@/services/http';

export interface MobileDeviceRegisterPayload {
  deviceId: string;
  platform: 'ANDROID' | 'IOS';
  deviceModel?: string;
  appVersion?: string;
  pushProvider?: 'APNS' | 'FCM' | 'VENDOR' | 'NONE';
  pushToken?: string;
}

export interface MobileDeviceVO {
  deviceRecordId: number;
  deviceId: string;
  platform: 'ANDROID' | 'IOS' | string;
  deviceModel?: string;
  appVersion?: string;
  pushProvider?: string;
  pushTokenBound: boolean;
  status: string;
  lastActiveTime?: string;
}

export interface MobileAppReleaseVO {
  releaseId: number;
  platform: 'ANDROID' | 'IOS' | string;
  versionCode: number;
  versionName: string;
  forceUpdate: boolean;
  downloadFileId?: number;
  downloadUrl?: string;
  releaseNotes?: string;
  status: string;
  createTime?: string;
}

export const mobileAppApi = {
  registerDevice: (data: MobileDeviceRegisterPayload) =>
    http.post<MobileDeviceVO>('/auth/mobile/devices/register', data),
  unregisterDevice: (deviceId: string) =>
    http.delete<void>(`/auth/mobile/devices/${encodeURIComponent(deviceId)}`),
  listMyDevices: () => http.get<MobileDeviceVO[]>('/auth/mobile/devices/mine'),
  getLatestRelease: (platform: 'ANDROID' | 'IOS', tenantId?: number) =>
    http.get<MobileAppReleaseVO | null>('/auth/mobile/release/latest', {
      params: { platform, tenantId },
      silent: true,
    }),
  listReleases: (platform?: 'ANDROID' | 'IOS') =>
    http.get<MobileAppReleaseVO[]>('/auth/mobile/releases', {
      params: platform ? { platform } : undefined,
    }),
  publishRelease: (data: {
    platform: 'ANDROID' | 'IOS';
    versionCode: number;
    versionName: string;
    forceUpdateFlag?: number;
    downloadFileId?: number;
    downloadUrl?: string;
    releaseNotes?: string;
    status?: string;
  }) => http.post<MobileAppReleaseVO>('/auth/mobile/releases', data),
};
