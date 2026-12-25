import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCalculator, IconCheck, IconPlus, IconRefresh, IconSend } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrLifecycleApi } from '@/services/hr/lifecycle';
import type {
  HrExitInterviewVO,
  HrLifecycleApplicationVO,
  HrSettlementVO,
  HrSeveranceRuleVO,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

const LIFECYCLE_TYPE_LABELS: Record<string, string> = {
  ONBOARDING: '入职',
  REGULARIZATION: '转正',
  TRANSFER: '调岗',
  RESIGNATION: '离职',
};

export default function HrLifecycleSettlementPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('applications');
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [workspaceSettlementId, setWorkspaceSettlementId] = useState<number | null>(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({ type: 'ONBOARDING', name: '', effectiveDate: '', remark: '' });

  const applicationsQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'applications', typeFilter],
    queryFn: () => hrLifecycleApi.listApplications({ type: typeFilter === 'ALL' ? undefined : typeFilter }),
    enabled: activeTab === 'applications',
  });

  const settlementsQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'settlements'],
    queryFn: () => hrLifecycleApi.listSettlements({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'settlements',
  });

  const workspaceQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'settlement-workspace', workspaceSettlementId],
    queryFn: () => hrLifecycleApi.getSettlementWorkspace(workspaceSettlementId!),
    enabled: workspaceSettlementId != null,
  });

  const interviewsQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'exit-interviews'],
    queryFn: () => hrLifecycleApi.listExitInterviews({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'interviews',
  });

  const rulesQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'severance-rules'],
    queryFn: () => hrLifecycleApi.listSeveranceRules({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'rules',
  });

  const createAppMutation = useMutation({
    mutationFn: () =>
      hrLifecycleApi.createApplication({
        type: form.type,
        name: form.name.trim(),
        effectiveDate: form.effectiveDate || undefined,
        remark: form.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('生命周期申请已创建');
      setCreateOpen(false);
      setForm({ type: 'ONBOARDING', name: '', effectiveDate: '', remark: '' });
      void queryClient.invalidateQueries({ queryKey: ['hr', 'lifecycle'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建申请失败')),
  });

  const appActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'cancel' }) =>
      hrLifecycleApi.changeApplicationStatus(id, action),
    onSuccess: () => {
      toast.success('状态已提交至审批流');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'lifecycle'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const settlementActionMutation = useMutation({
    mutationFn: async ({
      id,
      action,
      version,
    }: {
      id: number;
      action: 'calculate' | 'submit' | 'confirm' | 'close';
      version: number;
    }) => {
      if (action === 'calculate') return hrLifecycleApi.calculateSettlement(id, { version });
      if (action === 'submit') return hrLifecycleApi.submitSettlement(id, { version });
      if (action === 'confirm') return hrLifecycleApi.confirmSettlement(id, { version });
      return hrLifecycleApi.closeSettlement(id, { version });
    },
    onSuccess: () => {
      toast.success('结算单操作成功');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'lifecycle'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '结算操作失败')),
  });

  const appColumns = useMemo<DataTableColumn<HrLifecycleApplicationVO>[]>(
    () => [
      { key: 'no', title: '单号', width: 140, render: (r) => <span className="tabular-nums">{r.applicationNo || `#${r.id}`}</span> },
      {
        key: 'type',
        title: '类型',
        width: 90,
        render: (r) => <Badge tone="info">{LIFECYCLE_TYPE_LABELS[r.type] || r.type}</Badge>,
      },
      { key: 'name', title: '员工姓名', render: (r) => <span className="font-medium">{r.name || '—'}</span> },
      { key: 'dept', title: '部门', render: (r) => r.deptName || '—' },
      { key: 'date', title: '生效日期', width: 110, render: (r) => formatDateText(r.effectiveDate) },
      {
        key: 'status',
        title: '状态',
        width: 100,
        render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge>,
      },
      {
        key: 'actions',
        title: '操作',
        width: 140,
        align: 'right',
        render: (r) => (
          <div className="flex justify-end gap-1">
            {r.status === 'DRAFT' || r.status === 'REJECTED' ? (
              <Button
                variant="outline"
                size="sm"
                onClick={(e) => {
                  e.stopPropagation();
                  appActionMutation.mutate({ id: r.id, action: 'submit' });
                }}
              >
                <IconSend className="size-3" stroke={1.75} />
                提交审批
              </Button>
            ) : null}
          </div>
        ),
      },
    ],
    [appActionMutation],
  );

  const settlementColumns = useMemo<DataTableColumn<HrSettlementVO>[]>(
    () => [
      { key: 'no', title: '结算单号', width: 145, render: (r) => <span className="tabular-nums">{r.settlementNo || `#${r.settlementId}`}</span> },
      { key: 'emp', title: '离职员工', render: (r) => <span className="font-medium">{r.employeeName || '—'}</span> },
      { key: 'date', title: '离职日期', width: 110, render: (r) => formatDateText(r.resignDate) },
      { key: 'sev', title: '补偿金', width: 120, align: 'right', render: (r) => <span className="tabular-nums">{formatMoney(r.severanceAmount)}</span> },
      { key: 'net', title: '实付净额', width: 120, align: 'right', render: (r) => <span className="font-medium tabular-nums">{formatMoney(r.netPayableAmount)}</span> },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  const interviewColumns = useMemo<DataTableColumn<HrExitInterviewVO>[]>(
    () => [
      { key: 'emp', title: '离职员工', render: (r) => <span className="font-medium">{r.employeeName || '—'}</span> },
      { key: 'interviewer', title: '面谈人', render: (r) => r.interviewerName || '—' },
      { key: 'date', title: '面谈日期', width: 110, render: (r) => formatDateText(r.interviewDate) },
      { key: 'reason', title: '主要离职原因', render: (r) => r.primaryReason || '—' },
      { key: 'score', title: '满意度', width: 80, align: 'right', render: (r) => r.satisfactionScore ?? '—' },
    ],
    [],
  );

  const ruleColumns = useMemo<DataTableColumn<HrSeveranceRuleVO>[]>(
    () => [
      { key: 'code', title: '规则编码', width: 130, render: (r) => r.ruleCode || `#${r.ruleId}` },
      { key: 'name', title: '补偿规则名称', render: (r) => <span className="font-medium">{r.ruleName}</span> },
      { key: 'type', title: '适用场景', render: (r) => r.severanceType || '—' },
      { key: 'mult', title: 'N 倍数', width: 90, align: 'right', render: (r) => r.multiplier ?? '—' },
      { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  const ws = workspaceQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="入离职与人事异动"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr', 'lifecycle'] })}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => setCreateOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建异动单
            </Button>
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="applications">入转调离审批</TabsTrigger>
          <TabsTrigger value="settlements">离职结算台</TabsTrigger>
          <TabsTrigger value="interviews">离职面谈</TabsTrigger>
          <TabsTrigger value="rules">补偿金规则</TabsTrigger>
        </TabsList>

        <TabsContent value="applications" className="space-y-3 p-4">
          <div className="flex items-center gap-2">
            <div className="w-40">
              <Select value={typeFilter} onValueChange={(v) => setTypeFilter(String(v ?? 'ALL'))}>
                <SelectTrigger><SelectValue placeholder="异动类型" /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部类型</SelectItem>
                  <SelectItem value="ONBOARDING">入职</SelectItem>
                  <SelectItem value="REGULARIZATION">转正</SelectItem>
                  <SelectItem value="TRANSFER">调岗</SelectItem>
                  <SelectItem value="RESIGNATION">离职</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <DataTablePro
            columns={appColumns}
            data={applicationsQuery.data ?? []}
            rowKey={(r) => r.id}
            loading={applicationsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="settlements" className="p-4">
          <DataTablePro
            columns={settlementColumns}
            data={settlementsQuery.data?.items ?? []}
            rowKey={(r) => r.settlementId}
            loading={settlementsQuery.isLoading}
            onRowClick={(row) => setWorkspaceSettlementId(row.settlementId)}
          />
        </TabsContent>

        <TabsContent value="interviews" className="p-4">
          <DataTablePro
            columns={interviewColumns}
            data={interviewsQuery.data?.items ?? []}
            rowKey={(r) => r.interviewId}
            loading={interviewsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="rules" className="p-4">
          <DataTablePro
            columns={ruleColumns}
            data={rulesQuery.data?.items ?? []}
            rowKey={(r) => r.ruleId}
            loading={rulesQuery.isLoading}
          />
        </TabsContent>
      </Tabs>

      <DetailDrawer
        open={workspaceSettlementId != null}
        onOpenChange={(open) => { if (!open) setWorkspaceSettlementId(null); }}
        size="xl"
        title={ws?.settlement?.settlementNo || '离职结算全链路工作台'}
        description={ws?.settlement ? `${ws.settlement.employeeName || ''} · 离职日 ${formatDateText(ws.settlement.resignDate)}` : ''}
        headerExtra={
          ws?.settlement ? (
            <Badge tone={statusMeta(ws.settlement.status).tone} dot>{statusMeta(ws.settlement.status).label}</Badge>
          ) : null
        }
        footer={
          ws?.settlement ? (
            <>
              <Button
                variant="outline"
                size="sm"
                onClick={() =>
                  settlementActionMutation.mutate({
                    id: ws.settlement.settlementId,
                    action: 'calculate',
                    version: ws.settlement.version ?? 0,
                  })
                }
              >
                <IconCalculator className="size-3.5" stroke={1.75} />
                重算补偿与扣款
              </Button>
              <Button
                size="sm"
                onClick={() =>
                  settlementActionMutation.mutate({
                    id: ws.settlement.settlementId,
                    action: ws.settlement.status === 'DRAFT' ? 'submit' : 'confirm',
                    version: ws.settlement.version ?? 0,
                  })
                }
              >
                <IconCheck className="size-3.5" stroke={1.75} />
                {ws.settlement.status === 'DRAFT' ? '提交财务审批' : '确认结算'}
              </Button>
            </>
          ) : null
        }
      >
        {workspaceQuery.isLoading ? (
          <div className="py-10 text-center text-xs text-muted-foreground">正在聚合离职交接、面谈与结算单...</div>
        ) : ws ? (
          <div className="space-y-4">
            <div className="grid grid-cols-3 gap-3 rounded-[8px] border border-border p-3 text-[13px]">
              <div>
                <div className="text-xs text-muted-foreground">应发汇总</div>
                <div className="mt-0.5 text-base font-semibold tabular-nums">{formatMoney(ws.settlement.payableAmount)}</div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">扣款汇总（资产/借款/培训违约）</div>
                <div className="mt-0.5 text-base font-semibold text-[var(--error)] tabular-nums">{formatMoney(ws.settlement.deductionAmount)}</div>
              </div>
              <div>
                <div className="text-xs text-muted-foreground">实付净额</div>
                <div className="mt-0.5 text-base font-semibold text-[var(--success)] tabular-nums">{formatMoney(ws.settlement.netPayableAmount)}</div>
              </div>
            </div>

            <div>
              <h4 className="mb-2 text-xs font-semibold text-muted-foreground">离职交接任务 ({ws.handoverTasks?.length ?? 0})</h4>
              <DataTablePro
                columns={[
                  { key: 'name', title: '任务项', render: (r) => r.taskName },
                  { key: 'assignee', title: '负责人', render: (r) => r.assigneeName || '—' },
                  { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                ]}
                data={ws.handoverTasks ?? []}
                rowKey={(r) => r.id}
              />
            </div>

            {ws.exitInterview ? (
              <div className="rounded-[8px] border border-border p-3 text-[13px]">
                <div className="mb-1 text-xs font-semibold text-muted-foreground">离职面谈纪要</div>
                <div>原因：{ws.exitInterview.primaryReason || '—'} · 满意度：{ws.exitInterview.satisfactionScore ?? '—'}</div>
                <div className="mt-1 text-muted-foreground">{ws.exitInterview.summary || '暂无补充说明'}</div>
              </div>
            ) : null}
          </div>
        ) : null}
      </DetailDrawer>

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新建人事异动申请</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">异动类型</label>
              <Select value={form.type} onValueChange={(v) => setForm((p) => ({ ...p, type: String(v ?? 'ONBOARDING') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ONBOARDING">入职</SelectItem>
                  <SelectItem value="REGULARIZATION">转正</SelectItem>
                  <SelectItem value="TRANSFER">调岗</SelectItem>
                  <SelectItem value="RESIGNATION">离职</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">员工/候选人姓名 *</label>
              <Input value={form.name} onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">生效日期</label>
              <Input type="date" value={form.effectiveDate} onChange={(e) => setForm((p) => ({ ...p, effectiveDate: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">说明</label>
              <Textarea value={form.remark} onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button size="sm" disabled={!form.name.trim() || createAppMutation.isPending} onClick={() => createAppMutation.mutate()}>
              保存草稿
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
