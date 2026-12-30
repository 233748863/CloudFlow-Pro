import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface MyMessageVO {
  recordId: number;
  title: string;
  content?: string;
  messageCategory?: string;
  bizType?: string;
  bizId?: string;
  linkUrl?: string;
  readFlag: number;
  readTime?: string;
  sendTime?: string;
  createTime?: string;
  senderName?: string;
}

export interface MessageInboxSummaryVO {
  totalUnread: number;
  unreadByCategory: Record<string, number>;
  recentMessages: MyMessageVO[];
}

export interface MessageSubscribeVO {
  bizModule: string;
  messageCategory: string;
  channelType: string;
  enabledFlag: number;
  dndStart?: string;
  dndEnd?: string;
}

export interface SysMessageChannelVO {
  channelId: number;
  channelType: string;
  channelCode: string;
  channelName: string;
  provider?: string;
  signature?: string;
  apiKey?: string;
  apiSecret?: string;
  endpoint?: string;
  callbackUrl?: string;
  smtpHost?: string;
  smtpPort?: number;
  smtpSslFlag?: number;
  smtpUsername?: string;
  fromAddress?: string;
  fromName?: string;
  priority?: number;
  rateLimitMinute?: number;
  dailyLimit?: number;
  retryCount?: number;
  implementedFlag?: number;
  status: string;
  remark?: string;
}

export interface SysMessageTemplateVO {
  templateId: number;
  templateCode: string;
  templateName: string;
  bizModule?: string;
  channelType: string;
  messageCategory: string;
  titleTemplate: string;
  contentTemplate: string;
  linkUrlTemplate?: string;
  paramsDeclare?: string;
  forceSendFlag?: number;
  dedupeWindowSec?: number;
  status: string;
  version?: number;
  remark?: string;
  createTime?: string;
}

export interface SysMessageRecordVO {
  recordId: number;
  deliveryId?: number;
  traceId?: string;
  templateCode?: string;
  channelType: string;
  receiverName?: string;
  receiverAddrMask?: string;
  title: string;
  content?: string;
  messageCategory?: string;
  sendStatus: string;
  skipReason?: string;
  retryCount?: number;
  errorMsg?: string;
  sendTime?: string;
  readFlag?: number;
  createTime?: string;
}

export interface MessageStatisticsVO {
  totalCount: number;
  successCount: number;
  failedCount: number;
  pendingCount: number;
  skippedCount: number;
  successRate?: number;
}

export interface MessageRecordWorkspaceVO {
  page: PageResult<SysMessageRecordVO>;
  statistics: MessageStatisticsVO;
}

export function getInboxSummary(limit = 10): Promise<MessageInboxSummaryVO> {
  return request.get<MessageInboxSummaryVO>('/auth/system/messages/inbox/summary', {
    params: { limit },
    silent: true,
  });
}

export function getInboxPage(
  params: PageQueryParams & { category?: string; readFlag?: number; keyword?: string },
): Promise<PageResult<MyMessageVO>> {
  return request.get<PageResult<MyMessageVO>>('/auth/system/messages/inbox', { params });
}

export function getInboxDetail(recordId: number): Promise<MyMessageVO> {
  return request.get<MyMessageVO>(`/auth/system/messages/inbox/${recordId}`);
}

export function markInboxRead(payload: { recordIds?: number[]; all?: boolean }): Promise<void> {
  return request.put<void>('/auth/system/messages/inbox/read', payload);
}

export function getMySubscribePreferences(): Promise<MessageSubscribeVO[]> {
  return request.get<MessageSubscribeVO[]>('/auth/system/message/subscribe/mine');
}

export function saveMySubscribePreferences(list: MessageSubscribeVO[]): Promise<void> {
  return request.put<void>('/auth/system/message/subscribe/mine', list);
}

export function getMessageChannelPage(params: PageQueryParams & { channelType?: string; status?: string }): Promise<PageResult<SysMessageChannelVO>> {
  return request.get<PageResult<SysMessageChannelVO>>('/auth/system/messages/channels', { params });
}

export function saveMessageChannel(payload: Record<string, unknown>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/messages/channels', payload)
    : request.post<void>('/auth/system/messages/channels', payload);
}

export function deleteMessageChannels(channelIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/messages/channels/${channelIds.join(',')}`);
}

export function testMessageChannel(
  channelId: number,
  target?: string,
  content?: string,
): Promise<{ success: boolean; message?: string }> {
  return request.post<{ success: boolean; message?: string }>(`/auth/system/messages/channels/${channelId}/test`, {
    target,
    content,
  });
}

export function getMessageTemplatePage(params: PageQueryParams & { keyword?: string; channelType?: string; status?: string }): Promise<PageResult<SysMessageTemplateVO>> {
  return request.get<PageResult<SysMessageTemplateVO>>('/auth/system/messages/templates', { params });
}

export function saveMessageTemplate(payload: Record<string, unknown>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/messages/templates', payload)
    : request.post<void>('/auth/system/messages/templates', payload);
}

export function deleteMessageTemplates(ids: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/messages/templates/${ids.join(',')}`);
}

export interface MessageTemplatePreviewVO {
  title?: string;
  content?: string;
  linkUrl?: string;
  renderedTitle?: string;
  renderedContent?: string;
}

export function previewMessageTemplate(payload: {
  templateCode: string;
  channelType: string;
  params?: Record<string, unknown>;
}): Promise<MessageTemplatePreviewVO> {
  return request.post<MessageTemplatePreviewVO>('/auth/system/messages/templates/preview', payload);
}

export function getMessageRecordWorkspace(
  params: PageQueryParams & { channelType?: string; sendStatus?: string; keyword?: string },
): Promise<MessageRecordWorkspaceVO> {
  return request.get<MessageRecordWorkspaceVO>('/auth/system/messages/records/workspace', { params });
}

export function resendMessageRecords(recordIds: number[]): Promise<{ total: number; successCount: number }> {
  return request.post<{ total: number; successCount: number }>(`/auth/system/messages/records/${recordIds.join(',')}/resend`);
}
