import request from '@/services/api/request';
import type { PageResultData } from './definitions';

export interface AgentSettingItem {
  settingId: string;
  agentUserId: number;
  agentUserName?: string;
  agentMode: 'AGENT' | 'AGENT_ASSIST';
  definitionIds: string[];
  startTime: string;
  endTime: string;
  reason?: string;
  status?: string;
  effectiveStatus?: string;
  version: number;
  affectedTaskIds?: string[];
}

export interface AgentSettingPayload {
  agentUserId: number;
  agentMode: 'AGENT' | 'AGENT_ASSIST';
  definitionIds?: string[];
  startTime: string;
  endTime: string;
  reason?: string;
  version?: number;
}

export interface AgentDefinitionOption {
  definitionId: string;
  processKey: string;
  processName: string;
}

export function listMyAgentSettings(params?: {
  pageNum?: number;
  pageSize?: number;
}): Promise<PageResultData<AgentSettingItem>> {
  return request.get<PageResultData<AgentSettingItem>>('/workflow/agent-setting/mine', {
    params,
    silent: true,
  });
}

export function listAgentDefinitionOptions(params?: {
  pageNum?: number;
  pageSize?: number;
  keyword?: string;
}): Promise<PageResultData<AgentDefinitionOption>> {
  return request.get<PageResultData<AgentDefinitionOption>>(
    '/workflow/agent-setting/definitions',
    { params, silent: true },
  );
}

export function createAgentSetting(payload: AgentSettingPayload): Promise<AgentSettingItem> {
  return request.post<AgentSettingItem>('/workflow/agent-setting', payload);
}

export function updateAgentSetting(
  settingId: string,
  payload: AgentSettingPayload,
): Promise<AgentSettingItem> {
  return request.put<AgentSettingItem>(
    `/workflow/agent-setting/${encodeURIComponent(settingId)}`,
    payload,
  );
}

export function deleteAgentSetting(settingId: string, version: number): Promise<void> {
  return request.delete<void>(`/workflow/agent-setting/${encodeURIComponent(settingId)}`, {
    params: { version },
  });
}
