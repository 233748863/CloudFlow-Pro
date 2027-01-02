import React, { useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useAuth } from '@/context/AuthContext';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconCalculator,
  IconCash,
  IconCheck,
  IconPlus,
  IconRefresh,
  IconSend,
  IconShieldCheck,
  IconShieldExclamation,
  IconShoppingCart,
  IconTruck,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrPayrollApi } from '@/services/hr/payroll';
import type { PayrollVarianceAuditStatus } from '@/services/hr/payrollAudit';
import type {
  HrAdvanceVO,
  HrBenefitRequestVO,
  HrCompensationSimulateVO,
  HrMallItemVO,
  HrMallOrderVO,
  HrPayrollBatchDetailVO,
  HrPayrollBatchVO,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, statusMeta } from './_components/hrFormat';
import { PayrollVarianceAuditDrawer } from './_components/PayrollVarianceAuditDrawer';
import { HrPayrollConfigTab } from './_components/HrPayrollConfigTab';

type PayrollBatchRow = HrPayrollBatchVO & {
  batchId?: number;
  postingDate?: string;
  payrollPeriodId?: number;
  instanceId?: string;
  varianceAuditStatus?: PayrollVarianceAuditStatus;
  varianceBlockerCount?: number;
  varianceWarningCount?: number;
  varianceConfirmedWarningCount?: number;
};

type PayrollBatchEmployeeItem = NonNullable<HrPayrollBatchDetailVO['employees']>[number] & {
  id?: number;
  batchEmployeeId?: number;
  grossTotal?: number;
  taxAmount?: number;
  netTotal?: number;
  calcStatus?: string;
};

type PayrollBatchDetailResponse = Omit<HrPayrollBatchDetailVO, 'employees'> & {
  batch?: PayrollBatchRow;
  employees?: PayrollBatchEmployeeItem[];
  instanceId?: string;
  processInstanceId?: string;
};

function resolveBatchId(row: PayrollBatchRow): number {
  return row.batchId ?? row.id;
}

function resolveBatchPeriodText(row: PayrollBatchRow): string {
  if (row.periodMonth) return row.periodMonth;
  if (row.postingDate) return row.postingDate.slice(0, 7);
  return '—';
}

function renderAuditGateBadge(row: PayrollBatchRow): React.ReactNode {
  const auditStatus = row.varianceAuditStatus;
  if (auditStatus === 'PASSED') {
    return (
      <Badge tone="success" dot>
        审计通过
      </Badge>
    );
  }
  if (auditStatus === 'BLOCKED') {
    return (
      <Badge tone="danger" dot>
        阻断 {row.varianceBlockerCount ?? 0} 项
      </Badge>
    );
  }
  if (auditStatus === 'PENDING_CONFIRM') {
    const remaining = Math.max(
      0,
      (row.varianceWarningCount ?? 0) - (row.varianceConfirmedWarningCount ?? 0),
    );
    return (
      <Badge tone="warning" dot>
        待核 {remaining} 项
      </Badge>
    );
  }
  if (row.status === 'CALCULATED' || row.status === 'FAILED') {
    return <Badge tone="neutral">待生成审计</Badge>;
  }
  return <span className="text-xs text-muted-foreground">—</span>;
}

function resolveAuditAlertTone(status?: PayrollVarianceAuditStatus): {
  variant: 'error' | 'warning' | 'success' | 'info';
  title: string;
  badgeTone: BadgeTone;
} {
  if (status === 'BLOCKED') {
    return { variant: 'error', title: '差异审计红线阻断（提交审批已拦截）', badgeTone: 'danger' };
  }
  if (status === 'PENDING_CONFIRM') {
    return { variant: 'warning', title: '差异审计待人工核实确认', badgeTone: 'warning' };
  }
  if (status === 'PASSED') {
    return { variant: 'success', title: '发薪前环比差异审计门禁已通过', badgeTone: 'success' };
  }
  return { variant: 'info', title: '尚未生成发薪前环比差异审计', badgeTone: 'info' };
}

export default function HrPayrollAdvancePage({ defaultTab = 'batches' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuth();
  const canManagePayroll = hasPermission(['hr:compensation:list', 'hr:payroll:list', 'hr:compensation:manage']);
  const canViewPayrollAudit = hasPermission(['hr:payroll-audit:view', 'hr:payroll-audit:confirm', 'hr:payroll:list', 'hr:compensation:list']);
  const canConfirmPayrollAudit = hasPermission(['hr:payroll-audit:confirm', 'hr:payroll:submit', 'hr:compensation:manage']);
  const allowedTabs = useMemo(
    () =>
      canManagePayroll
        ? (['batches', 'config', 'simulator', 'advances', 'benefits', 'mall'] as const)
        : (['advances', 'benefits', 'mall'] as const),
    [canManagePayroll],
  );
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, allowedTabs);
  const [selectedBatchId, setSelectedBatchId] = useState<number | null>(null);
  const [auditTarget, setAuditTarget] = useState<{ batchId: number; batchLabel: string } | null>(null);
  const [simForm, setSimForm] = useState({ baseSalary: '20000', specialDeductions: '1500', city: '上海' });
  const [simResult, setSimResult] = useState<HrCompensationSimulateVO | null>(null);

  const [batchDialogOpen, setBatchDialogOpen] = useState(false);
  const [batchForm, setBatchForm] = useState({ batchName: '', periodMonth: new Date().toISOString().slice(0, 7) });

  const [advanceOpen, setAdvanceOpen] = useState(false);
  const [advanceForm, setAdvanceForm] = useState({
    amount: '',
    purpose: '',
    repayMode: 'SALARY_DEDUCT',
    repayStartMonth: new Date().toISOString().slice(0, 7),
    repayMonths: '3',
  });

  const [benefitOpen, setBenefitOpen] = useState(false);
  const [benefitForm, setBenefitForm] = useState({
    employeeId: undefined as number | undefined,
    requestType: 'ALLOWANCE',
    amount: '',
    reason: '',
  });

  const [mallItemOpen, setMallItemOpen] = useState(false);
  const [mallItemForm, setMallItemForm] = useState({ itemName: '', category: 'GIFT', pointPrice: '100', stock: '50' });

  const [orderItem, setOrderItem] = useState<HrMallItemVO | null>(null);
  const [orderForm, setOrderForm] = useState({ quantity: '1', receiverName: '', receiverPhone: '', receiverAddress: '', remark: '' });

  const [shipOrder, setShipOrder] = useState<HrMallOrderVO | null>(null);
  const [shipForm, setShipForm] = useState({ expressCompany: '顺丰速运', expressNo: '' });

  const batchesQuery = useQuery({
    queryKey: ['hr', 'payroll', 'batches'],
    queryFn: () => hrPayrollApi.listBatches(),
    enabled: activeTab === 'batches',
  });

  const batchDetailQuery = useQuery({
    queryKey: ['hr', 'payroll', 'batch-detail', selectedBatchId],
    queryFn: () => hrPayrollApi.getBatchDetail(selectedBatchId!),
    enabled: selectedBatchId != null,
  });

  const advancesQuery = useQuery({
    queryKey: ['hr', 'payroll', 'advances'],
    queryFn: () => (canManagePayroll ? hrPayrollApi.listAdvances({ pageNum: 1, pageSize: 50 }) : hrPayrollApi.listMyAdvances({ pageNum: 1, pageSize: 50 })),
    enabled: activeTab === 'advances',
  });

  const benefitsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'benefit-requests'],
    queryFn: () => (canManagePayroll ? hrPayrollApi.listBenefitRequests({ pageNum: 1, pageSize: 50 }) : hrPayrollApi.listMyBenefitRequests({ pageNum: 1, pageSize: 50 })),
    enabled: activeTab === 'benefits',
  });

  const mallItemsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'mall-items'],
    queryFn: () => hrPayrollApi.listMallItems({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'mall',
  });

  const mallOrdersQuery = useQuery({
    queryKey: ['hr', 'payroll', 'mall-orders'],
    queryFn: () => hrPayrollApi.listMallOrders({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'mall',
  });

  const invalidatePayroll = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll'] });

  const createBatchMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.createBatch({
        batchName: batchForm.batchName.trim() || `${batchForm.periodMonth} 月薪资批次`,
        periodMonth: batchForm.periodMonth,
      }),
    onSuccess: () => {
      toast.success('算薪批次已创建');
      setBatchDialogOpen(false);
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建算薪批次失败')),
  });

  const batchActionMutation = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: 'calculate' | 'retry' | 'submit' | 'pay' | 'cancel' }) => {
      if (action === 'calculate') return hrPayrollApi.calculateBatch(id);
      if (action === 'retry') return hrPayrollApi.retryBatch(id);
      if (action === 'submit') return hrPayrollApi.submitBatch(id);
      if (action === 'pay') return hrPayrollApi.payBatch(id);
      return hrPayrollApi.cancelBatch(id);
    },
    onSuccess: () => {
      toast.success('批次状态已更新');
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '批次操作失败')),
  });

  const simulateMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.simulateCompensation({
        baseSalary: Number(simForm.baseSalary) || 0,
        specialDeductions: Number(simForm.specialDeductions) || 0,
        city: simForm.city.trim() || undefined,
      }),
    onSuccess: (res) => {
      setSimResult(res);
      toast.success('已完成服务端实时个税与五险一金试算');
    },
    onError: (err) => toast.error(getErrorMessage(err, '薪酬试算失败')),
  });

  const createAdvanceMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.createAdvance(
        {
          amount: Number(advanceForm.amount),
          purpose: advanceForm.purpose.trim(),
          repayMode: advanceForm.repayMode,
          repayStartMonth: advanceForm.repayStartMonth || undefined,
          repayMonths: advanceForm.repayMode === 'SALARY_DEDUCT' ? Number(advanceForm.repayMonths) || 1 : undefined,
        },
        crypto.randomUUID(),
      ),
    onSuccess: () => {
      toast.success('借款申请草稿已创建');
      setAdvanceOpen(false);
      setAdvanceForm({ amount: '', purpose: '', repayMode: 'SALARY_DEDUCT', repayStartMonth: new Date().toISOString().slice(0, 7), repayMonths: '3' });
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建借款申请失败')),
  });

  const submitAdvanceMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrPayrollApi.submitAdvance(id, version),
    onSuccess: () => { toast.success('借款申请已提交审批'); invalidatePayroll(); },
    onError: (err) => toast.error(getErrorMessage(err, '提交借款失败')),
  });

  const withdrawAdvanceMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrPayrollApi.withdrawAdvance(id, version, '申请人主动撤回'),
    onSuccess: () => { toast.success('借款申请已撤回'); invalidatePayroll(); },
    onError: (err) => toast.error(getErrorMessage(err, '撤回借款失败')),
  });

  const createBenefitMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.createBenefitRequest({
        employeeId: benefitForm.employeeId,
        requestType: benefitForm.requestType,
        amount: Number(benefitForm.amount) || 0,
        reason: benefitForm.reason.trim(),
      }),
    onSuccess: () => {
      toast.success('福利申请已创建');
      setBenefitOpen(false);
      setBenefitForm({ employeeId: undefined, requestType: 'ALLOWANCE', amount: '', reason: '' });
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建福利申请失败')),
  });

  const submitBenefitMutation = useMutation({
    mutationFn: (id: number) => hrPayrollApi.submitBenefitRequest(id),
    onSuccess: () => { toast.success('福利申请已提交审批'); invalidatePayroll(); },
    onError: (err) => toast.error(getErrorMessage(err, '提交福利申请失败')),
  });

  const createMallItemMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.createMallItem({
        itemName: mallItemForm.itemName.trim(),
        category: mallItemForm.category.trim() || 'GIFT',
        pointPrice: Number(mallItemForm.pointPrice) || 100,
        stock: Number(mallItemForm.stock) || 10,
      }),
    onSuccess: () => {
      toast.success('积分商品已创建');
      setMallItemOpen(false);
      setMallItemForm({ itemName: '', category: 'GIFT', pointPrice: '100', stock: '50' });
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建商品失败')),
  });

  const toggleItemShelfMutation = useMutation({
    mutationFn: ({ id, onShelf }: { id: number; onShelf: boolean }) => hrPayrollApi.toggleMallItemShelf(id, onShelf),
    onSuccess: () => { toast.success('商品上架状态已更新'); invalidatePayroll(); },
    onError: (err) => toast.error(getErrorMessage(err, '更新商品状态失败')),
  });

  const placeOrderMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.placeMallOrder({
        itemId: orderItem!.id,
        quantity: Number(orderForm.quantity) || 1,
        receiverName: orderForm.receiverName.trim(),
        receiverPhone: orderForm.receiverPhone.trim(),
        receiverAddress: orderForm.receiverAddress.trim(),
        remark: orderForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('积分兑换下单成功');
      setOrderItem(null);
      setOrderForm({ quantity: '1', receiverName: '', receiverPhone: '', receiverAddress: '', remark: '' });
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '下单失败')),
  });

  const shipOrderMutation = useMutation({
    mutationFn: () => hrPayrollApi.shipMallOrder(shipOrder!.id, shipForm.expressCompany.trim(), shipForm.expressNo.trim()),
    onSuccess: () => {
      toast.success('订单已发货');
      setShipOrder(null);
      setShipForm({ expressCompany: '顺丰速运', expressNo: '' });
      invalidatePayroll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '发货失败')),
  });

  const completeOrderMutation = useMutation({
    mutationFn: (id: number) => hrPayrollApi.completeMallOrder(id),
    onSuccess: () => { toast.success('已确认收货'); invalidatePayroll(); },
    onError: (err) => toast.error(getErrorMessage(err, '确认收货失败')),
  });

  const cancelOrderMutation = useMutation({
    mutationFn: (id: number) => hrPayrollApi.cancelMallOrder(id, '主动取消'),
    onSuccess: () => { toast.success('订单已取消'); invalidatePayroll(); },
    onError: (err) => toast.error(getErrorMessage(err, '取消订单失败')),
  });

  const batchColumns = useMemo<DataTableColumn<PayrollBatchRow>[]>(
    () => [
      { key: 'no', title: '批次号', width: 155, render: (r) => <span className="tabular-nums">{r.batchNo}</span> },
      { key: 'name', title: '批次名称', render: (r) => <span className="font-medium">{r.batchName || resolveBatchPeriodText(r)}</span> },
      { key: 'month', title: '算薪月份', width: 96, render: (r) => resolveBatchPeriodText(r) },
      { key: 'cnt', title: '人数', width: 72, align: 'right', render: (r) => r.employeeCount ?? 0 },
      { key: 'gross', title: '应发总额', width: 124, align: 'right', render: (r) => formatMoney(r.totalGross) },
      { key: 'net', title: '实发总额', width: 124, align: 'right', render: (r) => <span className="font-medium">{formatMoney(r.totalNet)}</span> },
      { key: 'status', title: '状态', width: 94, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
      { key: 'audit', title: '差异审计门禁', width: 118, render: (r) => renderAuditGateBadge(r) },
      {
        key: 'ops',
        title: '操作',
        width: 110,
        align: 'right',
        render: (r) => {
          const id = resolveBatchId(r);
          const canAudit = canViewPayrollAudit && ['CALCULATED', 'FAILED', 'SUBMITTED', 'PAID'].includes(r.status);
          return canAudit ? (
            <Button
              variant={r.varianceAuditStatus === 'BLOCKED' ? 'destructive' : 'outline'}
              size="sm"
              onClick={(event) => {
                event.stopPropagation();
                setAuditTarget({ batchId: id, batchLabel: r.batchNo || `#${id}` });
              }}
            >
              {r.varianceAuditStatus === 'BLOCKED' ? (
                <IconShieldExclamation className="size-3.5" stroke={1.75} />
              ) : (
                <IconShieldCheck className="size-3.5" stroke={1.75} />
              )}
              差异审计
            </Button>
          ) : null;
        },
      },
    ],
    [canViewPayrollAudit],
  );

  const rawDetail = batchDetailQuery.data as PayrollBatchDetailResponse | undefined;
  const detailBatch: PayrollBatchRow | undefined = rawDetail?.batch ?? rawDetail;
  const detailBatchId = detailBatch ? resolveBatchId(detailBatch) : null;
  const detailRows: PayrollBatchEmployeeItem[] = useMemo(() => {
    if (!rawDetail) return [];
    if (Array.isArray(rawDetail.slips) && rawDetail.slips.length > 0) {
      return rawDetail.slips.map((slip) => ({
        id: slip.id,
        employeeId: slip.employeeId ?? slip.id,
        employeeName: slip.employeeName,
        grossSalary: slip.grossSalary != null ? Number(slip.grossSalary) : Number(slip.grossTotal ?? 0),
        personalTax: slip.personalTax != null ? Number(slip.personalTax) : Number(slip.taxAmount ?? 0),
        netSalary: slip.netSalary != null ? Number(slip.netSalary) : Number(slip.netTotal ?? 0),
        status: slip.status,
      }));
    }
    return rawDetail.employees ?? [];
  }, [rawDetail]);
  const detailAuditMeta = detailBatch ? resolveAuditAlertTone(detailBatch.varianceAuditStatus) : null;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="薪酬算薪与借款福利"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidatePayroll}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {canManagePayroll && activeTab === 'batches' ? (
              <Button size="sm" onClick={() => setBatchDialogOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建算薪批次
              </Button>
            ) : null}
            {activeTab === 'advances' ? (
              <Button size="sm" onClick={() => setAdvanceOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                申请员工借款
              </Button>
            ) : null}
            {activeTab === 'benefits' ? (
              <Button size="sm" onClick={() => setBenefitOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                发起福利申请
              </Button>
            ) : null}
            {canManagePayroll && activeTab === 'mall' ? (
              <Button size="sm" onClick={() => setMallItemOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增积分商品
              </Button>
            ) : null}
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          {canManagePayroll ? <TabsTrigger value="batches">算薪批次与发薪</TabsTrigger> : null}
          {canManagePayroll ? <TabsTrigger value="config">周期·定薪·调薪与社保配置</TabsTrigger> : null}
          {canManagePayroll ? <TabsTrigger value="simulator">服务端薪酬个税模拟</TabsTrigger> : null}
          <TabsTrigger value="advances">员工借款与还款</TabsTrigger>
          <TabsTrigger value="benefits">福利申请</TabsTrigger>
          <TabsTrigger value="mall">积分商城与兑换订单</TabsTrigger>
        </TabsList>

        <TabsContent value="batches" className="p-4">
          <DataTablePro<PayrollBatchRow>
            columns={batchColumns}
            data={(batchesQuery.data ?? []) as PayrollBatchRow[]}
            rowKey={(r) => resolveBatchId(r)}
            loading={batchesQuery.isLoading}
            onRowClick={(r) => setSelectedBatchId(resolveBatchId(r))}
          />
        </TabsContent>

        {canManagePayroll ? (
          <TabsContent value="config">
            <HrPayrollConfigTab />
          </TabsContent>
        ) : null}

        <TabsContent value="simulator" className="p-4">
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
            <Card className="space-y-3 p-4 lg:col-span-5">
              <h3 className="text-sm font-semibold text-foreground">薪酬个税模拟（后端累计预扣引擎）</h3>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">月度基本薪资（元）</label>
                <Input type="number" value={simForm.baseSalary} onChange={(e) => setSimForm((p) => ({ ...p, baseSalary: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">月度专项附加扣除（元）</label>
                <Input type="number" value={simForm.specialDeductions} onChange={(e) => setSimForm((p) => ({ ...p, specialDeductions: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">参保城市</label>
                <Input value={simForm.city} onChange={(e) => setSimForm((p) => ({ ...p, city: e.target.value }))} />
              </div>
              <Button size="sm" disabled={simulateMutation.isPending} onClick={() => simulateMutation.mutate()}>
                <IconCalculator className="size-3.5" stroke={1.75} />
                执行服务端试算
              </Button>
            </Card>

            <Card className="p-4 lg:col-span-7">
              <h3 className="mb-3 text-sm font-semibold text-foreground">试算结果</h3>
              {simResult ? (
                <div className="grid grid-cols-2 gap-3 text-[13px] sm:grid-cols-3">
                  <div><div className="text-xs text-muted-foreground">应发总额</div><div className="font-semibold tabular-nums">{formatMoney(simResult.gross)}</div></div>
                  <div><div className="text-xs text-muted-foreground">社保个人缴费</div><div className="font-semibold tabular-nums">{formatMoney(simResult.socialPersonal)}</div></div>
                  <div><div className="text-xs text-muted-foreground">专项附加扣除</div><div className="font-semibold tabular-nums">{formatMoney(simResult.specialDeductions)}</div></div>
                  <div><div className="text-xs text-muted-foreground">应纳税所得额</div><div className="font-semibold tabular-nums">{formatMoney(simResult.taxableIncome)}</div></div>
                  <div><div className="text-xs text-muted-foreground">个人所得税</div><div className="font-semibold text-[var(--error)] tabular-nums">{formatMoney(simResult.personalTax)}</div></div>
                  <div><div className="text-xs text-muted-foreground">实发净额</div><div className="text-base font-semibold text-[var(--success)] tabular-nums">{formatMoney(simResult.netSalary)}</div></div>
                </div>
              ) : (
                <div className="py-10 text-center text-xs text-muted-foreground">输入参数后点击“执行服务端试算”获取真实个税与实发结果</div>
              )}
            </Card>
          </div>
        </TabsContent>

        <TabsContent value="advances" className="p-4">
          <DataTablePro<HrAdvanceVO>
            columns={[
              { key: 'no', title: '借款单号', width: 145, render: (r) => r.advanceNo || `#${r.advanceId}` },
              { key: 'emp', title: '借款人', render: (r) => <span className="font-medium">{r.employeeName || '—'}</span> },
              { key: 'amt', title: '借款金额', width: 120, align: 'right', render: (r) => formatMoney(r.amount) },
              { key: 'rem', title: '待还余额', width: 120, align: 'right', render: (r) => formatMoney(r.remainingAmount) },
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              {
                key: 'ops',
                title: '操作',
                width: 150,
                align: 'right',
                render: (r) => (
                  <div className="flex justify-end gap-1">
                    {['DRAFT', 'APPLYING', 'REJECTED'].includes(r.status) ? (
                      <Button variant="outline" size="sm" onClick={() => submitAdvanceMutation.mutate({ id: r.advanceId, version: r.version ?? 0 })}>
                        <IconSend className="size-3" stroke={1.75} />
                        提审
                      </Button>
                    ) : null}
                    {['SUBMITTED', 'APPROVING', 'APPLYING'].includes(r.status) ? (
                      <Button variant="ghost" size="sm" onClick={() => withdrawAdvanceMutation.mutate({ id: r.advanceId, version: r.version ?? 0 })}>
                        撤回
                      </Button>
                    ) : null}
                  </div>
                ),
              },
            ]}
            data={advancesQuery.data?.items ?? []}
            rowKey={(r) => r.advanceId}
            loading={advancesQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="benefits" className="p-4">
          <DataTablePro<HrBenefitRequestVO>
            columns={[
              { key: 'no', title: '申请单号', width: 145, render: (r) => r.requestNo || `#${r.id}` },
              { key: 'emp', title: '申请人', render: (r) => r.employeeName || '—' },
              { key: 'type', title: '福利类型', render: (r) => r.benefitType || '—' },
              { key: 'amt', title: '金额', width: 120, align: 'right', render: (r) => formatMoney(r.amount) },
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              {
                key: 'ops',
                title: '操作',
                width: 100,
                align: 'right',
                render: (r) =>
                  r.status === 'DRAFT' || r.status === 'REJECTED' ? (
                    <Button variant="outline" size="sm" onClick={() => submitBenefitMutation.mutate(r.id)}>
                      <IconSend className="size-3" stroke={1.75} />
                      提审
                    </Button>
                  ) : null,
              },
            ]}
            data={benefitsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={benefitsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="mall" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">积分商品目录</h3>
            <DataTablePro<HrMallItemVO>
              columns={[
                { key: 'name', title: '商品名称', render: (r) => <span className="font-medium">{r.itemName}</span> },
                { key: 'pts', title: '所需积分', width: 85, align: 'right', render: (r) => r.pointsRequired },
                { key: 'stock', title: '库存', width: 65, align: 'right', render: (r) => r.stock },
                { key: 'status', title: '状态', width: 85, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                {
                  key: 'op',
                  title: '操作',
                  width: 150,
                  align: 'right',
                  render: (r) => (
                    <div className="flex justify-end gap-1">
                      {r.status === 'ON_SHELF' && (r.stock ?? 0) > 0 ? (
                        <Button variant="outline" size="sm" onClick={() => setOrderItem(r)}>
                          <IconShoppingCart className="size-3" stroke={1.75} />
                          兑换
                        </Button>
                      ) : null}
                      {canManagePayroll ? (
                        <Button variant="ghost" size="sm" onClick={() => toggleItemShelfMutation.mutate({ id: r.id, onShelf: r.status !== 'ON_SHELF' })}>
                          {r.status === 'ON_SHELF' ? '下架' : '上架'}
                        </Button>
                      ) : null}
                    </div>
                  ),
                },
              ]}
              data={mallItemsQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={mallItemsQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">兑换订单</h3>
            <DataTablePro<HrMallOrderVO>
              columns={[
                { key: 'no', title: '订单号', render: (r) => r.orderNo || `#${r.id}` },
                { key: 'item', title: '商品', render: (r) => `${r.itemName || '—'} ×${r.quantity}` },
                { key: 'pts', title: '积分', width: 70, align: 'right', render: (r) => r.totalPoints },
                { key: 'status', title: '状态', width: 85, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                {
                  key: 'ops',
                  title: '操作',
                  width: 140,
                  align: 'right',
                  render: (r) => (
                    <div className="flex justify-end gap-1">
                      {canManagePayroll && ['PAID', 'APPROVED', 'PENDING_SHIP'].includes(r.status) ? (
                        <Button variant="outline" size="sm" onClick={() => setShipOrder(r)}>
                          <IconTruck className="size-3" stroke={1.75} />
                          发货
                        </Button>
                      ) : null}
                      {r.status === 'SHIPPED' ? (
                        <Button variant="outline" size="sm" onClick={() => completeOrderMutation.mutate(r.id)}>
                          <IconCheck className="size-3" stroke={1.75} />
                          签收
                        </Button>
                      ) : null}
                      {['PENDING', 'PAID'].includes(r.status) ? (
                        <Button variant="ghost" size="sm" onClick={() => cancelOrderMutation.mutate(r.id)}>取消</Button>
                      ) : null}
                    </div>
                  ),
                },
              ]}
              data={mallOrdersQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={mallOrdersQuery.isLoading}
            />
          </div>
        </TabsContent>
      </Tabs>

      {/* 算薪批次明细抽屉 */}
      <DetailDrawer
        open={selectedBatchId != null}
        onOpenChange={(open) => { if (!open) setSelectedBatchId(null); }}
        size="xl"
        approvalInstanceId={rawDetail?.processInstanceId ?? detailBatch?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['hr'] })}
        title={detailBatch?.batchNo || '算薪批次明细'}
        description={
          detailBatch
            ? `${resolveBatchPeriodText(detailBatch)} · SHA-256 封存校验 ${detailBatch.sealHash ? detailBatch.sealHash.slice(0, 12) + '…' : '待封存'}`
            : ''
        }
        headerExtra={detailBatch ? renderAuditGateBadge(detailBatch) : null}
        footer={
          detailBatch && detailBatchId != null ? (
            <>
              <Button variant="outline" size="sm" onClick={() => batchActionMutation.mutate({ id: detailBatchId, action: 'calculate' })}>
                <IconCalculator className="size-3.5" stroke={1.75} />
                重算批次
              </Button>
              <Button variant="outline" size="sm" onClick={() => batchActionMutation.mutate({ id: detailBatchId, action: 'retry' })}>
                重试失败项
              </Button>
              {canViewPayrollAudit && ['CALCULATED', 'FAILED', 'SUBMITTED', 'PAID'].includes(detailBatch.status) ? (
                <Button
                  variant={detailBatch.varianceAuditStatus === 'BLOCKED' ? 'destructive' : 'outline'}
                  size="sm"
                  onClick={() =>
                    setAuditTarget({
                      batchId: detailBatchId,
                      batchLabel: detailBatch.batchNo || `#${detailBatchId}`,
                    })
                  }
                >
                  {detailBatch.varianceAuditStatus === 'PENDING_CONFIRM' ? (
                    <IconAlertTriangle className="size-3.5" stroke={1.75} />
                  ) : (
                    <IconShieldCheck className="size-3.5" stroke={1.75} />
                  )}
                  差异审计
                </Button>
              ) : null}
              <Button
                variant="outline"
                size="sm"
                disabled={batchActionMutation.isPending}
                onClick={() => batchActionMutation.mutate({ id: detailBatchId, action: 'submit' })}
              >
                <IconSend className="size-3.5" stroke={1.75} />
                提交审批
              </Button>
              <Button size="sm" onClick={() => batchActionMutation.mutate({ id: detailBatchId, action: 'pay' })}>
                <IconCash className="size-3.5" stroke={1.75} />
                确认发薪
              </Button>
              {detailBatch.status !== 'PAID' && detailBatch.status !== 'CANCELLED' ? (
                <Button variant="ghost" size="sm" onClick={() => batchActionMutation.mutate({ id: detailBatchId, action: 'cancel' })}>
                  作废
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {detailBatch && detailBatchId != null ? (
          <div className="space-y-4">
            {canViewPayrollAudit && detailAuditMeta && ['CALCULATED', 'FAILED'].includes(detailBatch.status) ? (
              <Alert variant={detailAuditMeta.variant}>
                <AlertTitle>{detailAuditMeta.title}</AlertTitle>
                <AlertDescription className="flex flex-wrap items-center justify-between gap-2">
                  <span>
                    {detailBatch.varianceAuditStatus === 'BLOCKED'
                      ? `存在 ${detailBatch.varianceBlockerCount ?? 0} 项红线阻断，须修正源数据并重算后再提交发薪。`
                      : detailBatch.varianceAuditStatus === 'PENDING_CONFIRM'
                        ? `尚有 ${Math.max(0, (detailBatch.varianceWarningCount ?? 0) - (detailBatch.varianceConfirmedWarningCount ?? 0))} 项高波动预警待核实签注，确认全部预警后即可提交审批。`
                        : detailBatch.varianceAuditStatus === 'PASSED'
                          ? '0 项红线阻断且高波动预警已全部核实确认，可直接提交审批封存。'
                          : '点击右侧「打开差异审计」自动对比上期工资单并生成 100% 守恒差额归因。'}
                  </span>
                  <Button
                    variant="outline"
                    size="xs"
                    onClick={() =>
                      setAuditTarget({
                        batchId: detailBatchId,
                        batchLabel: detailBatch.batchNo || `#${detailBatchId}`,
                      })
                    }
                  >
                    <IconShieldCheck className="size-3.5" stroke={1.75} />
                    打开差异审计
                  </Button>
                </AlertDescription>
              </Alert>
            ) : null}

            <div className="grid grid-cols-3 gap-3 rounded-[8px] border border-border p-3 text-[13px]">
              <div><div className="text-xs text-muted-foreground">应发总额</div><div className="font-semibold tabular-nums">{formatMoney(detailBatch.totalGross)}</div></div>
              <div><div className="text-xs text-muted-foreground">个税总额</div><div className="font-semibold tabular-nums">{formatMoney(detailBatch.totalTax)}</div></div>
              <div><div className="text-xs text-muted-foreground">实发总额</div><div className="font-semibold text-[var(--success)] tabular-nums">{formatMoney(detailBatch.totalNet)}</div></div>
            </div>
            <DataTablePro<PayrollBatchEmployeeItem>
              columns={[
                { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
                { key: 'gross', title: '应发', align: 'right', render: (r) => formatMoney(r.grossSalary ?? r.grossTotal) },
                { key: 'tax', title: '个税', align: 'right', render: (r) => formatMoney(r.personalTax ?? r.taxAmount) },
                { key: 'net', title: '实发', align: 'right', render: (r) => <span className="font-medium">{formatMoney(r.netSalary ?? r.netTotal)}</span> },
                { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status ?? r.calcStatus).tone}>{statusMeta(r.status ?? r.calcStatus).label}</Badge> },
              ]}
              data={detailRows}
              rowKey={(r) => r.id ?? r.batchEmployeeId ?? r.employeeId}
            />
          </div>
        ) : null}
      </DetailDrawer>

      {/* V2-HR-05 发薪前环比差异审计与归因穿透工作抽屉 */}
      <PayrollVarianceAuditDrawer
        batchId={auditTarget?.batchId ?? null}
        batchLabel={auditTarget?.batchLabel}
        open={auditTarget != null}
        onOpenChange={(open) => {
          if (!open) setAuditTarget(null);
        }}
        canConfirm={canConfirmPayrollAudit}
        onAuditUpdated={invalidatePayroll}
        submittingBatch={batchActionMutation.isPending}
        onSubmitBatch={(id) => {
          batchActionMutation.mutate(
            { id, action: 'submit' },
            {
              onSuccess: () => {
                setAuditTarget(null);
              },
            },
          );
        }}
      />

      {/* 新建算薪批次 */}
      <Dialog open={batchDialogOpen} onOpenChange={setBatchDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建月度算薪批次</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">算薪月份</label>
              <Input type="month" value={batchForm.periodMonth} onChange={(e) => setBatchForm((p) => ({ ...p, periodMonth: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">批次名称</label>
              <Input value={batchForm.batchName} onChange={(e) => setBatchForm((p) => ({ ...p, batchName: e.target.value }))} placeholder="如：2026-12 正式员工月薪" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setBatchDialogOpen(false)}>取消</Button>
            <Button size="sm" disabled={createBatchMutation.isPending} onClick={() => createBatchMutation.mutate()}>创建批次</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 申请借款 */}
      <Dialog open={advanceOpen} onOpenChange={setAdvanceOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起员工借款申请</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">借款金额（元）*</label>
                <Input type="number" min={1} value={advanceForm.amount} onChange={(e) => setAdvanceForm((p) => ({ ...p, amount: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">还款方式</label>
                <Select value={advanceForm.repayMode} onValueChange={(v) => setAdvanceForm((p) => ({ ...p, repayMode: String(v ?? 'SALARY_DEDUCT') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="SALARY_DEDUCT">工资分期抵扣</SelectItem>
                    <SelectItem value="LUMP_SUM">一次性还款</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            {advanceForm.repayMode === 'SALARY_DEDUCT' ? (
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">起始抵扣月份</label>
                  <Input type="month" value={advanceForm.repayStartMonth} onChange={(e) => setAdvanceForm((p) => ({ ...p, repayStartMonth: e.target.value }))} />
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-muted-foreground">分期月数</label>
                  <Input type="number" min={1} max={36} value={advanceForm.repayMonths} onChange={(e) => setAdvanceForm((p) => ({ ...p, repayMonths: e.target.value }))} />
                </div>
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">借款用途 *</label>
              <Textarea value={advanceForm.purpose} onChange={(e) => setAdvanceForm((p) => ({ ...p, purpose: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setAdvanceOpen(false)}>取消</Button>
            <Button size="sm" disabled={!advanceForm.amount || Number(advanceForm.amount) <= 0 || !advanceForm.purpose.trim() || createAdvanceMutation.isPending} onClick={() => createAdvanceMutation.mutate()}>保存草稿</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发起福利申请 */}
      <Dialog open={benefitOpen} onOpenChange={setBenefitOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起员工福利申请</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            {canManagePayroll ? (
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">申请员工（代提时选择）</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={benefitForm.employeeId}
                  onChange={(val) => setBenefitForm((p) => ({ ...p, employeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
            ) : null}
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">福利类型</label>
                <Select value={benefitForm.requestType} onValueChange={(v) => setBenefitForm((p) => ({ ...p, requestType: String(v ?? 'ALLOWANCE') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALLOWANCE">津贴补贴</SelectItem>
                    <SelectItem value="FESTIVAL">节日慰问</SelectItem>
                    <SelectItem value="HEALTH">体检医疗</SelectItem>
                    <SelectItem value="EDUCATION">进修补贴</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">申请金额（元）*</label>
                <Input type="number" min={1} value={benefitForm.amount} onChange={(e) => setBenefitForm((p) => ({ ...p, amount: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">申请事由 *</label>
              <Textarea value={benefitForm.reason} onChange={(e) => setBenefitForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setBenefitOpen(false)}>取消</Button>
            <Button size="sm" disabled={!benefitForm.amount || !benefitForm.reason.trim() || createBenefitMutation.isPending} onClick={() => createBenefitMutation.mutate()}>提交保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增积分商品 */}
      <Dialog open={mallItemOpen} onOpenChange={setMallItemOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增积分商城商品</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">商品名称 *</label>
              <Input value={mallItemForm.itemName} onChange={(e) => setMallItemForm((p) => ({ ...p, itemName: e.target.value }))} />
            </div>
            <div className="grid grid-cols-3 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">分类</label>
                <Input value={mallItemForm.category} onChange={(e) => setMallItemForm((p) => ({ ...p, category: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">所需积分 *</label>
                <Input type="number" min={1} value={mallItemForm.pointPrice} onChange={(e) => setMallItemForm((p) => ({ ...p, pointPrice: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">初始库存 *</label>
                <Input type="number" min={1} value={mallItemForm.stock} onChange={(e) => setMallItemForm((p) => ({ ...p, stock: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setMallItemOpen(false)}>取消</Button>
            <Button size="sm" disabled={!mallItemForm.itemName.trim() || createMallItemMutation.isPending} onClick={() => createMallItemMutation.mutate()}>保存商品</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 积分兑换下单 */}
      <Dialog open={orderItem != null} onOpenChange={(o) => { if (!o) setOrderItem(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>积分兑换 · {orderItem?.itemName}</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">兑换数量 *</label>
                <Input type="number" min={1} max={orderItem?.stock ?? 99} value={orderForm.quantity} onChange={(e) => setOrderForm((p) => ({ ...p, quantity: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">收件人姓名 *</label>
                <Input value={orderForm.receiverName} onChange={(e) => setOrderForm((p) => ({ ...p, receiverName: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">收件人手机号 *</label>
              <Input value={orderForm.receiverPhone} onChange={(e) => setOrderForm((p) => ({ ...p, receiverPhone: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">收货地址 *</label>
              <Input value={orderForm.receiverAddress} onChange={(e) => setOrderForm((p) => ({ ...p, receiverAddress: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setOrderItem(null)}>取消</Button>
            <Button
              size="sm"
              disabled={!orderForm.receiverName.trim() || !orderForm.receiverPhone.trim() || !orderForm.receiverAddress.trim() || placeOrderMutation.isPending}
              onClick={() => placeOrderMutation.mutate()}
            >
              确认兑换
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 订单发货 */}
      <Dialog open={shipOrder != null} onOpenChange={(o) => { if (!o) setShipOrder(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>订单发货 · {shipOrder?.orderNo || `#${shipOrder?.id}`}</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">快递公司 *</label>
              <Input value={shipForm.expressCompany} onChange={(e) => setShipForm((p) => ({ ...p, expressCompany: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">运单号 *</label>
              <Input value={shipForm.expressNo} onChange={(e) => setShipForm((p) => ({ ...p, expressNo: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setShipOrder(null)}>取消</Button>
            <Button size="sm" disabled={!shipForm.expressCompany.trim() || !shipForm.expressNo.trim() || shipOrderMutation.isPending} onClick={() => shipOrderMutation.mutate()}>确认发货</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
