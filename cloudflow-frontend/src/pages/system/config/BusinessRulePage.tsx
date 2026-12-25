import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconHistory, IconPlus, IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  createBusinessRule,
  getBusinessRulePage,
  getBusinessRuleVersions,
  publishBusinessRuleVersion,
  setBusinessRuleEnabled,
  type BusinessRuleVO,
} from '@/services/system/config';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  BIZ_MODULE_LABELS,
  COMMON_STATUS_LABELS,
  RULE_EFFECT_LABELS,
  labelOf,
} from '@/lib/enum-labels';

export default function BusinessRulePage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [moduleFilter, setModuleFilter] = React.useState('ALL');
  const [ruleCodeFilter, setRuleCodeFilter] = React.useState('');
  const [selectedRule, setSelectedRule] = React.useState<BusinessRuleVO | null>(null);
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [form, setForm] = React.useState({
    ruleCode: '',
    ruleName: '',
    module: 'OA',
    thresholdValue: 0,
    effect: 'WARN',
    priority: 100,
    remark: '',
  });

  const rulesQuery = useQuery({
    queryKey: ['config', 'rules', pageNum, pageSize, moduleFilter, ruleCodeFilter],
    queryFn: () =>
      getBusinessRulePage({
        pageNum,
        pageSize,
        module: moduleFilter === 'ALL' ? undefined : moduleFilter,
        ruleCode: ruleCodeFilter.trim() || undefined,
      }),
  });

  const versionsQuery = useQuery({
    queryKey: ['config', 'rule-versions', selectedRule?.id],
    queryFn: () => getBusinessRuleVersions({ pageNum: 1, pageSize: 50, ruleId: selectedRule!.id }),
    enabled: Boolean(selectedRule),
  });

  const createMutation = useMutation({
    mutationFn: () => createBusinessRule({ ...form, enabled: 1 }),
    onSuccess: async () => {
      toast.success('业务规则已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['config', 'rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建规则失败')),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: number }) => setBusinessRuleEnabled(id, enabled),
    onSuccess: async () => {
      toast.success('规则状态已更新');
      await queryClient.invalidateQueries({ queryKey: ['config', 'rules'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '切换状态失败')),
  });

  const publishMutation = useMutation({
    mutationFn: (versionId: number) => publishBusinessRuleVersion(versionId),
    onSuccess: async () => {
      toast.success('规则版本已发布');
      await queryClient.invalidateQueries({ queryKey: ['config'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发布失败')),
  });

  const columns: DataTableColumn<BusinessRuleVO>[] = [
    { key: 'ruleCode', title: '规则编码', render: (row) => <span className="font-mono text-xs">{row.ruleCode}</span> },
    { key: 'ruleName', title: '规则名称', render: (row) => <span className="font-medium">{row.ruleName}</span> },
    { key: 'module', title: '所属域', width: 100, render: (row) => <Badge tone="info">{labelOf(row.module, BIZ_MODULE_LABELS)}</Badge> },
    { key: 'thresholdValue', title: '阈值', width: 100, render: (row) => <span className="tabular-nums">{row.thresholdValue ?? '-'}</span> },
    {
      key: 'effect',
      title: '处置动作',
      width: 100,
      render: (row) => (
        <Badge tone={row.effect === 'BLOCK' ? 'danger' : row.effect === 'WARN' ? 'warning' : 'neutral'}>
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
      width: 90,
      align: 'right',
      render: (row) => (
        <Button size="xs" variant="ghost" onClick={() => setSelectedRule(row)}>
          <IconHistory className="size-3.5" />
          版本
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="业务规则引擎"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void rulesQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => setDialogOpen(true)}>
              <IconPlus className="size-3.5" />
              新建规则
            </Button>
          </>
        }
        filterBar={
          <div className="flex flex-wrap items-center gap-2">
            <Input
              value={ruleCodeFilter}
              onChange={(e) => { setRuleCodeFilter(e.target.value); setPageNum(1); }}
              placeholder="搜索规则编码…"
              className="w-60"
            />
            <Select value={moduleFilter} onValueChange={(v) => { setModuleFilter(v || 'ALL'); setPageNum(1); }}>
              <SelectTrigger className="w-36"><SelectValue placeholder="业务域" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部业务域</SelectItem>
                <SelectItem value="OA">协同办公</SelectItem>
                <SelectItem value="CRM">客户经营</SelectItem>
                <SelectItem value="HR">人力资源</SelectItem>
                <SelectItem value="WORKFLOW">流程审批</SelectItem>
              </SelectContent>
            </Select>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={rulesQuery.data?.items ?? []}
          rowKey={(row) => row.id}
          loading={rulesQuery.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={rulesQuery.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
        />
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建业务规则</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规则编码</label>
              <Input value={form.ruleCode} onChange={(e) => setForm((p) => ({ ...p, ruleCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规则名称</label>
              <Input value={form.ruleName} onChange={(e) => setForm((p) => ({ ...p, ruleName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">业务域</label>
              <Select value={form.module} onValueChange={(v) => setForm((p) => ({ ...p, module: v || 'OA' }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="OA">协同办公</SelectItem>
                  <SelectItem value="CRM">客户经营</SelectItem>
                  <SelectItem value="HR">人力资源</SelectItem>
                  <SelectItem value="WORKFLOW">流程审批</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">阈值</label>
              <Input type="number" value={form.thresholdValue} onChange={(e) => setForm((p) => ({ ...p, thresholdValue: Number(e.target.value) }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">处置动作</label>
              <Select value={form.effect} onValueChange={(v) => setForm((p) => ({ ...p, effect: v || 'WARN' }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="INFO">提示</SelectItem>
                  <SelectItem value="WARN">预警</SelectItem>
                  <SelectItem value="BLOCK">拦截</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">优先级</label>
              <Input type="number" value={form.priority} onChange={(e) => setForm((p) => ({ ...p, priority: Number(e.target.value) }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={createMutation.isPending} onClick={() => createMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <DetailDrawer
        open={Boolean(selectedRule)}
        onOpenChange={(open) => { if (!open) setSelectedRule(null); }}
        title={`规则版本 - ${selectedRule?.ruleName || ''}`}
        description={selectedRule?.ruleCode}
        size="md"
      >
        <div className="space-y-2">
          {(versionsQuery.data?.items ?? []).map((v) => (
            <div key={v.id} className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2.5 text-xs">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-semibold">v{v.versionNo}</span>
                  <Badge tone={v.status === 'PUBLISHED' ? 'success' : 'neutral'}>
                    {labelOf(v.status, COMMON_STATUS_LABELS)}
                  </Badge>
                </div>
                <div className="mt-0.5 text-muted-foreground">
                  阈值：{v.thresholdValue ?? '-'} · 动作：{labelOf(v.effect, RULE_EFFECT_LABELS, '-')}
                </div>
              </div>
              {v.status !== 'PUBLISHED' ? (
                <Button size="xs" disabled={publishMutation.isPending} onClick={() => publishMutation.mutate(v.id)}>
                  发布生效
                </Button>
              ) : null}
            </div>
          ))}
        </div>
      </DetailDrawer>
    </div>
  );
}
