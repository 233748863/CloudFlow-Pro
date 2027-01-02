import { invoke } from '@tauri-apps/api/core';
import { clearMobileSnapshots } from '@/utils/mobileSnapshots';
import { clearAuthSession } from '@/utils/sessionCleanup';
import { desktopProxyFetch } from '@/services/desktop/desktopHttpAdapter';

const DEFAULT_API_BASE_URL = 'http://localhost:9000';
const ACTIVE_SERVER_KEY = 'cf-mobile-active-server-v1';
const SAVED_SERVERS_KEY = 'cf-mobile-saved-servers-v1';

export interface DesktopRuntimeConfig {
  apiBaseUrl: string;
  wsBaseUrl?: string;
  tenantCode?: string;
  configPath?: string;
  source: 'browser-env' | 'default' | 'file' | 'user-override' | 'tauri-error';
}

export interface SavedServerProfile {
  id: string;
  name: string;
  apiBaseUrl: string;
  wsBaseUrl?: string;
  defaultTenantCode?: string;
  updatedAt: number;
}

export interface ParsedServerQrConfig {
  name?: string;
  apiBaseUrl: string;
  wsBaseUrl?: string;
  defaultTenantCode?: string;
}

export interface ServerProbeResult {
  reachable: boolean;
  latencyMs: number;
  message: string;
  tenantCount?: number;
}

let runtimeConfigPromise: Promise<DesktopRuntimeConfig> | null = null;

export function isTauriRuntime(): boolean {
  return typeof window !== 'undefined' && Boolean((window as Window & { __TAURI_INTERNALS__?: unknown }).__TAURI_INTERNALS__);
}

export function isMobileTauriRuntime(): boolean {
  if (!isTauriRuntime() || typeof navigator === 'undefined') {
    return false;
  }
  return /Android|iPhone|iPad|iPod|Mobile/i.test(navigator.userAgent);
}

export function normalizeServerBaseUrl(value: unknown, fallback = ''): string {
  if (typeof value !== 'string') {
    return fallback;
  }
  const normalized = value.trim().replace(/\/+$/, '');
  return normalized || fallback;
}

export function isValidServerUrl(raw: string): boolean {
  const trimmed = raw.trim();
  if (!trimmed) return false;
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'http:' || parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

function readLocalActiveOverride(): SavedServerProfile | null {
  if (typeof window === 'undefined') return null;
  try {
    const raw = localStorage.getItem(ACTIVE_SERVER_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<SavedServerProfile>;
    if (!parsed.apiBaseUrl || !isValidServerUrl(parsed.apiBaseUrl)) return null;
    return {
      id: parsed.id || parsed.apiBaseUrl,
      name: parsed.name || '私有化服务器',
      apiBaseUrl: normalizeServerBaseUrl(parsed.apiBaseUrl),
      wsBaseUrl: normalizeServerBaseUrl(parsed.wsBaseUrl) || undefined,
      defaultTenantCode: parsed.defaultTenantCode?.trim() || undefined,
      updatedAt: Number(parsed.updatedAt) || Date.now(),
    };
  } catch {
    return null;
  }
}

export function getSavedServerProfiles(): SavedServerProfile[] {
  if (typeof window === 'undefined') return [];
  try {
    const raw = localStorage.getItem(SAVED_SERVERS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as unknown;
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((item): item is SavedServerProfile =>
        Boolean(item && typeof item === 'object' && typeof (item as SavedServerProfile).apiBaseUrl === 'string'),
      )
      .sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0));
  } catch {
    return [];
  }
}

export async function saveActiveServerProfile(input: {
  name?: string;
  apiBaseUrl: string;
  wsBaseUrl?: string;
  defaultTenantCode?: string;
}): Promise<SavedServerProfile> {
  const apiBaseUrl = normalizeServerBaseUrl(input.apiBaseUrl);
  if (!isValidServerUrl(apiBaseUrl)) {
    throw new Error('请输入合法的 http:// 或 https:// 服务器地址');
  }
  const wsBaseUrl = normalizeServerBaseUrl(input.wsBaseUrl) || undefined;
  const profile: SavedServerProfile = {
    id: apiBaseUrl.toLowerCase(),
    name: input.name?.trim() || new URL(apiBaseUrl).host,
    apiBaseUrl,
    wsBaseUrl,
    defaultTenantCode: input.defaultTenantCode?.trim() || undefined,
    updatedAt: Date.now(),
  };

  // 切换私有服务器前强制清理前序会话与离线快照，杜绝跨服务器串号
  clearAuthSession();
  clearMobileSnapshots();

  try {
    localStorage.setItem(ACTIVE_SERVER_KEY, JSON.stringify(profile));
    const existing = getSavedServerProfiles().filter((item) => item.id !== profile.id);
    localStorage.setItem(SAVED_SERVERS_KEY, JSON.stringify([profile, ...existing].slice(0, 10)));
  } catch {
    // 忽略受限环境存储异常
  }

  if (isTauriRuntime()) {
    try {
      await invoke('save_desktop_config', {
        apiBaseUrl: profile.apiBaseUrl,
        wsBaseUrl: profile.wsBaseUrl ?? null,
      });
    } catch {
      // 旧桌面壳不支持写文件时退回本地持久化
    }
  }

  runtimeConfigPromise = null;
  return profile;
}

export function deleteSavedServerProfile(id: string): SavedServerProfile[] {
  const next = getSavedServerProfiles().filter((item) => item.id !== id);
  try {
    localStorage.setItem(SAVED_SERVERS_KEY, JSON.stringify(next));
    const active = readLocalActiveOverride();
    if (active && active.id === id) {
      localStorage.removeItem(ACTIVE_SERVER_KEY);
      runtimeConfigPromise = null;
    }
  } catch {
    // 忽略受限环境存储异常
  }
  return next;
}

export function parseServerQrPayload(rawText: string): ParsedServerQrConfig | null {
  const trimmed = rawText.trim();
  if (!trimmed) return null;

  if (trimmed.startsWith('cloudflow://')) {
    try {
      const url = new URL(trimmed);
      const api = normalizeServerBaseUrl(url.searchParams.get('api'));
      if (!isValidServerUrl(api)) return null;
      return {
        apiBaseUrl: api,
        wsBaseUrl: normalizeServerBaseUrl(url.searchParams.get('ws')) || undefined,
        defaultTenantCode: url.searchParams.get('tenant')?.trim() || undefined,
        name: url.searchParams.get('name')?.trim() || undefined,
      };
    } catch {
      return null;
    }
  }

  if (trimmed.startsWith('{')) {
    try {
      const obj = JSON.parse(trimmed) as Record<string, unknown>;
      const api = normalizeServerBaseUrl(obj.apiBaseUrl ?? obj.api ?? obj.serverUrl);
      if (!isValidServerUrl(api)) return null;
      return {
        apiBaseUrl: api,
        wsBaseUrl: normalizeServerBaseUrl(obj.wsBaseUrl ?? obj.ws) || undefined,
        defaultTenantCode: typeof obj.tenantCode === 'string' ? obj.tenantCode.trim() : undefined,
        name: typeof obj.name === 'string' ? obj.name.trim() : undefined,
      };
    } catch {
      return null;
    }
  }

  if (isValidServerUrl(trimmed)) {
    return { apiBaseUrl: normalizeServerBaseUrl(trimmed) };
  }
  return null;
}

export function buildServerQrPayload(config: {
  apiBaseUrl: string;
  wsBaseUrl?: string;
  defaultTenantCode?: string;
  name?: string;
}): string {
  const params = new URLSearchParams();
  params.set('api', normalizeServerBaseUrl(config.apiBaseUrl));
  if (config.wsBaseUrl?.trim()) params.set('ws', normalizeServerBaseUrl(config.wsBaseUrl));
  if (config.defaultTenantCode?.trim()) params.set('tenant', config.defaultTenantCode.trim());
  if (config.name?.trim()) params.set('name', config.name.trim());
  return `cloudflow://connect?${params.toString()}`;
}

export async function probeServerHealth(rawBaseUrl: string): Promise<ServerProbeResult> {
  const baseUrl = normalizeServerBaseUrl(rawBaseUrl);
  if (!isValidServerUrl(baseUrl)) {
    return { reachable: false, latencyMs: 0, message: '服务器地址必须以 http:// 或 https:// 开头' };
  }
  const started = performance.now();
  if (isTauriRuntime()) {
    try {
      const res = await desktopProxyFetch({
        method: 'GET',
        url: `${baseUrl}/auth/bootstrap`,
        headers: { Accept: 'application/json' },
        timeoutMs: 8000,
        allowBootstrapProbe: true,
      });
      const latencyMs = Math.max(1, Math.round(performance.now() - started));
      if (!res.ok) {
        return { reachable: false, latencyMs, message: `服务器响应异常（HTTP ${res.status}）` };
      }
      const json = JSON.parse(res.text) as { code?: number; data?: { tenants?: unknown[] } };
      if (json && (json.code === 200 || json.data)) {
        const tenantCount = Array.isArray(json.data?.tenants) ? json.data.tenants.length : undefined;
        return {
          reachable: true,
          latencyMs,
          tenantCount,
          message: `连接成功（${latencyMs} ms${tenantCount !== undefined ? ` · ${tenantCount} 个可用企业` : ''}）`,
        };
      }
      return { reachable: false, latencyMs, message: '目标地址不是有效的 CloudFlow Pro 服务' };
    } catch {
      const latencyMs = Math.max(1, Math.round(performance.now() - started));
      return {
        reachable: false,
        latencyMs,
        message: '无法连接目标服务器，请检查地址、端口与网络连通性',
      };
    }
  }
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), 8000);
  try {
    const res = await fetch(`${baseUrl}/auth/bootstrap`, {
      method: 'GET',
      headers: { Accept: 'application/json' },
      signal: controller.signal,
    });
    const latencyMs = Math.max(1, Math.round(performance.now() - started));
    if (!res.ok) {
      return { reachable: false, latencyMs, message: `服务器响应异常（HTTP ${res.status}）` };
    }
    const json = (await res.json()) as { code?: number; data?: { tenants?: unknown[] } };
    if (json && (json.code === 200 || json.data)) {
      const tenantCount = Array.isArray(json.data?.tenants) ? json.data.tenants.length : undefined;
      return {
        reachable: true,
        latencyMs,
        tenantCount,
        message: `连接成功（${latencyMs} ms${tenantCount !== undefined ? ` · ${tenantCount} 个可用企业` : ''}）`,
      };
    }
    return { reachable: false, latencyMs, message: '目标地址不是有效的 CloudFlow Pro 服务' };
  } catch (err) {
    const latencyMs = Math.max(1, Math.round(performance.now() - started));
    const msg =
      err instanceof DOMException && err.name === 'AbortError'
        ? '连接超时（8 秒），请核对内网 VPN 或服务器地址'
        : '无法连接目标服务器，请检查地址、端口与网络连通性';
    return { reachable: false, latencyMs, message: msg };
  } finally {
    window.clearTimeout(timer);
  }
}

function getBrowserConfig(): DesktopRuntimeConfig {
  const override = readLocalActiveOverride();
  if (override) {
    return {
      apiBaseUrl: override.apiBaseUrl,
      wsBaseUrl: override.wsBaseUrl,
      tenantCode: override.defaultTenantCode,
      source: 'user-override',
    };
  }
  return {
    apiBaseUrl: normalizeServerBaseUrl(import.meta.env.VITE_API_BASE_URL, '/api'),
    wsBaseUrl: normalizeServerBaseUrl(import.meta.env.VITE_WS_BASE_URL) || undefined,
    source: 'browser-env',
  };
}

export async function loadDesktopRuntimeConfig(): Promise<DesktopRuntimeConfig> {
  if (!runtimeConfigPromise) {
    runtimeConfigPromise = (async () => {
      const override = readLocalActiveOverride();
      if (override) {
        return {
          apiBaseUrl: override.apiBaseUrl,
          wsBaseUrl: override.wsBaseUrl,
          tenantCode: override.defaultTenantCode,
          source: 'user-override' as const,
        };
      }

      if (!isTauriRuntime()) {
        return getBrowserConfig();
      }

      try {
        const config = await invoke<Partial<DesktopRuntimeConfig>>('load_desktop_config');
        return {
          apiBaseUrl: normalizeServerBaseUrl(config.apiBaseUrl, DEFAULT_API_BASE_URL),
          wsBaseUrl: normalizeServerBaseUrl(config.wsBaseUrl) || undefined,
          configPath: config.configPath,
          source: config.source === 'file' ? 'file' : 'default',
        };
      } catch (error) {
        console.warn('Failed to load desktop config, using default API gateway.', error);
        return {
          apiBaseUrl: DEFAULT_API_BASE_URL,
          source: 'tauri-error',
        };
      }
    })();
  }

  return runtimeConfigPromise;
}

export function buildHttpUrl(apiBaseUrl: string, path: string) {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  if (/^https?:\/\//i.test(apiBaseUrl)) {
    return `${apiBaseUrl}${normalizedPath}`;
  }
  return `${apiBaseUrl}${normalizedPath}`;
}

export function resolveWebSocketBaseUrl(config: DesktopRuntimeConfig) {
  if (config.wsBaseUrl) {
    return config.wsBaseUrl;
  }

  if (/^https?:\/\//i.test(config.apiBaseUrl)) {
    try {
      const url = new URL(config.apiBaseUrl);
      url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:';
      url.pathname = url.pathname.replace(/\/+$/, '');
      url.search = '';
      url.hash = '';
      return url.toString().replace(/\/+$/, '');
    } catch {
      return DEFAULT_API_BASE_URL.replace(/^http:/, 'ws:').replace(/^https:/, 'wss:');
    }
  }

  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}`;
}

export function buildWebSocketUrl(config: DesktopRuntimeConfig, path: string) {
  const baseUrl = resolveWebSocketBaseUrl(config);
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  return `${baseUrl}${normalizedPath}`;
}
