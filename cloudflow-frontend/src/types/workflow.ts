/**
 * 工作流相关类型定义
 * 完整的 TypeScript 类型定义，避免使用 any
 */

import { 
  WorkflowDefinition, 
  FormDefinition, 
  Task, 
  TaskStatus,
  Role 
} from '../types';
import type { FieldPermission, WorkflowTaskType } from './workflowSemantic';

// ==================== API 响应类型 ====================

/**
 * 分页结果
 */
export interface PageResult<T> {
  total: number;
  records: T[];
  rows?: T[]; // 兼容不同后端返回格式
}

/**
 * 标准 API 响应
 */
export interface ApiResponse<T = unknown> {
  code: number;
  msg: string;
  data: T;
}

// ==================== 流程实例相关类型 ====================

/**
 * 流程实例状态
 */
export enum ProcessInstanceStatus {
  DRAFT = 'DRAFT',
  RUNNING = 'RUNNING',
  PASSED = 'PASSED',
  AUTO_PASSED = 'AUTO_PASSED',
  REJECTED = 'REJECTED',
  TERMINATED = 'TERMINATED',
  INVALIDATED = 'INVALIDATED',
  CANCELLED = 'CANCELLED',
  WITHDRAWN = 'WITHDRAWN',
  TASK_BACK = 'TASK_BACK',
  PAUSED = 'PAUSED',
  RESTARTED = 'RESTARTED',
  PENDING = 'PENDING',
  FAILED = 'FAILED',
}

/**
 * 流程实例
 */
export interface ProcessInstance {
  id: string;
  workflowId: string;
  workflowName: string;
  workflowVersion: number;
  status: ProcessInstanceStatus;
  applicantId: string;
  applicantName: string;
  formId?: string;
  formDefinition?: FormDefinition;
  fieldPermissions?: FieldPermission[];
  formNodeKey?: string;
  formData?: Record<string, unknown>;
  currentNodeKey?: string;
  currentNodeName?: string;
  startTime: string;
  endTime?: string;
  variables?: Record<string, unknown>;
}

/**
 * 流程轨迹节点状态
 */
export enum TraceNodeStatus {
  PENDING = 'PENDING',
  ACTIVE = 'ACTIVE',
  COMPLETED = 'COMPLETED',
  REJECTED = 'REJECTED',
  SKIPPED = 'SKIPPED'
}

export interface ProcessTraceHistoryDetail {
  taskType?: WorkflowTaskType;
  nodeType?: string;
  completeTime?: string;
  lastUrgeTime?: string;
  urgeElapsedSeconds?: number;
  historyId: string;
  taskId: string;
  nodeKey: string;
  nodeName: string;
  operatorId: string;
  operatorName: string;
  action: string;
  onBehalfOfUserId?: string | number;
  onBehalfOfUserName?: string;
  comment?: string;
  createTime: string;
}

/**
 * 流程轨迹活动任务详情
 */
export interface ProcessTraceActiveDetail {
  taskType?: WorkflowTaskType;
  nodeType?: string;
  allowUrge?: boolean;
  taskId?: string;
  nodeKey: string;
  nodeName: string;
  assignee?: string | number;
  assigneeId?: string | number;
  assigneeName?: string;
  status?: string;
  createTime?: string;
}

/**
 * 流程轨迹
 */
export interface WorkflowGatewayRound {
  roundId: string;
  nodeKey: string;
  nodeName?: string;
  joinNodeKey: string;
  joinType: 'PARALLEL' | 'INCLUSIVE';
  arrivedCount: number;
  expectedCount: number;
  status: 'WAITING' | 'RELEASED' | 'CANCELLED';
  createTime?: string;
  releasedTime?: string;
}

export interface ProcessTrace {
  instanceId?: string;
  workflowName?: string;
  status?: ProcessInstanceStatus;
  applicantId?: string;
  applicantName?: string;
  startTime?: string;
  endTime?: string;
  logs?: ProcessLog[];
  // 后端实际返回的字段
  finished: string[];
  active: string[];
  historyDetails?: ProcessTraceHistoryDetail[];
  activeDetails?: ProcessTraceActiveDetail[];
  gatewayRounds?: WorkflowGatewayRound[];
  parallelBranches?: Array<{
    branchId?: string;
    branchName?: string;
    nodeKeys?: string[];
    status?: string;
  }>;
}

/**
 * 流程日志
 */
export interface ProcessLog {
  id: string;
  instanceId: string;
  nodeKey: string;
  nodeName: string;
  operatorId: string;
  operatorName: string;
  action: string;
  comment?: string;
  timestamp: string;
}

// ==================== 任务相关类型 ====================

/**
 * 任务详情（扩展 Task 类型）
 */
export interface TaskDetail extends Task {
  processInstance?: ProcessInstance;
  formDefinition?: FormDefinition;
  canApprove: boolean;
  canReject: boolean;
  canDelegate: boolean;
  canEdit: boolean;
}

/**
 * 任务统计
 */
export interface TasksCount {
  pending: number;
  completed: number;
  myApplications: number;
}

// ==================== 流程定义相关类型 ====================

/**
 * 流程定义列表项
 */
export interface ProcessDefinitionListItem {
  id: string;
  name: string;
  key: string;
  version: number;
  formId?: string;
  formName?: string;
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
  createTime: string;
  updateTime: string;
  // 后端实际返回的字段名（兼容）
  processKey?: string;
  processName?: string;
  definitionId?: string;
  category?: string;
}

/**
 * 流程定义详情
 */
export interface ProcessDefinitionDetail extends WorkflowDefinition {
  processName?: string;
  modelJson?: string;
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
  createTime: string;
  updateTime: string;
  creatorId: string;
  creatorName: string;
}

// ==================== 表单定义相关类型 ====================

/**
 * 表单定义列表项
 */
export interface FormDefinitionListItem {
  id: string;
  name: string;
  fieldCount: number;
  createTime: string;
  updateTime: string;
}

// ==================== API 请求参数类型 ====================

/**
 * 启动流程请求
 */
export interface ProcessStartResult {
  instanceId: string;
  processNo: string;
}

export interface StartProcessRequest {
  processDefKey: string;
  businessKey?: string;
  title?: string;
  startUserId?: string;
  startUserName?: string;
  variables?: Record<string, unknown>;
  nodeAssignees?: Record<string, Array<number | string>>;
}

/**
 * 完成任务请求
 */
export interface CompleteTaskRequest {
  taskId: string;
  action: 'APPROVE' | 'REJECT' | 'DELEGATE';
  comment?: string;
  delegateUserId?: string;
  modifiedData?: Record<string, unknown>;
  variables?: Record<string, unknown>;
}

/**
 * 保存流程定义请求
 */
export interface SaveProcessDefinitionRequest {
  definitionId?: string;
  processName: string;
  processKey: string;
  formId?: string;
  modelJson: string;
  description?: string;           // P1: 流程描述
  category?: string;              // P1: 流程分类
  tags?: string;                  // P1: 流程标签（JSON 数组字符串）
  startPermissionType?: string;   // P1: 启动权限类型 (ALL/ROLE/DEPT/USER)
  startPermissionValue?: string;  // P1: 启动权限值
  deptId?: number;                // P1: 部门ID（数据权限）
}

/**
 * 保存流程定义响应
 */
export interface SaveProcessDefinitionResponse {
  id: string;
  version: number;
  processKey: string;
}

/**
 * 保存表单定义请求
 */
export interface SaveFormDefinitionRequest {
  formId?: string;
  formKey?: string;
  formName: string;
  versionLock?: number;
  changeLog?: string;
  fieldsJson: string; // JSON 字符串，而不是数组
}

/**
 * 催办请求
 */
export interface UrgeTaskRequest {
  taskId: string;
  reason: string;
}

// ==================== 用户和角色相关类型 ====================

/**
 * 用户简要信息
 */
export interface UserBrief {
  id: string;
  name: string;
  email?: string;
  avatar?: string;
  deptId?: string;
  deptName?: string;
}

/**
 * 角色信息
 */
export interface RoleInfo {
  id: string;
  name: string;
  code: Role | string;
  key?: string;
  roleKey?: string;
  description?: string;
}

// ==================== 工具函数类型 ====================

/**
 * 从 PageResult 或数组中提取列表
 */
export type ExtractList<T> = T extends PageResult<infer U> 
  ? U[] 
  : T extends Array<infer U> 
    ? U[] 
    : T[];

/**
 * API 错误
 */
export class ApiError extends Error {
  constructor(
    public code: number,
    public msg: string,
    public data?: unknown
  ) {
    super(msg);
    this.name = 'ApiError';
  }
}

// ==================== 常量枚举 ====================

/**
 * 任务操作类型
 */
export enum TaskAction {
  APPROVE = 'APPROVE',
  REJECT = 'REJECT',
  DELEGATE = 'DELEGATE',
  RETURN = 'RETURN',
  MODIFY = 'MODIFY'
}

/**
 * 流程定义状态
 */
export enum ProcessDefinitionStatus {
  DRAFT = 'DRAFT',
  PUBLISHED = 'PUBLISHED',
  ARCHIVED = 'ARCHIVED'
}
