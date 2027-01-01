import React, { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAdjustments,
  IconAlertCircle,
  IconAlertTriangle,
  IconArrowRight,
  IconCheck,
  IconChecks,
  IconCircleCheck,
  IconInfoCircle,
  IconRefresh,
  IconScale,
  IconSearch,
  IconSend,
  IconShieldCheck,
  IconShieldExclamation,
  IconTrendingDown,
  IconTrendingUp,
} from '@tabler/icons-react';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { FilterChips, type FilterChipOption } from '@/components/ui/filter-chips';
import { Input } from '@/components/ui/input';
import { Progress } from '@/components/ui/progress';
import { Separator } from '@/components/ui/separator';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import {
  hrPayrollAuditApi,
  type PayrollAttributionLineVO,
  type PayrollVarianceAuditStatus,
  type PayrollVarianceChangeCategory,
  type PayrollVarianceItemVO,
  type PayrollVarianceSeverity,
} from '@/services/hr/payrollAudit';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateTimeText, formatMoney } from './hrFormat';

type AuditFilterKey = 'ALL' | 'BLOCKER' | 'UNCONFIRMED' | 'WARNING' | 'INFO';

export interface PayrollVarianceAuditDrawerProps {
  batchId: number | null;
  batchLabel?: string;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  canConfirm?: boolean;
  onAuditUpdated?: () => void;
  onSubmitBatch?: (batchId: number) => void;
  submittingBatch?: boolean;
}

const AUDIT_STATUS_META: Record<
  PayrollVarianceAuditStatus,
  { label: string; tone: BadgeTone }
> = {
  BLOCKED: { label: '红线阻断 · 禁止提交', tone: 'danger' },
  PENDING_CONFIRM: { label: '待核验确认', tone: 'warning' },
  PASSED: { label: '审计通过 · 允许提交', tone: 'success' },
};

const SEVERITY_META: Record<
  PayrollVarianceSeverity,
  { label: string; tone: BadgeTone }
> = {
  BLOCKER: { label: '红线阻断', tone: 'danger' },
  WARNING: { label: '高波动预警', tone: 'warning' },
  INFO: { label: '常规变动', tone: 'neutral' },
};

const CATEGORY_LABEL: Record<PayrollVarianceChangeCategory, string> = {
  BLOCKER: '红线异常',
  NEW_HIRE: '新入职',
  OFFBOARD: '离职/未入批',
  SPIKE: '环比大涨',
  DROP: '环比大降',
  NORMAL: '正常范围',
};

const QUICK_REMARKS: readonly string[] = [
  '已核对调薪/晋升审批单，金额变动无误',
  '已核对考勤扣款、加班费及提成依据无误',
  '已核对新入职/离职按日折算口径无误',
];

function formatSignedMoney(val?: number | null): string {
  if (val == null || !Number.isFinite(val)) return '—';
  const abs = Math.abs(val);
  const formatted = new Intl.NumberFormat('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(abs);
  if (val > 0) return `+¥${formatted}`;
  if (val < 0) return `-¥${formatted}`;
  return `¥${formatted}`;
}

function formatSignedPct(val?: number | null): string {
  if (val == null || !Number.isFinite(val)) return '0.00%';
  const sign = val > 0 ? '+' : '';
  return `${sign}${val.toFixed(2)}%`;
}

function deltaTextColor(val: number): string {
  if (val > 0) return 'text-emerald-600 dark:text-emerald-400';
  if (val < 0) return 'text-red-600 dark:text-red-400';
  return 'text-muted-foreground';
}

export function PayrollVarianceAuditDrawer({
  batchId,
  batchLabel,
  open,
  onOpenChange,
  canConfirm = false,
  onAuditUpdated,
  onSubmitBatch,
  submittingBatch = false,
}: PayrollVarianceAuditDrawerProps) {
  const queryClient = useQueryClient();
  const [filterKey, setFilterKey] = useState<AuditFilterKey>('ALL');
  const [keyword, setKeyword] = useState('');
  const [selectedItemId, setSelectedItemId] = useState<number | null>(null);
  const [confirmRemark, setConfirmRemark] = useState('');
  const [showThresholdBar, setShowThresholdBar] = useState(false);
  const [pctInput, setPctInput] = useState('15.00');
  const [absInput, setAbsInput] = useState('2000.00');
  const [showBatchConfirmBar, setShowBatchConfirmBar] = useState(false);
  const [batchRemark, setBatchRemark] = useState('');

  const auditQuery = useQuery({
    queryKey: ['hr', 'payroll', 'variance-audit', batchId],
    queryFn: () => hrPayrollAuditApi.getAudit(batchId!),
    enabled: open && batchId != null,
  });

  const audit = auditQuery.data;

  useEffect(() => {
    if (!audit) return;
    setPctInput(String(audit.warnPctThreshold ?? 15));
    setAbsInput(String(audit.warnAbsThreshold ?? 2000));
  }, [audit?.auditId, audit?.warnPctThreshold, audit?.warnAbsThreshold]);

  useEffect(() => {
    if (!open) {
      setSelectedItemId(null);
      setConfirmRemark('');
      setShowThresholdBar(false);
      setShowBatchConfirmBar(false);
      setBatchRemark('');
      setFilterKey('ALL');
      setKeyword('');
    }
  }, [open, batchId]);

  const filteredItems = useMemo<PayrollVarianceItemVO[]>(() => {
    const items = audit?.items ?? [];
    const kw = keyword.trim().toLowerCase();
    return items.filter((item) => {
      if (filterKey === 'BLOCKER' && item.severity !== 'BLOCKER') return false;
      if (filterKey === 'WARNING' && item.severity !== 'WARNING') return false;
      if (filterKey === 'INFO' && item.severity !== 'INFO') return false;
      if (filterKey === 'UNCONFIRMED' && (item.severity !== 'WARNING' || item.confirmed)) {
        return false;
      }
      if (!kw) return true;
      const haystack = `${item.employeeName} ${item.deptName ?? ''} ${item.reasonSummary ?? ''}`.toLowerCase();
      return haystack.includes(kw);
    });
  }, [audit?.items, filterKey, keyword]);

  const selectedItem = useMemo<PayrollVarianceItemVO | null>(() => {
    if (filteredItems.length === 0) return null;
    if (selectedItemId != null) {
      const found = filteredItems.find((item) => item.itemId === selectedItemId);
      if (found) return found;
    }
    return filteredItems[0] ?? null;
  }, [filteredItems, selectedItemId]);

  useEffect(() => {
    if (selectedItem) {
      setConfirmRemark(selectedItem.confirmRemark ?? '');
    } else {
      setConfirmRemark('');
    }
  }, [selectedItem?.itemId, selectedItem?.confirmRemark]);

  const unconfirmedWarningIds = useMemo<number[]>(() => {
    return (audit?.items ?? [])
      .filter((item) => item.severity === 'WARNING' && !item.confirmed)
      .map((item) => item.itemId);
  }, [audit?.items]);

  const syncAuditCache = () => {
    void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll', 'variance-audit', batchId] });
    void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll', 'batches'] });
    void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll', 'batch-detail', batchId] });
    onAuditUpdated?.();
  };

  const regenerateMutation = useMutation({
    mutationFn: (payload?: { warnPctThreshold?: number; warnAbsThreshold?: number }) =>
      hrPayrollAuditApi.regenerate(batchId!, payload),
    onSuccess: (next) => {
      queryClient.setQueryData(['hr', 'payroll', 'variance-audit', batchId], next);
      toast.success('已完成发薪前环比差异重新审计');
      setShowThresholdBar(false);
      syncAuditCache();
    },
    onError: (err) => toast.error(getErrorMessage(err, '重新审计失败')),
  });

  const confirmItemMutation = useMutation({
    mutationFn: ({ itemId, remark }: { itemId: number; remark: string }) =>
      hrPayrollAuditApi.confirmItem(batchId!, itemId, { remark }),
    onSuccess: (next) => {
      queryClient.setQueryData(['hr', 'payroll', 'variance-audit', batchId], next);
      toast.success(
        next.auditStatus === 'PASSED'
          ? '核实签注已保存，审计门禁已全部通过！'
          : '该高波动预警项已核实确认',
      );
      syncAuditCache();
    },
    onError: (err) => toast.error(getErrorMessage(err, '核实确认失败')),
  });

  const batchConfirmMutation = useMutation({
    mutationFn: ({ itemIds, remark }: { itemIds: number[]; remark: string }) =>
      hrPayrollAuditApi.batchConfirm(batchId!, { itemIds, remark }),
    onSuccess: (next) => {
      queryClient.setQueryData(['hr', 'payroll', 'variance-audit', batchId], next);
      toast.success(
        next.auditStatus === 'PASSED'
          ? '全部预警已批量核实确认，提交门禁已解锁！'
          : '已批量核实确认所选预警项',
      );
      setShowBatchConfirmBar(false);
      setBatchRemark('');
      syncAuditCache();
    },
    onError: (err) => toast.error(getErrorMessage(err, '批量确认失败')),
  });

  const filterOptions = useMemo<FilterChipOption<AuditFilterKey>[]>(
    () => [
      { value: 'ALL', label: '全部员工', count: audit?.totalEmployeeCount ?? 0 },
      { value: 'BLOCKER', label: '红线阻断', count: audit?.blockerCount ?? 0, tone: 'danger' },
      {
        value: 'UNCONFIRMED',
        label: '待核预警',
        count: audit?.unconfirmedWarningCount ?? 0,
        tone: 'warning',
      },
      { value: 'WARNING', label: '全部预警', count: audit?.warningCount ?? 0, tone: 'warning' },
      { value: 'INFO', label: '常规变动', count: audit?.infoCount ?? 0 },
    ],
    [audit],
  );

  const columns = useMemo<CrmTableColumn<PayrollVarianceItemVO>[]>(
    () => [
      {
        key: 'employee',
        title: '员工 / 部门',
        minWidth: 160,
        render: (row) => (
          <div className="min-w-0">
            <div className="flex items-center gap-1.5">
              <span className="truncate font-medium text-foreground">{row.employeeName}</span>
              <Badge tone={row.severity === 'BLOCKER' ? 'danger' : row.severity === 'WARNING' ? 'warning' : 'neutral'}>
                {CATEGORY_LABEL[row.changeCategory] ?? row.changeCategory}
              </Badge>
            </div>
            <div className="truncate text-[11px] text-muted-foreground">
              {row.deptName || `员工 #${row.employeeId}`}
            </div>
          </div>
        ),
      },
      {
        key: 'severity',
        title: '风险分级',
        width: 96,
        render: (row) => {
          const meta = SEVERITY_META[row.severity];
          return (
            <Badge tone={meta.tone} dot>
              {meta.label}
            </Badge>
          );
        },
      },
      {
        key: 'prevNet',
        title: '上期实发',
        width: 112,
        align: 'right',
        render: (row) => <span className="tabular-nums text-muted-foreground">{formatMoney(row.prevNet)}</span>,
      },
      {
        key: 'currNet',
        title: '本期实发',
        width: 112,
        align: 'right',
        render: (row) => (
          <span
            className={
              row.currNet <= 0 && row.changeCategory !== 'OFFBOARD'
                ? 'font-semibold tabular-nums text-red-600'
                : 'font-medium tabular-nums text-foreground'
            }
          >
            {formatMoney(row.currNet)}
          </span>
        ),
      },
      {
        key: 'netDelta',
        title: '环比差额 / 变动率',
        width: 148,
        align: 'right',
        render: (row) => (
          <div className="text-right tabular-nums">
            <div className={`font-semibold ${deltaTextColor(row.netDelta)}`}>
              {formatSignedMoney(row.netDelta)}
            </div>
            <div className="text-[11px] text-muted-foreground">{formatSignedPct(row.netDeltaPct)}</div>
          </div>
        ),
      },
      {
        key: 'confirmStatus',
        title: '门禁核验',
        width: 108,
        align: 'center',
        render: (row) => {
          if (row.severity === 'BLOCKER') {
            return <Badge tone="danger">必须修正</Badge>;
          }
          if (row.severity === 'WARNING') {
            return row.confirmed ? (
              <Badge tone="success" icon={<IconCheck className="size-3" stroke={2} />}>
                已核实
              </Badge>
            ) : (
              <Badge tone="warning" dot>
                待签注
              </Badge>
            );
          }
          return <Badge tone="neutral">免核放行</Badge>;
        },
      },
    ],
    [],
  );

  const isBatchEditable = audit?.batchStatus === 'CALCULATED' || audit?.batchStatus === 'FAILED';
  const gateMeta = audit ? AUDIT_STATUS_META[audit.auditStatus] : null;
  const maxAttrMagnitude = useMemo(() => {
    const lines = selectedItem?.attributions ?? [];
    return lines.reduce((acc, line) => Math.max(acc, Math.abs(line.netImpact)), 0) || 1;
  }, [selectedItem?.attributions]);

  const handleRegenerateWithThresholds = () => {
    const pct = Number(pctInput);
    const abs = Number(absInput);
    if (!Number.isFinite(pct) || pct <= 0 || pct > 1000) {
      toast.error('高波动百分比阈值须在 0.01% ~ 1000% 之间');
      return;
    }
    if (!Number.isFinite(abs) || abs <= 0) {
      toast.error('绝对差额阈值须大于 0');
      return;
    }
    regenerateMutation.mutate({ warnPctThreshold: pct, warnAbsThreshold: abs });
  };

  const handleConfirmSelected = () => {
    if (!selectedItem || !confirmRemark.trim()) {
      toast.error('请填写核实确认说明');
      return;
    }
    confirmItemMutation.mutate({ itemId: selectedItem.itemId, remark: confirmRemark.trim() });
  };

  const handleBatchConfirm = () => {
    if (unconfirmedWarningIds.length === 0) return;
    if (!batchRemark.trim()) {
      toast.error('请填写批量核实确认说明');
      return;
    }
    batchConfirmMutation.mutate({ itemIds: unconfirmedWarningIds, remark: batchRemark.trim() });
  };

  return (
    <DetailDrawer
      open={open}
      onOpenChange={onOpenChange}
      size="xl"
      className="w-[1060px] max-w-[calc(100vw-20px)]"
      title={
        <div className="flex items-center gap-2">
          <IconShieldCheck className="size-4 shrink-0 text-primary" stroke={1.8} />
          <span className="truncate">
            发薪前环比差异审计 · {audit?.batchNo || batchLabel || (batchId ? `#${batchId}` : '')}
          </span>
        </div>
      }
      description={
        audit
          ? `对比基线：${audit.baselineBatchNo || '首次发薪（无历史封存基线）'} · 预警阈值：±${audit.warnPctThreshold.toFixed(2)}% 或 ≥ ¥${audit.warnAbsThreshold.toFixed(2)} · 审计时间：${formatDateTimeText(audit.auditedTime)}`
          : '自动逐人对比上期封存工资单，执行红线阻断、高波动预警与 100% 财务守恒归因穿透'
      }
      headerExtra={
        <div className="flex items-center gap-2">
          {gateMeta ? (
            <Badge tone={gateMeta.tone} size="md" dot>
              {gateMeta.label}
            </Badge>
          ) : null}
          {canConfirm && isBatchEditable ? (
            <>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setShowThresholdBar((v) => !v)}
              >
                <IconAdjustments className="size-3.5" stroke={1.75} />
                阈值
              </Button>
              <Button
                variant="outline"
                size="sm"
                disabled={regenerateMutation.isPending}
                onClick={() => regenerateMutation.mutate(undefined)}
              >
                <IconRefresh className="size-3.5" stroke={1.75} />
                重新审计
              </Button>
            </>
          ) : null}
        </div>
      }
      footer={
        <div className="flex w-full items-center justify-between gap-3">
          <div className="flex items-center gap-2 text-xs text-muted-foreground">
            {audit ? (
              <>
                <span>红线阻断 {audit.blockerCount}</span>
                <span>·</span>
                <span>
                  高波动核验 {audit.confirmedWarningCount}/{audit.warningCount}
                </span>
                <span>·</span>
                <span>常规变动 {audit.infoCount}</span>
              </>
            ) : null}
          </div>
          <div className="flex items-center gap-2">
            <Button variant="outline" size="sm" onClick={() => onOpenChange(false)}>
              关闭
            </Button>
            {audit?.canSubmit && isBatchEditable && onSubmitBatch && batchId != null ? (
              <Button
                size="sm"
                disabled={submittingBatch}
                onClick={() => onSubmitBatch(batchId)}
              >
                <IconSend className="size-3.5" stroke={1.75} />
                审计已通过 · 提交审批
              </Button>
            ) : null}
          </div>
        </div>
      }
    >
      {auditQuery.isError ? (
        <Alert variant="error">
          <AlertTitle>无法加载环比差异审计报告</AlertTitle>
          <AlertDescription>
            {getErrorMessage(auditQuery.error, '请先确认批次已完成算薪核算后再打开审计抽屉')}
          </AlertDescription>
        </Alert>
      ) : (
        <div className="space-y-4">
          {/* 自定义阈值调参重算条 */}
          {showThresholdBar && canConfirm && isBatchEditable ? (
            <Card className="border-dashed bg-muted/25">
              <CardContent className="flex flex-wrap items-end gap-3 p-3">
                <div className="w-40 space-y-1">
                  <label className="text-[11px] text-muted-foreground">环比变动率阈值（%）</label>
                  <Input
                    type="number"
                    min={0.01}
                    max={1000}
                    step={0.5}
                    value={pctInput}
                    onChange={(e) => setPctInput(e.target.value)}
                  />
                </div>
                <div className="w-44 space-y-1">
                  <label className="text-[11px] text-muted-foreground">绝对差额阈值（元）</label>
                  <Input
                    type="number"
                    min={0.01}
                    step={100}
                    value={absInput}
                    onChange={(e) => setAbsInput(e.target.value)}
                  />
                </div>
                <Button
                  size="sm"
                  disabled={regenerateMutation.isPending}
                  onClick={handleRegenerateWithThresholds}
                >
                  应用阈值并重新审计
                </Button>
                <Button variant="ghost" size="sm" onClick={() => setShowThresholdBar(false)}>
                  收起
                </Button>
              </CardContent>
            </Card>
          ) : null}

          {/* 顶部审计门禁提示横幅 */}
          {audit ? (
            audit.auditStatus === 'BLOCKED' ? (
              <Alert variant="error">
                <AlertTitle>红线阻断：已拦截本批次提交审批</AlertTitle>
                <AlertDescription>
                  检测到 {audit.blockerCount} 名员工触发红线阻断（实发 ≤ 0、算薪失败、重复工资单或缺失有效发薪银行卡）。红线项不可人工跳过，请修正源数据后重算批次。
                </AlertDescription>
              </Alert>
            ) : audit.auditStatus === 'PENDING_CONFIRM' ? (
              <Alert variant="warning">
                <AlertTitle>
                  待人工核验：尚有 {audit.unconfirmedWarningCount} 项高波动预警未签注确认
                </AlertTitle>
                <AlertDescription className="space-y-1.5">
                  <div>
                    请在下方列表点击员工展开 100% 财务守恒归因明细，核实变动原因并填写签注确认；全部确认后自动解锁提交审批。
                  </div>
                  <Progress
                    value={audit.confirmedWarningCount}
                    max={Math.max(1, audit.warningCount)}
                    tone="warning"
                    size="sm"
                    label={`预警核验进度 (${audit.confirmedWarningCount}/${audit.warningCount})`}
                  />
                </AlertDescription>
              </Alert>
            ) : (
              <Alert variant="success">
                <AlertTitle>发薪前差异审计门禁已通过</AlertTitle>
                <AlertDescription>
                  本批次 0 项红线阻断，全部 {audit.warningCount} 项高波动预警均已核实签注，现已解锁提交发薪审批。
                </AlertDescription>
              </Alert>
            )
          ) : null}

          {/* 4 张核心 KPI 指标卡 */}
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Card>
              <CardContent className="space-y-1 p-3.5">
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>红线阻断</span>
                  <IconShieldExclamation
                    className={`size-4 ${(audit?.blockerCount ?? 0) > 0 ? 'text-red-500' : 'text-muted-foreground'}`}
                    stroke={1.75}
                  />
                </div>
                <div
                  className={`text-xl font-semibold tabular-nums ${(audit?.blockerCount ?? 0) > 0 ? 'text-red-600' : 'text-foreground'}`}
                >
                  {audit?.blockerCount ?? 0}
                </div>
                <div className="text-[11px] text-muted-foreground">负实发 / 失败 / 重单 / 缺卡</div>
              </CardContent>
            </Card>

            <Card>
              <CardContent className="space-y-1 p-3.5">
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>待核预警</span>
                  <IconAlertTriangle
                    className={`size-4 ${(audit?.unconfirmedWarningCount ?? 0) > 0 ? 'text-amber-500' : 'text-muted-foreground'}`}
                    stroke={1.75}
                  />
                </div>
                <div
                  className={`text-xl font-semibold tabular-nums ${(audit?.unconfirmedWarningCount ?? 0) > 0 ? 'text-amber-600' : 'text-foreground'}`}
                >
                  {audit?.unconfirmedWarningCount ?? 0}
                </div>
                <div className="text-[11px] text-muted-foreground">
                  高波动预警共 {audit?.warningCount ?? 0} 人
                </div>
              </CardContent>
            </Card>

            <Card>
              <CardContent className="space-y-1 p-3.5">
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>已核实确认</span>
                  <IconCircleCheck className="size-4 text-emerald-500" stroke={1.75} />
                </div>
                <div className="text-xl font-semibold tabular-nums text-emerald-600">
                  {audit?.confirmedWarningCount ?? 0}
                </div>
                <div className="text-[11px] text-muted-foreground">
                  常规免核 {audit?.infoCount ?? 0} 人
                </div>
              </CardContent>
            </Card>

            <Card>
              <CardContent className="space-y-1 p-3.5">
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>实发总额环比差</span>
                  {(audit?.totalNetDelta ?? 0) >= 0 ? (
                    <IconTrendingUp className="size-4 text-emerald-500" stroke={1.75} />
                  ) : (
                    <IconTrendingDown className="size-4 text-red-500" stroke={1.75} />
                  )}
                </div>
                <div
                  className={`truncate text-lg font-semibold tabular-nums ${deltaTextColor(audit?.totalNetDelta ?? 0)}`}
                >
                  {formatSignedMoney(audit?.totalNetDelta ?? 0)}
                </div>
                <div className="truncate text-[11px] tabular-nums text-muted-foreground">
                  {formatSignedPct(audit?.totalNetDeltaPct ?? 0)} · 本期 {formatMoney(audit?.currTotalNet ?? 0)}
                </div>
              </CardContent>
            </Card>
          </div>

          {/* 过滤胶囊 + 搜索 + 批量确认 */}
          <div className="flex flex-wrap items-center justify-between gap-2">
            <FilterChips
              options={filterOptions}
              value={filterKey}
              onChange={(value) => setFilterKey(value as AuditFilterKey)}
            />
            <div className="flex items-center gap-2">
              <div className="relative w-52">
                <IconSearch
                  className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                  placeholder="搜索姓名 / 部门 / 摘要"
                  className="h-7 pl-8 text-xs"
                />
              </div>
              {canConfirm && isBatchEditable && unconfirmedWarningIds.length > 0 ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setShowBatchConfirmBar((v) => !v)}
                >
                  <IconChecks className="size-3.5" stroke={1.75} />
                  批量确认 ({unconfirmedWarningIds.length})
                </Button>
              ) : null}
            </div>
          </div>

          {/* 批量签注确认面板 */}
          {showBatchConfirmBar && canConfirm && isBatchEditable && unconfirmedWarningIds.length > 0 ? (
            <Card className="border-amber-200 bg-amber-50/40 dark:border-amber-900/60 dark:bg-amber-950/20">
              <CardContent className="space-y-2 p-3">
                <div className="text-xs font-medium text-foreground">
                  一键批量核实确认剩余 {unconfirmedWarningIds.length} 条高波动预警（红线阻断项不受影响）
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <Input
                    value={batchRemark}
                    onChange={(e) => setBatchRemark(e.target.value)}
                    placeholder="填写统一核实说明（如：已逐项比对本月调薪与考勤汇总表，无异常）"
                    className="min-w-[260px] flex-1"
                  />
                  <Button
                    size="sm"
                    disabled={!batchRemark.trim() || batchConfirmMutation.isPending}
                    onClick={handleBatchConfirm}
                  >
                    <IconChecks className="size-3.5" stroke={1.75} />
                    确认签注
                  </Button>
                  <Button variant="ghost" size="sm" onClick={() => setShowBatchConfirmBar(false)}>
                    取消
                  </Button>
                </div>
              </CardContent>
            </Card>
          ) : null}

          {/* 逐人差异审计清单（CrmTable） */}
          <CrmTable<PayrollVarianceItemVO>
            columns={columns}
            data={filteredItems}
            rowKey={(row) => row.itemId}
            loading={auditQuery.isLoading}
            skeletonRows={5}
            selectedRowKey={selectedItem?.itemId ?? null}
            onRowClick={(row) => setSelectedItemId(row.itemId)}
            trayTitle={`异常与变动员工清单（点击任意行展开左右对比与归因瀑布 · 共 ${filteredItems.length} 人）`}
            className="max-h-[300px]"
            emptyState={
              <Empty>
                <EmptyIcon>
                  <IconInfoCircle className="size-5" stroke={1.75} />
                </EmptyIcon>
                <EmptyTitle>当前筛选条件下无差异记录</EmptyTitle>
                <EmptyDescription>可切换上方风险分级胶囊查看全部算薪员工</EmptyDescription>
              </Empty>
            }
          />

          {/* 点击员工展开：左右并排上期 vs 本期对比 + 100% 守恒差额归因瀑布 + 核实签注 */}
          {selectedItem ? (
            <Card>
              <CardHeader>
                <div className="flex flex-wrap items-center gap-2">
                  <CardTitle>
                    {selectedItem.employeeName}
                    {selectedItem.deptName ? ` · ${selectedItem.deptName}` : ''}
                  </CardTitle>
                  <Badge tone={SEVERITY_META[selectedItem.severity].tone} dot>
                    {SEVERITY_META[selectedItem.severity].label}
                  </Badge>
                  <Badge tone="neutral">
                    {CATEGORY_LABEL[selectedItem.changeCategory] ?? selectedItem.changeCategory}
                  </Badge>
                  {selectedItem.balanced ? (
                    <Badge tone="success" icon={<IconScale className="size-3" stroke={1.75} />}>
                      100% 财务守恒 · 误差 ¥0.00
                    </Badge>
                  ) : null}
                </div>
                <div className="text-[11px] text-muted-foreground tabular-nums">
                  上期工资单 {selectedItem.prevSalarySlipId ? `#${selectedItem.prevSalarySlipId}` : '无'} → 本期工资单{' '}
                  {selectedItem.salarySlipId ? `#${selectedItem.salarySlipId}` : '无'}
                </div>
              </CardHeader>

              <CardContent className="space-y-4">
                {/* 差异摘要 */}
                <div className="rounded-[8px] border border-border bg-muted/35 px-3 py-2 text-xs text-foreground">
                  <span className="font-medium text-muted-foreground">审计判定说明：</span>
                  {selectedItem.reasonSummary || '—'}
                </div>

                {/* 左右并排：上期 vs 本期 对比卡片 */}
                <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
                  <div className="rounded-[10px] border border-border p-3">
                    <div className="text-[11px] text-muted-foreground">应发工资（上期 → 本期）</div>
                    <div className="mt-1 flex items-center gap-1.5 text-xs tabular-nums">
                      <span className="text-muted-foreground">{formatMoney(selectedItem.prevGross)}</span>
                      <IconArrowRight className="size-3 text-muted-foreground" stroke={1.75} />
                      <span className="font-semibold text-foreground">{formatMoney(selectedItem.currGross)}</span>
                    </div>
                    <div className={`mt-1 text-xs font-medium tabular-nums ${deltaTextColor(selectedItem.grossDelta)}`}>
                      差额 {formatSignedMoney(selectedItem.grossDelta)}
                    </div>
                  </div>

                  <div className="rounded-[10px] border border-border p-3">
                    <div className="text-[11px] text-muted-foreground">个人所得税（上期 → 本期）</div>
                    <div className="mt-1 flex items-center gap-1.5 text-xs tabular-nums">
                      <span className="text-muted-foreground">{formatMoney(selectedItem.prevTax)}</span>
                      <IconArrowRight className="size-3 text-muted-foreground" stroke={1.75} />
                      <span className="font-semibold text-foreground">{formatMoney(selectedItem.currTax)}</span>
                    </div>
                    <div className={`mt-1 text-xs font-medium tabular-nums ${deltaTextColor(-selectedItem.taxDelta)}`}>
                      税额差 {formatSignedMoney(selectedItem.taxDelta)}
                    </div>
                  </div>

                  <div className="rounded-[10px] border border-border bg-muted/20 p-3">
                    <div className="text-[11px] text-muted-foreground">实发净额（上期 → 本期）</div>
                    <div className="mt-1 flex items-center gap-1.5 text-xs tabular-nums">
                      <span className="text-muted-foreground">{formatMoney(selectedItem.prevNet)}</span>
                      <IconArrowRight className="size-3 text-muted-foreground" stroke={1.75} />
                      <span className="font-semibold text-foreground">{formatMoney(selectedItem.currNet)}</span>
                    </div>
                    <div className={`mt-1 text-xs font-semibold tabular-nums ${deltaTextColor(selectedItem.netDelta)}`}>
                      净变动 {formatSignedMoney(selectedItem.netDelta)} ({formatSignedPct(selectedItem.netDeltaPct)})
                    </div>
                  </div>
                </div>

                {/* 100% 守恒差额归因瀑布清单 */}
                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <div className="text-xs font-semibold text-foreground">
                      逐项确定性差额归因瀑布（收入项 = 本期 - 上期；扣款项 = -(本期 - 上期)）
                    </div>
                    <span className="text-[11px] tabular-nums text-muted-foreground">
                      共 {selectedItem.attributions.length} 个归因项
                    </span>
                  </div>

                  <div className="divide-y divide-border rounded-[10px] border border-border">
                    {selectedItem.attributions.map((line: PayrollAttributionLineVO) => {
                      const ratio = Math.min(100, Math.round((Math.abs(line.netImpact) / maxAttrMagnitude) * 100));
                      return (
                        <div
                          key={line.itemKey}
                          className="grid grid-cols-12 items-center gap-2 px-3 py-2 text-xs"
                        >
                          <div className="col-span-4 min-w-0">
                            <div className="truncate font-medium text-foreground">{line.itemName}</div>
                            {line.formulaNote ? (
                              <div className="truncate text-[11px] text-muted-foreground">{line.formulaNote}</div>
                            ) : null}
                          </div>
                          <div className="col-span-3 flex items-center justify-end gap-1 text-[11px] tabular-nums text-muted-foreground">
                            <span>{formatMoney(line.prevAmount)}</span>
                            <IconArrowRight className="size-3 shrink-0" stroke={1.5} />
                            <span className="text-foreground">{formatMoney(line.currAmount)}</span>
                          </div>
                          <div className="col-span-3 px-2">
                            <div className="h-2 w-full overflow-hidden rounded-full bg-muted">
                              <div
                                style={{ width: `${line.netImpact === 0 ? 0 : Math.max(6, ratio)}%` }}
                                className={
                                  line.netImpact > 0
                                    ? 'h-full rounded-full bg-emerald-500'
                                    : line.netImpact < 0
                                      ? 'h-full rounded-full bg-red-500'
                                      : 'h-full rounded-full bg-muted-foreground/30'
                                }
                              />
                            </div>
                          </div>
                          <div
                            className={`col-span-2 text-right font-semibold tabular-nums ${deltaTextColor(line.netImpact)}`}
                          >
                            {formatSignedMoney(line.netImpact)}
                          </div>
                        </div>
                      );
                    })}

                    {/* 守恒总计校验栏 */}
                    <div className="flex items-center justify-between bg-muted/35 px-3 py-2 text-xs">
                      <div className="flex items-center gap-1.5 font-medium text-foreground">
                        <IconScale className="size-3.5 text-emerald-600" stroke={1.8} />
                        <span>归因分项净影响总计（守恒核对）</span>
                      </div>
                      <div className="flex items-center gap-3 tabular-nums">
                        <span className={`font-semibold ${deltaTextColor(selectedItem.attributionSum)}`}>
                          Σ = {formatSignedMoney(selectedItem.attributionSum)}
                        </span>
                        <span className="text-muted-foreground">|</span>
                        <span className="font-semibold text-foreground">
                          实发总差额 = {formatSignedMoney(selectedItem.netDelta)}
                        </span>
                      </div>
                    </div>
                  </div>
                </div>

                <Separator />

                {/* 人工签注核实区 */}
                {selectedItem.severity === 'BLOCKER' ? (
                  <Alert variant="error">
                    <AlertTitle>红线阻断项禁止人工确认跳过</AlertTitle>
                    <AlertDescription>
                      请根据上方审计说明修正对应员工的工资单、考勤或银行卡档案，并在批次抽屉点击「重算批次」后再重新审计。
                    </AlertDescription>
                  </Alert>
                ) : selectedItem.severity === 'WARNING' ? (
                  selectedItem.confirmed ? (
                    <div className="flex flex-wrap items-start justify-between gap-2 rounded-[10px] border border-emerald-200 bg-emerald-50/60 p-3 text-xs dark:border-emerald-900/60 dark:bg-emerald-950/20">
                      <div className="space-y-1">
                        <div className="flex items-center gap-1.5 font-semibold text-emerald-700 dark:text-emerald-400">
                          <IconCircleCheck className="size-4" stroke={1.8} />
                          <span>
                            已由 {selectedItem.confirmedBy || '薪酬专员'} 于{' '}
                            {formatDateTimeText(selectedItem.confirmedTime)} 核实签注确认
                          </span>
                        </div>
                        <div className="text-foreground">核实说明：{selectedItem.confirmRemark}</div>
                      </div>
                      <Badge tone="success">已放行</Badge>
                    </div>
                  ) : (
                    <div className="space-y-2.5">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                          <IconAlertCircle className="size-4 text-amber-500" stroke={1.75} />
                          <span>填写人工核实签注说明（确认后放行本条预警）</span>
                        </div>
                        <div className="flex flex-wrap items-center gap-1">
                          {QUICK_REMARKS.map((preset) => (
                            <Button
                              key={preset}
                              type="button"
                              variant="ghost"
                              size="xs"
                              disabled={!canConfirm || !isBatchEditable}
                              onClick={() => setConfirmRemark(preset)}
                            >
                              {preset}
                            </Button>
                          ))}
                        </div>
                      </div>
                      <Textarea
                        rows={2}
                        value={confirmRemark}
                        disabled={!canConfirm || !isBatchEditable}
                        onChange={(e) => setConfirmRemark(e.target.value)}
                        placeholder="请输入核实依据（例如：已核对 2026-06 调薪审批单与加班核算单，差额完全吻合）"
                      />
                      <div className="flex justify-end">
                        <Button
                          size="sm"
                          disabled={
                            !canConfirm ||
                            !isBatchEditable ||
                            !confirmRemark.trim() ||
                            confirmItemMutation.isPending
                          }
                          onClick={handleConfirmSelected}
                        >
                          <IconCheck className="size-3.5" stroke={1.75} />
                          核实无误 · 签注确认
                        </Button>
                      </div>
                    </div>
                  )
                ) : (
                  <div className="flex items-center gap-2 text-xs text-muted-foreground">
                    <IconInfoCircle className="size-4 shrink-0" stroke={1.75} />
                    <span>该员工环比波动处于正常阈值范围内，自动归类为常规信息项，无需人工签注。</span>
                  </div>
                )}
              </CardContent>
            </Card>
          ) : null}
        </div>
      )}
    </DetailDrawer>
  );
}
