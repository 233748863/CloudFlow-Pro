import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowDown,
  IconArrowUp,
  IconBolt,
  IconClock,
  IconCopy,
  IconEdit,
  IconGitBranch,
  IconHistory,
  IconListDetails,
  IconPlayerPlay,
  IconPlus,
  IconRefresh,
  IconRotateClockwise,
  IconSearch,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import {
  createAutomationRule,
  deleteAutomationRule,
  getAutomationEventCatalog,
  getAutomationRunDetail,
  getAutomationRules,
  getAutomationRuns,
  replayAutomationRun,
  testRunAutomationRule,
  updateAutomationRule,
  updateAutomationRuleStatus,
  type AutoConditionItem,
  type AutoFlowStep,
  type AutoRuleStatus,
  type AutoRuleVO,
  type AutoRunDetailVO,
  type AutoRunVO,
  type AutoTriggerType,
  type DomainEventCatalogVO,
} from '@/services/system/automation';
import { getErrorMessage } from '@/utils/errorMessage';

const TRIGGER_TYPE_OPTIONS: Array<{ value: AutoTriggerType; label: string }> = [
  { value: 'DOMAIN_EVENT', label: '领域事件触发' },
  { value: 'SCHEDULE_CRON', label: 'Cron 定时触发' },
  { value: 'INBOUND_WEBHOOK', label: '入站 Webhook 触发' },
];

const TRIGGER_LABELS: Record<string, string> = {
  DOMAIN_EVENT: '领域事件',
  SCHEDULE_CRON: 'Cron 定时',
  INBOUND_WEBHOOK: '入站 Webhook',
};

const NODE_TYPE_OPTIONS: Array<{ value: string; label: string; category: 'CONTROL' | 'ACTION' }> = [
  { value: 'CONDITION_BRANCH', label: '条件分支过滤 (Condition)', category: 'CONTROL' },
  { value: 'DELAY', label: '延时等待 (Delay)', category: 'CONTROL' },
  { value: 'LOOP_COLLECTION', label: '集合循环 (Loop ≤100)', category: 'CONTROL' },
  { value: 'SEND_NOTIFICATION', label: '发送统一消息通知', category: 'ACTION' },
  { value: 'CREATE_OA_PROJECT_OR_TASK', label: 'OA 自动建项目/任务', category: 'ACTION' },
  { value: 'CREATE_CRM_ACTIVITY_OR_ENROLL', label: 'CRM 建跟进/加入剧本', category: 'ACTION' },
  { value: 'START_WORKFLOW_INSTANCE', label: '发起工作流审批实例', category: 'ACTION' },
  { value: 'UPDATE_ENTITY_FIELD', label: '更新白名单安全字段', category: 'ACTION' },
  { value: 'HTTP_REQUEST', label: '受控出站 HTTP 请求 (SSRF 防护)', category: 'ACTION' },
];

const NODE_TYPE_LABELS: Record<string, string> = Object.fromEntries(
  NODE_TYPE_OPTIONS.map((item) => [item.value, item.label]),
);

const OPERATOR_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'EQ', label: '等于 (EQ)' },
  { value: 'NEQ', label: '不等于 (NEQ)' },
  { value: 'GT', label: '大于 (GT)' },
  { value: 'GTE', label: '大于等于 (GTE)' },
  { value: 'LT', label: '小于 (LT)' },
  { value: 'LTE', label: '小于等于 (LTE)' },
  { value: 'IN', label: '属于集合 (IN)' },
  { value: 'CONTAINS', label: '包含 (CONTAINS)' },
  { value: 'CHANGED_TO', label: '变更为 (CHANGED_TO)' },
];

const SAFE_ENTITY_FIELD_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'tags', label: '业务标签 (tags)' },
  { value: 'remark', label: '业务备注 (remark)' },
  { value: 'owner_id', label: '负责人 (owner_id)' },
  { value: 'assignee_id', label: '经办人 (assignee_id)' },
  { value: 'priority', label: '优先级 (priority)' },
  { value: 'stage_note', label: '阶段说明 (stage_note)' },
  { value: 'follow_status', label: '跟进状态 (follow_status)' },
  { value: 'category_label', label: '分类标记 (category_label)' },
];

interface RuleFormState {
  ruleId?: number;
  version?: number;
  ruleCode: string;
  ruleName: string;
  description: string;
  triggerType: AutoTriggerType;
  triggerEventType: string;
  cronExpression: string;
  maxRunsPerMinute: string;
  triggerConditions: AutoConditionItem[];
  steps: AutoFlowStep[];
}

function createEmptyStep(index: number, nodeType = 'SEND_NOTIFICATION'): AutoFlowStep {
  return {
    nodeId: `step_${Date.now()}_${index}`,
    nodeName: nodeType === 'CONDITION_BRANCH' ? '业务条件判断' : '发送业务通知',
    nodeType,
    logicOperator: 'AND',
    conditions: nodeType === 'CONDITION_BRANCH' ? [{ field: 'amount', operator: 'GTE', value: '500000' }] : [],
    delayMinutes: nodeType === 'DELAY' ? 30 : undefined,
    collectionField: nodeType === 'LOOP_COLLECTION' ? 'items' : undefined,
    titleTemplate: nodeType === 'SEND_NOTIFICATION' ? '自动化提醒：{{trigger.customerName}}' : '',
    contentTemplate: nodeType === 'SEND_NOTIFICATION' ? '事件已触发，请及时跟进处理。' : '',
    receiverUserIds: [],
    channelTypes: ['INTERNAL'],
    targetModule: 'OA',
    targetAction: 'CREATE_PROJECT',
    entityField: 'tags',
    entityValue: '',
    targetUrl: '',
    httpMethod: 'POST',
    emittedEventType: '',
  };
}

const DEFAULT_RULE_FORM: RuleFormState = {
  ruleCode: '',
  ruleName: '',
  description: '',
  triggerType: 'DOMAIN_EVENT',
  triggerEventType: 'crm.opportunity.won',
  cronExpression: '0 0 9 * * ?',
  maxRunsPerMinute: '60',
  triggerConditions: [],
  steps: [createEmptyStep(1, 'CONDITION_BRANCH'), createEmptyStep(2, 'SEND_NOTIFICATION')],
};

function ruleStatusBadge(status: string): { label: string; tone: BadgeTone } {
  switch (status) {
    case 'ACTIVE':
      return { label: '已启用', tone: 'success' };
    case 'PAUSED':
      return { label: '已暂停', tone: 'warning' };
    default:
      return { label: '草稿', tone: 'neutral' };
  }
}

function runStatusBadge(status: string): { label: string; tone: BadgeTone } {
  switch (status) {
    case 'SUCCESS':
      return { label: '成功', tone: 'success' };
    case 'WAITING':
      return { label: '延时等待', tone: 'info' };
    case 'RUNNING':
      return { label: '执行中', tone: 'info' };
    case 'PARTIAL_FAILED':
      return { label: '部分失败', tone: 'warning' };
    case 'LOOP_BLOCKED':
      return { label: '死循环熔断', tone: 'danger' };
    case 'SKIPPED':
      return { label: '已跳过', tone: 'neutral' };
    default:
      return { label: '失败', tone: 'danger' };
  }
}

function buildSamplePayload(catalog?: DomainEventCatalogVO): string {
  if (!catalog || !catalog.fields || catalog.fields.length === 0) {
    return JSON.stringify({ customerName: '示例客户', amount: 600000, ownerId: 1 }, null, 2);
  }
  const obj: Record<string, string | number> = {};
  for (const field of catalog.fields) {
    if (field.toLowerCase().includes('amount') || field.toLowerCase().includes('score')) {
      obj[field] = 600000;
    } else if (field.toLowerCase().endsWith('id')) {
      obj[field] = 1001;
    } else {
      obj[field] = `sample_${field}`;
    }
  }
  return JSON.stringify(obj, null, 2);
}

export default function AutomationCenterPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('rules');
  const [ruleKeyword, setRuleKeyword] = React.useState('');
  const [ruleStatusFilter, setRuleStatusFilter] = React.useState('ALL');
  const [catalogModuleFilter, setCatalogModuleFilter] = React.useState('ALL');

  const [runPageNum, setRunPageNum] = React.useState(1);
  const [runPageSize, setRunPageSize] = React.useState(20);
  const [runRuleIdFilter, setRunRuleIdFilter] = React.useState<number | undefined>(undefined);
  const [runStatusFilter, setRunStatusFilter] = React.useState('ALL');

  const [editorOpen, setEditorOpen] = React.useState(false);
  const [isEditMode, setIsEditMode] = React.useState(false);
  const [ruleForm, setRuleForm] = React.useState<RuleFormState>(DEFAULT_RULE_FORM);

  const [inboundSecretDialog, setInboundSecretDialog] = React.useState<{
    open: boolean;
    ruleCode: string;
    inboundUrl: string;
    plainSecret: string;
  }>({ open: false, ruleCode: '', inboundUrl: '', plainSecret: '' });

  const [testRunTarget, setTestRunTarget] = React.useState<AutoRuleVO | null>(null);
  const [testPayloadText, setTestPayloadText] = React.useState('{}');
  const [testCascadeDepth, setTestCascadeDepth] = React.useState('0');

  const [runDetailOpen, setRunDetailOpen] = React.useState(false);
  const [activeRunDetail, setActiveRunDetail] = React.useState<AutoRunDetailVO | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<AutoRuleVO | null>(null);

  const catalogQuery = useQuery({
    queryKey: ['automation', 'catalog'],
    queryFn: () => getAutomationEventCatalog({ automationOnly: true }),
  });

  const rulesQuery = useQuery({
    queryKey: ['automation', 'rules', ruleKeyword, ruleStatusFilter],
    queryFn: () =>
      getAutomationRules({
        keyword: ruleKeyword.trim() || undefined,
        status: ruleStatusFilter === 'ALL' ? undefined : ruleStatusFilter,
      }),
  });

  const runsQuery = useQuery({
    queryKey: ['automation', 'runs', runPageNum, runPageSize, runRuleIdFilter, runStatusFilter],
    queryFn: () =>
      getAutomationRuns({
        pageNum: runPageNum,
        pageSize: runPageSize,
        ruleId: runRuleIdFilter,
        status: runStatusFilter === 'ALL' ? undefined : runStatusFilter,
      }),
  });

  const catalogByType = React.useMemo(() => {
    const map = new Map<string, DomainEventCatalogVO>();
    for (const item of catalogQuery.data ?? []) {
      map.set(item.eventType, item);
    }
    return map;
  }, [catalogQuery.data]);

  const selectedEventCatalog = catalogByType.get(ruleForm.triggerEventType);

  const saveRuleMutation = useMutation({
    mutationFn: async () => {
      if (!ruleForm.ruleCode.trim() || !ruleForm.ruleName.trim()) {
        throw new Error('请填写规则编码和规则名称');
      }
      if (ruleForm.steps.length === 0) {
        throw new Error('请至少编排一个自动化步骤');
      }
      const payload = {
        ruleCode: ruleForm.ruleCode.trim(),
        ruleName: ruleForm.ruleName.trim(),
        description: ruleForm.description.trim() || undefined,
        triggerType: ruleForm.triggerType,
        triggerEventType: ruleForm.triggerType === 'DOMAIN_EVENT' ? ruleForm.triggerEventType : undefined,
        cronExpression: ruleForm.triggerType === 'SCHEDULE_CRON' ? ruleForm.cronExpression.trim() : undefined,
        triggerConditions: ruleForm.triggerConditions,
        steps: ruleForm.steps,
        maxRunsPerMinute: Math.max(1, Math.min(300, Number(ruleForm.maxRunsPerMinute) || 60)),
        version: isEditMode ? ruleForm.version : undefined,
      };
      if (isEditMode && ruleForm.ruleId) {
        const updated = await updateAutomationRule(ruleForm.ruleId, payload);
        return { rule: updated, plainInboundSecret: null };
      }
      return createAutomationRule(payload);
    },
    onSuccess: async (res) => {
      toast.success(isEditMode ? '自动化规则已更新' : '自动化规则已创建');
      setEditorOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['automation'] });
      if (res.plainInboundSecret) {
        setInboundSecretDialog({
          open: true,
          ruleCode: res.rule.ruleCode,
          inboundUrl: res.rule.inboundUrl || `/auth/public/automation/inbound/${res.rule.ruleCode}`,
          plainSecret: res.plainInboundSecret,
        });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存自动化规则失败')),
  });

  const toggleStatusMutation = useMutation({
    mutationFn: (params: { rule: AutoRuleVO; nextStatus: AutoRuleStatus }) =>
      updateAutomationRuleStatus(params.rule.ruleId, params.nextStatus, params.rule.version),
    onSuccess: async () => {
      toast.success('规则状态已更新');
      await queryClient.invalidateQueries({ queryKey: ['automation', 'rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '切换状态失败')),
  });

  const deleteRuleMutation = useMutation({
    mutationFn: (ruleId: number) => deleteAutomationRule(ruleId),
    onSuccess: async () => {
      toast.success('自动化规则已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['automation'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除规则失败')),
  });

  const testRunMutation = useMutation({
    mutationFn: () => {
      if (!testRunTarget) {
        throw new Error('请选择要试跑的规则');
      }
      return testRunAutomationRule(testRunTarget.ruleId, {
        payloadJson: testPayloadText,
        cascadeDepth: Math.max(0, Number(testCascadeDepth) || 0),
      });
    },
    onSuccess: async (detail) => {
      toast.success(`试跑完成：${runStatusBadge(detail.run.status).label}`);
      setTestRunTarget(null);
      setActiveRunDetail(detail);
      setRunDetailOpen(true);
      await queryClient.invalidateQueries({ queryKey: ['automation'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '规则试跑失败')),
  });

  const replayRunMutation = useMutation({
    mutationFn: (runId: number) => replayAutomationRun(runId),
    onSuccess: async (detail) => {
      toast.success(`断点重跑已执行：${runStatusBadge(detail.run.status).label}`);
      setActiveRunDetail(detail);
      await queryClient.invalidateQueries({ queryKey: ['automation', 'runs'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '断点重跑失败')),
  });

  const openRunDetail = async (runId: number) => {
    try {
      const detail = await getAutomationRunDetail(runId);
      setActiveRunDetail(detail);
      setRunDetailOpen(true);
    } catch (err) {
      toast.error(getErrorMessage(err, '读取运行轨迹详情失败'));
    }
  };

  const openCreateRule = (presetEventType?: string) => {
    const defaultEvent = presetEventType || catalogQuery.data?.[0]?.eventType || 'crm.opportunity.won';
    setIsEditMode(false);
    setRuleForm({
      ...DEFAULT_RULE_FORM,
      ruleCode: `AUTO_${Date.now().toString().slice(-6)}`,
      triggerEventType: defaultEvent,
      steps: [createEmptyStep(1, 'CONDITION_BRANCH'), createEmptyStep(2, 'SEND_NOTIFICATION')],
    });
    setEditorOpen(true);
  };

  const openEditRule = (rule: AutoRuleVO) => {
    setIsEditMode(true);
    setRuleForm({
      ruleId: rule.ruleId,
      version: rule.version,
      ruleCode: rule.ruleCode,
      ruleName: rule.ruleName,
      description: rule.description || '',
      triggerType: (rule.triggerType as AutoTriggerType) || 'DOMAIN_EVENT',
      triggerEventType: rule.triggerEventType || 'crm.opportunity.won',
      cronExpression: rule.cronExpression || '0 0 9 * * ?',
      maxRunsPerMinute: String(rule.maxRunsPerMinute ?? 60),
      triggerConditions: rule.triggerConditions ?? [],
      steps: rule.steps?.length ? rule.steps : [createEmptyStep(1, 'SEND_NOTIFICATION')],
    });
    setEditorOpen(true);
  };

  const openTestRunDialog = (rule: AutoRuleVO) => {
    const catalog = rule.triggerEventType ? catalogByType.get(rule.triggerEventType) : undefined;
    setTestRunTarget(rule);
    setTestPayloadText(buildSamplePayload(catalog));
    setTestCascadeDepth('0');
  };

  const addStep = (nodeType: string) => {
    setRuleForm((prev) => ({
      ...prev,
      steps: [...prev.steps, createEmptyStep(prev.steps.length + 1, nodeType)],
    }));
  };

  const updateStep = (index: number, patch: Partial<AutoFlowStep>) => {
    setRuleForm((prev) => ({
      ...prev,
      steps: prev.steps.map((s, idx) => (idx === index ? { ...s, ...patch } : s)),
    }));
  };

  const moveStep = (index: number, delta: -1 | 1) => {
    setRuleForm((prev) => {
      const target = index + delta;
      if (target < 0 || target >= prev.steps.length) return prev;
      const next = [...prev.steps];
      [next[index], next[target]] = [next[target], next[index]];
      return { ...prev, steps: next };
    });
  };

  const removeStep = (index: number) => {
    setRuleForm((prev) => ({
      ...prev,
      steps: prev.steps.filter((_, idx) => idx !== index),
    }));
  };

  const copyText = async (value: string, label: string) => {
    try {
      await navigator.clipboard.writeText(value);
      toast.success(`${label}已复制到剪贴板`);
    } catch {
      toast.error('复制失败，请手动选中复制');
    }
  };

  const ruleColumns: CrmTableColumn<AutoRuleVO>[] = [
    {
      key: 'ruleName',
      title: '规则名称 / 编码',
      minWidth: 220,
      render: (row) => (
        <div className="space-y-0.5">
          <div className="font-medium text-foreground">{row.ruleName}</div>
          <div className="font-mono text-[11px] text-muted-foreground">{row.ruleCode}</div>
        </div>
      ),
    },
    {
      key: 'trigger',
      title: '触发方式与订阅事件',
      width: 240,
      render: (row) => (
        <div className="space-y-0.5">
          <Badge tone="info">{TRIGGER_LABELS[row.triggerType] || row.triggerType}</Badge>
          <div className="truncate font-mono text-[11px] text-muted-foreground">
            {row.triggerEventType || row.cronExpression || row.inboundUrl || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'steps',
      title: '编排步骤',
      width: 96,
      align: 'center',
      render: (row) => <Badge tone="neutral">{row.steps?.length ?? 0} 步</Badge>,
    },
    {
      key: 'stats',
      title: '运行 / 失败',
      width: 120,
      align: 'right',
      render: (row) => (
        <span className="tabular-nums text-xs">
          {row.runCount ?? 0} / <span className="text-destructive">{row.failCount ?? 0}</span>
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态 / 启停',
      width: 130,
      render: (row) => {
        const badge = ruleStatusBadge(row.status);
        return (
          <div className="flex items-center gap-2">
            <Switch
              checked={row.status === 'ACTIVE'}
              onCheckedChange={(checked) =>
                toggleStatusMutation.mutate({ rule: row, nextStatus: checked ? 'ACTIVE' : 'PAUSED' })
              }
            />
            <Badge tone={badge.tone}>{badge.label}</Badge>
          </div>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 180,
      pinned: 'right',
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="试跑测试" onClick={() => openTestRunDialog(row)}>
            <IconPlayerPlay className="size-3.5" />
          </Button>
          <Button
            size="icon-xs"
            variant="ghost"
            title="查看运行轨迹"
            onClick={() => {
              setRunRuleIdFilter(row.ruleId);
              setRunPageNum(1);
              setActiveTab('runs');
            }}
          >
            <IconHistory className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑编排" onClick={() => openEditRule(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除规则" onClick={() => setDeleteTarget(row)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const runColumns: CrmTableColumn<AutoRunVO>[] = [
    {
      key: 'ruleName',
      title: '执行规则',
      minWidth: 200,
      render: (row) => (
        <div className="space-y-0.5">
          <div className="font-medium">{row.ruleName}</div>
          <div className="font-mono text-[11px] text-muted-foreground">{row.triggerEventType || row.ruleCode}</div>
        </div>
      ),
    },
    {
      key: 'traceId',
      title: '链路 TraceId / 级联深度',
      width: 210,
      render: (row) => (
        <div className="space-y-0.5">
          <div className="truncate font-mono text-[11px]">{row.traceId}</div>
          <Badge tone={row.cascadeDepth > 5 ? 'danger' : 'neutral'}>Depth = {row.cascadeDepth} / 5</Badge>
        </div>
      ),
    },
    {
      key: 'status',
      title: '执行状态',
      width: 120,
      render: (row) => {
        const badge = runStatusBadge(row.status);
        return <Badge tone={badge.tone}>{badge.label}</Badge>;
      },
    },
    {
      key: 'durationMs',
      title: '耗时',
      width: 90,
      align: 'right',
      render: (row) => <span className="tabular-nums text-xs">{row.durationMs ?? 0} ms</span>,
    },
    {
      key: 'startedTime',
      title: '触发时间',
      width: 165,
      render: (row) => <span className="tabular-nums text-xs text-muted-foreground">{row.startedTime}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 130,
      pinned: 'right',
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => void openRunDetail(row.runId)}>
            轨迹详情
          </Button>
          {(row.status === 'FAILED' || row.status === 'PARTIAL_FAILED') ? (
            <Button
              size="icon-xs"
              variant="ghost"
              title="从失败步骤断点重跑"
              onClick={() => replayRunMutation.mutate(row.runId)}
            >
              <IconRotateClockwise className="size-3.5" />
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  const filteredCatalog = React.useMemo(() => {
    const all = catalogQuery.data ?? [];
    if (catalogModuleFilter === 'ALL') return all;
    return all.filter((item) => item.module === catalogModuleFilter);
  }, [catalogQuery.data, catalogModuleFilter]);

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="跨模块无代码事件自动化引擎"
        subtitle="可视化 Trigger → Condition → Action 编排，内置级联深度=5 死循环与重入熔断防线"
        domain="system"
        actions={
          <>
            <Button
              size="sm"
              variant="outline"
              onClick={() => void queryClient.invalidateQueries({ queryKey: ['automation'] })}
            >
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => openCreateRule()}>
              <IconPlus className="size-3.5" />
              新建自动化规则
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="rules">
              <IconBolt className="mr-1 size-3.5" />
              自动化规则 ({rulesQuery.data?.length ?? 0})
            </TabsTrigger>
            <TabsTrigger value="runs">
              <IconHistory className="mr-1 size-3.5" />
              运行轨迹与重跑
            </TabsTrigger>
            <TabsTrigger value="catalog">
              <IconListDetails className="mr-1 size-3.5" />
              领域事件目录 ({catalogQuery.data?.length ?? 0})
            </TabsTrigger>
          </TabsList>

          <TabsContent value="rules" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-64">
                <IconSearch className="pointer-events-none absolute top-2 left-2.5 size-3.5 text-muted-foreground" />
                <Input
                  className="pl-8"
                  placeholder="搜索规则名称、编码或订阅事件…"
                  value={ruleKeyword}
                  onChange={(e) => setRuleKeyword(e.target.value)}
                />
              </div>
              <Select value={ruleStatusFilter} onValueChange={(v) => setRuleStatusFilter(String(v ?? 'ALL'))}>
                <SelectTrigger className="w-36">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="ACTIVE">已启用</SelectItem>
                  <SelectItem value="DRAFT">草稿</SelectItem>
                  <SelectItem value="PAUSED">已暂停</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <CrmTable
              columns={ruleColumns}
              data={rulesQuery.data ?? []}
              rowKey={(row) => row.ruleId}
              loading={rulesQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="runs" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <Select
                value={runRuleIdFilter ? String(runRuleIdFilter) : 'ALL'}
                onValueChange={(v) => {
                  const val = String(v ?? 'ALL');
                  setRunRuleIdFilter(val === 'ALL' ? undefined : Number(val));
                  setRunPageNum(1);
                }}
              >
                <SelectTrigger className="w-52">
                  <SelectValue placeholder="按规则筛选" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部自动化规则</SelectItem>
                  {(rulesQuery.data ?? []).map((r) => (
                    <SelectItem key={r.ruleId} value={String(r.ruleId)}>
                      {r.ruleName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Select
                value={runStatusFilter}
                onValueChange={(v) => {
                  setRunStatusFilter(String(v ?? 'ALL'));
                  setRunPageNum(1);
                }}
              >
                <SelectTrigger className="w-40">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="SUCCESS">成功</SelectItem>
                  <SelectItem value="PARTIAL_FAILED">部分失败</SelectItem>
                  <SelectItem value="FAILED">失败</SelectItem>
                  <SelectItem value="LOOP_BLOCKED">死循环熔断</SelectItem>
                  <SelectItem value="WAITING">延时等待</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <CrmTable
              columns={runColumns}
              data={runsQuery.data?.items ?? []}
              rowKey={(row) => row.runId}
              loading={runsQuery.isLoading}
              onRowClick={(row) => void openRunDetail(row.runId)}
              footer={
                <Pagination
                  pageNum={runPageNum}
                  pageSize={runPageSize}
                  total={runsQuery.data?.total ?? 0}
                  onPageChange={setRunPageNum}
                  onPageSizeChange={(size) => {
                    setRunPageSize(size);
                    setRunPageNum(1);
                  }}
                />
              }
            />
          </TabsContent>

          <TabsContent value="catalog" className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto">
            <div className="flex flex-wrap items-center gap-2">
              {(['ALL', 'CRM', 'OA', 'HR', 'WORKFLOW'] as const).map((mod) => (
                <Button
                  key={mod}
                  size="xs"
                  variant={catalogModuleFilter === mod ? 'default' : 'outline'}
                  onClick={() => setCatalogModuleFilter(mod)}
                >
                  {mod === 'ALL' ? '全部模块' : mod}
                </Button>
              ))}
            </div>

            <div className="grid grid-cols-1 gap-3 md:grid-cols-2 lg:grid-cols-3">
              {filteredCatalog.map((evt) => (
                <Card key={evt.eventType}>
                  <CardHeader className="pb-2">
                    <div className="flex items-center justify-between gap-2">
                      <CardTitle className="text-sm">{evt.eventName}</CardTitle>
                      <Badge tone="info">{evt.module}</Badge>
                    </div>
                  </CardHeader>
                  <CardContent className="space-y-2 text-xs">
                    <div className="font-mono text-muted-foreground">{evt.eventType}</div>
                    <p className="text-muted-foreground">{evt.description || '跨模块标准业务领域事件'}</p>
                    <div className="flex flex-wrap gap-1">
                      {(evt.fields ?? []).map((f) => (
                        <Badge key={f} tone="neutral" className="font-mono text-[10px]">
                          {f}
                        </Badge>
                      ))}
                    </div>
                    <div className="pt-1">
                      <Button size="xs" variant="outline" onClick={() => openCreateRule(evt.eventType)}>
                        <IconPlus className="size-3" />
                        以此事件创建规则
                      </Button>
                    </div>
                  </CardContent>
                </Card>
              ))}
            </div>
          </TabsContent>
        </Tabs>
      </div>

      {/* 可视化 Trigger -> Condition -> Action 编排抽屉 */}
      <DetailDrawer
        open={editorOpen}
        onOpenChange={setEditorOpen}
        size="xl"
        title={isEditMode ? '编辑无代码自动化规则' : '新建无代码自动化规则'}
        description="按竖向流编排触发器（Trigger）与后续条件/延时/循环/跨模块动作（Action）"
        footer={
          <>
            <Button variant="outline" size="sm" onClick={() => setEditorOpen(false)}>
              取消
            </Button>
            <Button size="sm" disabled={saveRuleMutation.isPending} onClick={() => saveRuleMutation.mutate()}>
              {isEditMode ? '保存修改' : '创建规则'}
            </Button>
          </>
        }
      >
        <div className="space-y-4 text-xs">
          {/* 基本信息 */}
          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="text-xs font-semibold">1. 规则标识与限流护栏</CardTitle>
            </CardHeader>
            <CardContent className="grid grid-cols-1 gap-3 md:grid-cols-3">
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">规则编码 *</label>
                <Input
                  disabled={isEditMode}
                  value={ruleForm.ruleCode}
                  onChange={(e) => setRuleForm((p) => ({ ...p, ruleCode: e.target.value }))}
                  placeholder="如 CRM_WON_TO_OA_PROJECT"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">规则名称 *</label>
                <Input
                  value={ruleForm.ruleName}
                  onChange={(e) => setRuleForm((p) => ({ ...p, ruleName: e.target.value }))}
                  placeholder="如 商机赢单自动建交付项目"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">单规则每分钟上限 (1~300)</label>
                <Input
                  type="number"
                  min={1}
                  max={300}
                  value={ruleForm.maxRunsPerMinute}
                  onChange={(e) => setRuleForm((p) => ({ ...p, maxRunsPerMinute: e.target.value }))}
                />
              </div>
              <div className="space-y-1 md:col-span-3">
                <label className="font-medium text-muted-foreground">业务说明</label>
                <Input
                  value={ruleForm.description}
                  onChange={(e) => setRuleForm((p) => ({ ...p, description: e.target.value }))}
                  placeholder="描述该自动化规则的业务目标与影响范围"
                />
              </div>
            </CardContent>
          </Card>

          {/* Trigger 配置卡片 */}
          <Card>
            <CardHeader className="pb-2">
              <div className="flex items-center justify-between">
                <CardTitle className="flex items-center gap-1.5 text-xs font-semibold">
                  <IconBolt className="size-3.5 text-primary" />
                  2. 触发器（Trigger）
                </CardTitle>
                <Badge tone="info">{TRIGGER_LABELS[ruleForm.triggerType]}</Badge>
              </div>
            </CardHeader>
            <CardContent className="space-y-3">
              <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">触发类型</label>
                  <Select
                    value={ruleForm.triggerType}
                    onValueChange={(v) => setRuleForm((p) => ({ ...p, triggerType: String(v ?? 'DOMAIN_EVENT') as AutoTriggerType }))}
                  >
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {TRIGGER_TYPE_OPTIONS.map((opt) => (
                        <SelectItem key={opt.value} value={opt.value}>
                          {opt.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>

                {ruleForm.triggerType === 'DOMAIN_EVENT' ? (
                  <div className="space-y-1">
                    <label className="font-medium text-muted-foreground">订阅标准领域事件 *</label>
                    <Select
                      value={ruleForm.triggerEventType}
                      onValueChange={(v) => setRuleForm((p) => ({ ...p, triggerEventType: String(v ?? '') }))}
                    >
                      <SelectTrigger>
                        <SelectValue placeholder="选择领域事件" />
                      </SelectTrigger>
                      <SelectContent>
                        {(catalogQuery.data ?? []).map((evt) => (
                          <SelectItem key={evt.eventType} value={evt.eventType}>
                            [{evt.module}] {evt.eventName} ({evt.eventType})
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                ) : ruleForm.triggerType === 'SCHEDULE_CRON' ? (
                  <div className="space-y-1">
                    <label className="font-medium text-muted-foreground">Cron 表达式 *</label>
                    <Input
                      value={ruleForm.cronExpression}
                      onChange={(e) => setRuleForm((p) => ({ ...p, cronExpression: e.target.value }))}
                      placeholder="0 0 9 * * ?"
                    />
                  </div>
                ) : (
                  <Alert variant="info">
                    <AlertTitle>专属入站地址与 HMAC 密钥</AlertTitle>
                    <AlertDescription>
                      创建保存后自动生成租户专属入站 URL 与一次性签名密钥，外部系统须使用 Standard Webhooks HMAC-SHA256 签名调用。
                    </AlertDescription>
                  </Alert>
                )}
              </div>

              {selectedEventCatalog && ruleForm.triggerType === 'DOMAIN_EVENT' ? (
                <div className="rounded border border-border bg-muted/30 p-2.5">
                  <div className="mb-1.5 text-[11px] font-medium text-muted-foreground">
                    当前事件可用插值变量（可在下方步骤模板中使用 {'{{trigger.字段名}}'}）：
                  </div>
                  <div className="flex flex-wrap gap-1">
                    {selectedEventCatalog.fields.map((f) => (
                      <Button
                        key={f}
                        type="button"
                        size="xs"
                        variant="outline"
                        className="h-6 font-mono text-[11px]"
                        onClick={() => void copyText(`{{trigger.${f}}}`, `变量 {{trigger.${f}}}`)}
                      >
                        {`{{trigger.${f}}}`}
                      </Button>
                    ))}
                  </div>
                </div>
              ) : null}
            </CardContent>
          </Card>

          {/* Condition / Action 竖向流程步骤编排 */}
          <div className="space-y-2.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-1.5 text-xs font-semibold">
                <IconGitBranch className="size-3.5 text-primary" />
                3. 编排流程步骤（Condition → Action，共 {ruleForm.steps.length} 步）
              </div>
              <div className="flex flex-wrap items-center gap-1.5">
                <Button type="button" size="xs" variant="outline" onClick={() => addStep('CONDITION_BRANCH')}>
                  + 条件分支
                </Button>
                <Button type="button" size="xs" variant="outline" onClick={() => addStep('DELAY')}>
                  + 延时等待
                </Button>
                <Button type="button" size="xs" variant="outline" onClick={() => addStep('SEND_NOTIFICATION')}>
                  + 发送通知
                </Button>
                <Button type="button" size="xs" variant="outline" onClick={() => addStep('CREATE_OA_PROJECT_OR_TASK')}>
                  + OA 建项目/任务
                </Button>
                <Button type="button" size="xs" variant="outline" onClick={() => addStep('HTTP_REQUEST')}>
                  + 受控 HTTP
                </Button>
              </div>
            </div>

            {ruleForm.steps.map((step, idx) => (
              <Card key={step.nodeId}>
                <CardHeader className="pb-2">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Badge tone={step.nodeType === 'CONDITION_BRANCH' ? 'purple' : 'info'}>
                        步骤 {idx + 1}
                      </Badge>
                      <span className="font-medium">{step.nodeName || NODE_TYPE_LABELS[step.nodeType]}</span>
                    </div>
                    <div className="flex items-center gap-1">
                      <Button
                        type="button"
                        size="icon-xs"
                        variant="ghost"
                        disabled={idx === 0}
                        onClick={() => moveStep(idx, -1)}
                      >
                        <IconArrowUp className="size-3.5" />
                      </Button>
                      <Button
                        type="button"
                        size="icon-xs"
                        variant="ghost"
                        disabled={idx === ruleForm.steps.length - 1}
                        onClick={() => moveStep(idx, 1)}
                      >
                        <IconArrowDown className="size-3.5" />
                      </Button>
                      <Button
                        type="button"
                        size="icon-xs"
                        variant="ghost"
                        disabled={ruleForm.steps.length <= 1}
                        onClick={() => removeStep(idx)}
                      >
                        <IconTrash className="size-3.5 text-destructive" />
                      </Button>
                    </div>
                  </div>
                </CardHeader>
                <CardContent className="space-y-3">
                  <div className="grid grid-cols-1 gap-2.5 md:grid-cols-2">
                    <div className="space-y-1">
                      <label className="text-muted-foreground">节点名称 *</label>
                      <Input
                        value={step.nodeName}
                        onChange={(e) => updateStep(idx, { nodeName: e.target.value })}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-muted-foreground">节点类型</label>
                      <Select
                        value={step.nodeType}
                        onValueChange={(v) => {
                          const nextType = String(v ?? 'SEND_NOTIFICATION');
                          updateStep(idx, {
                            nodeType: nextType,
                            conditions:
                              nextType === 'CONDITION_BRANCH' && !(step.conditions?.length)
                                ? [{ field: 'amount', operator: 'GTE', value: '500000' }]
                                : step.conditions,
                          });
                        }}
                      >
                        <SelectTrigger>
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {NODE_TYPE_OPTIONS.map((opt) => (
                            <SelectItem key={opt.value} value={opt.value}>
                              {opt.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                  </div>

                  {step.nodeType === 'CONDITION_BRANCH' ? (
                    <div className="space-y-2 rounded border border-border bg-muted/20 p-2.5">
                      <div className="flex items-center justify-between">
                        <span className="font-medium text-muted-foreground">白名单条件过滤（严禁自由脚本 eval）</span>
                        <div className="flex items-center gap-2">
                          <Select
                            value={step.logicOperator || 'AND'}
                            onValueChange={(v) => updateStep(idx, { logicOperator: String(v ?? 'AND') })}
                          >
                            <SelectTrigger className="h-7 w-28">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="AND">满足全部 (AND)</SelectItem>
                              <SelectItem value="OR">满足任一 (OR)</SelectItem>
                            </SelectContent>
                          </Select>
                          <Button
                            type="button"
                            size="xs"
                            variant="outline"
                            onClick={() =>
                              updateStep(idx, {
                                conditions: [...(step.conditions ?? []), { field: '', operator: 'EQ', value: '' }],
                              })
                            }
                          >
                            + 条件项
                          </Button>
                        </div>
                      </div>
                      {(step.conditions ?? []).map((cond, cIdx) => (
                        <div key={cIdx} className="grid grid-cols-12 items-center gap-2">
                          <Input
                            className="col-span-4"
                            placeholder="字段路径，如 amount"
                            value={cond.field}
                            onChange={(e) => {
                              const nextConds = (step.conditions ?? []).map((c, i) =>
                                i === cIdx ? { ...c, field: e.target.value } : c,
                              );
                              updateStep(idx, { conditions: nextConds });
                            }}
                          />
                          <div className="col-span-4">
                            <Select
                              value={cond.operator}
                              onValueChange={(v) => {
                                const nextConds = (step.conditions ?? []).map((c, i) =>
                                  i === cIdx ? { ...c, operator: String(v ?? 'EQ') } : c,
                                );
                                updateStep(idx, { conditions: nextConds });
                              }}
                            >
                              <SelectTrigger>
                                <SelectValue />
                              </SelectTrigger>
                              <SelectContent>
                                {OPERATOR_OPTIONS.map((op) => (
                                  <SelectItem key={op.value} value={op.value}>
                                    {op.label}
                                  </SelectItem>
                                ))}
                              </SelectContent>
                            </Select>
                          </div>
                          <Input
                            className="col-span-3"
                            placeholder="期望值"
                            value={cond.value ?? ''}
                            onChange={(e) => {
                              const nextConds = (step.conditions ?? []).map((c, i) =>
                                i === cIdx ? { ...c, value: e.target.value } : c,
                              );
                              updateStep(idx, { conditions: nextConds });
                            }}
                          />
                          <Button
                            type="button"
                            size="icon-xs"
                            variant="ghost"
                            className="col-span-1"
                            onClick={() =>
                              updateStep(idx, {
                                conditions: (step.conditions ?? []).filter((_, i) => i !== cIdx),
                              })
                            }
                          >
                            <IconTrash className="size-3.5 text-destructive" />
                          </Button>
                        </div>
                      ))}
                    </div>
                  ) : null}

                  {step.nodeType === 'DELAY' ? (
                    <div className="flex items-center gap-2">
                      <IconClock className="size-4 text-muted-foreground" />
                      <span>延时等待</span>
                      <Input
                        className="w-28"
                        type="number"
                        min={1}
                        max={43200}
                        value={String(step.delayMinutes ?? 30)}
                        onChange={(e) => updateStep(idx, { delayMinutes: Number(e.target.value) || 1 })}
                      />
                      <span>分钟后异步唤醒继续执行后续步骤</span>
                    </div>
                  ) : null}

                  {step.nodeType === 'LOOP_COLLECTION' ? (
                    <div className="grid grid-cols-2 gap-2.5">
                      <div className="space-y-1">
                        <label className="text-muted-foreground">集合数组字段路径（单次上限 100 条）</label>
                        <Input
                          value={step.collectionField ?? ''}
                          onChange={(e) => updateStep(idx, { collectionField: e.target.value })}
                          placeholder="如 items"
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="text-muted-foreground">迭代项渲染模板</label>
                        <Input
                          value={step.contentTemplate ?? ''}
                          onChange={(e) => updateStep(idx, { contentTemplate: e.target.value })}
                          placeholder="如 明细：{{name}}"
                        />
                      </div>
                    </div>
                  ) : null}

                  {step.nodeType === 'SEND_NOTIFICATION' ? (
                    <div className="grid grid-cols-1 gap-2.5 md:grid-cols-2">
                      <div className="space-y-1">
                        <label className="text-muted-foreground">消息标题模板</label>
                        <Input
                          value={step.titleTemplate ?? ''}
                          onChange={(e) => updateStep(idx, { titleTemplate: e.target.value })}
                          placeholder="如 商机赢单：{{trigger.customerName}}"
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="text-muted-foreground">接收人用户 ID（逗号分隔）</label>
                        <Input
                          value={(step.receiverUserIds ?? []).join(',')}
                          onChange={(e) => {
                            const ids = e.target.value
                              .split(',')
                              .map((s) => Number(s.trim()))
                              .filter((n) => Number.isFinite(n) && n > 0);
                            updateStep(idx, { receiverUserIds: ids });
                          }}
                          placeholder="如 1,2"
                        />
                      </div>
                      <div className="space-y-1 md:col-span-2">
                        <label className="text-muted-foreground">消息正文模板</label>
                        <Textarea
                          rows={2}
                          value={step.contentTemplate ?? ''}
                          onChange={(e) => updateStep(idx, { contentTemplate: e.target.value })}
                          placeholder="支持 {{trigger.xxx}} 字段变量插值"
                        />
                      </div>
                    </div>
                  ) : null}

                  {step.nodeType === 'CREATE_OA_PROJECT_OR_TASK' ||
                  step.nodeType === 'CREATE_CRM_ACTIVITY_OR_ENROLL' ||
                  step.nodeType === 'START_WORKFLOW_INSTANCE' ? (
                    <div className="grid grid-cols-1 gap-2.5 md:grid-cols-3">
                      <div className="space-y-1">
                        <label className="text-muted-foreground">目标模块</label>
                        <Input
                          value={step.targetModule ?? ''}
                          onChange={(e) => updateStep(idx, { targetModule: e.target.value })}
                          placeholder="OA / CRM / WORKFLOW"
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="text-muted-foreground">动作编码 / 流程 Key</label>
                        <Input
                          value={step.targetAction ?? ''}
                          onChange={(e) => updateStep(idx, { targetAction: e.target.value })}
                          placeholder="如 CREATE_PROJECT"
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="text-muted-foreground">可选派生事件（受深度=5防线保护）</label>
                        <Input
                          value={step.emittedEventType ?? ''}
                          onChange={(e) => updateStep(idx, { emittedEventType: e.target.value })}
                          placeholder="如 oa.project.milestone_delayed"
                        />
                      </div>
                      <div className="space-y-1 md:col-span-3">
                        <label className="text-muted-foreground">单据标题模板</label>
                        <Input
                          value={step.titleTemplate ?? ''}
                          onChange={(e) => updateStep(idx, { titleTemplate: e.target.value })}
                          placeholder="如 {{trigger.customerName}}-交付项目"
                        />
                      </div>
                    </div>
                  ) : null}

                  {step.nodeType === 'UPDATE_ENTITY_FIELD' ? (
                    <div className="grid grid-cols-1 gap-2.5 md:grid-cols-3">
                      <div className="space-y-1">
                        <label className="text-muted-foreground">目标模块</label>
                        <Input
                          value={step.targetModule ?? ''}
                          onChange={(e) => updateStep(idx, { targetModule: e.target.value })}
                          placeholder="CRM / OA / HR"
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="text-muted-foreground">白名单安全字段</label>
                        <Select
                          value={step.entityField || 'tags'}
                          onValueChange={(v) => updateStep(idx, { entityField: String(v ?? 'tags') })}
                        >
                          <SelectTrigger>
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            {SAFE_ENTITY_FIELD_OPTIONS.map((f) => (
                              <SelectItem key={f.value} value={f.value}>
                                {f.label}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      </div>
                      <div className="space-y-1">
                        <label className="text-muted-foreground">目标值模板</label>
                        <Input
                          value={step.entityValue ?? ''}
                          onChange={(e) => updateStep(idx, { entityValue: e.target.value })}
                          placeholder="如 重点VIP"
                        />
                      </div>
                    </div>
                  ) : null}

                  {step.nodeType === 'HTTP_REQUEST' ? (
                    <div className="grid grid-cols-1 gap-2.5 md:grid-cols-4">
                      <div className="space-y-1">
                        <label className="text-muted-foreground">方法</label>
                        <Select
                          value={step.httpMethod || 'POST'}
                          onValueChange={(v) => updateStep(idx, { httpMethod: String(v ?? 'POST') })}
                        >
                          <SelectTrigger>
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="POST">POST</SelectItem>
                            <SelectItem value="PUT">PUT</SelectItem>
                            <SelectItem value="GET">GET</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>
                      <div className="space-y-1 md:col-span-3">
                        <label className="text-muted-foreground">目标 HTTPS URL（自动拦截内网/回环/元数据 SSRF）</label>
                        <Input
                          value={step.targetUrl ?? ''}
                          onChange={(e) => updateStep(idx, { targetUrl: e.target.value })}
                          placeholder="https://api.partner.example.com/hook"
                        />
                      </div>
                    </div>
                  ) : null}
                </CardContent>
              </Card>
            ))}
          </div>
        </div>
      </DetailDrawer>

      {/* 入站密钥一次性提示弹窗 */}
      <Dialog
        open={inboundSecretDialog.open}
        onOpenChange={(open) => setInboundSecretDialog((p) => ({ ...p, open }))}
      >
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>入站 Webhook 触发密钥（仅显示一次）</DialogTitle>
            <DialogDescription>
              请立即保存以下签名密钥，系统采用 AES-GCM 密文存储，关闭弹窗后无法再次查看明文。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <div className="font-medium text-muted-foreground">入站 URL</div>
              <div className="flex items-center gap-2">
                <Input readOnly value={inboundSecretDialog.inboundUrl} className="font-mono" />
                <Button size="xs" variant="outline" onClick={() => void copyText(inboundSecretDialog.inboundUrl, '入站 URL')}>
                  <IconCopy className="size-3.5" />
                </Button>
              </div>
            </div>
            <div className="space-y-1">
              <div className="font-medium text-muted-foreground">HMAC-SHA256 验签密钥</div>
              <div className="flex items-center gap-2">
                <Input readOnly value={inboundSecretDialog.plainSecret} className="font-mono" />
                <Button size="xs" variant="outline" onClick={() => void copyText(inboundSecretDialog.plainSecret, '签名密钥')}>
                  <IconCopy className="size-3.5" />
                </Button>
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button size="sm" onClick={() => setInboundSecretDialog((p) => ({ ...p, open: false }))}>
              我已安全保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 规则试跑测试弹窗 */}
      <Dialog open={Boolean(testRunTarget)} onOpenChange={(open) => !open && setTestRunTarget(null)}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>试跑自动化规则：{testRunTarget?.ruleName}</DialogTitle>
            <DialogDescription>
              以模拟载荷执行当前编排流并生成完整步骤轨迹，可手动调整级联深度以验证 Depth=5 死循环熔断防线。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模拟触发载荷 JSON</label>
              <Textarea
                rows={7}
                className="font-mono text-xs"
                value={testPayloadText}
                onChange={(e) => setTestPayloadText(e.target.value)}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模拟级联深度 cascadeDepth（超过 5 触发 LOOP_BLOCKED 熔断）</label>
              <Input
                type="number"
                min={0}
                max={10}
                value={testCascadeDepth}
                onChange={(e) => setTestCascadeDepth(e.target.value)}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTestRunTarget(null)}>
              取消
            </Button>
            <Button size="sm" disabled={testRunMutation.isPending} onClick={() => testRunMutation.mutate()}>
              <IconPlayerPlay className="size-3.5" />
              立即试跑
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 运行轨迹详情与失败步骤断点重跑抽屉 */}
      <DetailDrawer
        open={runDetailOpen}
        onOpenChange={setRunDetailOpen}
        size="lg"
        title={activeRunDetail ? `运行轨迹 #${activeRunDetail.run.runId} · ${activeRunDetail.run.ruleName}` : '运行轨迹详情'}
        description={activeRunDetail ? `TraceId: ${activeRunDetail.run.traceId} · 级联深度 ${activeRunDetail.run.cascadeDepth}/5` : undefined}
        headerExtra={
          activeRunDetail &&
          (activeRunDetail.run.status === 'FAILED' || activeRunDetail.run.status === 'PARTIAL_FAILED') ? (
            <Button
              size="xs"
              disabled={replayRunMutation.isPending}
              onClick={() => replayRunMutation.mutate(activeRunDetail.run.runId)}
            >
              <IconRotateClockwise className="size-3.5" />
              从失败步骤断点重跑
            </Button>
          ) : null
        }
      >
        {activeRunDetail ? (
          <div className="space-y-4 text-xs">
            <div className="grid grid-cols-2 gap-2.5 md:grid-cols-4">
              <div className="rounded border border-border bg-muted/20 p-2.5">
                <div className="text-muted-foreground">状态</div>
                <div className="mt-1">
                  <Badge tone={runStatusBadge(activeRunDetail.run.status).tone}>
                    {runStatusBadge(activeRunDetail.run.status).label}
                  </Badge>
                </div>
              </div>
              <div className="rounded border border-border bg-muted/20 p-2.5">
                <div className="text-muted-foreground">总耗时</div>
                <div className="mt-1 font-semibold tabular-nums">{activeRunDetail.run.durationMs} ms</div>
              </div>
              <div className="rounded border border-border bg-muted/20 p-2.5">
                <div className="text-muted-foreground">级联深度</div>
                <div className="mt-1 font-semibold tabular-nums">{activeRunDetail.run.cascadeDepth} / 5</div>
              </div>
              <div className="rounded border border-border bg-muted/20 p-2.5">
                <div className="text-muted-foreground">触发时间</div>
                <div className="mt-1 tabular-nums">{activeRunDetail.run.startedTime}</div>
              </div>
            </div>

            {activeRunDetail.run.errorMessage ? (
              <Alert variant="error">
                <AlertTitle>执行异常 / 熔断原因</AlertTitle>
                <AlertDescription>{activeRunDetail.run.errorMessage}</AlertDescription>
              </Alert>
            ) : null}

            <div className="space-y-1">
              <div className="font-medium text-muted-foreground">脱敏触发载荷快照</div>
              <pre className="max-h-36 overflow-auto rounded border border-border bg-muted/30 p-2.5 font-mono text-[11px]">
                {activeRunDetail.run.triggerPayloadJson || '{}'}
              </pre>
            </div>

            <div className="space-y-2">
              <div className="font-medium text-foreground">步骤执行明细（{activeRunDetail.steps.length}）</div>
              {activeRunDetail.steps.length === 0 ? (
                <div className="rounded border border-dashed border-border p-4 text-center text-muted-foreground">
                  无步骤执行记录（可能已在入口被死循环熔断或限流拦截）
                </div>
              ) : (
                activeRunDetail.steps.map((step) => {
                  const sBadge = runStatusBadge(step.status);
                  return (
                    <Card key={step.stepRunId}>
                      <CardHeader className="pb-1.5">
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <Badge tone="neutral">#{step.stepOrder}</Badge>
                            <span className="font-medium">{step.nodeName || step.nodeId}</span>
                            <span className="font-mono text-[11px] text-muted-foreground">{step.nodeType}</span>
                          </div>
                          <div className="flex items-center gap-2">
                            <span className="tabular-nums text-muted-foreground">{step.durationMs} ms</span>
                            <Badge tone={sBadge.tone}>{sBadge.label}</Badge>
                          </div>
                        </div>
                      </CardHeader>
                      <CardContent className="space-y-2">
                        {step.errorMessage ? (
                          <div className="rounded bg-destructive/10 px-2.5 py-1.5 text-destructive">
                            {step.errorMessage}
                          </div>
                        ) : null}
                        <div className="grid grid-cols-1 gap-2 md:grid-cols-2">
                          <div>
                            <div className="mb-1 text-[11px] text-muted-foreground">输入快照</div>
                            <pre className="max-h-28 overflow-auto rounded border border-border bg-muted/20 p-2 font-mono text-[11px]">
                              {step.inputSnapshotJson || '{}'}
                            </pre>
                          </div>
                          <div>
                            <div className="mb-1 text-[11px] text-muted-foreground">输出快照</div>
                            <pre className="max-h-28 overflow-auto rounded border border-border bg-muted/20 p-2 font-mono text-[11px]">
                              {step.outputSnapshotJson || '{}'}
                            </pre>
                          </div>
                        </div>
                      </CardContent>
                    </Card>
                  );
                })
              )}
            </div>
          </div>
        ) : null}
      </DetailDrawer>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="删除自动化规则"
        description={`确定要删除规则「${deleteTarget?.ruleName ?? ''}」吗？`}
        alertTitle="高风险操作审计"
        alertMessage="删除后该规则将立即停止响应领域事件并写入高危审计日志。"
        destructive
        confirmLabel="确认删除"
        loading={deleteRuleMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) {
            deleteRuleMutation.mutate(deleteTarget.ruleId);
          }
        }}
      />
    </div>
  );
}
