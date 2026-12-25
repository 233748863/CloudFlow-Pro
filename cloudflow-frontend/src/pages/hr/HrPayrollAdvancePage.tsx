import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCalculator, IconCash, IconPlus, IconRefresh, IconSend } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
import { hrPayrollApi } from '@/services/hr/payroll';
import type {
  HrAdvanceVO,
  HrBenefitRequestVO,
  HrCompensationSimulateVO,
  HrMallItemVO,
  HrMallOrderVO,
  HrPayrollBatchVO,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

export default function HrPayrollAdvancePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('batches');
  const [selectedBatchId, setSelectedBatchId] = useState<number | null>(null);
  const [simForm, setSimForm] = useState({ baseSalary: '20000', specialDeductions: '1500', city: '上海' });
  const [simResult, setSimResult] = useState<HrCompensationSimulateVO | null>(null);
  const [batchDialogOpen, setBatchDialogOpen] = useState(false);
  const [batchForm, setBatchForm] = useState({
    batchName: '',
    periodMonth: new Date().toISOString().slice(0, 7),
  });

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
    queryFn: () => hrPayrollApi.listAdvances({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'advances',
  });

  const benefitsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'benefit-requests'],
    queryFn: () => hrPayrollApi.listBenefitRequests({ pageNum: 1, pageSize: 50 }),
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

  const createBatchMutation = useMutation({
    mutationFn: () =>
      hrPayrollApi.createBatch({
        batchName: batchForm.batchName.trim() || `${batchForm.periodMonth} 月薪资批次`,
        periodMonth: batchForm.periodMonth,
      }),
    onSuccess: () => {
      toast.success('算薪批次已创建');
      setBatchDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll', 'batches'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建算薪批次失败')),
  });

  const batchActionMutation = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: 'calculate' | 'submit' | 'pay' | 'cancel' }) => {
      if (action === 'calculate') {
        await hrPayrollApi.calculateBatch(id);
        return;
      }
      if (action === 'submit') {
        await hrPayrollApi.submitBatch(id);
        return;
      }
      if (action === 'pay') {
        await hrPayrollApi.payBatch(id);
        return;
      }
      await hrPayrollApi.cancelBatch(id);
    },
    onSuccess: () => {
      toast.success('批次状态已更新');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll'] });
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

  const toggleItemShelfMutation = useMutation({
    mutationFn: ({ id, onShelf }: { id: number; onShelf: boolean }) =>
      hrPayrollApi.toggleMallItemShelf(id, onShelf),
    onSuccess: () => {
      toast.success('商品上架状态已更新');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll', 'mall-items'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新商品状态失败')),
  });

  const batchColumns = useMemo<DataTableColumn<HrPayrollBatchVO>[]>(
    () => [
      { key: 'no', title: '批次号', width: 150, render: (r) => <span className="tabular-nums">{r.batchNo}</span> },
      { key: 'name', title: '批次名称', render: (r) => <span className="font-medium">{r.batchName || r.periodMonth}</span> },
      { key: 'month', title: '算薪月份', width: 100, render: (r) => r.periodMonth },
      { key: 'cnt', title: '人数', width: 80, align: 'right', render: (r) => r.employeeCount ?? 0 },
      { key: 'gross', title: '应发总额', width: 130, align: 'right', render: (r) => formatMoney(r.totalGross) },
      { key: 'net', title: '实发总额', width: 130, align: 'right', render: (r) => <span className="font-medium">{formatMoney(r.totalNet)}</span> },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  const detail = batchDetailQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="薪酬算薪与借款福利"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr', 'payroll'] })}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => setBatchDialogOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建算薪批次
            </Button>
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="batches">算薪批次与发薪</TabsTrigger>
          <TabsTrigger value="simulator">服务端薪酬个税模拟</TabsTrigger>
          <TabsTrigger value="advances">员工借款与还款</TabsTrigger>
          <TabsTrigger value="benefits">福利申请</TabsTrigger>
          <TabsTrigger value="mall">积分商城与兑换订单</TabsTrigger>
        </TabsList>

        <TabsContent value="batches" className="p-4">
          <DataTablePro
            columns={batchColumns}
            data={batchesQuery.data ?? []}
            rowKey={(r) => r.id}
            loading={batchesQuery.isLoading}
            onRowClick={(r) => setSelectedBatchId(r.id)}
          />
        </TabsContent>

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
                { key: 'pts', title: '所需积分', width: 95, align: 'right', render: (r) => r.pointsRequired },
                { key: 'stock', title: '库存', width: 75, align: 'right', render: (r) => r.stock },
                { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                {
                  key: 'op',
                  title: '上下架',
                  width: 90,
                  align: 'right',
                  render: (r) => (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => toggleItemShelfMutation.mutate({ id: r.id, onShelf: r.status !== 'ON_SHELF' })}
                    >
                      {r.status === 'ON_SHELF' ? '下架' : '上架'}
                    </Button>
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
                { key: 'emp', title: '兑换人', render: (r) => r.employeeName || '—' },
                { key: 'item', title: '商品', render: (r) => `${r.itemName || '—'} ×${r.quantity}` },
                { key: 'pts', title: '积分', width: 80, align: 'right', render: (r) => r.totalPoints },
                { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={mallOrdersQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={mallOrdersQuery.isLoading}
            />
          </div>
        </TabsContent>
      </Tabs>

      <DetailDrawer
        open={selectedBatchId != null}
        onOpenChange={(open) => { if (!open) setSelectedBatchId(null); }}
        size="xl"
        title={detail?.batchNo || '算薪批次明细'}
        description={detail ? `${detail.periodMonth} · SHA-256 封存校验 ${detail.sealHash ? detail.sealHash.slice(0, 12) + '…' : '待封存'}` : ''}
        footer={
          detail ? (
            <>
              <Button variant="outline" size="sm" onClick={() => batchActionMutation.mutate({ id: detail.id, action: 'calculate' })}>
                <IconCalculator className="size-3.5" stroke={1.75} />
                重算批次
              </Button>
              <Button variant="outline" size="sm" onClick={() => batchActionMutation.mutate({ id: detail.id, action: 'submit' })}>
                <IconSend className="size-3.5" stroke={1.75} />
                提交审批
              </Button>
              <Button size="sm" onClick={() => batchActionMutation.mutate({ id: detail.id, action: 'pay' })}>
                <IconCash className="size-3.5" stroke={1.75} />
                确认发薪
              </Button>
            </>
          ) : null
        }
      >
        {detail ? (
          <div className="space-y-4">
            <div className="grid grid-cols-3 gap-3 rounded-[8px] border border-border p-3 text-[13px]">
              <div><div className="text-xs text-muted-foreground">应发总额</div><div className="font-semibold tabular-nums">{formatMoney(detail.totalGross)}</div></div>
              <div><div className="text-xs text-muted-foreground">个税总额</div><div className="font-semibold tabular-nums">{formatMoney(detail.totalTax)}</div></div>
              <div><div className="text-xs text-muted-foreground">实发总额</div><div className="font-semibold text-[var(--success)] tabular-nums">{formatMoney(detail.totalNet)}</div></div>
            </div>
            <DataTablePro
              columns={[
                { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
                { key: 'gross', title: '应发', align: 'right', render: (r) => formatMoney(r.grossSalary) },
                { key: 'tax', title: '个税', align: 'right', render: (r) => formatMoney(r.personalTax ?? r.taxAmount) },
                { key: 'net', title: '实发', align: 'right', render: (r) => <span className="font-medium">{formatMoney(r.netSalary)}</span> },
                { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={detail.slips ?? []}
              rowKey={(r) => r.id}
            />
          </div>
        ) : null}
      </DetailDrawer>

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
    </div>
  );
}
