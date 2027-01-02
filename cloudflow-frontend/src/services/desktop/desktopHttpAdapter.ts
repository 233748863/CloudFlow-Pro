import { invoke } from '@tauri-apps/api/core';
import axios, { AxiosError, AxiosHeaders, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios';

interface NativeProxyHttpRequest {
  method: string;
  url: string;
  headers?: Record<string, string>;
  bodyBase64?: string;
  timeoutMs?: number;
  allowBootstrapProbe?: boolean;
}

export interface NativeProxyHttpResponse {
  status: number;
  statusText: string;
  headers: Record<string, string>;
  bodyBase64: string;
}

function bytesToBase64(bytes: Uint8Array): string {
  if (bytes.byteLength === 0) return '';
  const chunkSize = 0x8000;
  const parts: string[] = [];
  for (let offset = 0; offset < bytes.byteLength; offset += chunkSize) {
    const slice = bytes.subarray(offset, Math.min(offset + chunkSize, bytes.byteLength));
    parts.push(String.fromCharCode(...slice));
  }
  return btoa(parts.join(''));
}

function base64ToBytes(b64: string): Uint8Array {
  if (!b64) return new Uint8Array(0);
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeUtf8(bytes: Uint8Array): string {
  if (bytes.byteLength === 0) return '';
  return new TextDecoder('utf-8').decode(bytes);
}

function encodeUtf8(text: string): Uint8Array {
  return new TextEncoder().encode(text);
}

function buildTargetUrl(config: InternalAxiosRequestConfig): string {
  const rawUrl = config.url || '';
  let fullUrl: string;
  if (/^https?:\/\//i.test(rawUrl)) {
    fullUrl = rawUrl;
  } else {
    const base = (config.baseURL || '').replace(/\/+$/, '');
    const path = rawUrl.startsWith('/') ? rawUrl : `/${rawUrl}`;
    fullUrl = `${base}${path}`;
  }

  const params = config.params;
  if (!params) return fullUrl;

  const urlObj = new URL(fullUrl);
  if (params instanceof URLSearchParams) {
    params.forEach((value, key) => urlObj.searchParams.append(key, value));
    return urlObj.toString();
  }
  if (typeof params === 'object') {
    for (const [key, val] of Object.entries(params as Record<string, unknown>)) {
      if (val === undefined || val === null) continue;
      if (Array.isArray(val)) {
        for (const item of val) {
          if (item !== undefined && item !== null) {
            urlObj.searchParams.append(key, String(item));
          }
        }
      } else {
        urlObj.searchParams.append(key, String(val));
      }
    }
  }
  return urlObj.toString();
}

function extractPlainHeaders(config: InternalAxiosRequestConfig): Record<string, string> {
  const out: Record<string, string> = {};
  if (!config.headers) return out;
  const raw =
    config.headers instanceof AxiosHeaders
      ? config.headers.toJSON()
      : (config.headers as Record<string, unknown>);
  for (const [key, value] of Object.entries(raw)) {
    if (value === undefined || value === null || typeof value === 'object') continue;
    out[key] = String(value);
  }
  return out;
}

async function serializeRequestBody(
  data: unknown,
  headers: Record<string, string>,
): Promise<string | undefined> {
  if (data === undefined || data === null) return undefined;

  if (typeof FormData !== 'undefined' && data instanceof FormData) {
    // 利用 WebView2 原生 Response 自动生成标准 multipart/form-data 字节流与 boundary
    const encoded = new Response(data);
    const contentType = encoded.headers.get('content-type');
    // 移除调用方可能手写的不带 boundary 的 Content-Type
    for (const key of Object.keys(headers)) {
      if (key.toLowerCase() === 'content-type') {
        delete headers[key];
      }
    }
    if (contentType) {
      headers['Content-Type'] = contentType;
    }
    const buf = await encoded.arrayBuffer();
    return bytesToBase64(new Uint8Array(buf));
  }

  if (typeof Blob !== 'undefined' && data instanceof Blob) {
    const buf = await data.arrayBuffer();
    return bytesToBase64(new Uint8Array(buf));
  }

  if (data instanceof ArrayBuffer) {
    return bytesToBase64(new Uint8Array(data));
  }

  if (ArrayBuffer.isView(data)) {
    return bytesToBase64(new Uint8Array(data.buffer, data.byteOffset, data.byteLength));
  }

  if (data instanceof URLSearchParams) {
    const hasCt = Object.keys(headers).some((k) => k.toLowerCase() === 'content-type');
    if (!hasCt) {
      headers['Content-Type'] = 'application/x-www-form-urlencoded;charset=UTF-8';
    }
    return bytesToBase64(encodeUtf8(data.toString()));
  }

  if (typeof data === 'string') {
    return bytesToBase64(encodeUtf8(data));
  }

  const hasCt = Object.keys(headers).some((k) => k.toLowerCase() === 'content-type');
  if (!hasCt) {
    headers['Content-Type'] = 'application/json;charset=UTF-8';
  }
  return bytesToBase64(encodeUtf8(JSON.stringify(data)));
}

/**
 * 直接调用 Rust 受控同服 HTTP 代理（免受 WebView2 CORS 限制，支持任意私有化网关）。
 */
export async function desktopProxyFetch(params: {
  method?: string;
  url: string;
  headers?: Record<string, string>;
  timeoutMs?: number;
  allowBootstrapProbe?: boolean;
}): Promise<{
  ok: boolean;
  status: number;
  statusText: string;
  headers: Record<string, string>;
  text: string;
}> {
  const res = await invoke<NativeProxyHttpResponse>('proxy_http_request', {
    request: {
      method: (params.method || 'GET').toUpperCase(),
      url: params.url,
      headers: params.headers,
      timeoutMs: params.timeoutMs,
      allowBootstrapProbe: params.allowBootstrapProbe,
    } satisfies NativeProxyHttpRequest,
  });
  const bytes = base64ToBytes(res.bodyBase64);
  return {
    ok: res.status >= 200 && res.status < 300,
    status: res.status,
    statusText: res.statusText,
    headers: res.headers,
    text: decodeUtf8(bytes),
  };
}

/**
 * Axios 桌面端专用 Adapter：将发往当前私有化服务器的请求交由 Rust 传输层执行，
 * 绕开 WebView2 Origin: http://tauri.localhost 触发的私有化网关 CORS 403 问题。
 */
export async function desktopAxiosAdapter(
  config: InternalAxiosRequestConfig,
): Promise<AxiosResponse> {
  if (config.signal?.aborted) {
    throw new axios.CanceledError('请求已取消', undefined, config);
  }

  const url = buildTargetUrl(config);
  const method = (config.method || 'get').toUpperCase();
  const headers = extractPlainHeaders(config);
  const bodyBase64 = await serializeRequestBody(config.data, headers);

  let nativeRes: NativeProxyHttpResponse;
  try {
    nativeRes = await invoke<NativeProxyHttpResponse>('proxy_http_request', {
      request: {
        method,
        url,
        headers,
        bodyBase64,
        timeoutMs: typeof config.timeout === 'number' && config.timeout > 0 ? config.timeout : undefined,
      } satisfies NativeProxyHttpRequest,
    });
  } catch (err) {
    const message = typeof err === 'string' ? err : err instanceof Error ? err.message : '无法连接目标服务器';
    throw new AxiosError(message, AxiosError.ERR_NETWORK, config);
  }

  if (config.signal?.aborted) {
    throw new axios.CanceledError('请求已取消', undefined, config);
  }

  const respBytes = base64ToBytes(nativeRes.bodyBase64);
  const contentType = (nativeRes.headers['content-type'] || '').toLowerCase();
  let parsedData: unknown;

  if (config.responseType === 'arraybuffer') {
    parsedData = respBytes.buffer.slice(respBytes.byteOffset, respBytes.byteOffset + respBytes.byteLength);
  } else if (config.responseType === 'blob') {
    const arrayBuffer = respBytes.buffer.slice(
      respBytes.byteOffset,
      respBytes.byteOffset + respBytes.byteLength,
    ) as ArrayBuffer;
    parsedData = new Blob([arrayBuffer], {
      type: nativeRes.headers['content-type'] || 'application/octet-stream',
    });
  } else {
    const text = decodeUtf8(respBytes);
    if (config.responseType === 'text') {
      parsedData = text;
    } else if (text && (contentType.includes('json') || text.trim().startsWith('{') || text.trim().startsWith('['))) {
      try {
        parsedData = JSON.parse(text);
      } catch {
        parsedData = text;
      }
    } else {
      parsedData = text;
    }
  }

  const response: AxiosResponse = {
    data: parsedData,
    status: nativeRes.status,
    statusText: nativeRes.statusText,
    headers: AxiosHeaders.from(nativeRes.headers),
    config,
  };

  const validateStatus = config.validateStatus ?? ((status: number) => status >= 200 && status < 300);
  if (!validateStatus(response.status)) {
    throw new AxiosError(
      `Request failed with status code ${response.status}`,
      response.status >= 500 ? AxiosError.ERR_BAD_RESPONSE : AxiosError.ERR_BAD_REQUEST,
      config,
      null,
      response,
    );
  }

  return response;
}
