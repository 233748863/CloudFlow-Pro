import request from '@/services/http';
import type { DomainEventCatalogVO } from './automation';
import type { PageQueryParams, PageResult } from './types';

export interface WebhookHeaderItem {
  key: string;
  value: string;
}

export interface WebhookEndpointVO {
  endpointId: number;
  endpointName: string;
  description?: string;
  targetUrl: string;
  subscribedEvents: string[];
  customHeaders: WebhookHeaderItem[];
  secretMasked: string;
  hasPreviousSecret: boolean;
  previousSecretExpireTime?: string | null;
  timeoutMs: number;
  maxConcurrency: number;
  consecutiveFailCount: number;
  firstFailTime?: string | null;
  status: 'ACTIVE' | 'DISABLED' | 'CIRCUIT_OPEN' | string;
  version: number;
  createBy?: string;
  createTime?: string;
  updateTime?: string;
}

export interface WebhookEndpointCreateVO {
  endpoint: WebhookEndpointVO;
  plainSecret: string;
}

export interface WebhookEndpointSavePayload {
  endpointName: string;
  description?: string;
  targetUrl: string;
  subscribedEvents: string[];
  customHeaders?: WebhookHeaderItem[];
  timeoutMs?: number;
  maxConcurrency?: number;
  version?: number;
}

export interface WebhookSecretRotatePayload {
  graceHours: number;
  reason?: string;
}

export interface WebhookSecretRotateVO {
  endpointId: number;
  plainSecret: string;
  secretMasked: string;
  graceHours: number;
  previousSecretExpireTime: string;
}

export interface WebhookTestPushPayload {
  eventType?: string;
  samplePayloadJson?: string;
}

export interface WebhookTestPushVO {
  endpointId: number;
  eventType: string;
  webhookId: string;
  timestamp: number;
  signatureHeader: string;
  success: boolean;
  httpStatus?: number | null;
  durationMs: number;
  responseSnippet?: string | null;
  errorReason?: string | null;
  payloadJson?: string | null;
  javaVerifySnippet: string;
  nodeVerifySnippet: string;
  pythonVerifySnippet: string;
}

export interface WebhookMessageVO {
  msgId: number;
  webhookUid: string;
  endpointId: number;
  endpointName: string;
  eventType: string;
  eventId: string;
  payloadJson: string;
  attemptCount: number;
  nextRetryTime?: string | null;
  status: 'PENDING' | 'DELIVERED' | 'RETRYING' | 'EXHAUSTED' | 'CIRCUIT_SKIPPED' | string;
  lastHttpStatus?: number | null;
  deliveredTime?: string | null;
  createTime: string;
}

export interface WebhookAttemptVO {
  attemptId: number;
  msgId: number;
  endpointId: number;
  attemptNo: number;
  requestHeadersJson?: string | null;
  responseStatus?: number | null;
  responseBodySnippet?: string | null;
  errorReason?: string | null;
  durationMs: number;
  replayFlag: boolean;
  attemptTime: string;
}

export interface WebhookReplayWindowPayload {
  startTime: string;
  endTime: string;
  statuses?: string[];
  limit?: number;
}

export interface WebhookReplayResultVO {
  endpointId: number;
  replayedCount: number;
  skippedCount: number;
  message: string;
}

export function getWebhookEventCatalog(module?: string): Promise<DomainEventCatalogVO[]> {
  return request.get<DomainEventCatalogVO[]>('/auth/system/webhooks/events/catalog', {
    params: module ? { module } : undefined,
  });
}

export function getWebhookEndpoints(params?: {
  keyword?: string;
  status?: string;
}): Promise<WebhookEndpointVO[]> {
  return request.get<WebhookEndpointVO[]>('/auth/system/webhooks/endpoints', { params });
}

export function createWebhookEndpoint(
  payload: WebhookEndpointSavePayload,
): Promise<WebhookEndpointCreateVO> {
  return request.post<WebhookEndpointCreateVO>('/auth/system/webhooks/endpoints', payload);
}

export function updateWebhookEndpoint(
  endpointId: number,
  payload: WebhookEndpointSavePayload,
): Promise<WebhookEndpointVO> {
  return request.put<WebhookEndpointVO>(`/auth/system/webhooks/endpoints/${endpointId}`, payload);
}

export function changeWebhookEndpointStatus(
  endpointId: number,
  status: 'ACTIVE' | 'DISABLED',
  version?: number,
): Promise<WebhookEndpointVO> {
  return request.put<WebhookEndpointVO>(`/auth/system/webhooks/endpoints/${endpointId}/status`, {
    status,
    version,
  });
}

export function deleteWebhookEndpoint(endpointId: number): Promise<void> {
  return request.delete<void>(`/auth/system/webhooks/endpoints/${endpointId}`);
}

export function rotateWebhookSecret(
  endpointId: number,
  payload: WebhookSecretRotatePayload,
): Promise<WebhookSecretRotateVO> {
  return request.post<WebhookSecretRotateVO>(
    `/auth/system/webhooks/endpoints/${endpointId}/rotate-secret`,
    payload,
  );
}

export function sendWebhookTestEvent(
  endpointId: number,
  payload?: WebhookTestPushPayload,
): Promise<WebhookTestPushVO> {
  return request.post<WebhookTestPushVO>(
    `/auth/system/webhooks/endpoints/${endpointId}/test`,
    payload ?? {},
  );
}

export function getWebhookMessages(
  params?: PageQueryParams & { endpointId?: number; eventType?: string; status?: string },
): Promise<PageResult<WebhookMessageVO>> {
  return request.get<PageResult<WebhookMessageVO>>('/auth/system/webhooks/messages', { params });
}

export function getWebhookMessageAttempts(msgId: number): Promise<WebhookAttemptVO[]> {
  return request.get<WebhookAttemptVO[]>(`/auth/system/webhooks/messages/${msgId}/attempts`);
}

export function replayWebhookMessage(msgId: number): Promise<WebhookAttemptVO> {
  return request.post<WebhookAttemptVO>(`/auth/system/webhooks/messages/${msgId}/replay`, {});
}

export function replayWebhookWindow(
  endpointId: number,
  payload: WebhookReplayWindowPayload,
): Promise<WebhookReplayResultVO> {
  return request.post<WebhookReplayResultVO>(
    `/auth/system/webhooks/endpoints/${endpointId}/replay-window`,
    payload,
  );
}
