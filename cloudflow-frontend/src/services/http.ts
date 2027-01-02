import axios, { AxiosError, AxiosResponse } from 'axios';
import { toast } from '@/components/ui/toast';
import { API_TIMEOUT, API_SUCCESS_CODE, API_ERROR_CODES } from '@/constants/api';
import { handleApiError, ApiErrorResponse } from '@/utils/errorHandler';
import { clearAuthSession } from '@/utils/sessionCleanup';
import { getAuthSessionVersion, getAuthToken, getCurrentUserSnapshot } from '@/utils/authStorage';
import { navigateTo } from '@/utils/navigation';
import { isTauriRuntime, loadDesktopRuntimeConfig } from '@/services/desktopConfig';
import { desktopAxiosAdapter } from '@/services/desktop/desktopHttpAdapter';
import { attachTraceId, createTraceId, getRequestTraceContext, rememberRequestTrace, validTraceId } from '@/utils/trace';
import type { RequestTraceContext } from '@/utils/trace';
import { getFormFieldErrors } from '@/utils/formFieldErrors';

const appBasePath = import.meta.env.BASE_URL === '/'
  ? ''
  : import.meta.env.BASE_URL.replace(/\/$/, '');

const CSRF_COOKIE_NAME = 'XSRF-TOKEN';
const CSRF_HEADER_NAME = 'X-CSRF-Token';
const UNSAFE_METHODS = new Set(['post', 'put', 'patch', 'delete']);

export interface RuleWarningVO {
  ruleCode?: string;
  ruleName?: string;
  message: string;
  severity?: 'INFO' | 'WARN' | 'BLOCK' | string;
}

export interface ApiResponse<T = unknown> {
  code: number;
  msg: string;
  data: T;
  traceId?: string;
  warnings?: RuleWarningVO[];
}

function hasStructuredErrorPayload(data: unknown): data is ApiErrorResponse {
  if (!data || typeof data !== 'object') {
    return false;
  }
  const record = data as Record<string, unknown>;
  return typeof record.code === 'string'
    || typeof record.message === 'string'
    || Array.isArray(record.errors);
}

function getResponseErrorMessage(data: unknown, fallback = '网络请求失败') {
  if (data && typeof data === 'object') {
    const record = data as Record<string, unknown>;
    const message = record.message ?? record.msg ?? record.error;
    if (typeof message === 'string' && message.trim()) {
      return message.trim();
    }
  }
  return fallback;
}

function isForcePasswordChangeUser() {
  const user = getCurrentUserSnapshot();
  return Boolean(user?.forcePasswordChange);
}

function getCookieValue(name: string) {
  if (typeof document === 'undefined' || !document.cookie) {
    return '';
  }

  const encodedName = `${encodeURIComponent(name)}=`;
  const cookies = document.cookie.split(';');
  for (const item of cookies) {
    const cookie = item.trim();
    if (cookie.startsWith(encodedName)) {
      return decodeURIComponent(cookie.slice(encodedName.length));
    }
  }
  return '';
}

function isUnsafeMethod(method?: string) {
  return UNSAFE_METHODS.has((method || 'get').toLowerCase());
}

declare module 'axios' {
  export interface AxiosRequestConfig {
    silent?: boolean;
    authSessionVersion?: number;
    requestTraceContext?: RequestTraceContext;
    trackRequestTrace?: boolean;
  }
  export interface AxiosInstance {
    get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>;
    post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>;
    put<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>;
    delete<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>;
    patch<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>;
  }
}

function tryGetDownloadFileName(contentDisposition?: string) {
  if (!contentDisposition) {
    return '';
  }

  const utf8Match = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i);
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1]);
    } catch {
      return utf8Match[1];
    }
  }

  const normalMatch = contentDisposition.match(/filename="?([^\";]+)"?/i);
  return normalMatch?.[1] ?? '';
}

async function normalizeBinaryError(response: AxiosResponse<Blob | ArrayBuffer>) {
  const data = response.data;
  const blob = data instanceof Blob ? data : new Blob([data]);
  const fileName = tryGetDownloadFileName(response.headers?.['content-disposition']);
  const isJsonFile = fileName.toLowerCase().endsWith('.json');

  if (isJsonFile) {
    return null;
  }

  const headBuffer = await blob.slice(0, 16).arrayBuffer();
  const headBytes = new Uint8Array(headBuffer);
  const isZipPayload = headBytes.length >= 2 && headBytes[0] === 0x50 && headBytes[1] === 0x4b;
  if (isZipPayload) {
    return null;
  }

  const headText = new TextDecoder('utf-8').decode(headBytes).trim();
  const contentType = String(response.headers?.['content-type'] || blob.type || '').toLowerCase();
  const looksLikeJson = contentType.includes('json') || headText.startsWith('{') || headText.startsWith('[');
  if (!looksLikeJson) {
    return null;
  }

  try {
    const text = (await blob.text()).trim();
    const parsed = JSON.parse(text);
    if (parsed && typeof parsed === 'object' && 'code' in parsed) {
      return new Error((parsed as { msg?: string }).msg || '下载失败');
    }
  } catch {
    return null;
  }

  return null;
}

function normalizeBinaryResponse(response: AxiosResponse<Blob | ArrayBuffer>) {
  const data = response.data;
  const contentType = String(response.headers?.['content-type'] || '');
  const blob = data instanceof Blob
    ? data
    : new Blob([data], { type: contentType || 'application/octet-stream' });
  const fileName = tryGetDownloadFileName(response.headers?.['content-disposition']);

  if (!fileName || typeof File === 'undefined') {
    return blob;
  }

  return new File([blob], fileName, {
    type: blob.type || contentType || 'application/octet-stream',
    lastModified: Date.now(),
  });
}

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: API_TIMEOUT,
  withCredentials: true,
  adapter: isTauriRuntime() ? desktopAxiosAdapter : undefined,
  headers: {
    'Content-Type': 'application/json',
  },
});

let isOnline = navigator.onLine;
let redirectingSessionVersion: number | null = null;
window.addEventListener('online', () => { isOnline = true; });
window.addEventListener('offline', () => { isOnline = false; });

function redirectToLoginWhenUnauthorized(options: { silent?: boolean; authSessionVersion?: number } = {}) {
  const currentVersion = getAuthSessionVersion();
  if (options.authSessionVersion !== currentVersion) {
    return;
  }
  if (redirectingSessionVersion === currentVersion) {
    return;
  }
  redirectingSessionVersion = currentVersion;

  if (options.silent) {
    clearAuthSession();
    window.dispatchEvent(new Event('cloudflow:auth-expired'));
    setTimeout(() => {
      if (redirectingSessionVersion === currentVersion) redirectingSessionVersion = null;
    }, 1500);
    return;
  }

  if (isForcePasswordChangeUser()) {
    redirectingSessionVersion = null;
    return;
  }

  toast.error('登录已过期，请重新登录');
  clearAuthSession();
  window.dispatchEvent(new Event('cloudflow:auth-expired'));

  const loginPath = `${appBasePath}/login`;
  if (window.location.pathname !== loginPath) {
    navigateTo(loginPath, { replace: true });
  }

  setTimeout(() => {
    if (redirectingSessionVersion === currentVersion) redirectingSessionVersion = null;
  }, 1500);
}

request.interceptors.request.use(
  async (config) => {
    const sessionVersion = getAuthSessionVersion();
    const traceId = validTraceId(config.headers['X-Trace-Id']) ?? createTraceId();
    config.headers['X-Trace-Id'] = traceId;
    const runtimeConfig = await loadDesktopRuntimeConfig();
    if (sessionVersion !== getAuthSessionVersion()) throw new axios.CanceledError('登录身份已变化，请重新操作');
    const tauriRuntime = isTauriRuntime();
    config.baseURL = runtimeConfig.apiBaseUrl;
    if (tauriRuntime) {
      config.withCredentials = false;
    }

    const isSilent = config.silent;
    if (!isOnline) {
      if (!isSilent) {
        toast.error('网络连接已断开，请检查网络设置');
      }
      return Promise.reject(attachTraceId(new Error('网络连接已断开'), traceId));
    }

    const token = getAuthToken();
    config.authSessionVersion = sessionVersion;
    config.requestTraceContext = getRequestTraceContext();
    if (token) {
      config.headers['Authorization'] = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
    }

    if (!tauriRuntime && isUnsafeMethod(config.method)) {
      const csrfToken = getCookieValue(CSRF_COOKIE_NAME);
      if (csrfToken) {
        config.headers[CSRF_HEADER_NAME] = csrfToken;
      }
    }

    const user = getCurrentUserSnapshot();
    if (user?.tenantId != null) {
      config.headers['X-Tenant-Id'] = String(user.tenantId);
    }

    return config;
  },
  (error) => Promise.reject(error),
);

request.interceptors.response.use(
  async (response: AxiosResponse<unknown>) => {
    const traceId = validTraceId(response.headers['x-trace-id']) ?? validTraceId(response.config.headers['X-Trace-Id']);
    if (response.config.trackRequestTrace !== false) rememberRequestTrace(traceId, response.config.requestTraceContext);
    if (response.config?.responseType === 'blob' || response.config?.responseType === 'arraybuffer') {
      const binaryError = await normalizeBinaryError(response as AxiosResponse<Blob | ArrayBuffer>);
      if (binaryError) {
        return Promise.reject(attachTraceId(binaryError, traceId));
      }
      return normalizeBinaryResponse(response as AxiosResponse<Blob | ArrayBuffer>) as unknown as AxiosResponse<unknown>;
    }

    const rawData = response.data;
    const isSilent = response.config?.silent;
    if (!rawData || typeof rawData !== 'object' || !('code' in rawData)) {
      return rawData as AxiosResponse<unknown>;
    }
    const res = rawData as ApiResponse<unknown>;
    if (res.code !== API_SUCCESS_CODE) {
      if (res.code === API_ERROR_CODES.UNAUTHORIZED) {
        redirectToLoginWhenUnauthorized({ silent: isSilent, authSessionVersion: response.config.authSessionVersion });
        return Promise.reject(attachTraceId(new Error(res.msg || '登录已过期，请重新登录'), traceId));
      }
      if (res.code === 503) {
        console.warn('[API] 服务暂时不可用');
        return Promise.reject(attachTraceId(new Error(res.msg || '服务暂时不可用'), traceId));
      }
      if (res.code === 403) {
        if (!isSilent) {
          toast.error(res.msg || '您没有权限执行此操作', {
            duration: 4000,
            description: '如需访问此功能，请联系系统管理员',
          });
        }
        return Promise.reject(attachTraceId(new Error(res.msg || '权限不足'), traceId));
      }
      if (!isSilent) {
        toast.error(res.msg || '操作失败');
      }
      return Promise.reject(attachTraceId(new Error(res.msg || '错误'), traceId));
    }
    if (!isSilent && Array.isArray(res.warnings) && res.warnings.length > 0) {
      for (const warning of res.warnings) {
        const message = typeof warning?.message === 'string' ? warning.message.trim() : '';
        if (message) {
          toast.warning(message, { duration: 10000 });
        }
      }
    } else if (!isSilent && (response.headers['x-crm-rule-warning'] === 'true' || response.headers['x-oa-rule-warning'] === 'true') && typeof res.msg === 'string') {
      toast.warning(res.msg, { duration: 10000 });
    }
    return res.data as AxiosResponse<unknown>;
  },
  (error: AxiosError<ApiResponse | ApiErrorResponse>) => {
    if (axios.isCancel(error)) return Promise.reject(error);
    const traceId = validTraceId(error.response?.headers['x-trace-id']) ?? validTraceId(error.config?.headers['X-Trace-Id']);
    if (error.config?.trackRequestTrace !== false) rememberRequestTrace(traceId, error.config?.requestTraceContext);
    attachTraceId(error, traceId);
    const isSilent = error.config?.silent;

    if (error.code === 'ECONNABORTED' || error.message.includes('timeout')) {
      if (!isSilent) {
        toast.error('请求超时，请稍后重试');
      }
      return Promise.reject(attachTraceId(new Error('请求超时'), traceId));
    }

    if (error.message === 'Network Error' || !isOnline) {
      if (!isSilent) {
        toast.error('网络连接失败，请检查网络设置');
      }
      return Promise.reject(attachTraceId(new Error('网络连接失败'), traceId));
    }

    if (error.response && error.response.status === 401) {
      redirectToLoginWhenUnauthorized({ silent: isSilent, authSessionVersion: error.config?.authSessionVersion });
    } else if (error.response && error.response.status === 503) {
      console.warn('[API] 服务暂时不可用');
    } else if (error.response) {
      const responseData = error.response.data;
      if (hasStructuredErrorPayload(responseData)) {
        handleApiError(error as AxiosError<ApiErrorResponse>, { silent: isSilent });
        const msg = getResponseErrorMessage(responseData, error.message || '网络请求失败');
        return Promise.reject(attachTraceId(Object.assign(new Error(msg), {
          status: error.response.status,
          code: responseData.code,
          fieldErrors: getFormFieldErrors(responseData),
        }), traceId));
      }
      const msg = getResponseErrorMessage(responseData, error.message || '网络请求失败');
      if (!isSilent) {
        toast.error(msg);
      }
      return Promise.reject(attachTraceId(Object.assign(new Error(msg), { status: error.response.status }), traceId));
    } else {
      if (!isSilent) {
        toast.error('请求失败，请稍后重试');
      }
    }

    return Promise.reject(error);
  },
);

export { request as http };
export default request;
