import { invoke } from '@tauri-apps/api/core';
import {
  isMobileTauriRuntime,
  isTauriRuntime,
  isValidServerUrl,
  normalizeServerBaseUrl,
  type ParsedServerQrConfig,
} from '@/services/desktopConfig';

export const DEFAULT_GLOBAL_SHORTCUT = 'Alt+Shift+C';
const PENDING_DEEPLINK_KEY = 'cf-desktop-pending-deeplink-path-v1';

/** PRD §3.2.4 强制站内深链路由白名单前缀 */
export const ALLOWED_DEEP_LINK_PATH_PREFIXES = [
  '/dashboard',
  '/workflow/',
  '/tasks',
  '/hr/',
  '/oa/',
  '/office/',
  '/crm/',
  '/schedule',
  '/profile',
  '/system/bi',
] as const;

export type DndMode = 'OFF' | 'MANUAL' | 'ONE_HOUR' | 'TODAY';
export type DesktopNoticeCategory = 'APPROVAL' | 'TICKET_RISK' | 'ANNOUNCEMENT';

export interface DesktopPreferences {
  notificationsEnabled: boolean;
  notifyApproval: boolean;
  notifyTicketRisk: boolean;
  notifyAnnouncement: boolean;
  flashTaskbarOnUrgent: boolean;
  dndMode: DndMode;
  dndUntilEpochMs?: number | null;
  globalShortcut: string;
  startMinimized: boolean;
  skippedVersionCode?: number | null;
}

export interface DesktopRuntimeInfo {
  version: string;
  versionCode: number;
  osType: string;
  arch: string;
  updaterPublicKeyConfigured: boolean;
}

export interface DesktopNotificationPayload {
  title: string;
  body: string;
  route?: string;
  category?: DesktopNoticeCategory;
  urgent?: boolean;
  force?: boolean;
}

export interface DesktopNotificationResult {
  dispatched: boolean;
  reason: string;
}

export interface SystemNotificationStatus {
  osToastEnabled: boolean;
  appToastEnabled: boolean;
  aumidRegistered: boolean;
  aumid: string;
}

export interface UpdateDownloadProgress {
  downloadedBytes: number;
  totalBytes: number;
  percent: number;
  phase: 'downloading' | 'verifying' | 'verified' | string;
}

export interface VerifiedUpdatePackage {
  filePath: string;
  sha256: string;
  fileSizeBytes: number;
  installerType: string;
  signatureVerified: boolean;
}

export type ParsedDeepLinkAction =
  | { kind: 'open'; path: string }
  | { kind: 'connect'; server: ParsedServerQrConfig }
  | { kind: 'invalid'; reason: string };

export const DEFAULT_DESKTOP_PREFERENCES: DesktopPreferences = {
  notificationsEnabled: true,
  notifyApproval: true,
  notifyTicketRisk: true,
  notifyAnnouncement: true,
  flashTaskbarOnUrgent: true,
  dndMode: 'OFF',
  dndUntilEpochMs: null,
  globalShortcut: DEFAULT_GLOBAL_SHORTCUT,
  startMinimized: false,
  skippedVersionCode: null,
};

export function isWindowsDesktopRuntime(): boolean {
  return isTauriRuntime() && !isMobileTauriRuntime();
}

/**
 * 校验站内路由是否满足深链安全门禁（PRD §3.2.4）
 */
export function isAllowedDeepLinkPath(rawPath: string): boolean {
  const path = rawPath.trim();
  if (!path || path.length > 512) return false;
  if (!path.startsWith('/') || path.startsWith('//') || path.startsWith('/\\')) return false;
  if (/[\r\n\t\0]/.test(path)) return false;

  let decoded = path;
  try {
    decoded = decodeURIComponent(path);
  } catch {
    return false;
  }
  const lower = decoded.toLowerCase();
  if (
    lower.includes('..') ||
    lower.includes('\\') ||
    lower.includes('javascript:') ||
    lower.includes('data:') ||
    lower.includes('http:') ||
    lower.includes('https:')
  ) {
    return false;
  }

  const pathname = path.split('?')[0].split('#')[0];
  return ALLOWED_DEEP_LINK_PATH_PREFIXES.some(
    (prefix) => pathname === prefix || pathname.startsWith(prefix),
  );
}

/**
 * 解析并安全校验 cloudflow:// 自定义协议链接
 */
export function parseAndValidateDeepLink(rawUrl: string): ParsedDeepLinkAction {
  const trimmed = rawUrl.trim();
  if (!trimmed || trimmed.length > 2048 || /[\r\n\0]/.test(trimmed)) {
    return { kind: 'invalid', reason: '深链长度超限或包含非法控制字符' };
  }

  let parsed: URL;
  try {
    parsed = new URL(trimmed);
  } catch {
    return { kind: 'invalid', reason: '深链 URL 语法无效' };
  }

  if (parsed.protocol.toLowerCase() !== 'cloudflow:') {
    return { kind: 'invalid', reason: '仅允许 cloudflow:// 协议链接' };
  }

  const action = (parsed.hostname || parsed.pathname.replace(/^\/+/, '')).toLowerCase();
  if (action === 'open') {
    const targetPath = parsed.searchParams.get('path')?.trim() ?? '';
    if (!isAllowedDeepLinkPath(targetPath)) {
      return { kind: 'invalid', reason: `安全拦截：不允许通过深链跳转至受限或外部路径（${targetPath || '空路径'}）` };
    }
    return { kind: 'open', path: targetPath };
  }

  if (action === 'connect') {
    const api = normalizeServerBaseUrl(parsed.searchParams.get('api'));
    if (!isValidServerUrl(api)) {
      return { kind: 'invalid', reason: '切服深链缺少合法的 http:// 或 https:// 服务器地址' };
    }
    const ws = normalizeServerBaseUrl(parsed.searchParams.get('ws')) || undefined;
    if (ws && !/^wss?:\/\//i.test(ws)) {
      return { kind: 'invalid', reason: 'WebSocket 地址必须以 ws:// 或 wss:// 开头' };
    }
    return {
      kind: 'connect',
      server: {
        apiBaseUrl: api,
        wsBaseUrl: ws,
        defaultTenantCode: parsed.searchParams.get('tenant')?.trim() || undefined,
        name: parsed.searchParams.get('name')?.trim() || undefined,
      },
    };
  }

  return { kind: 'invalid', reason: `不支持的深链指令：${action || '未知'}` };
}

/**
 * 通知正文隐私脱敏（PRD §3.1 红线）：隐藏手机号、身份证、银行卡与薪资/底价敏感金额
 */
export function sanitizeDesktopNotificationBody(rawText: string, maxLength = 120): string {
  if (!rawText) return '请点击查看业务详情';
  let text = rawText.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
  // 脱敏 18 位身份证号
  text = text.replace(/\b\d{6}(?:19|20)\d{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\d|3[01])\d{3}[\dXx]\b/g, '******');
  // 脱敏 11 位中国大陆手机号
  text = text.replace(/(?<!\d)1[3-9]\d{9}(?!\d)/g, (m) => `${m.slice(0, 3)}****${m.slice(7)}`);
  // 脱敏 16~19 位银行卡号
  text = text.replace(/(?<!\d)\d{16,19}(?!\d)/g, '****-****');
  // 脱敏薪资/工资/底价/合同价后紧跟的金额数字
  text = text.replace(
    /(薪资|工资|实发|应发|底价|合同价|报价|金额)\s*[:：]?\s*(?:[¥￥$]|RMB|CNY)?\s*[\d,]+(?:\.\d{1,2})?\s*元?/gi,
    '$1：***',
  );
  // 脱敏独立货币符号金额（如 ¥128,000.00）
  text = text.replace(/[¥￥]\s*[\d,]+(?:\.\d{1,2})?/g, '¥***');
  if (!text) return '请点击查看业务详情';
  return text.length > maxLength ? `${text.slice(0, maxLength - 1)}…` : text;
}

export function classifyNotificationCategory(
  title: string,
  content: string,
  linkUrl?: string,
): { category: DesktopNoticeCategory; urgent: boolean } {
  const combined = `${title} ${content} ${linkUrl ?? ''}`.toLowerCase();
  if (
    combined.includes('审批') ||
    combined.includes('待办') ||
    combined.includes('催办') ||
    combined.includes('驳回') ||
    combined.includes('退回') ||
    combined.includes('/workflow/') ||
    combined.includes('/tasks')
  ) {
    return {
      category: 'APPROVAL',
      urgent: combined.includes('催办') || combined.includes('超时') || combined.includes('驳回'),
    };
  }
  if (
    combined.includes('工单') ||
    combined.includes('sla') ||
    combined.includes('预警') ||
    combined.includes('告警') ||
    combined.includes('风险') ||
    combined.includes('/crm/tickets') ||
    combined.includes('/risk-alerts')
  ) {
    return {
      category: 'TICKET_RISK',
      urgent: combined.includes('超时') || combined.includes('紧急') || combined.includes('告警') || combined.includes('风险'),
    };
  }
  return { category: 'ANNOUNCEMENT', urgent: combined.includes('必读') || combined.includes('紧急') };
}

export function savePendingDeepLinkPath(path: string): void {
  if (!isAllowedDeepLinkPath(path)) return;
  try {
    sessionStorage.setItem(PENDING_DEEPLINK_KEY, path);
  } catch {
    // 忽略受限存储
  }
}

export function consumePendingDeepLinkPath(): string | null {
  try {
    const raw = sessionStorage.getItem(PENDING_DEEPLINK_KEY);
    if (!raw) return null;
    sessionStorage.removeItem(PENDING_DEEPLINK_KEY);
    return isAllowedDeepLinkPath(raw) ? raw : null;
  } catch {
    return null;
  }
}

export function isDndCurrentlyActive(prefs: DesktopPreferences, nowMs = Date.now()): boolean {
  if (prefs.dndMode === 'MANUAL') return true;
  if (prefs.dndMode === 'ONE_HOUR' || prefs.dndMode === 'TODAY') {
    return typeof prefs.dndUntilEpochMs === 'number' && prefs.dndUntilEpochMs > nowMs;
  }
  return false;
}

export function computeDndUntilEpochMs(mode: DndMode): number | null {
  if (mode === 'ONE_HOUR') {
    return Date.now() + 60 * 60 * 1000;
  }
  if (mode === 'TODAY') {
    const end = new Date();
    end.setHours(23, 59, 59, 999);
    return end.getTime();
  }
  return null;
}

export async function getDesktopPreferences(): Promise<DesktopPreferences> {
  if (!isWindowsDesktopRuntime()) return DEFAULT_DESKTOP_PREFERENCES;
  try {
    return await invoke<DesktopPreferences>('get_desktop_preferences');
  } catch {
    return DEFAULT_DESKTOP_PREFERENCES;
  }
}

export async function saveDesktopPreferences(prefs: DesktopPreferences): Promise<DesktopPreferences> {
  if (!isWindowsDesktopRuntime()) return prefs;
  return invoke<DesktopPreferences>('save_desktop_preferences', { prefs });
}

export async function setDesktopDndMode(mode: DndMode): Promise<DesktopPreferences> {
  const untilEpochMs = computeDndUntilEpochMs(mode);
  if (!isWindowsDesktopRuntime()) {
    return { ...DEFAULT_DESKTOP_PREFERENCES, dndMode: mode, dndUntilEpochMs: untilEpochMs };
  }
  return invoke<DesktopPreferences>('set_dnd_mode', { mode, untilEpochMs });
}

export async function getAutostartEnabled(): Promise<boolean> {
  if (!isWindowsDesktopRuntime()) return false;
  try {
    return await invoke<boolean>('get_autostart_enabled');
  } catch {
    return false;
  }
}

export async function setAutostartEnabled(enabled: boolean): Promise<boolean> {
  if (!isWindowsDesktopRuntime()) return false;
  return invoke<boolean>('set_autostart_enabled', { enabled });
}

export async function updateGlobalShortcut(shortcut: string): Promise<DesktopPreferences> {
  if (!isWindowsDesktopRuntime()) {
    return { ...DEFAULT_DESKTOP_PREFERENCES, globalShortcut: shortcut };
  }
  return invoke<DesktopPreferences>('update_global_shortcut', { shortcut });
}

export async function consumePendingNativeDeepLinks(): Promise<string[]> {
  if (!isWindowsDesktopRuntime()) return [];
  try {
    return await invoke<string[]>('consume_pending_deep_links');
  } catch {
    return [];
  }
}

export async function syncUnreadTaskbarBadge(count: number): Promise<void> {
  if (!isWindowsDesktopRuntime()) return;
  const safeCount = Math.max(0, Math.min(9999, Math.floor(count)));
  try {
    await invoke('set_unread_badge', { count: safeCount });
  } catch {
    // 忽略旧壳不支持
  }
}

export async function dispatchDesktopNotification(
  payload: DesktopNotificationPayload,
): Promise<DesktopNotificationResult> {
  if (!isWindowsDesktopRuntime()) {
    return { dispatched: false, reason: 'not_desktop' };
  }
  const safeRoute = payload.route && isAllowedDeepLinkPath(payload.route) ? payload.route : undefined;
  return invoke<DesktopNotificationResult>('send_desktop_notification', {
    request: {
      title: payload.title.trim().slice(0, 80),
      body: sanitizeDesktopNotificationBody(payload.body),
      route: safeRoute ?? null,
      category: payload.category ?? 'APPROVAL',
      urgent: Boolean(payload.urgent),
      force: Boolean(payload.force),
    },
  });
}

export async function getSystemNotificationStatus(): Promise<SystemNotificationStatus | null> {
  if (!isWindowsDesktopRuntime()) return null;
  try {
    return await invoke<SystemNotificationStatus>('get_system_notification_status');
  } catch {
    return null;
  }
}

export async function openWindowsNotificationSettings(): Promise<void> {
  if (!isWindowsDesktopRuntime()) return;
  await invoke('open_windows_notification_settings');
}

export async function getDesktopRuntimeInfo(): Promise<DesktopRuntimeInfo | null> {
  if (!isWindowsDesktopRuntime()) return null;
  try {
    return await invoke<DesktopRuntimeInfo>('get_desktop_runtime_info');
  } catch {
    return null;
  }
}

export async function downloadAndVerifyDesktopUpdate(params: {
  downloadUrl: string;
  expectedSha256: string;
  installerType: string;
  versionName: string;
  updaterSignature?: string | null;
}): Promise<VerifiedUpdatePackage> {
  return invoke<VerifiedUpdatePackage>('download_and_verify_update', {
    request: {
      downloadUrl: params.downloadUrl,
      expectedSha256: params.expectedSha256,
      installerType: params.installerType,
      versionName: params.versionName,
      updaterSignature: params.updaterSignature ?? null,
    },
  });
}

export async function installVerifiedDesktopUpdate(params: {
  filePath: string;
  expectedSha256: string;
  installerType: string;
}): Promise<void> {
  await invoke('install_verified_update', params);
}

export function resolveDesktopDownloadUrl(
  apiBaseUrl: string,
  release: {
    releaseId: number;
    downloadFileId?: number | null;
    downloadUrl?: string;
    resolvedDownloadPath?: string;
  },
): string {
  const normalizedBase = normalizeServerBaseUrl(apiBaseUrl);
  const joinPath = (base: string, rel: string) => `${base}${rel.startsWith('/') ? rel : `/${rel}`}`;

  if (release.resolvedDownloadPath) {
    if (/^https?:\/\//i.test(release.resolvedDownloadPath)) {
      return release.resolvedDownloadPath;
    }
    return joinPath(normalizedBase, release.resolvedDownloadPath);
  }
  if (release.downloadFileId) {
    return joinPath(normalizedBase, `/auth/desktop/release/${release.releaseId}/download`);
  }
  return release.downloadUrl?.trim() || '';
}
