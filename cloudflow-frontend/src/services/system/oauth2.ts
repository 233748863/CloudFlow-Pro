import request from '@/services/http';
import { getErrorMessage } from '@/utils/errorMessage';

export interface OauthScope {
  code: string;
  title: string;
  description: string;
  resource: string;
  authority: string;
}

export interface OauthAuthorization {
  clientName: string;
  description?: string | null;
  scopes: OauthScope[];
  requestToken: string | null;
  expiresTime: string;
  redirectUrl: string | null;
  automatic: boolean;
}

export const beginOauthAuthorization = (query: string, signal?: AbortSignal) =>
  request.get<OauthAuthorization>(`/oauth2/authorize${query}`, { signal, silent: true });

export const confirmOauthAuthorization = (requestToken: string, approve: boolean, scopes: string[]) =>
  request.post<OauthAuthorization>('/oauth2/authorize', { requestToken, approve, scopes }, { silent: true });

export function oauthError(failure: unknown, fallback: string): string {
  if (
    failure
    && typeof failure === 'object'
    && 'response' in failure
    && failure.response
    && typeof failure.response === 'object'
    && 'data' in failure.response
    && failure.response.data
    && typeof failure.response.data === 'object'
    && 'error_description' in failure.response.data
    && typeof failure.response.data.error_description === 'string'
  ) {
    return failure.response.data.error_description;
  }
  return getErrorMessage(failure, fallback);
}

export function oauthReturnUrl(value: string, registered: string | null): string {
  if (!registered || !value.startsWith(`${registered}${registered.includes('?') ? '&' : '?'}`)) {
    throw new Error('应用返回地址核验失败，请重新发起授权');
  }
  const target = new URL(value);
  const allowed = new URL(registered);
  if (
    target.username
    || target.password
    || target.hash
    || target.origin !== allowed.origin
    || target.pathname !== allowed.pathname
    || !(
      target.protocol === 'https:'
      || (target.protocol === 'http:' && ['127.0.0.1', 'localhost', '[::1]'].includes(target.hostname))
    )
  ) {
    throw new Error('应用返回地址核验失败，请重新发起授权');
  }
  return value;
}
