import { http } from '@/services/http';
import { buildHttpUrl, isTauriRuntime, loadDesktopRuntimeConfig } from '@/services/desktopConfig';
import { resolveDesktopDownloadUrl } from '@/services/desktop/desktopBridge';
import { desktopProxyFetch } from '@/services/desktop/desktopHttpAdapter';

export type DesktopInstallerType = 'MSI' | 'NSIS';
export type DesktopReleaseStatus = 'DRAFT' | 'PUBLISHED' | 'DISABLED';

export interface DesktopReleaseVO {
  releaseId: number;
  tenantId: number;
  osType: string;
  arch: string;
  installerType: DesktopInstallerType | string;
  versionCode: number;
  versionName: string;
  forceUpdate: boolean;
  minSupportedVersionCode: number;
  downloadFileId?: number | null;
  downloadUrl?: string;
  resolvedDownloadPath?: string;
  fileSizeBytes: number;
  packageSha256: string;
  updaterSignature?: string | null;
  releaseNotes?: string;
  status: DesktopReleaseStatus | string;
  version: number;
  createBy?: string;
  createTime?: string;
  updateTime?: string;
}

export interface DesktopReleaseCheckVO {
  hasUpdate: boolean;
  forceUpdate: boolean;
  currentVersionCode: number;
  latest?: DesktopReleaseVO | null;
}

export interface DesktopInstallerUploadVO {
  fileId: number;
  fileName: string;
  installerType: DesktopInstallerType;
  fileSizeBytes: number;
  packageSha256: string;
}

export interface DesktopReleaseCreatePayload {
  arch?: string;
  installerType: DesktopInstallerType;
  versionCode: number;
  versionName: string;
  forceUpdateFlag: number;
  minSupportedVersionCode: number;
  downloadFileId?: number | null;
  downloadUrl?: string;
  fileSizeBytes?: number;
  packageSha256?: string;
  updaterSignature?: string;
  releaseNotes?: string;
  status?: DesktopReleaseStatus;
  platformGlobalFlag?: boolean;
}

export const desktopReleaseApi = {
  /**
   * 桌面客户端检查私有化服务器上的最新版本（匿名受限白名单接口）
   */
  checkLatest: async (params: {
    arch: string;
    currentVersionCode: number;
    currentVersion?: string;
    tenantCode?: string;
  }): Promise<DesktopReleaseCheckVO> => {
    const config = await loadDesktopRuntimeConfig();
    const query = new URLSearchParams({
      arch: params.arch,
      currentVersionCode: String(params.currentVersionCode),
    });
    if (params.currentVersion) query.set('currentVersion', params.currentVersion);
    if (params.tenantCode) query.set('tenantCode', params.tenantCode);

    const url = buildHttpUrl(config.apiBaseUrl, `/auth/desktop/release/latest?${query.toString()}`);
    let rawText: string;
    if (isTauriRuntime()) {
      const proxied = await desktopProxyFetch({
        method: 'GET',
        url,
        headers: { Accept: 'application/json' },
        timeoutMs: 10_000,
      });
      if (!proxied.ok) {
        throw new Error(`检查更新失败（HTTP ${proxied.status}）`);
      }
      rawText = proxied.text;
    } else {
      const response = await fetch(url, {
        method: 'GET',
        headers: { Accept: 'application/json' },
      });
      if (!response.ok) {
        throw new Error(`检查更新失败（HTTP ${response.status}）`);
      }
      rawText = await response.text();
    }
    const body = JSON.parse(rawText) as {
      code?: number;
      msg?: string;
      data?: DesktopReleaseCheckVO;
    };
    if (body.code !== 200 || !body.data) {
      throw new Error(body.msg || '检查更新返回格式异常');
    }
    return body.data;
  },

  listReleases: (params?: { arch?: string; status?: string }) =>
    http.get<DesktopReleaseVO[]>('/auth/system/desktop/releases', { params }),

  uploadInstaller: (
    file: File,
    onProgress?: (percent: number) => void,
  ) => {
    const formData = new FormData();
    formData.append('file', file);
    return http.post<DesktopInstallerUploadVO>('/auth/system/desktop/releases/upload', formData, {
      timeout: 300_000,
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress: (evt) => {
        if (onProgress && evt.total && evt.total > 0) {
          onProgress(Math.min(100, Math.round((evt.loaded * 100) / evt.total)));
        }
      },
    });
  },

  createRelease: (data: DesktopReleaseCreatePayload) =>
    http.post<DesktopReleaseVO>('/auth/system/desktop/releases', data),

  updateReleaseStatus: (releaseId: number, data: { status: DesktopReleaseStatus; version: number; reason?: string }) =>
    http.put<DesktopReleaseVO>(`/auth/system/desktop/releases/${releaseId}/status`, data),
};

export function resolveFullReleaseDownloadUrl(apiBaseUrl: string, release: DesktopReleaseVO): string {
  return resolveDesktopDownloadUrl(apiBaseUrl, release);
}

export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}
