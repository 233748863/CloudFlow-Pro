import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconAlertTriangle, IconCash, IconCircleCheck, IconPlus, IconReceipt, IconRefresh, IconTargetArrow, IconTrendingUp } from '@tabler/icons-react';
import {
  addCrmReceiptRecord,
  bindCrmReceivableInvoice,
  confirmCrmCommissions,
  createCrmReceivable,
  createCrmSalesTarget,
  getCrmCommissionOptions,
  listCrmCommissions,
  listCrmReceiptRecords,
  listCrmReceivables,
  listCrmRefundReceipts,
  listCrmRenewals,
  listCrmSalesTargets,
  postCrmCommissionsToHr,
  submitCrmRefundApproval,
  writeoffCrmReceivable,
  type CrmCommissionRecordVO,
  type CrmReceiptRecordVO,
  type CrmReceivableVO,
  type CrmRenewalVO,
  type CrmSalesTargetVO,
} from '@/services/crm/receivables';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { getErrorMessage } from '@/utils/errorMessage';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { ApprovalStatusBadge } from '@/components/patterns/workflow';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import {
  COMMON_STATUS_LABELS,
  CRM_CALC_BASIS_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { CompactBreakdown, type BreakdownSegment } from '@/components/ui/compact-breakdown';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { toast } from '@/components/ui/toast';

function fmtMoney(v?: number | null): string {
  return `¥${Number(v ?? 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function recTone(status?: string): BadgeTone {
  if (status === 'RECEIVED') return 'success';
  if (status === 'PARTIAL_RECEIVED') return 'info';
  if (status === 'OVERDUE') return 'danger';
  return 'warning';
}

export function CrmReceivablePerformancePage({
  defaultTab = 'receivables',
}: {
  defaultTab?: 'receivables' | 'renewals' | 'targets' | 'commissions';
} = {}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab<'receivables' | 'renewals' | 'targets' | 'commissions'>(defaultTab, ['receivables', 'renewals', 'targets', 'commissions']);
  const [showBreakdown, setShowBreakdown] = React.useState(false);
  const [recPage, setRecPage] = React.useState(1);

  const [createRecOpen, setCreateRecOpen] = React.useState(false);
  const [recForm, setRecForm] = React.useState({ receivableName: '', customerId: '', plannedAmount: '', dueDate: '' });

  const [activeRec, setActiveRec] = React.useState<CrmReceivableVO | null>(null);
  const [receiptForm, setReceiptForm] = React.useState({ receiptAmount: '', paymentMethod: 'BANK_TRANSFER', voucherNo: '', remark: '' });
  const [bindInvoiceId, setBindInvoiceId] = React.useState<number | undefined>(undefined);
  const [writeoffForm, setWriteoffForm] = React.useState({ amount: '', remark: '' });
  const [refundOpen, setRefundOpen] = React.useState(false);
  const [refundForm, setRefundForm] = React.useState({ receiptEventId: '', refundAmount: '', reason: '' });

  const [postCommissionTarget, setPostCommissionTarget] = React.useState<CrmCommissionRecordVO | null>(null);
  const [postForm, setPostForm] = React.useState({ payrollPeriodId: '', salaryComponentId: '' });

  const [targetOpen, setTargetOpen] = React.useState(false);
  const [targetForm, setTargetForm] = React.useState({ targetName: '', periodValue: '2026-Q1', targetAmount: '' });

  const receivablesQuery = useQuery({
    queryKey: ['crm', 'receivables', recPage],
    queryFn: () => listCrmReceivables({ pageNum: recPage, pageSize: 20 }),
    enabled: tab === 'receivables',
  });

  const receiptsQuery = useQuery({
    queryKey: ['crm', 'receipt-records', activeRec?.receivableId],
    queryFn: () => listCrmReceiptRecords(activeRec!.receivableId),
    enabled: Boolean(activeRec),
  });

  const renewalsQuery = useQuery({
    queryKey: ['crm', 'renewals'],
    queryFn: () => listCrmRenewals({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'renewals',
  });

  const targetsQuery = useQuery({
    queryKey: ['crm', 'sales-targets'],
    queryFn: () => listCrmSalesTargets({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'targets',
  });

  const commissionsQuery = useQuery({
    queryKey: ['crm', 'commissions'],
    queryFn: () => listCrmCommissions({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'commissions',
  });

  const commissionOptionsQuery = useQuery({
    queryKey: ['crm', 'commission-options'],
    queryFn: getCrmCommissionOptions,
    enabled: Boolean(postCommissionTarget),
  });

  const refundSourcesQuery = useQuery({
    queryKey: ['crm', 'refund-sources', activeRec?.receivableId],
    queryFn: () => listCrmRefundReceipts(activeRec!.receivableId),
    enabled: Boolean(activeRec) && refundOpen,
  });

  const createRecMutation = useMutation({
    mutationFn: createCrmReceivable,
    onSuccess: () => {
      toast({ message: '回款计划已创建（已通过客户信用额度校验）', state: 'success' });
      setCreateRecOpen(false);
      setRecForm({ receivableName: '', customerId: '', plannedAmount: '', dueDate: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receivables'] });
    },
  });

  const addReceiptMutation = useMutation({
    mutationFn: ({ id, amount, version }: { id: number; amount: number; version?: number }) =>
      addCrmReceiptRecord(id, {
        receiptAmount: amount,
        paymentMethod: receiptForm.paymentMethod,
        voucherNo: receiptForm.voucherNo || undefined,
        remark: receiptForm.remark || undefined,
        version,
      }),
    onSuccess: () => {
      toast({ message: '分批实收流水已登记并同步更新未收余额', state: 'success' });
      setReceiptForm({ receiptAmount: '', paymentMethod: 'BANK_TRANSFER', voucherNo: '', remark: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receipt-records', activeRec?.receivableId] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receivables'] });
    },
  });

  const createTargetMutation = useMutation({
    mutationFn: createCrmSalesTarget,
    onSuccess: () => {
      toast({ message: '团队分摊口径销售目标已创建', state: 'success' });
      setTargetOpen(false);
      setTargetForm({ targetName: '', periodValue: '2026-Q1', targetAmount: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'sales-targets'] });
    },
  });

  const bindInvoiceMutation = useMutation({
    mutationFn: ({ receivableId, invoiceId }: { receivableId: number; invoiceId: number }) =>
      bindCrmReceivableInvoice(receivableId, invoiceId),
    onSuccess: () => {
      toast({ message: '已绑定 OA 发票并同步开票状态', state: 'success' });
      setBindInvoiceId(undefined);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receivables'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '绑定发票失败'), state: 'error' }),
  });

  const writeoffMutation = useMutation({
    mutationFn: ({ receivableId, amount, remark, version }: { receivableId: number; amount: number; remark?: string; version?: number }) =>
      writeoffCrmReceivable(receivableId, { amount, remark, version }),
    onSuccess: () => {
      toast({ message: '回款核销成功', state: 'success' });
      setWriteoffForm({ amount: '', remark: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receivables'] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receipt-records', activeRec?.receivableId] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '核销失败'), state: 'error' }),
  });

  const refundMutation = useMutation({
    mutationFn: () =>
      submitCrmRefundApproval({
        receivableId: activeRec!.receivableId,
        receiptEventId: Number(refundForm.receiptEventId),
        version: refundSourcesQuery.data?.version ?? activeRec?.version,
        refundAmount: Number(refundForm.refundAmount),
        reason: refundForm.reason.trim(),
      }),
    onSuccess: () => {
      toast({ message: '退款双级审批已提交，请在审批中心跟踪进度', state: 'success' });
      setRefundOpen(false);
      setRefundForm({ receiptEventId: '', refundAmount: '', reason: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'receivables'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '发起退款审批失败'), state: 'error' }),
  });

  const confirmCommissionMutation = useMutation({
    mutationFn: (allocationId: number) =>
      confirmCrmCommissions({ allocationIds: [allocationId], approvalBasis: 'CRM工作台确认' }),
    onSuccess: () => {
      toast({ message: '提成核算已确认', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'commissions'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '确认提成失败'), state: 'error' }),
  });

  const postCommissionMutation = useMutation({
    mutationFn: () =>
      postCrmCommissionsToHr({
        allocationIds: [postCommissionTarget!.allocationId ?? postCommissionTarget!.recordId ?? 0],
        payrollPeriodId: Number(postForm.payrollPeriodId),
        salaryComponentId: Number(postForm.salaryComponentId),
      }),
    onSuccess: () => {
      toast({ message: '提成已成功推送至 HR 薪酬核算期', state: 'success' });
      setPostCommissionTarget(null);
      setPostForm({ payrollPeriodId: '', salaryComponentId: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'commissions'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '推送 HR 薪资失败'), state: 'error' }),
  });

  const receivableColumns: CrmTableColumn<CrmReceivableVO>[] = [
    {
      key: 'name',
      title: '回款计划 / 客户',
      width: 240,
      render: (r) => (
        <div>
          <div className="font-medium text-foreground">{r.receivableName}</div>
          <div className="text-xs text-muted-foreground">{r.receivableNo} · {r.customerName || `客户 #${r.customerId}`}</div>
        </div>
      ),
    },
    { key: 'planned', title: '计划金额', width: 120, align: 'right', render: (r) => <span className="tabular-nums">{fmtMoney(r.plannedAmount)}</span> },
    {
      key: 'progress',
      title: '回款进度',
      width: 150,
      render: (r) => {
        const planned = Math.max(1, Number(r.plannedAmount || 0));
        const received = Math.max(0, Number(r.receivedAmount || 0));
        const pct = Math.min(100, Math.round((received / planned) * 100));
        return (
          <div className="flex items-center gap-2">
            <div className="h-1.5 w-16 overflow-hidden rounded-full bg-[#EFEFEF] dark:bg-[#27272A]">
              <div
                className="cf-viz-seg-grow h-full rounded-full bg-[#171717] dark:bg-[#FAFAFA]"
                style={{ width: `${pct}%` }}
              />
            </div>
            <span className="text-xs font-medium tabular-nums text-foreground">{pct}%</span>
          </div>
        );
      },
    },
    { key: 'received', title: '已收金额', width: 120, align: 'right', render: (r) => <span className="tabular-nums font-medium text-[var(--success)]">{fmtMoney(r.receivedAmount)}</span> },
    { key: 'outstanding', title: '未收余额', width: 120, align: 'right', render: (r) => <span className="tabular-nums font-semibold">{fmtMoney(r.outstandingAmount)}</span> },
    { key: 'dueDate', title: '应收日期', width: 110, render: (r) => <span className="tabular-nums text-xs text-muted-foreground">{r.dueDate || '—'}</span> },
    { key: 'status', title: '状态', width: 110, render: (r) => <Badge tone={recTone(r.status)} dot>{labelOf(r.status, COMMON_STATUS_LABELS)}</Badge> },
    {
      key: 'actions',
      title: '分批实收流水',
      width: 150,
      pinned: 'right',
      render: (r) => (
        <Button size="sm" variant="outline" onClick={() => setActiveRec(r)}>
          <IconReceipt className="mr-1.5 size-3.5" />
          登记回款
        </Button>
      ),
    },
  ];

  const receiptColumns: CrmTableColumn<CrmReceiptRecordVO>[] = [
    { key: 'no', title: '流水号', width: 160, render: (r) => <span className="font-mono text-xs">{r.receiptNo || `#${r.receiptRecordId}`}</span> },
    { key: 'amount', title: '本次实收', width: 120, align: 'right', render: (r) => <span className="tabular-nums font-medium">{fmtMoney(r.receiptAmount)}</span> },
    { key: 'date', title: '实收日期', width: 130, render: (r) => r.receiptDate || '—' },
    { key: 'voucher', title: '凭证号 / 备注', width: 180, render: (r) => r.voucherNo || r.remark || '—' },
  ];

  const renewalColumns: CrmTableColumn<CrmRenewalVO>[] = [
    { key: 'name', title: '续约单 / 客户', width: 240, render: (r) => <div><div className="font-medium">{r.renewalName}</div><div className="text-xs text-muted-foreground">{r.customerName}</div></div> },
    { key: 'expire', title: '当前到期日', width: 120, render: (r) => r.currentExpireDate || '—' },
    { key: 'amount', title: '预计续约额', width: 120, align: 'right', render: (r) => fmtMoney(r.expectedAmount) },
    {
      key: 'status',
      title: '状态',
      width: 110,
      render: (r) => {
        const instId = (r as { processInstanceId?: string; instanceId?: string }).processInstanceId
          ?? (r as { instanceId?: string }).instanceId;
        return instId ? (
          <ApprovalStatusBadge
            instanceId={instId}
            status={r.status}
            onActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['crm'] })}
          />
        ) : (
          <Badge tone={r.status === 'WON' ? 'success' : 'warning'}>{labelOf(r.status, COMMON_STATUS_LABELS)}</Badge>
        );
      },
    },
    {
      key: 'links',
      title: '闭环联动',
      width: 200,
      render: (r) => (
        <div className="text-xs text-muted-foreground">
          {r.renewedOpportunityId ? `商机 #${r.renewedOpportunityId}` : '未建续约商机'}
          {r.renewedContractId ? ` · 合同 #${r.renewedContractId}` : ''}
        </div>
      ),
    },
  ];

  const targetColumns: CrmTableColumn<CrmSalesTargetVO>[] = [
    { key: 'name', title: '目标名称', width: 220, render: (r) => <span className="font-medium">{r.targetName}</span> },
    { key: 'period', title: '周期', width: 110, render: (r) => r.periodValue || '—' },
    { key: 'basis', title: '业绩口径', width: 110, render: (r) => <Badge tone="purple">{labelOf(r.calculationBasis || 'TEAM_V2', CRM_CALC_BASIS_LABELS)}</Badge> },
    { key: 'target', title: '目标金额', width: 130, align: 'right', render: (r) => fmtMoney(r.targetAmount) },
    { key: 'achieved', title: '实际达成', width: 130, align: 'right', render: (r) => fmtMoney(r.achievedAmount) },
    {
      key: 'rate',
      title: '达成进度',
      width: 155,
      render: (r) => {
        const pct = Math.min(100, Math.max(0, Number(r.achievementRate ?? 0)));
        return (
          <div className="flex items-center gap-2">
            <div className="h-1.5 w-16 overflow-hidden rounded-full bg-[#EFEFEF] dark:bg-[#27272A]">
              <div
                className="cf-viz-seg-grow h-full rounded-full bg-[#2F6BFF]"
                style={{ width: `${pct}%` }}
              />
            </div>
            <span className="text-xs font-medium tabular-nums">{pct.toFixed(1)}%</span>
          </div>
        );
      },
    },
  ];

  const commissionColumns: CrmTableColumn<CrmCommissionRecordVO>[] = [
    { key: 'owner', title: '归属人 / 部门', width: 150, render: (r) => (
      <div>
        <div className="font-medium">{r.salesUserName || r.ownerName || '—'}</div>
        <div className="text-[11px] text-muted-foreground">{r.deptName || r.roleType || ''}</div>
      </div>
    ) },
    { key: 'receivable', title: '关联单据 / 客户', width: 210, render: (r) => (
      <div>
        <div className="truncate font-medium">{r.businessName || r.receivableNo || `#${r.bizId ?? r.allocationId ?? r.recordId}`}</div>
        <div className="truncate text-[11px] text-muted-foreground">{r.customerName || r.eventType || '—'}</div>
      </div>
    ) },
    { key: 'base', title: '分摊基数', width: 120, align: 'right', render: (r) => fmtMoney(r.allocatedAmount ?? r.baseAmount) },
    { key: 'commission', title: '提成金额', width: 120, align: 'right', render: (r) => <span className="font-semibold text-primary">{fmtMoney(r.commissionAmount)}</span> },
    { key: 'status', title: '核算 / 发薪状态', width: 145, render: (r) => {
      const st = (r.commissionStatus || r.status || 'PENDING').toUpperCase();
      const tone: BadgeTone =
        st === 'POSTED' || st === 'SETTLED'
          ? 'success'
          : st === 'CONFIRMED'
            ? 'info'
            : st === 'NOT_APPLICABLE'
              ? 'neutral'
              : 'warning';
      return (
        <div className="flex flex-col items-start gap-0.5">
          <Badge tone={tone}>
            {labelOf(st, COMMON_STATUS_LABELS)}
          </Badge>
          {r.payrollPeriodName ? <span className="text-[10px] text-muted-foreground">{r.payrollPeriodName}</span> : null}
        </div>
      );
    } },
    {
      key: 'actions',
      title: '提成流转',
      width: 190,
      pinned: 'right',
      render: (r) => {
        const id = r.allocationId ?? r.recordId ?? 0;
        const st = (r.commissionStatus || r.status || '').toUpperCase();
        if (st === 'NOT_APPLICABLE') {
          return <Badge tone="neutral">无需核算</Badge>;
        }
        return (
          <div className="flex items-center gap-1.5">
            {st !== 'CONFIRMED' && st !== 'POSTED' && id > 0 ? (
              <Button
                size="xs"
                variant="outline"
                disabled={confirmCommissionMutation.isPending}
                onClick={() => confirmCommissionMutation.mutate(id)}
              >
                确认提成
              </Button>
            ) : null}
            {st !== 'POSTED' && id > 0 ? (
              <Button size="xs" onClick={() => setPostCommissionTarget(r)}>
                推送 HR 薪资
              </Button>
            ) : (
              <Badge tone="success">已入薪资</Badge>
            )}
          </div>
        );
      },
    },
  ];

  const recItems = receivablesQuery.data?.items ?? [];
  const recSummary = React.useMemo(() => {
    let planned = 0;
    let received = 0;
    let outstanding = 0;
    let doneCnt = 0;
    let partialCnt = 0;
    let overdueCnt = 0;
    let pendingCnt = 0;
    for (const r of recItems) {
      planned += Number(r.plannedAmount || 0);
      received += Number(r.receivedAmount || 0);
      outstanding += Number(r.outstandingAmount || 0);
      if (r.status === 'RECEIVED') doneCnt += 1;
      else if (r.status === 'PARTIAL_RECEIVED') partialCnt += 1;
      else if (r.status === 'OVERDUE') overdueCnt += 1;
      else pendingCnt += 1;
    }
    const rate = planned > 0 ? Math.round((received / planned) * 100) : 0;
    const segments: BreakdownSegment[] = [
      { id: 'RECEIVED', label: '已全额回款', value: doneCnt, color: '#2F6BFF' },
      { id: 'PARTIAL', label: '部分回款', value: partialCnt, color: '#74A0FF' },
      { id: 'UNPAID', label: '待回款', value: pendingCnt, color: '#A8A8AE' },
      { id: 'OVERDUE', label: '已逾期', value: overdueCnt, color: '#E5484D' },
    ];
    return { planned: Math.round(planned), received: Math.round(received), outstanding: Math.round(outstanding), rate, segments };
  }, [recItems]);

  const kpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'planned',
        label: '当期计划回款',
        value: recSummary.planned,
        unit: '元',
        tone: 'info',
        hint: `共 ${receivablesQuery.data?.total ?? recItems.length} 笔回款计划`,
        icon: <IconCash className="size-4" stroke={1.75} />,
      },
      {
        id: 'received',
        label: '累计实收金额',
        value: recSummary.received,
        unit: '元',
        tone: 'success',
        hint: '支持分批实收流水核销',
        icon: <IconCircleCheck className="size-4" stroke={1.75} />,
      },
      {
        id: 'outstanding',
        label: '当前未收余额',
        value: recSummary.outstanding,
        unit: '元',
        tone: recSummary.outstanding > 0 ? 'warning' : 'success',
        hint: '按合同应收日期自动预警',
        icon: <IconAlertTriangle className="size-4" stroke={1.75} />,
      },
      {
        id: 'rate',
        label: '整体回款达成率',
        value: recSummary.rate,
        unit: '%',
        tone: recSummary.rate >= 80 ? 'success' : 'info',
        hint: '联动团队业绩与提成核算',
        icon: <IconTrendingUp className="size-4" stroke={1.75} />,
      },
    ],
    [recSummary, receivablesQuery.data?.total, recItems.length],
  );

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="回款、续约与业绩提成"
        subtitle="合同生效自动生成回款计划，支持分批实收核销与团队业绩分摊"
        extraLeft={
          <SegmentedControl<'receivables' | 'renewals' | 'targets' | 'commissions'>
            size="sm"
            value={tab}
            onChange={setTab}
            options={[
              { value: 'receivables', label: '回款计划', icon: <IconCash className="size-3.5" />, count: receivablesQuery.data?.total ?? recItems.length },
              { value: 'renewals', label: '续约预警' },
              { value: 'targets', label: '业绩目标' },
              { value: 'commissions', label: '提成核算' },
            ]}
          />
        }
        actions={
          <div className="flex items-center gap-2">
            {tab === 'receivables' ? (
              <Button size="default" variant="outline" onClick={() => setShowBreakdown((v) => !v)}>
                <span>{showBreakdown ? '收起履约分布' : '履约分布'}</span>
              </Button>
            ) : null}
            <Button size="default" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['crm'] })}>
              <IconRefresh className="size-3.5" />
              <span>刷新</span>
            </Button>
            {tab === 'receivables' && (
              <Button size="default" onClick={() => setCreateRecOpen(true)}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新建回款计划</span>
              </Button>
            )}
            {tab === 'targets' && (
              <Button size="default" onClick={() => setTargetOpen(true)}>
                <IconTargetArrow className="size-3.5" />
                <span>新建业绩目标</span>
              </Button>
            )}
          </div>
        }
      />

      <div className="min-h-0 min-w-0 flex-1 space-y-3 overflow-y-auto p-4">
        <KpiBoard items={kpis} />

        {tab === 'receivables' ? (
          <>
            {showBreakdown ? (
              <CompactBreakdown
                title="回款计划履约状态分布"
                subtitle="实时监控全额回款、部分到账与逾期风险"
                unit="笔"
                segments={recSummary.segments}
              />
            ) : null}
            <CrmTable
              columns={receivableColumns}
              data={recItems}
              rowKey={(r) => r.receivableId}
              loading={receivablesQuery.isLoading}
              footer={
                <Pagination
                  pageNum={recPage}
                  pageSize={20}
                  total={receivablesQuery.data?.total ?? 0}
                  onPageChange={setRecPage}
                  className="border-t-0 px-2.5 pt-2 pb-1"
                />
              }
            />
          </>
        ) : null}

        {tab === 'renewals' ? (
          <CrmTable columns={renewalColumns} data={renewalsQuery.data?.items ?? []} rowKey={(r) => r.renewalId} loading={renewalsQuery.isLoading} />
        ) : null}

        {tab === 'targets' ? (
          <CrmTable columns={targetColumns} data={targetsQuery.data?.items ?? []} rowKey={(r) => r.targetId} loading={targetsQuery.isLoading} />
        ) : null}

        {tab === 'commissions' ? (
          <CrmTable columns={commissionColumns} data={commissionsQuery.data?.items ?? []} rowKey={(r) => r.allocationId ?? r.recordId ?? 0} loading={commissionsQuery.isLoading} />
        ) : null}
      </div>

      {/* 新建回款计划 */}
      <Dialog open={createRecOpen} onOpenChange={setCreateRecOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新建回款计划</DialogTitle>
            <DialogDescription>手工创建无合同回款计划将自动触发客户信用额度校验。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="回款计划名称 *" value={recForm.receivableName} onChange={(e) => setRecForm((p) => ({ ...p, receivableName: e.target.value }))} />
            <BusinessEntityPicker
              entityType="customer"
              placeholder="选择关联客户 *"
              value={recForm.customerId ? Number(recForm.customerId) : undefined}
              onChange={(id) => setRecForm((p) => ({ ...p, customerId: id ? String(id) : '' }))}
            />
            <Input type="number" placeholder="计划金额 *" value={recForm.plannedAmount} onChange={(e) => setRecForm((p) => ({ ...p, plannedAmount: e.target.value }))} />
            <Input type="date" value={recForm.dueDate} onChange={(e) => setRecForm((p) => ({ ...p, dueDate: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreateRecOpen(false)}>取消</Button>
            <Button
              disabled={!recForm.receivableName.trim() || !recForm.customerId || !recForm.plannedAmount}
              onClick={() =>
                createRecMutation.mutate({
                  receivableName: recForm.receivableName.trim(),
                  customerId: Number(recForm.customerId),
                  plannedAmount: Number(recForm.plannedAmount),
                  dueDate: recForm.dueDate || undefined,
                })
              }
            >
              创建计划
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建业绩目标 */}
      <Dialog open={targetOpen} onOpenChange={setTargetOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新建销售目标（团队分摊）</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="目标名称 *" value={targetForm.targetName} onChange={(e) => setTargetForm((p) => ({ ...p, targetName: e.target.value }))} />
            <Input placeholder="考核周期（如 2026-Q1）" value={targetForm.periodValue} onChange={(e) => setTargetForm((p) => ({ ...p, periodValue: e.target.value }))} />
            <Input type="number" placeholder="目标金额 *" value={targetForm.targetAmount} onChange={(e) => setTargetForm((p) => ({ ...p, targetAmount: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTargetOpen(false)}>取消</Button>
            <Button
              disabled={!targetForm.targetName.trim() || !targetForm.targetAmount}
              onClick={() =>
                createTargetMutation.mutate({
                  targetName: targetForm.targetName.trim(),
                  periodValue: targetForm.periodValue,
                  targetAmount: Number(targetForm.targetAmount),
                  calculationBasis: 'TEAM_V2',
                })
              }
            >
              保存目标
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 分批实收流水抽屉 */}
      <Sheet open={Boolean(activeRec)} onOpenChange={(open) => !open && setActiveRec(null)}>
        <SheetContent side="right" size="md">
          <SheetHeader>
            <SheetTitle>{activeRec?.receivableName} · 分批回款登记</SheetTitle>
            <SheetDescription>
              计划 {fmtMoney(activeRec?.plannedAmount)} · 已收 {fmtMoney(activeRec?.receivedAmount)} · 未收余额 {fmtMoney(activeRec?.outstandingAmount)}
            </SheetDescription>
          </SheetHeader>

          <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
            {activeRec && Number(activeRec.outstandingAmount || 0) > 0 && (
              <div className="grid grid-cols-1 gap-2 rounded-[8px] border border-border bg-muted/20 p-3 sm:grid-cols-3">
                <Input
                  type="number"
                  placeholder="本次实收金额 *"
                  value={receiptForm.receiptAmount}
                  onChange={(e) => setReceiptForm((p) => ({ ...p, receiptAmount: e.target.value }))}
                />
                <Input
                  placeholder="银行凭证号"
                  value={receiptForm.voucherNo}
                  onChange={(e) => setReceiptForm((p) => ({ ...p, voucherNo: e.target.value }))}
                />
                <Button
                  disabled={!receiptForm.receiptAmount || addReceiptMutation.isPending}
                  onClick={() =>
                    addReceiptMutation.mutate({
                      id: activeRec.receivableId,
                      amount: Number(receiptForm.receiptAmount),
                      version: activeRec.version,
                    })
                  }
                >
                  确认登记实收
                </Button>
              </div>
            )}

            <CrmTable
              columns={receiptColumns}
              data={receiptsQuery.data ?? []}
              rowKey={(r) => r.receiptRecordId}
              loading={receiptsQuery.isLoading}
            />

            {activeRec ? (
              <div className="space-y-3 border-t border-border pt-4 text-xs">
                <div className="rounded-[8px] border border-border bg-card p-3 space-y-2">
                  <div className="font-medium text-foreground">绑定 OA 发票</div>
                  <div className="flex items-center gap-2">
                    <BusinessEntityPicker
                      entityType="invoice"
                      placeholder="搜索并选择 OA 发票…"
                      value={bindInvoiceId}
                      onChange={(id) => setBindInvoiceId(id)}
                    />
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={!bindInvoiceId || bindInvoiceMutation.isPending}
                      onClick={() =>
                        bindInvoiceId &&
                        bindInvoiceMutation.mutate({ receivableId: activeRec.receivableId, invoiceId: bindInvoiceId })
                      }
                    >
                      绑定发票
                    </Button>
                  </div>
                </div>

                <div className="rounded-[8px] border border-border bg-card p-3 space-y-2">
                  <div className="font-medium text-foreground">回款核销</div>
                  <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                    <Input
                      type="number"
                      placeholder="核销金额 *"
                      value={writeoffForm.amount}
                      onChange={(e) => setWriteoffForm((p) => ({ ...p, amount: e.target.value }))}
                    />
                    <Input
                      placeholder="核销说明（可选）"
                      value={writeoffForm.remark}
                      onChange={(e) => setWriteoffForm((p) => ({ ...p, remark: e.target.value }))}
                    />
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={!writeoffForm.amount || writeoffMutation.isPending}
                      onClick={() =>
                        writeoffMutation.mutate({
                          receivableId: activeRec.receivableId,
                          amount: Number(writeoffForm.amount),
                          remark: writeoffForm.remark || undefined,
                          version: activeRec.version,
                        })
                      }
                    >
                      执行核销
                    </Button>
                  </div>
                </div>

                {Number(activeRec.receivedAmount || 0) > 0 ? (
                  <div className="flex justify-end">
                    <Button
                      size="sm"
                      variant="outline"
                      className="text-destructive border-destructive/40"
                      onClick={() => {
                        setRefundForm({ receiptEventId: '', refundAmount: '', reason: '' });
                        setRefundOpen(true);
                      }}
                    >
                      发起退款双级审批
                    </Button>
                  </div>
                ) : null}
              </div>
            ) : null}
          </div>
        </SheetContent>
      </Sheet>

      {/* 退款双级审批弹窗 */}
      <Dialog open={refundOpen} onOpenChange={setRefundOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>发起客户退款审批</DialogTitle>
            <DialogDescription>选择已入账实收流水并填写退款金额与原因，提交后自动走双级财务审批。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">来源实收流水 *</label>
              <Select
                value={refundForm.receiptEventId}
                onValueChange={(v) => {
                  if (v) setRefundForm((p) => ({ ...p, receiptEventId: v }));
                }}
              >
                <SelectTrigger><SelectValue placeholder="选择实收流水" /></SelectTrigger>
                <SelectContent>
                  {(refundSourcesQuery.data?.items ?? refundSourcesQuery.data?.receipts ?? []).map((src) => {
                    const eid = src.receiptEventId ?? src.eventId ?? 0;
                    return (
                      <SelectItem key={eid} value={String(eid)}>
                        {src.receiptNo || `流水 #${eid}`} · 可退 {fmtMoney(src.refundableAmount ?? src.receiptAmount)}
                      </SelectItem>
                    );
                  })}
                </SelectContent>
              </Select>
            </div>
            <Input
              type="number"
              placeholder="退款金额（元）*"
              value={refundForm.refundAmount}
              onChange={(e) => setRefundForm((p) => ({ ...p, refundAmount: e.target.value }))}
            />
            <Textarea
              rows={3}
              placeholder="退款原因 *"
              value={refundForm.reason}
              onChange={(e) => setRefundForm((p) => ({ ...p, reason: e.target.value }))}
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRefundOpen(false)}>取消</Button>
            <Button
              disabled={
                !refundForm.receiptEventId ||
                !refundForm.refundAmount ||
                !refundForm.reason.trim() ||
                refundMutation.isPending
              }
              onClick={() => refundMutation.mutate()}
            >
              提交退款审批
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 推送提成至 HR 薪资弹窗 */}
      <Dialog open={Boolean(postCommissionTarget)} onOpenChange={(open) => !open && setPostCommissionTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>推送销售提成至 HR 薪酬周期</DialogTitle>
            <DialogDescription>
              归属人：{postCommissionTarget?.salesUserName || postCommissionTarget?.ownerName} · 提成金额{' '}
              {fmtMoney(postCommissionTarget?.commissionAmount)}
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">目标 HR 薪酬周期 *</label>
              <Select
                value={postForm.payrollPeriodId}
                onValueChange={(v) => {
                  if (v) setPostForm((p) => ({ ...p, payrollPeriodId: v }));
                }}
              >
                <SelectTrigger><SelectValue placeholder="选择发薪周期" /></SelectTrigger>
                <SelectContent>
                  {(commissionOptionsQuery.data?.periods ?? []).map((p) => (
                    <SelectItem key={p.id} value={String(p.id)}>{p.name}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">对应薪资项 *</label>
              <Select
                value={postForm.salaryComponentId}
                onValueChange={(v) => {
                  if (v) setPostForm((p) => ({ ...p, salaryComponentId: v }));
                }}
              >
                <SelectTrigger><SelectValue placeholder="选择提成薪资项" /></SelectTrigger>
                <SelectContent>
                  {(commissionOptionsQuery.data?.components ?? []).map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>{c.name}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setPostCommissionTarget(null)}>取消</Button>
            <Button
              disabled={!postForm.payrollPeriodId || !postForm.salaryComponentId || postCommissionMutation.isPending}
              onClick={() => postCommissionMutation.mutate()}
            >
              确认推送至 HR
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

export default CrmReceivablePerformancePage;
