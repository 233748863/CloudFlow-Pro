import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export type AutoTriggerType = 'DOMAIN_EVENT' | 'SCHEDULE_CRON' | 'INBOUND_WEBHOOK';
export type AutoRuleStatus = 'DRAFT' | 'ACTIVE' | 'PAUSED';
export type AutoConditionOperator =
  | 'EQ'
  | 'NEQ'
  | 'GT'
  | 'GTE'
  | 'LT'
  | 'LTE'
  | 'IN'
  | 'CONTAINS'
  | 'CHANGED_TO';

export type AutoFlowNodeType =
  | 'CONDITION_BRANCH'
  | 'DELAY'
  | 'LOOP_COLLECTION'
  | 'SEND_NOTIFICATION'
  | 'CREATE_OA_PROJECT_OR_TASK'
  | 'CREATE_CRM_ACTIVITY_OR_ENROLL'
  | 'START_WORKFLOW_INSTANCE'
  | 'UPDATE_ENTITY_FIELD'
  | 'HTTP_REQUEST';

export interface DomainEventCatalogVO {
  eventType: string;
  module: string;
  eventName: string;
  description?: string;
  fields: string[];
  allowAutomation: boolean;
  allowWebhook: boolean;
  status: string;
}

export interface AutoConditionItem {
  field: string;
  operator: AutoConditionOperator | string;
  value?: string;
  fromValue?: string;
}

export interface AutoFlowStep {
  nodeId: string;
  nodeName: string;
  nodeType: AutoFlowNodeType | string;
  logicOperator?: 'AND' | 'OR' | string;
  conditions?: AutoConditionItem[];
  delayMinutes?: number;
  collectionField?: string;
  titleTemplate?: string;
  contentTemplate?: string;
  receiverUserIds?: number[];
  channelTypes?: string[];
  targetModule?: string;
  targetAction?: string;
  entityField?: string;
  entityValue?: string;
  targetUrl?: string;
  httpMethod?: string;
  emittedEventType?: string;
  extraConfigJson?: string;
}

export interface AutoRuleVO {
  ruleId: number;
  ruleCode: string;
  ruleName: string;
  description?: string;
  triggerType: AutoTriggerType | string;
  triggerEventType?: string | null;
  cronExpression?: string | null;
  triggerConditions?: AutoConditionItem[];
  inboundUrl?: string | null;
  inboundSecretMasked?: string | null;
  steps: AutoFlowStep[];
  maxRunsPerMinute: number;
  status: AutoRuleStatus | string;
  runCount: number;
  failCount: number;
  lastRunTime?: string | null;
  version: number;
  createBy?: string;
  createTime?: string;
  updateTime?: string;
}

export interface AutoRuleCreateVO {
  rule: AutoRuleVO;
  plainInboundSecret?: string | null;
}

export interface AutoRuleSavePayload {
  ruleCode: string;
  ruleName: string;
  description?: string;
  triggerType: AutoTriggerType | string;
  triggerEventType?: string;
  cronExpression?: string;
  triggerConditions?: AutoConditionItem[];
  steps: AutoFlowStep[];
  maxRunsPerMinute?: number;
  version?: number;
}

export interface AutoRunVO {
  runId: number;
  ruleId: number;
  ruleCode: string;
  ruleName: string;
  traceId: string;
  cascadeDepth: number;
  triggerEventId?: string | null;
  triggerEventType?: string | null;
  triggerPayloadJson?: string | null;
  status: 'RUNNING' | 'WAITING' | 'SUCCESS' | 'PARTIAL_FAILED' | 'FAILED' | 'LOOP_BLOCKED' | string;
  resumeTime?: string | null;
  errorMessage?: string | null;
  durationMs: number;
  startedTime: string;
  finishedTime?: string | null;
}

export interface AutoRunStepVO {
  stepRunId: number;
  runId: number;
  nodeId: string;
  nodeName: string;
  nodeType: string;
  stepOrder: number;
  inputSnapshotJson?: string | null;
  outputSnapshotJson?: string | null;
  status: 'SUCCESS' | 'SKIPPED' | 'FAILED' | 'WAITING' | string;
  errorMessage?: string | null;
  durationMs: number;
}

export interface AutoRunDetailVO {
  run: AutoRunVO;
  steps: AutoRunStepVO[];
}

export interface AutoRuleTestRunPayload {
  payloadJson?: string;
  traceId?: string;
  cascadeDepth?: number;
  visitedRuleIds?: number[];
}

export function getAutomationEventCatalog(params?: {
  module?: string;
  automationOnly?: boolean;
  webhookOnly?: boolean;
}): Promise<DomainEventCatalogVO[]> {
  return request.get<DomainEventCatalogVO[]>('/auth/system/automation/events/catalog', { params });
}

export function getAutomationRules(params?: {
  keyword?: string;
  triggerType?: string;
  status?: string;
}): Promise<AutoRuleVO[]> {
  return request.get<AutoRuleVO[]>('/auth/system/automation/rules', { params });
}

export function getAutomationRule(ruleId: number): Promise<AutoRuleVO> {
  return request.get<AutoRuleVO>(`/auth/system/automation/rules/${ruleId}`);
}

export function createAutomationRule(payload: AutoRuleSavePayload): Promise<AutoRuleCreateVO> {
  return request.post<AutoRuleCreateVO>('/auth/system/automation/rules', payload);
}

export function updateAutomationRule(ruleId: number, payload: AutoRuleSavePayload): Promise<AutoRuleVO> {
  return request.put<AutoRuleVO>(`/auth/system/automation/rules/${ruleId}`, payload);
}

export function updateAutomationRuleStatus(
  ruleId: number,
  status: AutoRuleStatus,
  version?: number,
): Promise<AutoRuleVO> {
  return request.put<AutoRuleVO>(`/auth/system/automation/rules/${ruleId}/status`, { status, version });
}

export function deleteAutomationRule(ruleId: number): Promise<void> {
  return request.delete<void>(`/auth/system/automation/rules/${ruleId}`);
}

export function testRunAutomationRule(
  ruleId: number,
  payload?: AutoRuleTestRunPayload,
): Promise<AutoRunDetailVO> {
  return request.post<AutoRunDetailVO>(`/auth/system/automation/rules/${ruleId}/test-run`, payload ?? {});
}

export function getAutomationRuns(
  params?: PageQueryParams & { ruleId?: number; status?: string; traceId?: string },
): Promise<PageResult<AutoRunVO>> {
  return request.get<PageResult<AutoRunVO>>('/auth/system/automation/runs', { params });
}

export function getAutomationRunDetail(runId: number): Promise<AutoRunDetailVO> {
  return request.get<AutoRunDetailVO>(`/auth/system/automation/runs/${runId}`);
}

export function replayAutomationRun(runId: number): Promise<AutoRunDetailVO> {
  return request.post<AutoRunDetailVO>(`/auth/system/automation/runs/${runId}/replay`, {});
}
