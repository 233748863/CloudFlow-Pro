import React, { useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCalculator,
  IconCheck,
  IconChecklist,
  IconPlus,
  IconRefresh,
  IconSend,
  IconX,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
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
  HrLifecycleTaskVO,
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

export default function HrLifecycleSettlementPage({ defaultTab = 'applications' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['applications', 'settlements', 'interviews', 'rules']);
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [workspaceSettlementId, setWorkspaceSettlementId] = useState<number | null>(null);
  const [taskApp, setTaskApp] = useState<HrLifecycleApplicationVO | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({
    type: 'ONBOARDING',
    employeeId: undefined as number | undefined,
    name: '',
    deptId: undefined as number | undefined,
    effectiveDate: '',
    remark: '',
  });

  const [settlementOpen, setSettlementOpen] = useState(false);
  const [settlementForm, setSettlementForm] = useState({ lifecycleApplicationId: '', remark: '' });

  const [interviewOpen, setInterviewOpen] = useState(false);
  const [interviewForm, setInterviewForm] = useState({
    lifecycleApplicationId: '',
    interviewerId: undefined as number | undefined,
    interviewTime: '',
    location: '',
    leavingReason: '',
    employeeFeedback: '',
    managerComment: '',
  });

  const [ruleOpen, setRuleOpen] = useState(false);
  const [ruleForm, setRuleForm] = useState({
    ruleCode: '',
    ruleName: '',
    effectiveFrom: new Date().toISOString().slice(0, 10),
    averagingMonths: '12',
    serviceRounding: 'CEIL_HALF_YEAR',
    noticeMonths: '1',
    compensationMonths: '1',
  });

  const applicationsQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'applications', typeFilter],
    queryFn: () => hrLifecycleApi.listApplications({ type: typeFilter === 'ALL' ? undefined : typeFilter }),
    enabled: activeTab === 'applications',
  });

  const resignApplicationsQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'applications', 'RESIGNATION'],
    queryFn: () => hrLifecycleApi.listApplications({ type: 'RESIGNATION' }),
    enabled: settlementOpen || interviewOpen,
  });

  const appTasksQuery = useQuery({
    queryKey: ['hr', 'lifecycle', 'tasks', taskApp?.id],
    queryFn: () => hrLifecycleApi.listTasks(taskApp!.id),
    enabled: taskApp != null,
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

  const invalidateLifecycle = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'lifecycle'] });

  const createAppMutation = useMutation({
    mutationFn: () =>
      hrLifecycleApi.createApplication({
        type: form.type,
        employeeId: form.type === 'ONBOARDING' ? undefined : form.employeeId,
        name: form.name.trim(),
        deptId: form.deptId,
        effectiveDate: form.effectiveDate || undefined,
        remark: form.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('生命周期申请已创建');
      setCreateOpen(false);
      setForm({ type: 'ONBOARDING', employeeId: undefined, name: '', deptId: undefined, effectiveDate: '', remark: '' });
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建申请失败')),
  });

  const appActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'cancel' }) =>
      hrLifecycleApi.changeApplicationStatus(id, action),
    onSuccess: (_, vars) => {
      toast.success(vars.action === 'submit' ? '已提交至审批流' : '异动申请已撤回');
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const completeTaskMutation = useMutation({
    mutationFn: (taskId: number) => hrLifecycleApi.completeTask(taskId, { remark: '已办结确认' }),
    onSuccess: () => {
      toast.success('交接任务已办结');
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '完成任务失败')),
  });

  const createSettlementMutation = useMutation({
    mutationFn: () =>
      hrLifecycleApi.createSettlement({
        lifecycleApplicationId: Number(settlementForm.lifecycleApplicationId),
        remark: settlementForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('离职结算单已创建');
      setSettlementOpen(false);
      setSettlementForm({ lifecycleApplicationId: '', remark: '' });
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建结算单失败')),
  });

  const settlementActionMutation = useMutation({
    mutationFn: async ({
      id,
      action,
      version,
    }: {
      id: number;
      action: 'calculate' | 'submit' | 'withdraw' | 'confirm' | 'close';
      version: number;
    }) => {
      if (action === 'calculate') return hrLifecycleApi.calculateSettlement(id, { version });
      if (action === 'submit') return hrLifecycleApi.submitSettlement(id, { version });
      if (action === 'withdraw') return hrLifecycleApi.withdrawSettlement(id, { version, reason: '退回修改' });
      if (action === 'confirm') return hrLifecycleApi.confirmSettlement(id, { version });
      return hrLifecycleApi.closeSettlement(id, { version });
    },
    onSuccess: () => {
      toast.success('结算单操作成功');
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '结算操作失败')),
  });

  const createInterviewMutation = useMutation({
    mutationFn: () =>
      hrLifecycleApi.createExitInterview({
        lifecycleApplicationId: Number(interviewForm.lifecycleApplicationId),
        interviewerId: interviewForm.interviewerId,
        interviewTime: interviewForm.interviewTime.length === 16 ? `${interviewForm.interviewTime}:00` : interviewForm.interviewTime,
        location: interviewForm.location.trim() || undefined,
        leavingReason: interviewForm.leavingReason.trim() || undefined,
        employeeFeedback: interviewForm.employeeFeedback.trim() || undefined,
        managerComment: interviewForm.managerComment.trim() || undefined,
        status: 'DRAFT',
      }),
    onSuccess: () => {
      toast.success('离职面谈记录已创建');
      setInterviewOpen(false);
      setInterviewForm({
        lifecycleApplicationId: '',
        interviewerId: undefined,
        interviewTime: '',
        location: '',
        leavingReason: '',
        employeeFeedback: '',
        managerComment: '',
      });
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建面谈记录失败')),
  });

  const createRuleMutation = useMutation({
    mutationFn: () =>
      hrLifecycleApi.createSeveranceRule({
        ruleCode: ruleForm.ruleCode.trim(),
        ruleName: ruleForm.ruleName.trim(),
        effectiveFrom: ruleForm.effectiveFrom,
        salaryComponentIds: [],
        averagingMonths: Number(ruleForm.averagingMonths) || 12,
        serviceRounding: ruleForm.serviceRounding,
        noticeMonths: ruleForm.noticeMonths || '0',
        slabs: [
          {
            sortNo: 1,
            minServiceYears: '0',
            calculationMode: 'PER_YEAR',
            compensationMonths: ruleForm.compensationMonths || '1',
          },
        ],
      }),
    onSuccess: () => {
      toast.success('补偿金规则草稿已创建');
      setRuleOpen(false);
      setRuleForm({
        ruleCode: '',
        ruleName: '',
        effectiveFrom: new Date().toISOString().slice(0, 10),
        averagingMonths: '12',
        serviceRounding: 'CEIL_HALF_YEAR',
        noticeMonths: '1',
        compensationMonths: '1',
      });
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建补偿金规则失败')),
  });

  const confirmRuleMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrLifecycleApi.confirmSeveranceRule(id, version),
    onSuccess: () => {
      toast.success('补偿金规则已生效确认');
      invalidateLifecycle();
    },
    onError: (err) => toast.error(getErrorMessage(err, '确认规则失败')),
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
        width: 220,
        align: 'right',
        render: (r) => (
          <div className="flex justify-end gap-1">
            {r.status === 'DRAFT' || r.status === 'REJECTED' ? (
              <Button variant="outline" size="sm" onClick={(e) => { e.stopPropagation(); appActionMutation.mutate({ id: r.id, action: 'submit' }); }}>
                <IconSend className="size-3" stroke={1.75} />
                提审
              </Button>
            ) : null}
            {['DRAFT', 'SUBMITTED', 'PENDING', 'APPROVING'].includes(r.status) ? (
              <Button variant="ghost" size="sm" onClick={(e) => { e.stopPropagation(); appActionMutation.mutate({ id: r.id, action: 'cancel' }); }}>
                <IconX className="size-3" stroke={1.75} />
                撤回
              </Button>
            ) : null}
            <Button variant="outline" size="sm" onClick={(e) => { e.stopPropagation(); setTaskApp(r); }}>
              <IconChecklist className="size-3" stroke={1.75} />
              任务
            </Button>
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
      {
        key: 'ops',
        title: '操作',
        width: 100,
        align: 'right',
        render: (r) =>
          r.status === 'DRAFT' ? (
            <Button variant="outline" size="sm" onClick={() => confirmRuleMutation.mutate({ id: r.ruleId, version: r.version ?? 0 })}>
              <IconCheck className="size-3" stroke={1.75} />
              确认生效
            </Button>
          ) : null,
      },
    ],
    [confirmRuleMutation],
  );

  const ws = workspaceQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="入离职与人事异动"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidateLifecycle}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'applications' ? (
              <Button size="sm" onClick={() => setCreateOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建异动单
              </Button>
            ) : null}
            {activeTab === 'settlements' ? (
              <Button size="sm" onClick={() => setSettlementOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建离职结算
              </Button>
            ) : null}
            {activeTab === 'interviews' ? (
              <Button size="sm" onClick={() => setInterviewOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                登记离职面谈
              </Button>
            ) : null}
            {activeTab === 'rules' ? (
              <Button size="sm" onClick={() => setRuleOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建补偿规则
              </Button>
            ) : null}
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

      {/* 异动任务抽屉 */}
      <DetailDrawer
        open={taskApp != null}
        onOpenChange={(open) => { if (!open) setTaskApp(null); }}
        size="lg"
        approvalInstanceId={taskApp?.processInstanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['hr'] })}
        title={`交接/入职任务 · ${taskApp?.applicationNo || ''}`}
        description={taskApp ? `${LIFECYCLE_TYPE_LABELS[taskApp.type] || taskApp.type} · ${taskApp.name || ''}` : ''}
      >
        <DataTablePro<HrLifecycleTaskVO>
          columns={[
            { key: 'name', title: '任务项', render: (r) => <span className="font-medium">{r.taskName}</span> },
            { key: 'assignee', title: '负责人', render: (r) => r.assigneeName || '—' },
            { key: 'due', title: '截止日期', width: 110, render: (r) => formatDateText(r.dueDate) },
            { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 90,
              align: 'right',
              render: (r) =>
                r.status !== 'COMPLETED' && r.status !== 'DONE' ? (
                  <Button variant="outline" size="sm" onClick={() => completeTaskMutation.mutate(r.id)}>
                    <IconCheck className="size-3" stroke={1.75} />
                    办结
                  </Button>
                ) : null,
            },
          ]}
          data={appTasksQuery.data ?? []}
          rowKey={(r) => r.id}
          loading={appTasksQuery.isLoading}
        />
      </DetailDrawer>

      {/* 离职结算工作台抽屉 */}
      <DetailDrawer
        open={workspaceSettlementId != null}
        onOpenChange={(open) => { if (!open) setWorkspaceSettlementId(null); }}
        size="xl"
        approvalInstanceId={(ws?.settlement as { processInstanceId?: string } | undefined)?.processInstanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['hr'] })}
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
                onClick={() => settlementActionMutation.mutate({ id: ws.settlement.settlementId, action: 'calculate', version: ws.settlement.version ?? 0 })}
              >
                <IconCalculator className="size-3.5" stroke={1.75} />
                重算补偿与扣款
              </Button>
              {ws.settlement.status === 'SUBMITTED' || ws.settlement.status === 'APPROVING' ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => settlementActionMutation.mutate({ id: ws.settlement.settlementId, action: 'withdraw', version: ws.settlement.version ?? 0 })}
                >
                  撤回
                </Button>
              ) : null}
              {ws.settlement.status === 'PAID' ? (
                <Button
                  size="sm"
                  onClick={() => settlementActionMutation.mutate({ id: ws.settlement.settlementId, action: 'close', version: ws.settlement.version ?? 0 })}
                >
                  关单归档
                </Button>
              ) : (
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
              )}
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
                  {
                    key: 'ops',
                    title: '操作',
                    width: 85,
                    align: 'right',
                    render: (r) =>
                      r.status !== 'COMPLETED' && r.status !== 'DONE' ? (
                        <Button variant="outline" size="sm" onClick={() => completeTaskMutation.mutate(r.id)}>办结</Button>
                      ) : null,
                  },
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

      {/* 新建异动申请 */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建人事异动申请</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">异动类型</label>
              <Select
                value={form.type}
                onValueChange={(v) => setForm((p) => ({ ...p, type: String(v ?? 'ONBOARDING'), employeeId: undefined, name: '' }))}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ONBOARDING">入职</SelectItem>
                  <SelectItem value="REGULARIZATION">转正</SelectItem>
                  <SelectItem value="TRANSFER">调岗</SelectItem>
                  <SelectItem value="RESIGNATION">离职</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {form.type === 'ONBOARDING' ? (
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">候选人/新员工姓名 *</label>
                <Input value={form.name} onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))} />
              </div>
            ) : (
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">选择在职员工 *</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={form.employeeId}
                  onChange={(val, items) =>
                    setForm((p) => ({
                      ...p,
                      employeeId: typeof val === 'number' ? val : undefined,
                      name: items[0]?.name ?? p.name,
                      deptId: p.deptId ?? items[0]?.deptId,
                    }))
                  }
                />
              </div>
            )}
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">{form.type === 'TRANSFER' ? '目标部门' : '所属部门'}</label>
                <UnifiedOrgPicker
                  mode="dept"
                  value={form.deptId}
                  onChange={(val) => setForm((p) => ({ ...p, deptId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">生效日期</label>
                <Input type="date" value={form.effectiveDate} onChange={(e) => setForm((p) => ({ ...p, effectiveDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">说明</label>
              <Textarea value={form.remark} onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={(form.type === 'ONBOARDING' ? !form.name.trim() : !form.employeeId) || createAppMutation.isPending}
              onClick={() => createAppMutation.mutate()}
            >
              保存草稿
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建离职结算 */}
      <Dialog open={settlementOpen} onOpenChange={setSettlementOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建离职结算单</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">关联离职申请单 *</label>
              <Select value={settlementForm.lifecycleApplicationId} onValueChange={(v) => setSettlementForm((p) => ({ ...p, lifecycleApplicationId: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择已发起的离职申请单" /></SelectTrigger>
                <SelectContent>
                  {(resignApplicationsQuery.data ?? []).map((app) => (
                    <SelectItem key={app.id} value={String(app.id)}>
                      {app.applicationNo || `#${app.id}`} · {app.name || '未命名'} ({formatDateText(app.effectiveDate)})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">结算备注</label>
              <Textarea value={settlementForm.remark} onChange={(e) => setSettlementForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSettlementOpen(false)}>取消</Button>
            <Button size="sm" disabled={!settlementForm.lifecycleApplicationId || createSettlementMutation.isPending} onClick={() => createSettlementMutation.mutate()}>创建结算单</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 登记离职面谈 */}
      <Dialog open={interviewOpen} onOpenChange={setInterviewOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>登记离职面谈</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">关联离职申请 *</label>
              <Select value={interviewForm.lifecycleApplicationId} onValueChange={(v) => setInterviewForm((p) => ({ ...p, lifecycleApplicationId: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择离职申请单" /></SelectTrigger>
                <SelectContent>
                  {(resignApplicationsQuery.data ?? []).map((app) => (
                    <SelectItem key={app.id} value={String(app.id)}>{app.applicationNo || `#${app.id}`} · {app.name}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">面谈人 *</label>
                <UnifiedOrgPicker
                  mode="user"
                  value={interviewForm.interviewerId}
                  onChange={(val) => setInterviewForm((p) => ({ ...p, interviewerId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">面谈时间 *</label>
                <Input type="datetime-local" value={interviewForm.interviewTime} onChange={(e) => setInterviewForm((p) => ({ ...p, interviewTime: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">主要离职原因</label>
              <Input value={interviewForm.leavingReason} onChange={(e) => setInterviewForm((p) => ({ ...p, leavingReason: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">员工反馈</label>
              <Textarea value={interviewForm.employeeFeedback} onChange={(e) => setInterviewForm((p) => ({ ...p, employeeFeedback: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setInterviewOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={!interviewForm.lifecycleApplicationId || !interviewForm.interviewerId || !interviewForm.interviewTime || createInterviewMutation.isPending}
              onClick={() => createInterviewMutation.mutate()}
            >
              保存面谈记录
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建补偿金规则 */}
      <Dialog open={ruleOpen} onOpenChange={setRuleOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建经济补偿金规则</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">规则编码 *</label>
                <Input value={ruleForm.ruleCode} onChange={(e) => setRuleForm((p) => ({ ...p, ruleCode: e.target.value }))} placeholder="SEV-STD-N1" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">规则名称 *</label>
                <Input value={ruleForm.ruleName} onChange={(e) => setRuleForm((p) => ({ ...p, ruleName: e.target.value }))} placeholder="标准 N+1 经济补偿" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">生效日期 *</label>
                <Input type="date" value={ruleForm.effectiveFrom} onChange={(e) => setRuleForm((p) => ({ ...p, effectiveFrom: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">司龄折算方式</label>
                <Select value={ruleForm.serviceRounding} onValueChange={(v) => setRuleForm((p) => ({ ...p, serviceRounding: String(v ?? 'CEIL_HALF_YEAR') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="CEIL_HALF_YEAR">不满半年按半月/满半年按一年</SelectItem>
                    <SelectItem value="ACTUAL_MONTHS">按实际月数折算</SelectItem>
                    <SelectItem value="FLOOR_YEAR">按满整年计算</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-3 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">均薪月数</label>
                <Input type="number" min={1} max={120} value={ruleForm.averagingMonths} onChange={(e) => setRuleForm((p) => ({ ...p, averagingMonths: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">代通知金(月)</label>
                <Input type="number" step="0.5" min={0} value={ruleForm.noticeMonths} onChange={(e) => setRuleForm((p) => ({ ...p, noticeMonths: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">每年补偿(月)</label>
                <Input type="number" step="0.5" min={0} value={ruleForm.compensationMonths} onChange={(e) => setRuleForm((p) => ({ ...p, compensationMonths: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setRuleOpen(false)}>取消</Button>
            <Button size="sm" disabled={!ruleForm.ruleCode.trim() || !ruleForm.ruleName.trim() || createRuleMutation.isPending} onClick={() => createRuleMutation.mutate()}>保存规则</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
