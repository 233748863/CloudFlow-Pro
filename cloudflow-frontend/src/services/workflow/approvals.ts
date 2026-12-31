import { http } from '@/services/http';
import type {
  ActionResultVO,
  AgentPreviewVO,
  AgentRuleSaveReq,
  AgentRuleVO,
  ApprovalWorkspaceVO,
  BatchActionResultVO,
  SignatureVO,
  TaskActionReq,
  TaskListQuery,
  TaskListResponseVO,
} from './types';

const BASE = '/workflow/v2/approvals';

export function listApprovalTasks(query: TaskListQuery): Promise<TaskListResponseVO> {
  return http.get<TaskListResponseVO>(`${BASE}/tasks`, { params: query, silent: true });
}

export function getApprovalWorkspace(instanceId: string, taskId?: string | null): Promise<ApprovalWorkspaceVO> {
  return http.get<ApprovalWorkspaceVO>(`${BASE}/workspace/${encodeURIComponent(instanceId)}`, {
    params: taskId ? { taskId } : undefined,
    silent: true,
  });
}

export function getApprovalWorkspaceByTask(taskId: string): Promise<ApprovalWorkspaceVO> {
  return http.get<ApprovalWorkspaceVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/workspace`, {
    silent: true,
  });
}

export function approveApprovalTask(taskId: string, payload: TaskActionReq = {}): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/approve`, payload);
}

export function completeHandlingTask(taskId: string, payload: TaskActionReq = {}): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/handle`, payload);
}

export function rejectApprovalTask(taskId: string, payload: TaskActionReq): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/reject`, payload);
}

export function transferApprovalTask(taskId: string, payload: TaskActionReq): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/transfer`, payload);
}

export function consultApprovalTask(taskId: string, payload: TaskActionReq): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/consult`, payload);
}

export function addSignApprovalTask(taskId: string, payload: TaskActionReq): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/add-sign`, payload);
}

export function removeSignApprovalTask(taskId: string, payload: TaskActionReq): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/remove-sign`, payload);
}

export function urgeApprovalTask(taskId: string, payload: TaskActionReq = {}): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/tasks/${encodeURIComponent(taskId)}/urge`, payload);
}

export function batchApproveTasks(payload: {
  taskIds: string[];
  comment?: string;
  signatureFileId?: string;
}): Promise<BatchActionResultVO> {
  return http.post<BatchActionResultVO>(`${BASE}/tasks/batch-approve`, payload);
}

export function withdrawInstance(instanceId: string, reason?: string): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/instances/${encodeURIComponent(instanceId)}/withdraw`, { reason });
}

export function terminateInstance(instanceId: string, reason?: string): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/instances/${encodeURIComponent(instanceId)}/terminate`, { reason });
}

export function pauseInstance(instanceId: string, reason?: string): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/instances/${encodeURIComponent(instanceId)}/pause`, { reason });
}

export function resumeInstance(instanceId: string, reason?: string): Promise<ActionResultVO> {
  return http.post<ActionResultVO>(`${BASE}/instances/${encodeURIComponent(instanceId)}/resume`, { reason });
}

export function addInstanceComment(
  instanceId: string,
  content: string,
  mentionUserIds?: number[],
): Promise<void> {
  return http.post<void>(`${BASE}/instances/${encodeURIComponent(instanceId)}/comments`, {
    content,
    mentionUserIds,
  });
}

export function markCopiesRead(payload: { copyIds?: number[]; markAll?: boolean }): Promise<void> {
  return http.post<void>(`${BASE}/copies/read`, payload);
}

export function getMySignature(): Promise<SignatureVO | null> {
  return http.get<SignatureVO | null>(`${BASE}/signatures/mine`, { silent: true });
}

export function saveMySignature(payload: { fileId?: string; dataUrl?: string }): Promise<SignatureVO> {
  return http.post<SignatureVO>(`${BASE}/signatures/mine`, payload);
}

export function listAgentRules(): Promise<AgentRuleVO[]> {
  return http.get<AgentRuleVO[]>(`${BASE}/agent-rules`, { silent: true });
}

export function previewAgentRule(payload: AgentRuleSaveReq): Promise<AgentPreviewVO> {
  return http.post<AgentPreviewVO>(`${BASE}/agent-rules/preview`, payload, { silent: true });
}

export function createAgentRule(payload: AgentRuleSaveReq): Promise<AgentRuleVO> {
  return http.post<AgentRuleVO>(`${BASE}/agent-rules`, payload);
}

export function updateAgentRule(ruleId: string, payload: AgentRuleSaveReq): Promise<AgentRuleVO> {
  return http.put<AgentRuleVO>(`${BASE}/agent-rules/${encodeURIComponent(ruleId)}`, payload);
}

export function deleteAgentRule(ruleId: string): Promise<void> {
  return http.delete<void>(`${BASE}/agent-rules/${encodeURIComponent(ruleId)}`);
}
