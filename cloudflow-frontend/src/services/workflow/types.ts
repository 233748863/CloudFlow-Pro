/**
 * 流程与审批 v2 全栈统一强类型契约（1:1 对齐后端 WorkflowGraphDsl / FormSchemaDsl 与 7 大 REST v2 控制器 VO/DTO）。
 */

export interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface ProcessStartResult {
  instanceId: string;
  processNo?: string;
}

/* ==================== WorkflowGraphDSL v2 ==================== */

export type WorkflowNodeType =
  | 'START'
  | 'APPROVAL'
  | 'HANDLING'
  | 'CC'
  | 'EXCLUSIVE_GATEWAY'
  | 'PARALLEL_GATEWAY'
  | 'INCLUSIVE_GATEWAY'
  | 'TIMER'
  | 'HTTP_TRIGGER'
  | 'SCRIPT'
  | 'SUB_PROCESS'
  | 'NOTIFICATION'
  | 'END';

export type ApproverSource =
  | 'SPECIFIED_USERS'
  | 'DEPT_MANAGER'
  | 'FORM_DEPT_MANAGER'
  | 'MULTI_LEVEL_MANAGER'
  | 'ROLE'
  | 'DEPT'
  | 'INITIATOR'
  | 'INITIATOR_SELECTED'
  | 'FORM_USER_FIELD'
  | 'FROZEN_FROM_CALLER';

export type SignMode = 'SINGLE' | 'ANY' | 'ALL' | 'PERCENT' | 'SEQUENTIAL' | 'WEIGHT';

export type RejectStrategy =
  | 'TO_INITIATOR'
  | 'TO_PREVIOUS_NODE'
  | 'TO_SPECIFIED_NODE'
  | 'RETURN_TO_CURRENT'
  | 'TERMINATE';

export type DedupMode = 'NONE' | 'ADJACENT' | 'KEEP_FIRST' | 'KEEP_LAST';

export type MaskRule = 'NONE' | 'PHONE' | 'ID_CARD' | 'BANK_CARD' | 'AMOUNT';

export interface EscalationStopRule {
  mode: 'MAX_LEVEL' | 'JOB_LEVEL' | 'ROLE' | 'DEPT_DEPTH';
  maxLevel?: number;
  stopJobLevel?: number;
  stopRoleCode?: string;
  stopDeptDepth?: number;
}

export interface InitiatorSelectConfig {
  candidateType: 'ALL' | 'USERS' | 'DEPTS' | 'ROLES';
  candidateIds: number[];
  min: number;
  max: number;
}

export interface MemberWeight {
  userId: number;
  weight: number;
}

export interface WeightConfig {
  mode: 'CUSTOM' | 'HR_JOB_LEVEL';
  passWeight: number;
  customWeights: MemberWeight[];
}

export interface VerificationConfig {
  requireSignature: boolean;
  allowReuseSignature: boolean;
  secondaryAuth: 'NONE' | 'PASSWORD' | 'SMS_OTP' | 'TOTP';
}

export interface NodeActionsConfig {
  allowReject: boolean;
  rejectStrategies: RejectStrategy[];
  recalculateOnRoutingFieldChange: boolean;
  allowTransfer: boolean;
  allowConsult: boolean;
  allowAddSign: boolean;
  allowRemoveSign: boolean;
  commentRequiredOnApprove: boolean;
  commentRequiredOnReject: boolean;
}

export interface SlaConfig {
  enabled: boolean;
  durationMinutes: number;
  calendarMode: 'NATURAL' | 'WORKDAY';
  timeoutAction: 'NOTIFY' | 'AUTO_PASS' | 'AUTO_REJECT' | 'ESCALATE';
}

export interface WorkflowNodeConfig {
  approverSource?: ApproverSource;
  handlerSource?: ApproverSource;
  approverIds?: number[];
  roleCodes?: string[];
  deptIds?: number[];
  formDeptField?: string;
  formUserField?: string;
  escalationStopRule?: EscalationStopRule;
  initiatorSelectConfig?: InitiatorSelectConfig;
  signMode?: SignMode;
  passPercent?: number;
  weightConfig?: WeightConfig;
  emptyAssigneePolicy?: 'BLOCK' | 'AUTO_PASS' | 'TRANSFER_ADMIN';
  selfApprovalPolicy?: 'ALLOW' | 'AUTO_PASS' | 'ESCALATE_LEADER';
  verification?: VerificationConfig;
  actions?: NodeActionsConfig;
  sla?: SlaConfig;
  requiredFields?: string[];
  voucherHint?: string;
  allowReturnForSupplement?: boolean;
  requireSignature?: boolean;
  allowInitiatorExtraCc?: boolean;
  joinStrategy?: 'ALL' | 'ANY';
  timerMode?: 'RELATIVE' | 'DATE_FIELD' | 'ABSOLUTE' | 'CRON';
  delayMinutes?: number;
  timerCalendarMode?: 'NATURAL' | 'WORKDAY';
  targetDateField?: string;
  absoluteTime?: string;
  cronExpr?: string;
  httpMethod?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  httpUrl?: string;
  secretAlias?: string;
  headers?: Record<string, string>;
  bodyTemplate?: string;
  execMode?: 'ASYNC' | 'SYNC';
  timeoutMs?: number;
  failurePolicy?: 'TO_DLQ' | 'IGNORE' | 'PAUSE';
  scriptLang?: 'GROOVY' | 'EXPR';
  scriptBody?: string;
  outputVariable?: string;
  subProcessKey?: string;
  subProcessMode?: 'SYNC' | 'ASYNC';
  inputMapping?: Record<string, string>;
  outputMapping?: Record<string, string>;
  channels?: string[];
  botSecretAlias?: string;
  botPlatform?: 'WECOM' | 'DINGTALK' | 'FEISHU';
  emailTargets?: string[];
  emailField?: string;
  notifyUserIds?: number[];
  templateTitle?: string;
  templateMarkdown?: string;
  triggerTiming?: 'ON_PASS' | 'ON_ENTER' | 'ON_APPROVED' | 'ON_TIMEOUT';
}

export interface WorkflowNodeDef {
  id: string;
  type: WorkflowNodeType;
  title: string;
  position: { x: number; y: number };
  config: WorkflowNodeConfig;
}

export interface ConditionRule {
  field: string;
  operator: 'EQ' | 'NEQ' | 'GT' | 'GTE' | 'LT' | 'LTE' | 'IN' | 'CONTAINS' | 'IS_EMPTY' | 'NOT_EMPTY';
  value: unknown;
}

export interface ConditionGroup {
  logic: 'AND' | 'OR';
  rules: ConditionRule[];
}

export interface WorkflowEdgeDef {
  id: string;
  source: string;
  target: string;
  label?: string;
  priority?: number;
  isDefault?: boolean;
  conditionGroup?: ConditionGroup;
  conditionExpr?: string;
}

export interface DuplicateGuardConfig {
  enabled: boolean;
  mode: 'UNIQUE_FIELDS' | 'DATE_RANGE_OVERLAP';
  uniqueFields: string[];
  dateRangeField?: string;
  scopeStatuses: string[];
  conflictMessage: string;
}

export interface WorkflowGraphSettings {
  titleTemplate: string;
  dedupMode: DedupMode;
  duplicateGuard?: DuplicateGuardConfig;
  allowInitiatorWithdraw: boolean;
  allowApproverRecall: boolean;
  allowUrgentUrge: boolean;
  urgeCooldownMinutes: number;
}

export interface WorkflowGraphDsl {
  schemaVersion: number;
  preferredMode: 'SIMPLE' | 'PRO';
  layoutDirection: 'TB' | 'LR';
  nodes: WorkflowNodeDef[];
  edges: WorkflowEdgeDef[];
  settings: WorkflowGraphSettings;
}

/* ==================== FormSchemaDSL v2 (42 控件) ==================== */

export type FormFieldType =
  | 'text'
  | 'textarea'
  | 'richtext'
  | 'number'
  | 'money'
  | 'currency'
  | 'phone'
  | 'email'
  | 'url'
  | 'password'
  | 'serial-no'
  | 'select'
  | 'multi-select'
  | 'radio'
  | 'checkbox'
  | 'switch'
  | 'date'
  | 'datetime'
  | 'time'
  | 'date-range'
  | 'date-range-duration'
  | 'region-cascader'
  | 'cascader'
  | 'rating'
  | 'slider'
  | 'user'
  | 'user-picker'
  | 'user-multi-picker'
  | 'dept'
  | 'dept-picker'
  | 'dept-multi-picker'
  | 'post-picker'
  | 'entity-picker'
  | 'linked-process'
  | 'upload-file'
  | 'upload-image'
  | 'file-upload'
  | 'image-upload'
  | 'signature'
  | 'location'
  | 'scan-code'
  | 'sub-table'
  | 'formula'
  | 'section'
  | 'tabs'
  | 'collapse'
  | 'divider';

export interface FormOptionItem {
  label: string;
  value: string;
  parentValue?: string;
  children?: FormOptionItem[];
}

export interface FormDataSourceConfig {
  mode: 'STATIC' | 'DICT' | 'ENTITY';
  dictType?: string;
  entityType?: string;
}

export interface FormDataLinkageItem {
  sourceProp: string;
  targetFieldId: string;
}

export interface FormSerialRule {
  prefix: string;
  datePattern: 'YYYYMMDD' | 'YYYYMM' | 'YYYY' | 'NONE';
  digits: number;
  resetCycle: 'DAILY' | 'MONTHLY' | 'YEARLY' | 'NEVER';
}

export interface SubTableColumnDef {
  id: string;
  type: 'text' | 'number' | 'money' | 'currency' | 'select' | 'date' | 'formula';
  label: string;
  required?: boolean;
  width?: number;
  precision?: number;
  min?: number;
  max?: number;
  dataSource?: FormDataSourceConfig;
  options?: FormOptionItem[];
  formulaExpr?: string;
}

export interface SummaryColumnDef {
  columnId: string;
  aggregation: 'SUM' | 'AVG' | 'COUNT' | 'MIN' | 'MAX';
  label?: string;
}

export interface FormTabPaneDef {
  id: string;
  title: string;
  children: FormItemDef[];
}

export interface FormItemDef {
  id: string;
  type: FormFieldType;
  label: string;
  placeholder?: string;
  helpText?: string;
  defaultValue?: unknown;
  span?: number;
  required?: boolean;
  readonly?: boolean;
  disabled?: boolean;
  hidden?: boolean;
  showChineseUpper?: boolean;
  precision?: number;
  min?: number;
  max?: number;
  minLength?: number;
  maxLength?: number;
  regexPreset?: string;
  customRegex?: string;
  defaultMaskRule?: MaskRule;
  visibleExpr?: string;
  disabledExpr?: string;
  formulaExpr?: string;
  dataSource?: FormDataSourceConfig;
  parentFieldId?: string;
  options?: FormOptionItem[];
  dataLinkage?: FormDataLinkageItem[];
  serialRule?: FormSerialRule;
  targetProcessKeys?: string[];
  allowedStatuses?: string[];
  exclusiveLock?: boolean;
  granularity?: 'HALF_DAY' | 'FULL_DAY' | 'HOUR';
  useHolidayCalendar?: boolean;
  allowReuseLast?: boolean;
  maxSizeMb?: number;
  maxCount?: number;
  acceptExts?: string[];
  collapsible?: boolean;
  panes?: FormTabPaneDef[];
  children?: FormItemDef[];
  allowAdd?: boolean;
  allowDelete?: boolean;
  allowCopyRow?: boolean;
  allowSort?: boolean;
  allowExcelImport?: boolean;
  allowClipboardPaste?: boolean;
  maxRows?: number;
  columns?: SubTableColumnDef[];
  summaryColumns?: SummaryColumnDef[];
}

export interface CrossFieldValidation {
  id: string;
  expr: string;
  message: string;
  targetFieldIds: string[];
}

export interface FormSchemaDsl {
  schemaVersion: number;
  layout: {
    columns: number;
    labelPosition: 'TOP' | 'LEFT';
    gutter: number;
  };
  items: FormItemDef[];
  crossFieldValidations: CrossFieldValidation[];
}

/* ==================== 审批中心 VO / DTO ==================== */

export type ApprovalTabKey = 'TODO' | 'DONE' | 'INITIATED' | 'CC' | 'DRAFTS';

export interface TaskListQuery {
  tab: ApprovalTabKey;
  keyword?: string;
  categoryId?: number;
  businessModule?: string;
  businessType?: string;
  priority?: string;
  status?: string;
  timeoutOnly?: boolean;
  nearTimeoutOnly?: boolean;
  proxyOnly?: boolean;
  startUserId?: number;
  startDateFrom?: string;
  startDateTo?: string;
  pageNum?: number;
  pageSize?: number;
}

export interface TabCountsVO {
  todoCount: number;
  doneCount: number;
  initiatedCount: number;
  ccUnreadCount: number;
  ccTotalCount: number;
  draftCount: number;
  urgentCount: number;
  timeoutCount: number;
}

export interface ApprovalTaskItemVO {
  taskId?: string | null;
  instanceId?: string | null;
  draftId?: string | null;
  copyId?: number | null;
  definitionId?: string | null;
  processKey?: string;
  processNo?: string;
  processName?: string;
  title: string;
  categoryName?: string;
  businessModule?: string;
  businessType?: string;
  businessTypeLabel?: string;
  businessId?: number;
  businessNo?: string;
  nodeKey?: string;
  nodeName?: string;
  taskKind?: string;
  signMode?: string;
  status?: string;
  instanceStatus?: string;
  priority?: string;
  startUserId?: number;
  startUserName?: string;
  startDeptName?: string;
  assigneeId?: number;
  assigneeName?: string;
  proxyUserId?: number;
  proxyUserName?: string;
  isProxyTask?: boolean;
  isTimeout?: number;
  slaLevel?: number;
  isRead?: number;
  stayMinutes?: number;
  slaPercentUsed?: number;
  createTime?: string;
  dueTime?: string;
  completeTime?: string;
}

export interface TaskListResponseVO {
  counts: TabCountsVO;
  page: PageResult<ApprovalTaskItemVO>;
}

export interface FieldPermissionVO {
  fieldId: string;
  visible: boolean;
  editable: boolean;
  required: boolean;
  maskRule: string;
}

export interface AttachmentVO {
  fileId: string;
  fieldPath?: string;
  fieldLabel?: string;
  fileName: string;
  size?: number;
  extension?: string;
  downloadUrl?: string;
}

export interface LinkedInstanceSummaryVO {
  direction: string;
  fieldId?: string;
  instanceId: string;
  processNo?: string;
  processName?: string;
  title: string;
  status: string;
  exclusiveLocked: boolean;
}

export interface RewindTargetVO {
  nodeKey: string;
  nodeName: string;
}

export interface VerificationRequirementVO {
  requireSignature: boolean;
  allowReuseSignature: boolean;
  lastSignatureFileId?: string;
  secondaryAuth: 'NONE' | 'PASSWORD' | 'SMS_OTP' | 'TOTP' | string;
}

export interface TrailStepVO {
  actionId: string;
  taskId?: string;
  nodeKey?: string;
  nodeName?: string;
  actionType?: string;
  actionLabel?: string;
  status?: string;
  operatorId?: number;
  operatorName?: string;
  operatorDeptName?: string;
  onBehalfOfUserId?: number;
  onBehalfOfUserName?: string;
  comment?: string;
  signatureFileId?: string;
  verifiedMode?: string;
  sourceChannel?: string;
  durationMs?: number;
  createTime?: string;
}

export interface SwimlaneItemVO {
  laneId: string;
  laneName: string;
  nodeKey: string;
  nodeName: string;
  nodeType?: string;
  assigneeName?: string;
  status: string;
  durationMs?: number;
  order: number;
}

export interface WaterfallItemVO {
  nodeKey: string;
  nodeName: string;
  nodeType?: string;
  executorName?: string;
  status: string;
  waitMs?: number;
  handleMs?: number;
  totalMs?: number;
  startTime?: string;
  endTime?: string;
}

export interface CommentItemVO {
  actionId: string;
  operatorId?: number;
  operatorName: string;
  content: string;
  mentionUserIds?: number[];
  createTime?: string;
}

export interface CountersignVoteVO {
  voterId: number;
  voterName: string;
  voteResult: string;
  voteWeight?: number;
  comment?: string;
  voteTime?: string;
}

export interface CountersignProgressVO {
  groupId: string;
  signMode: string;
  passPercent?: number;
  totalCount: number;
  votedCount: number;
  approveCount: number;
  rejectCount: number;
  totalWeight?: number;
  approveWeight?: number;
  passWeight?: number;
  status: string;
  votes: CountersignVoteVO[];
}

export interface ApprovalWorkspaceVO {
  instance: {
    instanceId: string;
    definitionId?: string;
    definitionVersionId?: string;
    processKey?: string;
    processNo?: string;
    processName?: string;
    title: string;
    status: string;
    priority?: string;
    startUserId?: number;
    startUserName?: string;
    startDeptId?: number;
    startDeptName?: string;
    starterLeft?: number;
    currentNodeKeys?: string;
    currentNodeNames?: string;
    startTime?: string;
    endTime?: string;
    durationMs?: number;
  };
  currentTask?: {
    taskId: string;
    nodeKey: string;
    nodeName: string;
    taskKind?: string;
    signMode?: string;
    status?: string;
    assigneeId?: number;
    assigneeName?: string;
    proxyUserId?: number;
    proxyUserName?: string;
    isTimeout?: number;
    slaLevel?: number;
    slaPercentUsed?: number;
    commentRequiredOnApprove?: boolean;
    commentRequiredOnReject?: boolean;
    handlingRequiredFields?: string[];
    voucherHint?: string;
    createTime?: string;
    dueTime?: string;
  } | null;
  businessCard?: {
    businessModule?: string;
    businessType?: string;
    businessTypeLabel?: string;
    businessId?: number;
    businessNo?: string;
    detailRoute?: string;
    fields: Array<{ key: string; label: string; value: string }>;
  } | null;
  formSchema?: FormSchemaDsl | null;
  formData: Record<string, unknown>;
  fieldPermissions: Record<string, FieldPermissionVO>;
  attachments: AttachmentVO[];
  linkedInstances: LinkedInstanceSummaryVO[];
  allowedActions: string[];
  allowedRejectStrategies: RejectStrategy[];
  rewindTargets: RewindTargetVO[];
  verification?: VerificationRequirementVO | null;
  graph?: WorkflowGraphDsl | null;
  completedNodeKeys: string[];
  activeNodeKeys: string[];
  rejectedNodeKeys: string[];
  trail: TrailStepVO[];
  swimlanes: SwimlaneItemVO[];
  waterfall: WaterfallItemVO[];
  comments: CommentItemVO[];
  countersign?: CountersignProgressVO | null;
}

export interface TaskActionReq {
  comment?: string;
  formData?: Record<string, unknown>;
  signatureFileId?: string;
  verifyMode?: string;
  verifyCode?: string;
  rejectStrategy?: RejectStrategy;
  targetNodeKey?: string;
  targetUserId?: number;
  targetUserIds?: number[];
  addSignType?: 'BEFORE' | 'AFTER' | 'PARALLEL';
  sourceChannel?: string;
}

export interface ActionResultVO {
  instanceId: string;
  taskId?: string;
  instanceStatus?: string;
  message?: string;
}

export interface BatchActionResultVO {
  total: number;
  successCount: number;
  failedCount: number;
  failedTaskIds: string[];
  errors: string[];
}

export interface SignatureVO {
  fileId: string;
  previewUrl?: string;
  updatedAt?: string;
}

export interface AgentRuleVO {
  ruleId: string;
  principalUserId: number;
  principalUserName: string;
  agentUserId: number;
  agentUserName: string;
  agentMode: 'AGENT' | 'AGENT_ASSIST' | string;
  definitionIds: string[];
  definitionNames: string[];
  startTime?: string;
  endTime?: string;
  reason?: string;
  status: 'ACTIVE' | 'DISABLED' | string;
  activeNow?: boolean;
  agentTodoLoad?: number;
}

export interface AgentRuleSaveReq {
  agentUserId: number;
  agentMode: 'AGENT' | 'AGENT_ASSIST';
  definitionIds: string[];
  startTime: string;
  endTime: string;
  reason?: string;
  status?: 'ACTIVE' | 'DISABLED';
}

export interface AgentPreviewVO {
  affectedTodoCount: number;
  agentCurrentTodoLoad: number;
  conflicts: string[];
}

/* ==================== 发起申请 VO / DTO ==================== */

export interface CatalogCategoryVO {
  categoryId: number;
  parentId: number;
  categoryCode: string;
  categoryName: string;
  icon?: string;
  sortOrder?: number;
  processCount: number;
  children: CatalogCategoryVO[];
}

export interface CatalogProcessItemVO {
  definitionId: string;
  activeVersionId?: string;
  processKey: string;
  processName: string;
  categoryId?: number;
  categoryName?: string;
  businessType?: string;
  businessModule?: string;
  icon?: string;
  description?: string;
  tags: string[];
  avgDurationMs?: number;
  favorite: boolean;
  formId?: string;
}

export interface DraftBriefVO {
  draftId: string;
  definitionId: string;
  processKey?: string;
  processName?: string;
  title?: string;
  lastSavedAt?: string;
  expireAt?: string;
}

export interface LaunchCatalogVO {
  categories: CatalogCategoryVO[];
  items: CatalogProcessItemVO[];
  recentDrafts: DraftBriefVO[];
  favoriteDefinitionIds: string[];
  recentDefinitionIds: string[];
}

export interface InitiatorSelectNodeVO {
  nodeKey: string;
  nodeName: string;
  candidateType?: string;
  candidateIds: number[];
  min: number;
  max: number;
}

export interface DraftDetailVO {
  draftId: string;
  title?: string;
  formData: Record<string, unknown>;
  nodeAssignees: Record<string, number[]>;
  lastSavedAt?: string;
}

export interface LaunchWorkspaceVO {
  definitionId: string;
  definitionVersionId?: string;
  processKey: string;
  processName: string;
  defaultTitle: string;
  formId?: string;
  formVersionNo?: number;
  formSchema?: FormSchemaDsl | null;
  fieldPermissions: Record<string, FieldPermissionVO>;
  initiatorSelectNodes: InitiatorSelectNodeVO[];
  allowExtraCc?: boolean;
  draft?: DraftDetailVO | null;
}

export interface PreviewNodeVO {
  nodeKey: string;
  nodeName: string;
  nodeType: string;
  signMode?: string;
  approverSource?: string;
  initiatorSelectRequired: boolean;
  skippedByDedup: boolean;
  skipReason?: string;
  conditionMatchedLabel?: string;
  assignees: Array<{
    userId: number;
    userName: string;
    deptName?: string;
    avatar?: string;
  }>;
}

export interface RoutePreviewVO {
  steps: PreviewNodeVO[];
  warnings: string[];
  valid: boolean;
}

/* ==================== 流程治理与模板 VO / DTO ==================== */

export interface CategoryTreeVO {
  categoryId: number;
  parentId: number;
  ancestors?: string;
  categoryCode: string;
  categoryName: string;
  icon?: string;
  sortOrder?: number;
  status: string;
  remark?: string;
  definitionCount: number;
  children: CategoryTreeVO[];
}

export interface DefinitionItemVO {
  definitionId: string;
  processKey: string;
  processName: string;
  categoryId?: number;
  categoryName?: string;
  businessType?: string;
  businessTypeLabel?: string;
  icon?: string;
  description?: string;
  tags: string[];
  activeVersionId?: string;
  activeVersionNo?: number;
  semanticVersion?: string;
  draftVersionId?: string;
  hasUnpublishedDraft?: boolean;
  formId?: string;
  formName?: string;
  startPermType?: string;
  startPermTargets?: number[];
  status: string;
  runningInstanceCount: number;
  publishedByName?: string;
  publishedAt?: string;
  updateTime?: string;
}

export interface DefinitionVersionVO {
  versionId: string;
  definitionId: string;
  versionNo: number;
  semanticVersion?: string;
  status: string;
  formId?: string;
  formVersionNo?: number;
  modelDigest?: string;
  changeType?: string;
  changeLog?: string;
  isRollback?: boolean;
  rollbackFromVer?: number;
  publishedByName?: string;
  runningInstanceCount: number;
  publishedAt?: string;
  createTime?: string;
}

export interface DiffEntryVO {
  targetId: string;
  targetName: string;
  changeType: 'ADDED' | 'REMOVED' | 'MODIFIED' | string;
  beforeSummary?: string;
  afterSummary?: string;
}

export interface VersionDiffVO {
  fromVersionNo: number;
  toVersionNo: number;
  nodeDiffs: DiffEntryVO[];
  edgeDiffs: DiffEntryVO[];
  permissionDiffs: DiffEntryVO[];
  settingDiffs: DiffEntryVO[];
}

export interface HotMigrateAnalyzeVO {
  fromVersionNo: number;
  toVersionNo: number;
  totalRunning: number;
  compatibleCount: number;
  needRemapCount: number;
  missingNodeKeys: string[];
  targetNodes: Array<{ nodeKey: string; nodeName: string; nodeType: string }>;
  instances: Array<{
    instanceId: string;
    processNo?: string;
    title: string;
    currentNodeKeys?: string;
    currentNodeNames?: string;
    compatible: boolean;
    reason?: string;
  }>;
}

export interface HotMigrationLogVO {
  id: number;
  definitionId: string;
  fromVersionNo: number;
  toVersionNo: number;
  migrationMode: string;
  totalCount: number;
  migratedCount: number;
  skippedCount: number;
  failedCount: number;
  executedByName?: string;
  executedAt?: string;
}

export interface TemplateItemVO {
  templateId: string;
  categoryId?: number;
  categoryName?: string;
  name: string;
  description?: string;
  icon?: string;
  tags: string[];
  isSystem?: boolean;
  usageCount: number;
  status: string;
  nodeCount: number;
  fieldCount: number;
  updateTime?: string;
}

export interface TemplatePreviewVO {
  meta: TemplateItemVO;
  graph?: WorkflowGraphDsl | null;
  formSchema?: FormSchemaDsl | null;
}

/* ==================== 设计器 VO / DTO ==================== */

export interface NodeFieldPermissionItem {
  nodeKey: string;
  fieldId: string;
  visible: boolean;
  editable: boolean;
  required?: boolean;
  maskRule: string;
}

export interface BusinessTypeOptionVO {
  code: string;
  module: string;
  displayName: string;
}

export interface DesignerLoadVO {
  definitionId: string;
  versionId?: string;
  versionNo?: number;
  semanticVersion?: string;
  processKey: string;
  processName: string;
  categoryId?: number;
  businessType?: string;
  icon?: string;
  description?: string;
  tags: string[];
  status?: string;
  startPermType?: string;
  startPermTargets: number[];
  formId?: string;
  formName?: string;
  formVersionNo?: number;
  formSchema?: FormSchemaDsl | null;
  graph: WorkflowGraphDsl;
  fieldPermissions: NodeFieldPermissionItem[];
  businessTypes: BusinessTypeOptionVO[];
}

export interface ValidationResultVO {
  valid: boolean;
  simpleModeCompatible: boolean;
  errors: Array<{ code: string; nodeId?: string; edgeId?: string; message: string }>;
  warnings: Array<{ code: string; nodeId?: string; edgeId?: string; message: string }>;
}

export interface SimulationResultVO {
  passed: boolean;
  endStatus: string;
  visitedNodeIds: string[];
  visitedEdgeIds: string[];
  steps: Array<{
    stepOrder: number;
    nodeId: string;
    nodeName: string;
    nodeType: string;
    outcome: string;
    detail?: string;
    assigneeNames: string[];
  }>;
  warnings: string[];
}

export interface PublishResultVO {
  definitionId: string;
  versionId: string;
  versionNo: number;
  semanticVersion: string;
  modelDigest: string;
}

/* ==================== 低代码表单 VO / DTO ==================== */

export interface FormSummaryStatsVO {
  totalCount: number;
  publishedCount: number;
  draftCount: number;
  referencedCount: number;
}

export interface FormItemVO {
  formId: string;
  formKey: string;
  formName: string;
  categoryId?: number;
  categoryName?: string;
  description?: string;
  latestVersionNo?: number;
  publishedVersionNo?: number;
  status: string;
  processRefCount: number;
  submissionCount: number;
  createBy?: string;
  updateTime?: string;
}

export interface FormDetailVO {
  meta: FormItemVO;
  schema: FormSchemaDsl;
  schemaDigest?: string;
}

export interface FormVersionVO {
  formVersionId: string;
  formId: string;
  versionNo: number;
  schemaDigest?: string;
  changeLog?: string;
  isRollback?: boolean;
  rollbackFromVer?: number;
  createBy?: string;
  createTime?: string;
}

export interface FormVersionDiffVO {
  fromVersionNo: number;
  toVersionNo: number;
  diffs: Array<{
    fieldId: string;
    label: string;
    changeType: string;
    beforeSummary?: string;
    afterSummary?: string;
  }>;
}

export interface ReferenceOptionVO {
  value: string;
  label: string;
  subLabel?: string;
  status?: string;
  exclusiveLocked?: boolean;
  children?: ReferenceOptionVO[];
}

export interface CalcDurationVO {
  days: number;
  hours: number;
  workdayCount: number;
  holidaySkippedCount: number;
}

export interface SubTableParseVO {
  totalRows: number;
  validRows: number;
  rows: Array<Record<string, unknown>>;
  errors: string[];
}

export interface FormLedgerResponseVO {
  formId: string;
  formName: string;
  columns: Array<{ fieldId: string; label: string; type: string }>;
  items: Array<{
    instanceId: string;
    processNo?: string;
    title: string;
    status: string;
    startUserName?: string;
    startTime?: string;
    endTime?: string;
    values: Record<string, unknown>;
  }>;
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface FormFileMetaVO {
  fileId: string;
  fileName: string;
  size?: number;
  extension?: string;
  url?: string;
}

/* ==================== 流程监控 VO / DTO ==================== */

export interface OverviewVO {
  runningCount: number;
  todayCompletedCount: number;
  yesterdayCompletedCount: number;
  timeoutTodoCount: number;
  alertAndDlq24hCount: number;
  pendingDlqCount: number;
  unresolvedAlertCount: number;
  trends: Array<{
    bucketLabel: string;
    startedCount: number;
    completedCount: number;
    rejectedCount: number;
    withdrawnCount: number;
    timeoutCount: number;
  }>;
}

export interface LatencySeriesVO {
  processKey?: string;
  slaLineMs: number;
  buckets: Array<{
    bucketLabel: string;
    avgMs: number;
    p50Ms: number;
    p95Ms: number;
    maxMs: number;
    sampleCount: number;
  }>;
}

export interface BottleneckItemVO {
  processKey: string;
  processName: string;
  nodeKey: string;
  nodeName: string;
  plannedSlaMs: number;
  actualAvgMs: number;
  p95Ms: number;
  sampleCount: number;
  overdueRatio: number;
}

export interface MonitorInstanceVO {
  instanceId: string;
  processNo?: string;
  processKey: string;
  processName: string;
  title: string;
  businessModule?: string;
  businessType?: string;
  status: string;
  currentNodeKeys?: string;
  currentNodeNames?: string;
  startUserName?: string;
  hasTimeoutTask?: number;
  durationMs?: number;
  startTime?: string;
  endTime?: string;
}

export interface RootCauseNodeVO {
  id: string;
  label: string;
  severity?: string;
  detail?: string;
  suggestedAction?: string;
  children?: RootCauseNodeVO[];
}

export interface AlertItemVO {
  alertId: number;
  tenantId: number;
  alertCategory: string;
  alertCode?: string;
  severity: string;
  instanceId?: string;
  taskId?: string;
  processKey?: string;
  processName?: string;
  nodeKey?: string;
  nodeName?: string;
  businessModule?: string;
  businessType?: string;
  businessId?: number;
  assigneeId?: number;
  assigneeName?: string;
  levelNo?: number;
  summary: string;
  rootCauseTree?: RootCauseNodeVO | null;
  resolvedFlag: number;
  resolvedByName?: string;
  resolveAction?: string;
  resolveNote?: string;
  alertTime?: string;
  resolvedAt?: string;
}

export interface DlqItemVO {
  id: number;
  tenantId: number;
  sourceType: string;
  streamKey?: string;
  instanceId?: string;
  nodeKey?: string;
  businessType?: string;
  businessId?: number;
  dedupKey?: string;
  payloadJson?: string;
  retryCount: number;
  lastError?: string;
  status: string;
  createTime?: string;
  updateTime?: string;
}

export interface SlaRuleVO {
  id?: number;
  businessModule: string;
  levelNo: number;
  timeoutMinutes: number;
  actionType: string;
  actionTarget?: string;
  enabled: boolean;
}

export interface EfficiencyVO {
  funnel: Array<{
    stageKey: string;
    stageName: string;
    enteredCount: number;
    passedCount: number;
    rejectedCount: number;
    withdrawnCount: number;
    passRate: number;
  }>;
  processRanks: Array<{
    targetId: string;
    targetName: string;
    completedCount: number;
    avgMs: number;
    p95Ms: number;
    overdueRate: number;
  }>;
  approverRanks: Array<{
    targetId: string;
    targetName: string;
    completedCount: number;
    avgMs: number;
    p95Ms: number;
    overdueRate: number;
  }>;
}

export interface AuditLogVO {
  auditId: string;
  operationType: string;
  targetType: string;
  targetId: string;
  targetName?: string;
  operatorId?: string;
  operatorName?: string;
  operationReason?: string;
  operationDetailsJson?: string;
  operationResult?: string;
  ipAddress?: string;
  createTime?: string;
}
