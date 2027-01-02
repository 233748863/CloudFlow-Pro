import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconBan,
  IconCheck,
  IconEdit,
  IconEye,
  IconLink,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type StatusMeta } from '@/services/oa/common';
import { oaFinanceApi, type InvoiceVO } from '@/services/oa/finance';

const DIRECTION_OPTIONS = [
  { value: 'ALL', label: '全部方向' },
  { value: 'INPUT', label: '进项发票' },
  { value: 'OUTPUT', label: '销项发票' },
] as const;

const INVOICE_TYPE_OPTIONS = [
  { value: 'VAT_SPECIAL', label: '增值税专用发票' },
  { value: 'VAT_NORMAL', label: '增值税普通发票' },
  { value: 'ELECTRONIC', label: '全电数电发票' },
  { value: 'OTHER', label: '其他票据' },
] as const;

const INVOICE_STATUS_OPTIONS = [
  { value: 'ALL', label: '全部状态' },
  { value: 'REGISTERED', label: '已登记' },
  { value: 'BOUND', label: '已绑定' },
  { value: 'WRITEOFF_PARTIAL', label: '部分核销' },
  { value: 'WRITEOFF_FULL', label: '已全额核销' },
  { value: 'VOID', label: '已作废' },
] as const;

const INVOICE_STATUS_FALLBACK: Record<string, StatusMeta> = {
  REGISTERED: { label: '已登记', tone: 'info' },
  BOUND: { label: '已绑定', tone: 'brand' },
  WRITEOFF_PARTIAL: { label: '部分核销', tone: 'warning' },
  WRITEOFF_FULL: { label: '已全额核销', tone: 'success' },
  PARTIAL_WRITTEN_OFF: { label: '部分核销', tone: 'warning' },
  WRITTEN_OFF: { label: '已核销', tone: 'success' },
  VOID: { label: '已作废', tone: 'danger' },
  VOIDED: { label: '已作废', tone: 'danger' },
};

function toBadgeTone(tone?: string): BadgeTone {
  if (tone === 'brand') return 'purple';
  if (
    tone === 'neutral'
    || tone === 'info'
    || tone === 'success'
    || tone === 'warning'
    || tone === 'danger'
    || tone === 'purple'
  ) {
    return tone;
  }
  return 'neutral';
}

function getOptionLabel(
  options: ReadonlyArray<{ value: string; label: string }>,
  value?: string | null,
  fallback = '-',
): string {
  if (!value) return fallback;
  return options.find((item) => item.value === value)?.label ?? value;
}

function getInvoiceTotal(inv: InvoiceVO): number {
  if (inv.totalAmount !== undefined && inv.totalAmount !== null) {
    return Number(inv.totalAmount);
  }
  return Number(inv.amount ?? 0) + Number(inv.taxAmount ?? 0);
}

function getInvoiceRemaining(inv: InvoiceVO): number {
  return Math.max(0, Number((getInvoiceTotal(inv) - Number(inv.writtenOffAmount ?? 0)).toFixed(2)));
}

function WriteOffProgress({ writtenOff, total }: { writtenOff: number; total: number }) {
  const rate = total > 0 ? Math.max(0, Math.min(100, (writtenOff / total) * 100)) : 0;
  return (
    <div className="flex w-32 items-center gap-2">
      <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-muted">
        <div
          className={cn(
            'h-full rounded-full transition-all',
            rate >= 100 ? 'bg-[var(--success)]' : rate > 0 ? 'bg-primary' : 'bg-muted-foreground/30',
          )}
          style={{ width: `${rate}%` }}
        />
      </div>
      <span className="shrink-0 text-[11px] font-medium text-muted-foreground tabular-nums">
        {rate.toFixed(0)}%
      </span>
    </div>
  );
}

interface InvoiceFormState {
  invoiceId?: number;
  invoiceNo: string;
  invoiceCode: string;
  direction: 'INPUT' | 'OUTPUT';
  invoiceType: string;
  counterpartyName: string;
  amount: string;
  taxAmount: string;
  totalAmount: string;
  invoiceDate: string;
  contractId: string;
  paymentId: string;
  remark: string;
  version?: number;
}

const EMPTY_INVOICE_FORM: InvoiceFormState = {
  invoiceNo: '',
  invoiceCode: '',
  direction: 'INPUT',
  invoiceType: 'VAT_SPECIAL',
  counterpartyName: '',
  amount: '',
  taxAmount: '',
  totalAmount: '',
  invoiceDate: new Date().toISOString().slice(0, 10),
  contractId: '',
  paymentId: '',
  remark: '',
};

export default function InvoiceCenterPage() {
  const queryClient = useQueryClient();

  // Filters
  const [keyword, setKeyword] = React.useState('');
  const [direction, setDirection] = React.useState('ALL');
  const [status, setStatus] = React.useState('ALL');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // Drawer & Dialogs
  const [activeInvoice, setActiveInvoice] = React.useState<InvoiceVO | null>(null);
  const [formDialogOpen, setFormDialogOpen] = React.useState(false);
  const [form, setForm] = React.useState<InvoiceFormState>(EMPTY_INVOICE_FORM);

  const [bindTarget, setBindTarget] = React.useState<InvoiceVO | null>(null);
  const [bindContractId, setBindContractId] = React.useState('');
  const [bindPaymentId, setBindPaymentId] = React.useState('');

  const [writeOffTarget, setWriteOffTarget] = React.useState<InvoiceVO | null>(null);
  const [writeOffAmount, setWriteOffAmount] = React.useState('');
  const [writeOffRemark, setWriteOffRemark] = React.useState('');

  const [voidTarget, setVoidTarget] = React.useState<InvoiceVO | null>(null);
  const [voidReason, setVoidReason] = React.useState('');

  const [verifyTarget, setVerifyTarget] = React.useState<InvoiceVO | null>(null);
  const [verifyCodeInput, setVerifyCodeInput] = React.useState('');

  // Query
  const invoicesQuery = useQuery({
    queryKey: ['oa-invoices', keyword, direction, status, pageNum, pageSize],
    queryFn: () =>
      oaFinanceApi.listInvoices({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
        invoiceDirection: direction === 'ALL' ? undefined : direction,
        status: status === 'ALL' ? undefined : status,
      }),
  });

  const refreshInvoices = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa-invoices'] });
  };

  // Mutations
  const saveMutation = useMutation({
    mutationFn: (state: InvoiceFormState) => {
      const amount = Number(state.amount || 0);
      const taxAmount = Number(state.taxAmount || 0);
      const totalAmount = state.totalAmount ? Number(state.totalAmount) : Number((amount + taxAmount).toFixed(2));
      const payload: Partial<InvoiceVO> = {
        invoiceId: state.invoiceId,
        invoiceNo: state.invoiceNo.trim(),
        invoiceCode: state.invoiceCode.trim() || undefined,
        direction: state.direction,
        invoiceType: state.invoiceType,
        counterpartyName: state.counterpartyName.trim() || undefined,
        amount,
        taxAmount,
        totalAmount,
        invoiceDate: state.invoiceDate || undefined,
        contractId: state.contractId ? Number(state.contractId) : undefined,
        paymentId: state.paymentId ? Number(state.paymentId) : undefined,
        remark: state.remark.trim() || undefined,
        version: state.version,
      };
      return state.invoiceId
        ? oaFinanceApi.updateInvoice(payload)
        : oaFinanceApi.createInvoice(payload);
    },
    onSuccess: () => {
      toast.success(form.invoiceId ? '发票信息已更新' : '发票已登记');
      setFormDialogOpen(false);
      refreshInvoices();
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存发票失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.deleteInvoices([id]),
    onSuccess: (_res, id) => {
      toast.success('发票已删除');
      if (activeInvoice?.invoiceId === id) setActiveInvoice(null);
      refreshInvoices();
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除发票失败')),
  });

  const bindMutation = useMutation({
    mutationFn: ({
      id,
      contractId,
      paymentId,
    }: {
      id: number;
      contractId?: number;
      paymentId?: number;
    }) => oaFinanceApi.bindInvoice(id, { contractId, paymentId }),
    onSuccess: () => {
      toast.success('发票已绑定业务单据');
      setBindTarget(null);
      refreshInvoices();
    },
    onError: (err) => toast.error(getErrorMessage(err, '绑定单据失败')),
  });

  const writeOffMutation = useMutation({
    mutationFn: ({
      id,
      amount,
      invoiceVersion,
      remark,
    }: {
      id: number;
      amount: number;
      invoiceVersion?: number;
      remark?: string;
    }) => oaFinanceApi.writeOffInvoice(id, { amount, invoiceVersion, remark }),
    onSuccess: () => {
      toast.success('发票核销成功');
      setWriteOffTarget(null);
      refreshInvoices();
    },
    onError: (err) => toast.error(getErrorMessage(err, '核销失败')),
  });

  const voidMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      oaFinanceApi.voidInvoice(id, reason),
    onSuccess: () => {
      toast.success('发票已作废');
      setVoidTarget(null);
      setVoidReason('');
      refreshInvoices();
    },
    onError: (err) => toast.error(getErrorMessage(err, '作废发票失败')),
  });

  const verifyMutation = useMutation({
    mutationFn: ({ id, verifyCode }: { id: number; verifyCode?: string }) =>
      oaFinanceApi.verifyInvoice(id, verifyCode),
    onSuccess: () => {
      toast.success('发票验真通过');
      setVerifyTarget(null);
      setVerifyCodeInput('');
      refreshInvoices();
    },
    onError: (err) => toast.error(getErrorMessage(err, '发票验真失败')),
  });

  // Openers
  const openCreate = () => {
    setForm(EMPTY_INVOICE_FORM);
    setFormDialogOpen(true);
  };

  const openEdit = (row: InvoiceVO) => {
    setForm({
      invoiceId: row.invoiceId,
      invoiceNo: row.invoiceNo ?? '',
      invoiceCode: row.invoiceCode ?? '',
      direction: (row.direction || '').toUpperCase() === 'OUTPUT' ? 'OUTPUT' : 'INPUT',
      invoiceType: row.invoiceType ?? 'VAT_SPECIAL',
      counterpartyName: row.counterpartyName ?? '',
      amount: row.amount !== undefined ? String(row.amount) : '',
      taxAmount: row.taxAmount !== undefined ? String(row.taxAmount) : '',
      totalAmount: row.totalAmount !== undefined ? String(row.totalAmount) : '',
      invoiceDate: row.invoiceDate ?? '',
      contractId: row.contractId ? String(row.contractId) : '',
      paymentId: row.paymentId ? String(row.paymentId) : '',
      remark: row.remark ?? '',
      version: row.version,
    });
    setFormDialogOpen(true);
  };

  const openBind = (row: InvoiceVO) => {
    setBindTarget(row);
    setBindContractId(row.contractId ? String(row.contractId) : '');
    setBindPaymentId(row.paymentId ? String(row.paymentId) : '');
  };

  const openWriteOff = (row: InvoiceVO) => {
    const remaining = getInvoiceRemaining(row);
    setWriteOffTarget(row);
    setWriteOffAmount(remaining > 0 ? String(remaining) : '');
    setWriteOffRemark('');
  };

  const openVoid = (row: InvoiceVO) => {
    setVoidTarget(row);
    setVoidReason('');
  };

  // Update amount/tax auto-calc total
  const handleAmountChange = (field: 'amount' | 'taxAmount', value: string) => {
    setForm((prev) => {
      const next = { ...prev, [field]: value };
      const amt = Number(next.amount || 0);
      const tax = Number(next.taxAmount || 0);
      next.totalAmount = Number.isFinite(amt + tax) ? (amt + tax).toFixed(2) : prev.totalAmount;
      return next;
    });
  };

  // Summary metrics
  const items = invoicesQuery.data?.items ?? [];
  const summary = React.useMemo(() => {
    const totalSum = items.reduce((acc, inv) => acc + getInvoiceTotal(inv), 0);
    const writtenOffSum = items.reduce((acc, inv) => acc + Number(inv.writtenOffAmount ?? 0), 0);
    const remainingSum = items.reduce((acc, inv) => acc + getInvoiceRemaining(inv), 0);
    return {
      count: invoicesQuery.data?.total ?? items.length,
      totalSum,
      writtenOffSum,
      remainingSum,
    };
  }, [items, invoicesQuery.data?.total]);

  // Keep activeInvoice synced when list refetches
  React.useEffect(() => {
    if (!activeInvoice) return;
    const latest = items.find((item) => item.invoiceId === activeInvoice.invoiceId);
    if (latest) setActiveInvoice(latest);
  }, [items, activeInvoice]);

  const columns: DataTableColumn<InvoiceVO>[] = [
    {
      key: 'invoiceNo',
      title: '发票号码 / 代码',
      width: 190,
      render: (row) => (
        <div className="min-w-0 tabular-nums">
          <div className="truncate font-mono font-medium text-foreground">{row.invoiceNo}</div>
          <div className="truncate font-mono text-[11px] text-muted-foreground">
            {row.invoiceCode || `INV-${row.invoiceId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'direction',
      title: '方向 / 票种',
      width: 145,
      render: (row) => {
        const isOut = (row.direction || '').toUpperCase() === 'OUTPUT';
        return (
          <div className="space-y-0.5">
            <Badge tone={isOut ? 'success' : 'info'}>{isOut ? '销项发票' : '进项发票'}</Badge>
            <div className="truncate text-[11px] text-muted-foreground">
              {getOptionLabel(INVOICE_TYPE_OPTIONS, row.invoiceType)}
            </div>
          </div>
        );
      },
    },
    {
      key: 'counterpartyName',
      title: '开票方 / 购方抬头',
      width: 185,
      render: (row) => (
        <span className="block truncate text-foreground">{row.counterpartyName || '-'}</span>
      ),
    },
    {
      key: 'totalAmount',
      title: '价税合计 (不含税 / 税额)',
      align: 'right',
      width: 175,
      render: (row) => (
        <div className="tabular-nums">
          <div className="font-semibold text-foreground">{formatMoney(getInvoiceTotal(row))}</div>
          <div className="text-[11px] text-muted-foreground">
            {formatMoney(row.amount)} + 税 {formatMoney(row.taxAmount)}
          </div>
        </div>
      ),
    },
    {
      key: 'writtenOff',
      title: '核销进度',
      width: 155,
      render: (row) => {
        const total = getInvoiceTotal(row);
        const done = Number(row.writtenOffAmount ?? 0);
        return (
          <div className="space-y-1">
            <WriteOffProgress writtenOff={done} total={total} />
            <div className="text-[11px] text-muted-foreground tabular-nums">
              已核销 {formatMoney(done)}
            </div>
          </div>
        );
      },
    },
    {
      key: 'refs',
      title: '关联单据',
      width: 140,
      render: (row) => (
        <div className="flex flex-wrap gap-1 tabular-nums">
          {row.contractId ? <Badge tone="info">合同 #{row.contractId}</Badge> : null}
          {row.paymentId ? <Badge tone="purple">付款 #{row.paymentId}</Badge> : null}
          {!row.contractId && !row.paymentId ? (
            <span className="text-xs text-muted-foreground">未绑定</span>
          ) : null}
        </div>
      ),
    },
    {
      key: 'invoiceDate',
      title: '开票日期',
      width: 105,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">{row.invoiceDate || '-'}</span>
      ),
    },
    {
      key: 'status',
      title: '状态 / 验真',
      width: 115,
      render: (row) => {
        const meta = getStatusMeta(row.status, INVOICE_STATUS_FALLBACK);
        return (
          <div className="space-y-0.5">
            <Badge tone={toBadgeTone(meta.tone)} dot>
              {meta.label}
            </Badge>
            <div className="text-[11px] text-muted-foreground">
              {row.verifiedFlag === 1 ? '已验真' : '未验真'}
            </div>
          </div>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 240,
      render: (row) => {
        const st = (row.status || '').toUpperCase();
        const isVoided = st === 'VOID' || st === 'VOIDED';
        const remaining = getInvoiceRemaining(row);
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(event) => event.stopPropagation()}
          >
            <Button size="xs" variant="ghost" onClick={() => setActiveInvoice(row)} title="详情">
              <IconEye className="size-3.5" stroke={1.75} />
            </Button>
            {!isVoided ? (
              <>
                <Button size="xs" variant="ghost" onClick={() => openEdit(row)} title="编辑">
                  <IconEdit className="size-3.5" stroke={1.75} />
                </Button>
                {row.verifiedFlag !== 1 ? (
                  <Button
                    size="xs"
                    variant="outline"
                    onClick={() => {
                      setVerifyTarget(row);
                      setVerifyCodeInput(row.verifyCode ?? '');
                    }}
                  >
                    验真
                  </Button>
                ) : null}
                <Button size="xs" variant="outline" onClick={() => openBind(row)}>
                  <IconLink className="size-3.5" stroke={1.75} />
                  绑定
                </Button>
                {remaining > 0 ? (
                  <Button size="xs" variant="outline" onClick={() => openWriteOff(row)}>
                    <IconCheck className="size-3.5" stroke={1.75} />
                    核销
                  </Button>
                ) : null}
                <Button
                  size="xs"
                  variant="ghost"
                  onClick={() => openVoid(row)}
                  title="作废发票"
                >
                  <IconBan className="size-3.5 text-destructive" stroke={1.75} />
                </Button>
              </>
            ) : (
              <Button
                size="xs"
                variant="ghost"
                disabled={deleteMutation.isPending}
                onClick={() => deleteMutation.mutate(row.invoiceId)}
                title="删除"
              >
                <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
              </Button>
            )}
          </div>
        );
      },
    },
  ];

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="进销项发票台账"
        badge={<Badge tone="info">OA 税务</Badge>}
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void invoicesQuery.refetch()}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={openCreate}>
              <IconPlus className="size-3.5" stroke={2} />
              登记发票
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center gap-2">
            <div className="relative w-64">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={keyword}
                onChange={(e) => {
                  setKeyword(e.target.value);
                  setPageNum(1);
                }}
                placeholder="搜索发票号码、代码或抬头..."
                className="pl-8"
              />
            </div>

            <div className="w-36">
              <Select
                value={direction}
                onValueChange={(v) => {
                  setDirection(String(v ?? 'ALL'));
                  setPageNum(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(DIRECTION_OPTIONS, String(val ?? 'ALL'), '全部方向')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {DIRECTION_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="w-36">
              <Select
                value={status}
                onValueChange={(v) => {
                  setStatus(String(v ?? 'ALL'));
                  setPageNum(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(INVOICE_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {INVOICE_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
          <Card>
            <CardContent className="flex items-center justify-between py-2.5">
              <div>
                <div className="text-[11px] text-muted-foreground">发票总数</div>
                <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                  {summary.count}
                </div>
              </div>
              <Badge tone="neutral">本页 {items.length}</Badge>
            </CardContent>
          </Card>
          <Card>
            <CardContent className="py-2.5">
              <div className="text-[11px] text-muted-foreground">本页价税合计</div>
              <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                {formatMoney(summary.totalSum)}
              </div>
            </CardContent>
          </Card>
          <Card>
            <CardContent className="py-2.5">
              <div className="text-[11px] text-muted-foreground">累计已核销</div>
              <div className="mt-0.5 text-lg font-semibold text-[var(--success)] tabular-nums">
                {formatMoney(summary.writtenOffSum)}
              </div>
            </CardContent>
          </Card>
          <Card>
            <CardContent className="py-2.5">
              <div className="text-[11px] text-muted-foreground">待核销余额</div>
              <div className="mt-0.5 text-lg font-semibold text-[var(--warning)] tabular-nums">
                {formatMoney(summary.remainingSum)}
              </div>
            </CardContent>
          </Card>
        </div>

        <DataTablePro
          columns={columns}
          data={items}
          rowKey={(row) => row.invoiceId}
          loading={invoicesQuery.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={invoicesQuery.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => {
            setPageSize(size);
            setPageNum(1);
          }}
          onRowClick={(row) => setActiveInvoice(row)}
          activeRowKey={activeInvoice?.invoiceId ?? null}
          emptyTitle="暂无发票记录"
          emptyDescription="点击右上角「登记发票」录入进项或销项发票"
          className="min-h-0 flex-1"
        />
      </div>

      {/* 发票详情抽屉 */}
      <DetailDrawer
        open={activeInvoice !== null}
        onOpenChange={(open) => {
          if (!open) setActiveInvoice(null);
        }}
        size="lg"
        title={activeInvoice ? `发票 ${activeInvoice.invoiceNo}` : '发票详情'}
        description={
          activeInvoice
            ? `${activeInvoice.counterpartyName || '未填抬头'} · 开票日期 ${activeInvoice.invoiceDate || '-'}`
            : undefined
        }
        headerExtra={
          activeInvoice ? (
            <Badge
              tone={toBadgeTone(
                getStatusMeta(activeInvoice.status, INVOICE_STATUS_FALLBACK).tone,
              )}
              dot
            >
              {getStatusMeta(activeInvoice.status, INVOICE_STATUS_FALLBACK).label}
            </Badge>
          ) : null
        }
        footer={
          activeInvoice
          && !['VOID', 'VOIDED'].includes((activeInvoice.status || '').toUpperCase()) ? (
            <>
              <Button size="sm" variant="outline" onClick={() => openEdit(activeInvoice)}>
                <IconEdit className="size-3.5" stroke={1.75} />
                编辑
              </Button>
              <Button size="sm" variant="outline" onClick={() => openBind(activeInvoice)}>
                <IconLink className="size-3.5" stroke={1.75} />
                绑定单据
              </Button>
              {getInvoiceRemaining(activeInvoice) > 0 ? (
                <Button size="sm" onClick={() => openWriteOff(activeInvoice)}>
                  <IconCheck className="size-3.5" stroke={1.75} />
                  部分 / 全额核销
                </Button>
              ) : null}
              <Button size="sm" variant="destructive" onClick={() => openVoid(activeInvoice)}>
                <IconBan className="size-3.5" stroke={1.75} />
                作废
              </Button>
            </>
          ) : null
        }
      >
        {activeInvoice ? (
          <div className="space-y-4">
            <Card>
              <CardContent className="grid grid-cols-2 gap-3 text-xs">
                <div>
                  <div className="text-muted-foreground">进销项方向</div>
                  <div className="mt-1">
                    <Badge
                      tone={
                        (activeInvoice.direction || '').toUpperCase() === 'OUTPUT'
                          ? 'success'
                          : 'info'
                      }
                    >
                      {(activeInvoice.direction || '').toUpperCase() === 'OUTPUT'
                        ? '销项发票'
                        : '进项发票'}
                    </Badge>
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">发票类型</div>
                  <div className="mt-1 font-medium text-foreground">
                    {getOptionLabel(INVOICE_TYPE_OPTIONS, activeInvoice.invoiceType)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">发票号码</div>
                  <div className="mt-0.5 font-mono font-medium text-foreground">
                    {activeInvoice.invoiceNo}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">发票代码</div>
                  <div className="mt-0.5 font-mono text-foreground">
                    {activeInvoice.invoiceCode || '-'}
                  </div>
                </div>
                <div className="col-span-2">
                  <div className="text-muted-foreground">相对方抬头</div>
                  <div className="mt-0.5 font-medium text-foreground">
                    {activeInvoice.counterpartyName || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">不含税金额</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {formatMoney(activeInvoice.amount)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">税额</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {formatMoney(activeInvoice.taxAmount)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">价税合计</div>
                  <div className="mt-0.5 text-base font-semibold text-foreground tabular-nums">
                    {formatMoney(getInvoiceTotal(activeInvoice))}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">开票日期</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {activeInvoice.invoiceDate || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">关联合同</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {activeInvoice.contractId ? `合同 #${activeInvoice.contractId}` : '未绑定'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">关联付款单</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {activeInvoice.paymentId ? `付款 #${activeInvoice.paymentId}` : '未绑定'}
                  </div>
                </div>
                {activeInvoice.remark ? (
                  <div className="col-span-2">
                    <div className="text-muted-foreground">备注 / 作废说明</div>
                    <div className="mt-0.5 text-foreground">{activeInvoice.remark}</div>
                  </div>
                ) : null}
              </CardContent>
            </Card>

            <Card>
              <CardContent className="space-y-2.5 py-3">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold text-foreground">核销进度</span>
                  <span className="text-muted-foreground tabular-nums">
                    待核销余额：{formatMoney(getInvoiceRemaining(activeInvoice))}
                  </span>
                </div>
                <div className="h-2 w-full overflow-hidden rounded-full bg-muted">
                  <div
                    className="h-full rounded-full bg-[var(--success)] transition-all"
                    style={{
                      width: `${
                        getInvoiceTotal(activeInvoice) > 0
                          ? Math.min(
                              100,
                              (Number(activeInvoice.writtenOffAmount ?? 0) /
                                getInvoiceTotal(activeInvoice)) *
                                100,
                            )
                          : 0
                      }%`,
                    }}
                  />
                </div>
                <div className="flex items-center justify-between text-[11px] text-muted-foreground tabular-nums">
                  <span>已核销：{formatMoney(activeInvoice.writtenOffAmount)}</span>
                  <span>总额：{formatMoney(getInvoiceTotal(activeInvoice))}</span>
                </div>
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>

      {/* 新增 / 编辑发票弹窗 */}
      <Dialog open={formDialogOpen} onOpenChange={setFormDialogOpen}>
        <DialogContent className="w-[580px]">
          <DialogHeader>
            <DialogTitle>{form.invoiceId ? '编辑发票' : '登记发票'}</DialogTitle>
            <DialogDescription>录入进销项发票票面信息，系统自动计算价税合计</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">进销方向</label>
              <Select
                value={form.direction}
                onValueChange={(v) =>
                  setForm((p) => ({
                    ...p,
                    direction: String(v ?? 'INPUT') === 'OUTPUT' ? 'OUTPUT' : 'INPUT',
                  }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => (String(val ?? 'INPUT') === 'OUTPUT' ? '销项发票' : '进项发票')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="INPUT">进项发票</SelectItem>
                  <SelectItem value="OUTPUT">销项发票</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">发票类型</label>
              <Select
                value={form.invoiceType}
                onValueChange={(v) =>
                  setForm((p) => ({ ...p, invoiceType: String(v ?? 'VAT_SPECIAL') }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(INVOICE_TYPE_OPTIONS, String(val ?? 'VAT_SPECIAL'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {INVOICE_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">发票号码 *</label>
              <Input
                value={form.invoiceNo}
                onChange={(e) => setForm((p) => ({ ...p, invoiceNo: e.target.value }))}
                placeholder="例如：26112000000123456789"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">发票代码</label>
              <Input
                value={form.invoiceCode}
                onChange={(e) => setForm((p) => ({ ...p, invoiceCode: e.target.value }))}
                placeholder="全电发票可留空"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">相对方抬头 *</label>
              <Input
                value={form.counterpartyName}
                onChange={(e) => setForm((p) => ({ ...p, counterpartyName: e.target.value }))}
                placeholder="销方或购方公司全称"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">不含税金额 (元) *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={form.amount}
                onChange={(e) => handleAmountChange('amount', e.target.value)}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">税额 (元)</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={form.taxAmount}
                onChange={(e) => handleAmountChange('taxAmount', e.target.value)}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">价税合计 (元) *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={form.totalAmount}
                onChange={(e) => setForm((p) => ({ ...p, totalAmount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">开票日期</label>
              <Input
                type="date"
                value={form.invoiceDate}
                onChange={(e) => setForm((p) => ({ ...p, invoiceDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">关联合同</label>
              <BusinessEntityPicker
                entityType="contract"
                placeholder="选择关联合同（可选）"
                value={form.contractId ? Number(form.contractId) : undefined}
                onChange={(id) => setForm((p) => ({ ...p, contractId: id ? String(id) : '' }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">关联付款单</label>
              <BusinessEntityPicker
                entityType="payment"
                placeholder="选择关联付款单（可选）"
                value={form.paymentId ? Number(form.paymentId) : undefined}
                onChange={(id) => setForm((p) => ({ ...p, paymentId: id ? String(id) : '' }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">备注</label>
              <Textarea
                value={form.remark}
                onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写开票内容摘要或认证期间说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setFormDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveMutation.isPending}
              onClick={() => {
                if (!form.invoiceNo.trim()) {
                  toast.warning('请填写发票号码');
                  return;
                }
                if (!form.counterpartyName.trim()) {
                  toast.warning('请填写相对方抬头');
                  return;
                }
                if (!form.totalAmount || Number(form.totalAmount) <= 0) {
                  toast.warning('请填写大于 0 的价税合计');
                  return;
                }
                saveMutation.mutate(form);
              }}
            >
              保存发票
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 绑定合同 / 付款单弹窗 */}
      <Dialog
        open={bindTarget !== null}
        onOpenChange={(open) => {
          if (!open) setBindTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>绑定合同 / 付款单</DialogTitle>
            <DialogDescription>
              发票 {bindTarget?.invoiceNo}（{formatMoney(bindTarget ? getInvoiceTotal(bindTarget) : 0)}）
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">关联合同</label>
              <BusinessEntityPicker
                entityType="contract"
                placeholder="搜索并选择合同（可选）"
                value={bindContractId ? Number(bindContractId) : undefined}
                onChange={(id) => setBindContractId(id ? String(id) : '')}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">关联付款单</label>
              <BusinessEntityPicker
                entityType="payment"
                placeholder="搜索并选择付款申请（可选）"
                value={bindPaymentId ? Number(bindPaymentId) : undefined}
                onChange={(id) => setBindPaymentId(id ? String(id) : '')}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setBindTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={bindMutation.isPending}
              onClick={() => {
                if (!bindTarget) return;
                if (!bindContractId.trim() && !bindPaymentId.trim()) {
                  toast.warning('请至少选择关联合同或付款单');
                  return;
                }
                bindMutation.mutate({
                  id: bindTarget.invoiceId,
                  contractId: bindContractId ? Number(bindContractId) : undefined,
                  paymentId: bindPaymentId ? Number(bindPaymentId) : undefined,
                });
              }}
            >
              确认绑定
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 部分 / 全额核销弹窗 */}
      <Dialog
        open={writeOffTarget !== null}
        onOpenChange={(open) => {
          if (!open) setWriteOffTarget(null);
        }}
      >
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>发票核销</DialogTitle>
            <DialogDescription>
              发票 {writeOffTarget?.invoiceNo} · 支持多次部分核销直至余额清零
            </DialogDescription>
          </DialogHeader>
          {writeOffTarget ? (
            <div className="space-y-3 px-5 py-4">
              <div className="grid grid-cols-3 gap-2 rounded-[8px] border border-border bg-muted/30 p-2.5 text-xs tabular-nums">
                <div>
                  <div className="text-muted-foreground">价税合计</div>
                  <div className="mt-0.5 font-semibold text-foreground">
                    {formatMoney(getInvoiceTotal(writeOffTarget))}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">已核销</div>
                  <div className="mt-0.5 font-semibold text-[var(--success)]">
                    {formatMoney(writeOffTarget.writtenOffAmount)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">可核销余额</div>
                  <div className="mt-0.5 font-semibold text-[var(--warning)]">
                    {formatMoney(getInvoiceRemaining(writeOffTarget))}
                  </div>
                </div>
              </div>

              <div className="space-y-1">
                <div className="flex items-center justify-between">
                  <label className="text-xs font-medium text-foreground">本次核销金额 (元) *</label>
                  <Button
                    type="button"
                    size="xs"
                    variant="link"
                    onClick={() => setWriteOffAmount(String(getInvoiceRemaining(writeOffTarget)))}
                  >
                    填入全部余额
                  </Button>
                </div>
                <Input
                  type="number"
                  min="0.01"
                  step="0.01"
                  value={writeOffAmount}
                  onChange={(e) => setWriteOffAmount(e.target.value)}
                  placeholder="输入核销金额"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-foreground">核销备注</label>
                <Textarea
                  value={writeOffRemark}
                  onChange={(e) => setWriteOffRemark(e.target.value)}
                  placeholder="填写银行回单号或结算批次说明"
                />
              </div>
            </div>
          ) : null}
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setWriteOffTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={writeOffMutation.isPending}
              onClick={() => {
                if (!writeOffTarget) return;
                const val = Number(writeOffAmount);
                const rem = getInvoiceRemaining(writeOffTarget);
                if (!val || val <= 0) {
                  toast.warning('请填写大于 0 的核销金额');
                  return;
                }
                if (val > rem + 0.0001) {
                  toast.warning(`核销金额不能超过可核销余额 ${formatMoney(rem)}`);
                  return;
                }
                writeOffMutation.mutate({
                  id: writeOffTarget.invoiceId,
                  amount: val,
                  invoiceVersion: writeOffTarget.version,
                  remark: writeOffRemark.trim() || undefined,
                });
              }}
            >
              确认核销
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 作废发票弹窗 */}
      <Dialog
        open={voidTarget !== null}
        onOpenChange={(open) => {
          if (!open) setVoidTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>作废发票</DialogTitle>
            <DialogDescription>
              确认作废发票 {voidTarget?.invoiceNo}，作废后将不可再进行核销或绑定
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="flex items-start gap-2 rounded-[8px] border border-destructive/30 bg-destructive/5 p-2.5 text-xs text-destructive">
              <IconAlertTriangle className="mt-0.5 size-4 shrink-0" stroke={1.75} />
              <span>该操作不可撤销，请填写明确的作废或红冲原因以备财务审计留痕。</span>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">作废原因 *</label>
              <Textarea
                value={voidReason}
                onChange={(e) => setVoidReason(e.target.value)}
                placeholder="例如：发票抬头有误，已重新开具红字发票"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setVoidTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              variant="destructive"
              disabled={voidMutation.isPending}
              onClick={() => {
                if (!voidTarget) return;
                if (!voidReason.trim()) {
                  toast.warning('请填写作废原因');
                  return;
                }
                voidMutation.mutate({
                  id: voidTarget.invoiceId,
                  reason: voidReason.trim(),
                });
              }}
            >
              确认作废
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发票验真弹窗 */}
      <Dialog
        open={verifyTarget !== null}
        onOpenChange={(open) => {
          if (!open) setVerifyTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>进销项发票验真</DialogTitle>
            <DialogDescription>
              发票 {verifyTarget?.invoiceNo} · 校验价税一致性、重复录入与校验码
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">
                发票校验码（20位数电票可留空，纸质/普票填后6位）
              </label>
              <Input
                value={verifyCodeInput}
                onChange={(e) => setVerifyCodeInput(e.target.value)}
                placeholder="输入6至20位校验码"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setVerifyTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={verifyMutation.isPending}
              onClick={() => {
                if (!verifyTarget) return;
                verifyMutation.mutate({
                  id: verifyTarget.invoiceId,
                  verifyCode: verifyCodeInput.trim() || undefined,
                });
              }}
            >
              执行验真
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
