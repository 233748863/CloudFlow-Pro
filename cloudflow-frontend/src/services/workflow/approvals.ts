import request from '@/services/http';

export type ApprovalTabKey = 'TODO' | 'DONE' | 'INITIATED' | 'CC' | 'DRAFTS';

export interface ApprovalListQueryParams {
  tab: ApprovalTabKey;
  keyword?: string;
  priority?: string;
  status?: string;
  category?: string;
  pageNum?: number;
  pageSize?: number;
}

export interface ApprovalTabCounts {
  todoCount: number;
  overdueTodoCount: number;
  doneCount: number;
  initiatedCount: number;
  ccCount: number;
  unreadCcCount: number;
  draftCount: number;
}

export interface ApprovalListItem {
  taskId?: string | null;
  instanceId?: string | null;
  draftId?: string | null;
  definitionId?: string | null;
  copyId?: number | null;
  lockVersion?: number | null;
  processNo?: string;
  title: string;
  processDefKey?: string;
  processName?: string;
  category?: string;
  nodeKey?: string;
  nodeName?: string;
  taskKind?: string;
  status?: string;
  instanceStatus?: string;
  priority?: string;
  businessKey?: string;
  startUserId?: number;
  startUserName?: string;
  assigneeId?: number;
  assigneeName?: string;
  action?: string;
  comment?: string;
  isTimeout?: number;
  isRead?: number;
  durationSeconds?: number;
  createTime?: string;
  dueTime?: string;
  startTime?: string;
  endTime?: string;
}

export interface ApprovalCenterPageData {
  items: ApprovalListItem[];
  total: number;
  pageNum: number;
  pageSize: number;
  counts: ApprovalTabCounts;
}

export interface FormSchemaFieldNode {
  id: string;
  label?: string;
  type?: string;
  readonly?: boolean;
  required?: boolean;
  hidden?: boolean;
  placeholder?: string;
  defaultValue?: unknown;
  description?: string;
  options?: Array<{ label?: string; value?: string }>;
  children?: FormSchemaFieldNode[];
  columns?: FormSchemaFieldNode[];
  min?: number;
  max?: number;
  maxLength?: number;
  span?: number;
  formula?: string;
  visibleWhen?: string;
  visibleExpr?: string;
  disabledExpr?: string;
  precision?: number;
  multiple?: boolean;
  accept?: string;
  maskRule?: string;
  dictType?: string;
  minRows?: number;
  maxRows?: number;
  allowAdd?: boolean;
  allowDelete?: boolean;
  allowSort?: boolean;
  allowCopyRow?: boolean;
  emptyText?: string;
  summaryColumns?: Array<{ columnId: string; aggregation: 'SUM' | 'COUNT' | 'AVG' }>;
}

export interface CountersignVoteItem {
  voterId?: number;
  voterName?: string;
  voteResult?: string;
  voteWeight?: number;
  comment?: string;
  voteTime?: string;
}

export interface CountersignProgressData {
  countersignId?: string;
  nodeKey?: string;
  nodeName?: string;
  signType?: string;
  passPercent?: number;
  passWeight?: number;
  totalWeight?: number;
  approveWeight?: number;
  rejectWeight?: number;
  totalCount?: number;
  votedCount?: number;
  approveCount?: number;
  rejectCount?: number;
  approveRate?: number;
  status?: string;
  votes?: CountersignVoteItem[];
}

export interface FlowchartNodeData {
  id: string;
  type?: string;
  label?: string;
  status?: string;
  x?: number;
  y?: number;
  icon?: string;
  approverType?: string;
  approverValue?: string;
  condition?: string;
  signType?: string;
  joinNodeKey?: string;
}

export interface FlowchartEdgeData {
  id?: string;
  source: string;
  target: string;
  label?: string;
  status?: string;
  isDefault?: boolean;
}

export interface FlowchartData {
  definitionId?: string;
  processKey?: string;
  processName?: string;
  version?: number;
  instanceId?: string;
  processStatus?: string;
  nodes?: FlowchartNodeData[];
  edges?: FlowchartEdgeData[];
}

export interface FieldPermissionItem {
  nodeKey: string;
  fieldId: string;
  visibleFlag: boolean;
  editableFlag: boolean;
  requiredFlag?: boolean;
}

export interface ApprovalWorkspaceViewData {
  instance: {
    instanceId: string;
    definitionId?: string;
    processDefKey?: string;
    processName?: string;
    category?: string;
    processNo?: string;
    title: string;
    businessKey?: string;
    status?: string;
    priority?: string;
    startUserId?: number;
    startUserName?: string;
    deptId?: number;
    startTime?: string;
    endTime?: string;
    elapsedSeconds?: number;
  };
  currentTask: {
    taskId: string;
    nodeKey?: string;
    nodeName?: string;
    taskType?: string;
    taskKind?: string;
    status?: string;
    assigneeId?: number;
    assigneeName?: string;
    proxyUserId?: number;
    isTimeout?: number;
    createTime?: string;
    dueTime?: string;
    allowedActions?: {
      canApprove: boolean;
      canReject: boolean;
      canTransfer: boolean;
      canConsult: boolean;
      canAddSign: boolean;
      canRemoveSign: boolean;
      canWithdraw: boolean;
      canUrge: boolean;
      canTerminate: boolean;
    };
    rejectableNodes?: Array<{ nodeKey: string; nodeName: string }>;
    rejectStrategies?: string[];
    countersignProgress?: CountersignProgressData | null;
  } | null;
  formView: {
    formId?: string;
    formName?: string;
    formVersion?: number;
    nodeKey?: string;
    fields?: FormSchemaFieldNode[] | { fields?: FormSchemaFieldNode[] } | null;
    formData?: Record<string, unknown>;
    fieldPermissions?: FieldPermissionItem[];
    editableFields?: string[];
    requiredFields?: string[];
    attachments?: Array<{
      attachmentId: string;
      fileName: string;
      filePath?: string;
      fileSize?: number;
      fileType?: string;
      uploaderName?: string;
      uploadTime?: string;
    }>;
  };
  businessCard: {
    businessType?: string;
    businessKey?: string;
    summaryTitle?: string;
    routePath?: string;
    fields?: Array<{ label: string; value: string }>;
  } | null;
  traceView: {
    histories: Array<{
      historyId: string;
      taskId?: string;
      nodeKey?: string;
      nodeName?: string;
      operatorId?: number;
      operatorName?: string;
      onBehalfOfUserName?: string;
      action?: string;
      taskType?: string;
      comment?: string;
      durationSeconds?: number;
      createTime?: string;
    }>;
    activeNodes: Array<{
      taskId: string;
      nodeKey?: string;
      nodeName?: string;
      assigneeId?: number;
      assigneeName?: string;
      status?: string;
      isTimeout?: number;
      createTime?: string;
      dueTime?: string;
    }>;
    flowchart?: FlowchartData | null;
  };
}

export interface ApprovalTaskActionPayload {
  comment?: string;
  targetNodeKey?: string;
  rejectStrategy?: string;
  targetUserId?: number;
  signUserIds?: number[];
  mode?: 'BEFORE' | 'AFTER' | 'PARALLEL';
  formData?: Record<string, unknown>;
}

export function getApprovalTasks(params: ApprovalListQueryParams): Promise<ApprovalCenterPageData> {
  return request.get<ApprovalCenterPageData>('/workflow/tasks', { params, silent: true });
}

export function getApprovalWorkspaceView(
  instanceId: string,
  taskId?: string | null,
): Promise<ApprovalWorkspaceViewData> {
  return request.get<ApprovalWorkspaceViewData>(
    `/workflow/approval-views/${encodeURIComponent(instanceId)}`,
    {
      params: taskId ? { taskId } : undefined,
      silent: true,
    },
  );
}

export function getTodoTaskMeta(taskId: string): Promise<{ taskId: string; instanceId?: string }> {
  return request.get<{ taskId: string; instanceId?: string }>(
    `/workflow/wf/todo/${encodeURIComponent(taskId)}`,
    { silent: true },
  );
}

export function approveApprovalTask(taskId: string, payload: ApprovalTaskActionPayload = {}): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/approve`, payload);
}

export function rejectApprovalTask(taskId: string, payload: ApprovalTaskActionPayload): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/reject`, payload);
}

export function transferApprovalTask(taskId: string, payload: ApprovalTaskActionPayload): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/transfer`, payload);
}

export function consultApprovalTask(taskId: string, payload: ApprovalTaskActionPayload): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/consult`, payload);
}

export function urgeApprovalTask(taskId: string, payload: ApprovalTaskActionPayload = {}): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/urge`, payload);
}

export function addSignApprovalTask(taskId: string, payload: ApprovalTaskActionPayload): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/add-sign`, payload);
}

export function removeSignApprovalTask(taskId: string, payload: ApprovalTaskActionPayload): Promise<void> {
  return request.post<void>(`/workflow/tasks/${encodeURIComponent(taskId)}/remove-sign`, payload);
}

export function withdrawApprovalInstance(instanceId: string): Promise<void> {
  return request.post<void>(`/workflow/instances/${encodeURIComponent(instanceId)}/withdraw`);
}

export function terminateApprovalInstance(instanceId: string, comment?: string): Promise<void> {
  return request.post<void>(`/workflow/instances/${encodeURIComponent(instanceId)}/terminate`, {
    comment,
  });
}

export function markApprovalCopyRead(copyId: number): Promise<void> {
  return request.post<void>(`/workflow/copies/${copyId}/read`);
}
