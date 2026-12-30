import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconEdit,
  IconPlayerPlay,
  IconPlus,
  IconRefresh,
  IconRotateClockwise,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { toast } from '@/components/ui/toast';
import {
  createBusinessRule,
  createBusinessRuleDraft,
  evaluateBusinessRule,
  getBusinessRuleHitRecords,
  getBusinessRulePage,
  getBusinessRuleVersions,
  publishBusinessRuleVersion,
  rollbackBusinessRuleVersion,
  setBusinessRuleEnabled,
  type BusinessRuleHitRecordVO,
  type BusinessRuleVO,
  type BusinessRuleVersionVO,
  type RuleEvaluateResultVO,
} from '@/services/system/config';
import { getErrorMessage } from '@/utils/errorMessage';
import { BIZ_MODULE_LABELS, COMMON_STATUS_LABELS, OA_BIZ_TYPE_LABELS, RULE_EFFECT_LABELS, labelOf } from '@/lib/enum-labels';

function ruleResultTone(result?: string | null): 'danger' | 'warning' | 'success' {
  const key = String(result ?? '').trim().toUpperCase();
  if (['BLOCK', 'BLOCKED', 'REJECT', 'REJECTED', 'DENY', '拦截', '驳回'].includes(key)) {
    return 'danger';
  }
  if (['WARN', 'WARNING', 'ALERT', '预警', '告警'].includes(key)) {
    return 'warning';
  }
  return 'success';
}

interface RuleConditionItem {
  field: string;
  op: string;
  value: string;
}

interface RuleFormState {
  id?: number;
  ruleCode: string;
  ruleName: string;
  module: string;
  thresholdValue: string;
  effect: string;
  priority: string;
  remark: string;
  logic: 'AND' | 'OR';
  conditions: RuleConditionItem[];
}

const DEFAULT_FORM: RuleFormState = {
  ruleCode: '',
  ruleName: '',
  module: 'OA',
  thresholdValue: '10000',
  effect: 'WARN',
  priority: '100',
  remark: '',
  logic: 'AND',
  conditions: [],
};

const OPERATORS = [
  { value: '>=', label: '大于等于 (>=)' },
  { value: '>', label: '大于 (>)' },
  { value: '<=', label: '小于等于 (<=)' },
  { value: '<', label: '小于 (<)' },
  { value: '==', label: '等于 (==)' },
  { value: '!=', label: '不等于 (!=)' },
  { value: 'IN', label: '包含于 (IN, 逗号分隔)' },
  { value: 'CONTAINS', label: '文本包含 (CONTAINS)' },
];

function parseConditionExpression(raw?: string): { logic: 'AND' | 'OR'; conditions: RuleConditionItem[] } {
  if (!raw) return { logic: 'AND', conditions: [] };
  try {
    const parsed = JSON.parse(raw) as { logic?: string; conditions?: RuleConditionItem[] };
    return {
      logic: parsed.logic === 'OR' ? 'OR' : 'AND',
      conditions: Array.isArray(parsed.conditions) ? parsed.conditions : [],
    };
  } catch {
    return { logic: 'AND', conditions: [] };
  }
}

export default function BusinessRulePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('rules');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [moduleFilter, setModuleFilter] = React.useState('ALL');
  const [ruleCodeFilter, setRuleCodeFilter] = React.useState('');

  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [dialogMode, setDialogMode] = React.useState<'create' | 'draft'>('create');
  const [form, setForm] = React.useState<RuleFormState>(DEFAULT_FORM);

  const [evalTarget, setEvalTarget] = React.useState<BusinessRuleVO | null>(null);
  const [evalActualValue, setEvalActualValue] = React.useState('10000');
  const [evalContextJson, setEvalContextJson] = React.useState('{"amount": 10000}');
  const [evalResult, setEvalResult] = React.useState<RuleEvaluateResultVO | null>(null);

  const rulesQuery = useQuery({
    queryKey: ['rules', 'list', pageNum, pageSize, moduleFilter, ruleCodeFilter],
    queryFn: () =>
      getBusinessRulePage({
        pageNum,
        pageSize,
        module: moduleFilter === 'ALL' ? undefined : moduleFilter,
        ruleCode: ruleCodeFilter.trim() || undefined,
      }),
    enabled: activeTab === 'rules',
  });

  const versionsQuery = useQuery({
    queryKey: ['rules', 'versions', pageNum, pageSize, ruleCodeFilter],
    queryFn: () =>
      getBusinessRuleVersions({
        pageNum,
        pageSize,
        ruleCode: ruleCodeFilter.trim() || undefined,
      }),
    enabled: activeTab === 'versions',
  });

  const hitsQuery = useQuery({
    queryKey: ['rules', 'hits', pageNum, pageSize, ruleCodeFilter],
    queryFn: () =>
      getBusinessRuleHitRecords({
        pageNum,
        pageSize,
        ruleCode: ruleCodeFilter.trim() || undefined,
      }),
    enabled: activeTab === 'hits',
  });

  const saveRuleMutation = useMutation({
    mutationFn: async () => {
      if (!form.ruleCode.trim() || !form.ruleName.trim()) {
        throw new Error('请填写规则编码和名称');
      }
      const validConditions = form.conditions.filter((c) => c.field.trim() && c.value.trim());
      const conditionExpression = validConditions.length > 0
        ? JSON.stringify({ logic: form.logic, conditions: validConditions })
        : '';
      const payload = {
        id: dialogMode === 'draft' ? form.id : undefined,
        ruleCode: form.ruleCode.trim(),
        ruleName: form.ruleName.trim(),
        module: form.module,
        thresholdValue: Number(form.thresholdValue) || 0,
        effect: form.effect,
        priority: Number(form.priority) || 100,
        remark: form.remark.trim() || undefined,
        conditionExpression: conditionExpression || undefined,
      };
      if (dialogMode === 'draft') {
        await createBusinessRuleDraft(payload);
      } else {
        await createBusinessRule(payload);
      }
    },
    onSuccess: async () => {
      toast.success(dialogMode === 'draft' ? '新版本草稿已生成，请在版本流中发布生效' : '业务规则已创建并发布');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存业务规则失败')),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: number }) => setBusinessRuleEnabled(id, enabled),
    onSuccess: async () => {
      toast.success('规则状态已更新');
      await queryClient.invalidateQueries({ queryKey: ['rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '切换状态失败')),
  });

  const publishMutation = useMutation({
    mutationFn: (versionId: number) => publishBusinessRuleVersion(versionId),
    onSuccess: async () => {
      toast.success('规则版本已发布生效');
      await queryClient.invalidateQueries({ queryKey: ['rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发布失败')),
  });

  const rollbackMutation = useMutation({
    mutationFn: ({ ruleId, versionId }: { ruleId: number; versionId: number }) =>
      rollbackBusinessRuleVersion(ruleId, versionId),
    onSuccess: async () => {
      toast.success('已回滚至所选历史版本并发布生效');
      await queryClient.invalidateQueries({ queryKey: ['rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '版本回滚失败')),
  });

  const evaluateMutation = useMutation({
    mutationFn: () => {
      if (!evalTarget) throw new Error('未选择测试规则');
      let ctx: Record<string, unknown> = {};
      if (evalContextJson.trim()) {
        ctx = JSON.parse(evalContextJson) as Record<string, unknown>;
      }
      return evaluateBusinessRule({
        module: evalTarget.module,
        ruleCode: evalTarget.ruleCode,
        actualValue: Number(evalActualValue) || 0,
        context: ctx,
        recordHit: false,
      });
    },
    onSuccess: (res) => setEvalResult(res),
    onError: (err) => toast.error(getErrorMessage(err, '规则模拟测试失败（请检查 JSON 格式）')),
  });

  const openCreate = () => {
    setDialogMode('create');
    setForm(DEFAULT_FORM);
    setDialogOpen(true);
  };

  const openEditDraft = (row: BusinessRuleVO) => {
    const parsed = parseConditionExpression(row.conditionExpression);
    setDialogMode('draft');
    setForm({
      id: row.id,
      ruleCode: row.ruleCode,
      ruleName: row.ruleName,
      module: row.module,
      thresholdValue: String(row.thresholdValue ?? 0),
      effect: row.effect,
      priority: String(row.priority ?? 100),
      remark: row.remark || '',
      logic: parsed.logic,
      conditions: parsed.conditions,
    });
    setDialogOpen(true);
  };

  const openSimulator = (row: BusinessRuleVO) => {
    setEvalTarget(row);
    setEvalActualValue(String(row.thresholdValue ?? 0));
    const parsed = parseConditionExpression(row.conditionExpression);
    if (parsed.conditions.length > 0) {
      const sample: Record<string, unknown> = {};
      for (const c of parsed.conditions) {
        sample[c.field] = Number.isNaN(Number(c.value)) ? c.value : Number(c.value);
      }
      setEvalContextJson(JSON.stringify(sample, null, 2));
    } else {
      setEvalContextJson(JSON.stringify({ actualValue: row.thresholdValue ?? 0 }, null, 2));
    }
    setEvalResult(null);
  };

  const ruleColumns: DataTableColumn<BusinessRuleVO>[] = [
    { key: 'ruleCode', title: '规则编码', render: (row) => <span className="font-mono text-xs">{row.ruleCode}</span> },
    { key: 'ruleName', title: '规则名称', render: (row) => <span className="font-medium">{row.ruleName}</span> },
    { key: 'module', title: '模块', width: 95, render: (row) => <Badge tone="info">{labelOf(row.module, BIZ_MODULE_LABELS)}</Badge> },
    {
      key: 'condition',
      title: '判定模式 / 阈值',
      width: 170,
      render: (row) => {
        const parsed = parseConditionExpression(row.conditionExpression);
        if (parsed.conditions.length > 0) {
          return <Badge tone="info">{parsed.logic} 多条件 ({parsed.conditions.length})</Badge>;
        }
        return <span className="tabular-nums text-xs">阈值 ≥ {row.thresholdValue ?? '-'}</span>;
      },
    },
    {
      key: 'effect',
      title: '触发动作',
      width: 100,
      render: (row) => (
        <Badge tone={row.effect === 'BLOCK' ? 'danger' : row.effect === 'WARN' || row.effect === 'ALERT' ? 'warning' : 'success'}>
          {labelOf(row.effect, RULE_EFFECT_LABELS)}
        </Badge>
      ),
    },
    {
      key: 'enabled',
      title: '启用',
      width: 80,
      render: (row) => (
        <Switch
          checked={row.enabled === 1}
          onCheckedChange={(checked) => toggleMutation.mutate({ id: row.id, enabled: checked ? 1 : 0 })}
        />
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 175,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => openEditDraft(row)}>
            <IconEdit className="size-3.5" />
            改草稿
          </Button>
          <Button size="xs" variant="ghost" onClick={() => openSimulator(row)}>
            <IconPlayerPlay className="size-3.5" />
            试算
          </Button>
        </div>
      ),
    },
  ];

  const versionColumns: DataTableColumn<BusinessRuleVersionVO>[] = [
    { key: 'ruleCode', title: '规则编码', render: (row) => <span className="font-mono text-xs">{row.ruleCode || row.ruleId}</span> },
    { key: 'versionNo', title: '版本', width: 75, render: (row) => <Badge tone="neutral">v{row.versionNo}</Badge> },
    { key: 'thresholdValue', title: '阈值 / 多条件', width: 150, render: (row) => {
      const parsed = parseConditionExpression(row.conditionExpression);
      return parsed.conditions.length > 0
        ? <Badge tone="info">{parsed.logic} ({parsed.conditions.length})</Badge>
        : <span className="tabular-nums text-xs">{row.thresholdValue ?? '-'}</span>;
    }},
    { key: 'effect', title: '动作', width: 95, render: (row) => <Badge tone="info">{labelOf(row.effect, RULE_EFFECT_LABELS)}</Badge> },
    {
      key: 'status',
      title: '状态',
      width: 95,
      render: (row) => (
        <Badge tone={row.status === 'PUBLISHED' ? 'success' : row.status === 'DRAFT' ? 'warning' : 'neutral'}>
          {labelOf(row.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'remark', title: '变更说明', render: (row) => <span className="truncate text-xs text-muted-foreground">{row.remark || '-'}</span> },
    { key: 'createTime', title: '创建时间', width: 155, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 120,
      align: 'right',
      render: (row) => (
        row.status === 'DRAFT' ? (
          <Button size="xs" variant="outline" onClick={() => publishMutation.mutate(row.id)}>
            <IconUpload className="size-3.5" />
            发布
          </Button>
        ) : row.status === 'ARCHIVED' ? (
          <Button size="xs" variant="outline" onClick={() => rollbackMutation.mutate({ ruleId: row.ruleId, versionId: row.id })}>
            <IconRotateClockwise className="size-3.5" />
            回滚
          </Button>
        ) : null
      ),
    },
  ];

  const hitColumns: DataTableColumn<BusinessRuleHitRecordVO>[] = [
    { key: 'ruleCode', title: '规则编码', render: (row) => <span className="font-mono text-xs">{row.ruleCode}</span> },
    {
      key: 'businessType',
      title: '业务单据',
      width: 170,
      render: (row) => (
        <span className="text-xs">
          {labelOf(row.businessType, OA_BIZ_TYPE_LABELS, '业务单据')} #{row.businessId ?? '-'}
        </span>
      ),
    },
    { key: 'values', title: '实际值 / 阈值', width: 150, render: (row) => <span className="tabular-nums text-xs">{row.actualValue ?? 0} / {row.thresholdValue ?? 0}</span> },
    {
      key: 'hitResult',
      title: '命中结果',
      width: 100,
      render: (row) => (
        <Badge tone={ruleResultTone(row.hitResult)}>
          {labelOf(row.hitResult, RULE_EFFECT_LABELS)}
        </Badge>
      ),
    },
    { key: 'createdTime', title: '命中时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createdTime || '-'}</span> },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="业务规则引擎"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['rules'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={openCreate}>
              <IconPlus className="size-3.5" />
              新建规则
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <TabsList className="w-fit">
              <TabsTrigger value="rules">规则清单</TabsTrigger>
              <TabsTrigger value="versions">草稿与版本流</TabsTrigger>
              <TabsTrigger value="hits">规则命中日志</TabsTrigger>
            </TabsList>
            <div className="flex items-center gap-2">
              {activeTab === 'rules' ? (
                <Select value={moduleFilter} onValueChange={(v) => { setModuleFilter(String(v ?? 'ALL')); setPageNum(1); }}>
                  <SelectTrigger className="w-36"><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部模块</SelectItem>
                    <SelectItem value="OA">OA 办公</SelectItem>
                    <SelectItem value="CRM">CRM 客户</SelectItem>
                    <SelectItem value="HR">HR 人力</SelectItem>
                    <SelectItem value="WORKFLOW">工作流</SelectItem>
                  </SelectContent>
                </Select>
              ) : null}
              <Input
                value={ruleCodeFilter}
                onChange={(e) => { setRuleCodeFilter(e.target.value); setPageNum(1); }}
                placeholder="按规则编码筛选…"
                className="w-52"
              />
            </div>
          </div>

          <TabsContent value="rules" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={ruleColumns}
              data={rulesQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={rulesQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={rulesQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="versions" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={versionColumns}
              data={versionsQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={versionsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={versionsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="hits" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={hitColumns}
              data={hitsQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={hitsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={hitsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>{dialogMode === 'draft' ? '编辑规则草稿（生成待发布新版本）' : '新建业务规则'}</DialogTitle>
            <DialogDescription>支持单阈值触发或 AND/OR 多条件组合判定</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">规则编码 *</label>
              <Input value={form.ruleCode} disabled={dialogMode === 'draft'} onChange={(e) => setForm((p) => ({ ...p, ruleCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">规则名称 *</label>
              <Input value={form.ruleName} onChange={(e) => setForm((p) => ({ ...p, ruleName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">所属模块</label>
              <Select value={form.module} onValueChange={(v) => setForm((p) => ({ ...p, module: String(v ?? 'OA') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="OA">OA 办公</SelectItem>
                  <SelectItem value="CRM">CRM 客户</SelectItem>
                  <SelectItem value="HR">HR 人力</SelectItem>
                  <SelectItem value="WORKFLOW">工作流</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">命中效果</label>
              <Select value={form.effect} onValueChange={(v) => setForm((p) => ({ ...p, effect: String(v ?? 'WARN') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="BLOCK">强阻断 (BLOCK)</SelectItem>
                  <SelectItem value="ALERT">风险告警 (ALERT)</SelectItem>
                  <SelectItem value="WARN">提示预警 (WARN)</SelectItem>
                  <SelectItem value="PASS">放行记录 (PASS)</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">默认阈值</label>
              <Input type="number" value={form.thresholdValue} onChange={(e) => setForm((p) => ({ ...p, thresholdValue: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">优先级（越小越优先）</label>
              <Input type="number" value={form.priority} onChange={(e) => setForm((p) => ({ ...p, priority: e.target.value }))} />
            </div>

            <div className="col-span-2 space-y-2 rounded border border-border bg-muted/20 p-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="font-medium text-foreground">多条件组合（可选，留空则按单阈值判断）</span>
                  <Select value={form.logic} onValueChange={(v) => setForm((p) => ({ ...p, logic: (String(v) === 'OR' ? 'OR' : 'AND') }))}>
                    <SelectTrigger className="h-7 w-28"><SelectValue /></SelectTrigger>
                    <SelectContent>
                      <SelectItem value="AND">全部满足 (AND)</SelectItem>
                      <SelectItem value="OR">任一满足 (OR)</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() =>
                    setForm((p) => ({
                      ...p,
                      conditions: [...p.conditions, { field: 'amount', op: '>=', value: '' }],
                    }))
                  }
                >
                  <IconPlus className="size-3.5" />
                  添加条件
                </Button>
              </div>
              {form.conditions.map((cond, idx) => (
                <div key={idx} className="grid grid-cols-12 items-center gap-2">
                  <Input
                    className="col-span-4"
                    placeholder="字段名，如 amount / deptLevel"
                    value={cond.field}
                    onChange={(e) =>
                      setForm((p) => ({
                        ...p,
                        conditions: p.conditions.map((item, i) => (i === idx ? { ...item, field: e.target.value } : item)),
                      }))
                    }
                  />
                  <div className="col-span-4">
                    <Select
                      value={cond.op}
                      onValueChange={(v) =>
                        setForm((p) => ({
                          ...p,
                          conditions: p.conditions.map((item, i) => (i === idx ? { ...item, op: String(v ?? '>=') } : item)),
                        }))
                      }
                    >
                      <SelectTrigger><SelectValue /></SelectTrigger>
                      <SelectContent>
                        {OPERATORS.map((op) => (
                          <SelectItem key={op.value} value={op.value}>{op.label}</SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <Input
                    className="col-span-3"
                    placeholder="目标值"
                    value={cond.value}
                    onChange={(e) =>
                      setForm((p) => ({
                        ...p,
                        conditions: p.conditions.map((item, i) => (i === idx ? { ...item, value: e.target.value } : item)),
                      }))
                    }
                  />
                  <Button
                    type="button"
                    size="icon-xs"
                    variant="ghost"
                    className="col-span-1"
                    onClick={() =>
                      setForm((p) => ({
                        ...p,
                        conditions: p.conditions.filter((_, i) => i !== idx),
                      }))
                    }
                  >
                    <IconTrash className="size-3.5 text-destructive" />
                  </Button>
                </div>
              ))}
            </div>

            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">变更说明 / 备注</label>
              <Input value={form.remark} onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveRuleMutation.isPending} onClick={() => saveRuleMutation.mutate()}>
              {dialogMode === 'draft' ? '保存为草稿版本' : '创建并发布'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(evalTarget)} onOpenChange={(open) => { if (!open) setEvalTarget(null); }}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>规则在线试算：{evalTarget?.ruleName}</DialogTitle>
            <DialogDescription>不写入命中日志，仅验证当前已发布版本的规则判定结果</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">默认对比数值 (actualValue)</label>
              <Input type="number" value={evalActualValue} onChange={(e) => setEvalActualValue(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">多条件上下文 JSON (context)</label>
              <Textarea rows={4} className="font-mono text-xs" value={evalContextJson} onChange={(e) => setEvalContextJson(e.target.value)} />
            </div>
            <Button size="xs" disabled={evaluateMutation.isPending} onClick={() => evaluateMutation.mutate()}>
              <IconPlayerPlay className="size-3.5" />
              运行试算
            </Button>
            {evalResult ? (
              <div className="space-y-1 rounded border border-border bg-muted/25 p-3">
                <div className="flex items-center gap-2">
                  <span>判定结果：</span>
                  <Badge tone={evalResult.blocked ? 'danger' : evalResult.warning ? 'warning' : 'success'}>
                    {evalResult.matched ? `命中（${labelOf(evalResult.effect, RULE_EFFECT_LABELS)}）` : '未命中（放行）'}
                  </Badge>
                </div>
                <div className="text-muted-foreground">{evalResult.message}</div>
              </div>
            ) : null}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setEvalTarget(null)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
