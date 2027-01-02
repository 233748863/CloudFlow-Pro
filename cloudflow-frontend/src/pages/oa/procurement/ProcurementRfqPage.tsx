import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCheck,
  IconEdit,
  IconFileDescription,
  IconGavel,
  IconPlus,
  IconPrinter,
  IconRefresh,
  IconScale,
  IconSearch,
  IconSend,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { PrintPreviewModal } from '@/components/patterns/print-preview/PrintPreviewModal';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type StatusMeta } from '@/services/oa/common';
import {
  oaProcurementApi,
  type PurchaseRequestVO,
  type RfqVO,
} from '@/services/oa/procurement';

const PROCUREMENT_STATUS_META: Record<string, StatusMeta> = {
  DRAFT: { label: '草稿', tone: 'neutral' },
  PENDING: { label: '审批中', tone: 'info' },
  APPROVING: { label: '审批中', tone: 'info' },
  SUBMITTED: { label: '审批中', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
  PUBLISHED: { label: '询价中', tone: 'info' },
  QUOTING: { label: '报价中', tone: 'info' },
  AWARDED: { label: '已定标', tone: 'success' },
  CLOSED: { label: '已关闭', tone: 'neutral' },
  TERMINATED: { label: '已流标', tone: 'danger' },
};

function mapTone(tone: string): BadgeTone {
  if (tone === 'brand') return 'purple';
  if (
    tone === 'info' ||
    tone === 'success' ||
    tone === 'warning' ||
    tone === 'danger' ||
    tone === 'purple'
  ) {
    return tone;
  }
  return 'neutral';
}

function pickStr(record: Record<string, unknown>, keys: string[], fallback = '-'): string {
  for (const key of keys) {
    const val = record[key];
    if (val !== null && val !== undefined && String(val).trim() !== '') {
      return String(val);
    }
  }
  return fallback;
}

function extractRecordArray(source: Record<string, unknown> | undefined, keys: string[]): Array<Record<string, unknown>> {
  if (!source) return [];
  for (const key of keys) {
    const val = source[key];
    if (Array.isArray(val)) {
      return val.filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'));
    }
  }
  return [];
}

interface PurchaseLineForm {
  key: string;
  itemType: string;
  itemName: string;
  specification: string;
  unit: string;
  quantity: string;
  unitPrice: string;
}

interface PurchaseFormState {
  id?: number;
  title: string;
  supplierId: string;
  expectedDate: string;
  remark: string;
  items: PurchaseLineForm[];
}

function createLineItem(): PurchaseLineForm {
  return {
    key: `line-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    itemType: 'GOODS',
    itemName: '',
    specification: '',
    unit: '件',
    quantity: '1',
    unitPrice: '0',
  };
}

interface RfqCreateFormState {
  title: string;
  purchaseRequestId: string;
  deadlineTime: string;
  remark: string;
}

interface AwardFormState {
  supplierId: string;
  supplierName: string;
  awardedAmount: string;
  reason: string;
}

export default function ProcurementRfqPage({ defaultTab = 'purchase' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['purchase', 'rfq']);

  // Purchase state
  const [purchaseKeyword, setPurchaseKeyword] = React.useState('');
  const [purchaseStatus, setPurchaseStatus] = React.useState('');
  const [purchasePageNum, setPurchasePageNum] = React.useState(1);
  const [purchasePageSize, setPurchasePageSize] = React.useState(20);
  const [drawerPurchaseId, setDrawerPurchaseId] = React.useState<number | null>(null);
  const [printPurchaseId, setPrintPurchaseId] = React.useState<number | null>(null);
  const [purchaseDialogOpen, setPurchaseDialogOpen] = React.useState(false);
  const [purchaseForm, setPurchaseForm] = React.useState<PurchaseFormState>({
    title: '',
    supplierId: '',
    expectedDate: '',
    remark: '',
    items: [createLineItem()],
  });
  const [deletePurchaseTarget, setDeletePurchaseTarget] = React.useState<PurchaseRequestVO | null>(null);

  // RFQ state
  const [rfqKeyword, setRfqKeyword] = React.useState('');
  const [rfqStatus, setRfqStatus] = React.useState('');
  const [rfqPageNum, setRfqPageNum] = React.useState(1);
  const [rfqPageSize, setRfqPageSize] = React.useState(20);
  const [rfqCreateOpen, setRfqCreateOpen] = React.useState(false);
  const [rfqForm, setRfqForm] = React.useState<RfqCreateFormState>({
    title: '',
    purchaseRequestId: '',
    deadlineTime: '',
    remark: '',
  });
  const [drawerRfq, setDrawerRfq] = React.useState<RfqVO | null>(null);
  const [awardDialogOpen, setAwardDialogOpen] = React.useState(false);
  const [awardForm, setAwardForm] = React.useState<AwardFormState>({
    supplierId: '',
    supplierName: '',
    awardedAmount: '',
    reason: '',
  });

  // Queries
  const suppliersQuery = useQuery({
    queryKey: ['oa', 'supplier', 'options'],
    queryFn: () => oaProcurementApi.listSuppliers({ pageNum: 1, pageSize: 100 }),
  });
  const supplierOptions = suppliersQuery.data?.items ?? [];

  const purchasesQuery = useQuery({
    queryKey: ['oa', 'purchase', 'list', purchaseKeyword, purchaseStatus, purchasePageNum, purchasePageSize],
    queryFn: () =>
      oaProcurementApi.listPurchases({
        title: purchaseKeyword.trim() || undefined,
        keyword: purchaseKeyword.trim() || undefined,
        status: purchaseStatus || undefined,
        pageNum: purchasePageNum,
        pageSize: purchasePageSize,
      }),
  });

  const purchaseDetailQuery = useQuery({
    queryKey: ['oa', 'purchase', 'detail', drawerPurchaseId],
    queryFn: () => oaProcurementApi.getPurchaseDetail(drawerPurchaseId!),
    enabled: drawerPurchaseId !== null,
  });

  const threeWayMatchQuery = useQuery({
    queryKey: ['oa', 'purchase', 'three-way-match', drawerPurchaseId],
    queryFn: () => oaProcurementApi.getPurchaseThreeWayMatch(drawerPurchaseId!),
    enabled: drawerPurchaseId !== null,
  });

  const rfqsQuery = useQuery({
    queryKey: ['oa', 'rfq', 'list', rfqKeyword, rfqStatus, rfqPageNum, rfqPageSize],
    queryFn: () =>
      oaProcurementApi.listRfqs({
        title: rfqKeyword.trim() || undefined,
        keyword: rfqKeyword.trim() || undefined,
        status: rfqStatus || undefined,
        pageNum: rfqPageNum,
        pageSize: rfqPageSize,
      }),
    enabled: activeTab === 'rfq',
  });

  const rfqDetailQuery = useQuery({
    queryKey: ['oa', 'rfq', 'detail', drawerRfq?.rfqId],
    queryFn: () => oaProcurementApi.getRfqDetail(drawerRfq!.rfqId),
    enabled: drawerRfq !== null,
  });

  const rfqComparisonQuery = useQuery({
    queryKey: ['oa', 'rfq', 'comparison', drawerRfq?.rfqId],
    queryFn: () => oaProcurementApi.getRfqComparison(drawerRfq!.rfqId),
    enabled: drawerRfq !== null,
  });

  // Mutations - Purchase
  const computedPurchaseTotal = React.useMemo(() => {
    return purchaseForm.items.reduce((sum, item) => {
      const q = Number(item.quantity) || 0;
      const p = Number(item.unitPrice) || 0;
      return sum + q * p;
    }, 0);
  }, [purchaseForm.items]);

  const savePurchaseMutation = useMutation({
    mutationFn: async (form: PurchaseFormState) => {
      const validItems = form.items
        .filter((item) => item.itemName.trim())
        .map((item) => {
          const quantity = Number(item.quantity) || 1;
          const unitPrice = Number(item.unitPrice) || 0;
          return {
            itemType: item.itemType || 'GOODS',
            itemName: item.itemName.trim(),
            consumableName: item.itemName.trim(),
            specification: item.specification.trim() || undefined,
            spec: item.specification.trim() || undefined,
            unit: item.unit.trim() || '件',
            quantity,
            unitPrice,
            amount: Number((quantity * unitPrice).toFixed(2)),
          };
        });
      const totalAmount = validItems.reduce((sum, row) => sum + row.amount, 0);
      const selectedSupplier = supplierOptions.find((s) => String(s.supplierId) === form.supplierId);
      const payload: Partial<PurchaseRequestVO> = {
        id: form.id,
        title: form.title.trim(),
        supplierId: form.supplierId ? Number(form.supplierId) : undefined,
        supplierName: selectedSupplier?.supplierName,
        expectedDate: form.expectedDate || undefined,
        remark: form.remark.trim() || undefined,
        totalAmount: Number(totalAmount.toFixed(2)),
        items: validItems,
      };
      if (form.id) {
        return oaProcurementApi.updatePurchase(payload);
      }
      return oaProcurementApi.createPurchase(payload);
    },
    onSuccess: () => {
      toast.success(purchaseForm.id ? '采购申请已更新' : '采购申请已创建');
      setPurchaseDialogOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'purchase', 'list'] });
      if (drawerPurchaseId) {
        queryClient.invalidateQueries({ queryKey: ['oa', 'purchase', 'detail', drawerPurchaseId] });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存采购申请失败')),
  });

  const deletePurchaseMutation = useMutation({
    mutationFn: (id: number) => oaProcurementApi.deletePurchases([id]),
    onSuccess: () => {
      toast.success('采购申请已删除');
      if (deletePurchaseTarget && drawerPurchaseId === deletePurchaseTarget.id) {
        setDrawerPurchaseId(null);
      }
      setDeletePurchaseTarget(null);
      queryClient.invalidateQueries({ queryKey: ['oa', 'purchase', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除采购申请失败')),
  });

  const submitPurchaseMutation = useMutation({
    mutationFn: (id: number) => oaProcurementApi.submitPurchase(id),
    onSuccess: () => {
      toast.success('采购申请已提交审批');
      queryClient.invalidateQueries({ queryKey: ['oa', 'purchase'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交审批失败')),
  });

  const cancelPurchaseMutation = useMutation({
    mutationFn: (id: number) => oaProcurementApi.cancelPurchase(id),
    onSuccess: () => {
      toast.success('采购申请已取消');
      queryClient.invalidateQueries({ queryKey: ['oa', 'purchase'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消采购申请失败')),
  });

  // Mutations - RFQ
  const createRfqMutation = useMutation({
    mutationFn: () =>
      oaProcurementApi.createRfq({
        title: rfqForm.title.trim(),
        purchaseRequestId: rfqForm.purchaseRequestId ? Number(rfqForm.purchaseRequestId) : undefined,
        deadlineTime: rfqForm.deadlineTime || undefined,
        remark: rfqForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('询价单已创建');
      setRfqCreateOpen(false);
      setRfqForm({ title: '', purchaseRequestId: '', deadlineTime: '', remark: '' });
      queryClient.invalidateQueries({ queryKey: ['oa', 'rfq', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建询价单失败')),
  });

  const publishRfqMutation = useMutation({
    mutationFn: (id: number) => oaProcurementApi.publishRfq(id),
    onSuccess: () => {
      toast.success('询价单已发布');
      queryClient.invalidateQueries({ queryKey: ['oa', 'rfq'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发布询价单失败')),
  });

  const awardRfqMutation = useMutation({
    mutationFn: () => {
      if (!drawerRfq) throw new Error('未选择询价单');
      const supplier = supplierOptions.find((s) => String(s.supplierId) === awardForm.supplierId);
      return oaProcurementApi.awardRfq(drawerRfq.rfqId, {
        supplierId: awardForm.supplierId ? Number(awardForm.supplierId) : undefined,
        supplierName: awardForm.supplierName.trim() || supplier?.supplierName,
        awardedAmount: awardForm.awardedAmount ? Number(awardForm.awardedAmount) : undefined,
        reason: awardForm.reason.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('询价定标已完成');
      setAwardDialogOpen(false);
      setAwardForm({ supplierId: '', supplierName: '', awardedAmount: '', reason: '' });
      queryClient.invalidateQueries({ queryKey: ['oa', 'rfq'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '定标操作失败')),
  });

  // Handlers
  const openCreatePurchase = () => {
    setPurchaseForm({
      title: '',
      supplierId: '',
      expectedDate: '',
      remark: '',
      items: [createLineItem()],
    });
    setPurchaseDialogOpen(true);
  };

  const openEditPurchase = async (row: PurchaseRequestVO) => {
    let target = row;
    if (!row.items || row.items.length === 0) {
      try {
        target = await oaProcurementApi.getPurchaseDetail(row.id);
      } catch {
        target = row;
      }
    }
    setPurchaseForm({
      id: target.id,
      title: target.title ?? '',
      supplierId: target.supplierId ? String(target.supplierId) : '',
      expectedDate: target.expectedDate ?? '',
      remark: target.remark ?? '',
      items:
        target.items && target.items.length > 0
          ? target.items.map((item, idx) => ({
              key: `line-${item.id ?? idx}-${Date.now()}`,
              itemType: item.itemType ?? 'GOODS',
              itemName: item.itemName ?? '',
              specification: item.specification ?? '',
              unit: item.unit ?? '件',
              quantity: String(item.quantity ?? 1),
              unitPrice: String(item.unitPrice ?? 0),
            }))
          : [createLineItem()],
    });
    setPurchaseDialogOpen(true);
  };

  const updateLineItem = (key: string, field: keyof PurchaseLineForm, value: string) => {
    setPurchaseForm((prev) => ({
      ...prev,
      items: prev.items.map((item) => (item.key === key ? { ...item, [field]: value } : item)),
    }));
  };

  const removeLineItem = (key: string) => {
    setPurchaseForm((prev) => {
      const next = prev.items.filter((item) => item.key !== key);
      return { ...prev, items: next.length > 0 ? next : [createLineItem()] };
    });
  };

  // Columns
  const purchaseColumns: DataTableColumn<PurchaseRequestVO>[] = [
    {
      key: 'title',
      title: '采购主题 / 单号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          <div className="truncate text-[11px] tabular-nums text-muted-foreground">
            {row.purchaseNo || `PR-${row.id}`}
          </div>
        </div>
      ),
    },
    {
      key: 'applicant',
      title: '申请人 / 部门',
      width: 150,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.applicantName || '-'}</div>
          <div className="truncate text-[11px] text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'supplier',
      title: '意向供应商',
      width: 160,
      render: (row) => <span className="truncate text-foreground">{row.supplierName || '-'}</span>,
    },
    {
      key: 'totalAmount',
      title: '申请总金额',
      align: 'right',
      width: 130,
      render: (row) => (
        <span className="font-semibold tabular-nums text-foreground">
          {formatMoney(row.totalAmount)}
        </span>
      ),
    },
    {
      key: 'expectedDate',
      title: '期望交付日',
      width: 115,
      render: (row) => <span className="tabular-nums text-muted-foreground">{row.expectedDate || '-'}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 92,
      render: (row) => {
        const meta = getStatusMeta(row.status, PROCUREMENT_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 180,
      align: 'right',
      render: (row) => {
        const st = (row.status || 'DRAFT').toUpperCase();
        const isDraft = st === 'DRAFT' || st === 'REJECTED';
        const canCancel = st === 'DRAFT' || st === 'PENDING' || st === 'APPROVING' || st === 'SUBMITTED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            {isDraft ? (
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={submitPurchaseMutation.isPending}
                onClick={() => submitPurchaseMutation.mutate(row.id)}
              >
                <IconSend className="size-3" stroke={1.75} />
                提交
              </Button>
            ) : null}
            {isDraft ? (
              <Button
                type="button"
                variant="ghost"
                size="icon-xs"
                onClick={() => openEditPurchase(row)}
                title="编辑"
              >
                <IconEdit className="size-3.5" stroke={1.75} />
              </Button>
            ) : null}
            {canCancel ? (
              <Button
                type="button"
                variant="ghost"
                size="icon-xs"
                disabled={cancelPurchaseMutation.isPending}
                onClick={() => cancelPurchaseMutation.mutate(row.id)}
                title="取消申请"
              >
                <IconBan className="size-3.5" stroke={1.75} />
              </Button>
            ) : null}
            {isDraft ? (
              <Button
                type="button"
                variant="ghost"
                size="icon-xs"
                className="text-destructive hover:text-destructive"
                onClick={() => setDeletePurchaseTarget(row)}
                title="删除"
              >
                <IconTrash className="size-3.5" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const rfqColumns: DataTableColumn<RfqVO>[] = [
    {
      key: 'title',
      title: '询价单标题 / 编号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          <div className="truncate text-[11px] tabular-nums text-muted-foreground">
            {row.rfqNo || `RFQ-${row.rfqId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'deadlineTime',
      title: '报价截止时间',
      width: 150,
      render: (row) => <span className="tabular-nums text-muted-foreground">{row.deadlineTime || '-'}</span>,
    },
    {
      key: 'awarded',
      title: '中标供应商 / 金额',
      width: 210,
      render: (row) =>
        row.awardedSupplierName ? (
          <div className="min-w-0">
            <div className="truncate font-medium text-foreground">{row.awardedSupplierName}</div>
            <div className="text-[11px] tabular-nums text-primary">
              {formatMoney(row.awardedAmount)}
            </div>
          </div>
        ) : (
          <span className="text-xs text-muted-foreground">尚未定标</span>
        ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status, PROCUREMENT_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 175,
      align: 'right',
      render: (row) => {
        const isDraft = (row.status || 'DRAFT').toUpperCase() === 'DRAFT';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            {isDraft ? (
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={publishRfqMutation.isPending}
                onClick={() => publishRfqMutation.mutate(row.rfqId)}
              >
                <IconSend className="size-3" stroke={1.75} />
                发布
              </Button>
            ) : null}
            <Button
              type="button"
              variant="outline"
              size="xs"
              onClick={() => setDrawerRfq(row)}
            >
              <IconScale className="size-3" stroke={1.75} />
              比价定标
            </Button>
          </div>
        );
      },
    },
  ];

  const comparisonQuotations = React.useMemo(() => {
    const raw = rfqComparisonQuery.data;
    return extractRecordArray(raw, ['quotations', 'quotes', 'suppliers', 'rows', 'items', 'list']);
  }, [rfqComparisonQuery.data]);

  const comparisonColumns: DataTableColumn<Record<string, unknown>>[] = [
    {
      key: 'supplier',
      title: '报价供应商',
      render: (row) => (
        <span className="font-medium text-foreground">
          {pickStr(row, ['supplierName', 'vendorName', 'name'])}
        </span>
      ),
    },
    {
      key: 'totalAmount',
      title: '报价总额',
      align: 'right',
      width: 130,
      render: (row) => {
        const amt = row.totalAmount ?? row.quotedAmount ?? row.amount ?? row.totalPrice;
        return (
          <span className="font-semibold tabular-nums text-primary">
            {formatMoney(amt as number | string | null)}
          </span>
        );
      },
    },
    {
      key: 'delivery',
      title: '交期 / 税率',
      width: 130,
      render: (row) => (
        <span className="text-xs text-muted-foreground">
          {pickStr(row, ['deliveryDays', 'leadTime', 'taxRate', 'remark'])}
        </span>
      ),
    },
    {
      key: 'status',
      title: '报价状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(pickStr(row, ['status'], 'SUBMITTED'), PROCUREMENT_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'select',
      title: '定标',
      width: 90,
      align: 'right',
      render: (row) => (
        <Button
          type="button"
          size="xs"
          variant="outline"
          disabled={(drawerRfq?.status || '').toUpperCase() === 'AWARDED'}
          onClick={() => {
            setAwardForm({
              supplierId: pickStr(row, ['supplierId'], ''),
              supplierName: pickStr(row, ['supplierName', 'vendorName'], ''),
              awardedAmount: pickStr(row, ['totalAmount', 'quotedAmount', 'amount'], ''),
              reason: '',
            });
            setAwardDialogOpen(true);
          }}
        >
          选定
        </Button>
      ),
    },
  ];

  const purchaseDetail = purchaseDetailQuery.data;
  const purchaseList = purchasesQuery.data?.items ?? [];

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="采购申请与询价比价中心"
        badge={
          <Badge
            tone="info"
            count={activeTab === 'purchase' ? (purchasesQuery.data?.total ?? 0) : (rfqsQuery.data?.total ?? 0)}
            max={9999}
          />
        }
        actions={
          <>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                queryClient.invalidateQueries({ queryKey: ['oa', 'purchase'] });
                queryClient.invalidateQueries({ queryKey: ['oa', 'rfq'] });
              }}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'purchase' ? (
              <Button type="button" size="sm" onClick={openCreatePurchase}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建采购申请
              </Button>
            ) : (
              <Button type="button" size="sm" onClick={() => setRfqCreateOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建询价单
              </Button>
            )}
          </>
        }
      />

      <Tabs
        value={activeTab}
        onValueChange={(v) => setActiveTab(String(v))}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="purchase">
            <IconFileDescription className="size-3.5" stroke={1.75} />
            采购申请
          </TabsTrigger>
          <TabsTrigger value="rfq">
            <IconScale className="size-3.5" stroke={1.75} />
            询价比价与定标
          </TabsTrigger>
        </TabsList>

        {/* Tab 1: 采购申请 */}
        <TabsContent value="purchase" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={purchaseKeyword}
                  onChange={(e) => {
                    setPurchaseKeyword(e.target.value);
                    setPurchasePageNum(1);
                  }}
                  placeholder="搜索采购主题 / 单号"
                  className="pl-8"
                />
              </div>
              <div className="w-36">
                <Select
                  value={purchaseStatus || '__ALL__'}
                  onValueChange={(v) => {
                    const next = String(v ?? '');
                    setPurchaseStatus(next === '__ALL__' ? '' : next);
                    setPurchasePageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {purchaseStatus
                        ? getStatusMeta(purchaseStatus, PROCUREMENT_STATUS_META).label
                        : '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部状态</SelectItem>
                    <SelectItem value="DRAFT">草稿</SelectItem>
                    <SelectItem value="APPROVING">审批中</SelectItem>
                    <SelectItem value="APPROVED">已通过</SelectItem>
                    <SelectItem value="REJECTED">已驳回</SelectItem>
                    <SelectItem value="CANCELLED">已取消</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="text-xs text-muted-foreground">点击采购申请行查看明细与审批状态</div>
          </div>

          <DataTablePro
            className="min-h-0 flex-1"
            columns={purchaseColumns}
            data={purchaseList}
            rowKey={(row) => row.id}
            loading={purchasesQuery.isLoading}
            pageNum={purchasePageNum}
            pageSize={purchasePageSize}
            total={purchasesQuery.data?.total ?? 0}
            onPageChange={setPurchasePageNum}
            onPageSizeChange={(size) => {
              setPurchasePageSize(size);
              setPurchasePageNum(1);
            }}
            activeRowKey={drawerPurchaseId}
            onRowClick={(row) => setDrawerPurchaseId(row.id)}
            emptyTitle="暂无采购申请"
            emptyDescription="点击右上角新建采购申请并维护采购物品明细"
          />
        </TabsContent>

        {/* Tab 2: 询价比价与定标 */}
        <TabsContent value="rfq" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={rfqKeyword}
                  onChange={(e) => {
                    setRfqKeyword(e.target.value);
                    setRfqPageNum(1);
                  }}
                  placeholder="搜索询价标题 / 编号"
                  className="pl-8"
                />
              </div>
              <div className="w-36">
                <Select
                  value={rfqStatus || '__ALL__'}
                  onValueChange={(v) => {
                    const next = String(v ?? '');
                    setRfqStatus(next === '__ALL__' ? '' : next);
                    setRfqPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {rfqStatus
                        ? getStatusMeta(rfqStatus, PROCUREMENT_STATUS_META).label
                        : '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部状态</SelectItem>
                    <SelectItem value="DRAFT">草稿</SelectItem>
                    <SelectItem value="PUBLISHED">询价中</SelectItem>
                    <SelectItem value="AWARDED">已定标</SelectItem>
                    <SelectItem value="TERMINATED">已流标</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="text-xs text-muted-foreground">点击询价单打开保密比价与定标抽屉</div>
          </div>

          <DataTablePro
            className="min-h-0 flex-1"
            columns={rfqColumns}
            data={rfqsQuery.data?.items ?? []}
            rowKey={(row) => row.rfqId}
            loading={rfqsQuery.isLoading}
            pageNum={rfqPageNum}
            pageSize={rfqPageSize}
            total={rfqsQuery.data?.total ?? 0}
            onPageChange={setRfqPageNum}
            onPageSizeChange={(size) => {
              setRfqPageSize(size);
              setRfqPageNum(1);
            }}
            activeRowKey={drawerRfq?.rfqId ?? null}
            onRowClick={(row) => setDrawerRfq(row)}
            emptyTitle="暂无询价单"
            emptyDescription="点击新建询价单发起供应商邀请与比价"
          />
        </TabsContent>
      </Tabs>

      {/* 采购申请详情抽屉 */}
      <DetailDrawer
        open={drawerPurchaseId !== null}
        onOpenChange={(open) => {
          if (!open) setDrawerPurchaseId(null);
        }}
        approvalInstanceId={purchaseDetail?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'procurement'] })}
        title={purchaseDetail?.title || '采购申请详情'}
        description={purchaseDetail ? `${purchaseDetail.purchaseNo || `PR-${purchaseDetail.id}`}` : '加载中...'}
        size="lg"
        headerExtra={
          purchaseDetail ? (
            <div className="flex items-center gap-2">
              <Button
                type="button"
                size="xs"
                variant="outline"
                onClick={() => setPrintPurchaseId(purchaseDetail.id)}
              >
                <IconPrinter className="size-3.5" stroke={1.75} />
                套打预览
              </Button>
              <Badge
                tone={mapTone(getStatusMeta(purchaseDetail.status, PROCUREMENT_STATUS_META).tone)}
                dot
              >
                {getStatusMeta(purchaseDetail.status, PROCUREMENT_STATUS_META).label}
              </Badge>
            </div>
          ) : null
        }
        footer={
          purchaseDetail ? (
            <>
              {(purchaseDetail.status || 'DRAFT').toUpperCase() === 'DRAFT' ? (
                <>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => openEditPurchase(purchaseDetail)}
                  >
                    编辑
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    disabled={submitPurchaseMutation.isPending}
                    onClick={() => submitPurchaseMutation.mutate(purchaseDetail.id)}
                  >
                    <IconSend className="size-3.5" stroke={1.75} />
                    提交审批
                  </Button>
                </>
              ) : null}
            </>
          ) : null
        }
      >
        {purchaseDetailQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载采购明细...</div>
        ) : purchaseDetail ? (
          <div className="space-y-4">
            <Card>
              <CardContent className="grid grid-cols-2 gap-3 p-3.5 text-xs">
                <div>
                  <span className="text-muted-foreground">申请总金额：</span>
                  <span className="font-semibold tabular-nums text-primary">
                    {formatMoney(purchaseDetail.totalAmount)}
                  </span>
                </div>
                <div>
                  <span className="text-muted-foreground">期望交付日：</span>
                  <span className="tabular-nums text-foreground">{purchaseDetail.expectedDate || '-'}</span>
                </div>
                <div>
                  <span className="text-muted-foreground">意向供应商：</span>
                  <span className="text-foreground">{purchaseDetail.supplierName || '-'}</span>
                </div>
                <div>
                  <span className="text-muted-foreground">申请人：</span>
                  <span className="text-foreground">
                    {purchaseDetail.applicantName || '-'}
                    {purchaseDetail.deptName ? `（${purchaseDetail.deptName}）` : ''}
                  </span>
                </div>
                {purchaseDetail.remark ? (
                  <div className="col-span-2 text-muted-foreground">备注：{purchaseDetail.remark}</div>
                ) : null}
              </CardContent>
            </Card>

            {threeWayMatchQuery.data ? (
              <Card>
                <CardContent className="space-y-2 p-3.5 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-foreground">PO - 收货(GRN) - 进项发票三单匹配</span>
                    <Badge
                      tone={
                        threeWayMatchQuery.data.matchStatus === 'MATCHED'
                          ? 'success'
                          : threeWayMatchQuery.data.matchStatus === 'VARIANCE_BLOCKED'
                            ? 'danger'
                            : 'warning'
                      }
                    >
                      {threeWayMatchQuery.data.matchStatus === 'MATCHED'
                        ? '三单一致'
                        : threeWayMatchQuery.data.matchStatus === 'VARIANCE_BLOCKED'
                          ? '差异拦截'
                          : threeWayMatchQuery.data.matchStatus === 'MISSING_RECEIPT'
                            ? '待收货'
                            : threeWayMatchQuery.data.matchStatus === 'MISSING_INVOICE'
                              ? '待收票'
                              : '部分匹配'}
                    </Badge>
                  </div>
                  <div className="grid grid-cols-3 gap-2 rounded-[6px] bg-muted/30 p-2 tabular-nums">
                    <div>
                      <div className="text-[11px] text-muted-foreground">订单总额(PO)</div>
                      <div className="font-semibold text-foreground">
                        {formatMoney(threeWayMatchQuery.data.poTotalAmount)}
                      </div>
                    </div>
                    <div>
                      <div className="text-[11px] text-muted-foreground">
                        已收货金额({threeWayMatchQuery.data.receivedQuantity}/{threeWayMatchQuery.data.poTotalQuantity})
                      </div>
                      <div className="font-semibold text-foreground">
                        {formatMoney(threeWayMatchQuery.data.receivedAmount)}
                      </div>
                    </div>
                    <div>
                      <div className="text-[11px] text-muted-foreground">
                        进项已收票({threeWayMatchQuery.data.verifiedInvoiceCount}/{threeWayMatchQuery.data.invoicedCount}验真)
                      </div>
                      <div className="font-semibold text-foreground">
                        {formatMoney(threeWayMatchQuery.data.invoicedAmount)}
                      </div>
                    </div>
                  </div>
                  {threeWayMatchQuery.data.warnings.length > 0 ? (
                    <div className="text-[11px] text-[var(--warning)]">
                      {threeWayMatchQuery.data.warnings.join('；')}
                    </div>
                  ) : null}
                </CardContent>
              </Card>
            ) : null}

            <DataTablePro
              columns={[
                {
                  key: 'itemName',
                  title: '物品名称',
                  render: (row) => <span className="font-medium text-foreground">{row.itemName}</span>,
                },
                {
                  key: 'spec',
                  title: '规格型号',
                  render: (row) => <span className="text-muted-foreground">{row.specification || '-'}</span>,
                },
                {
                  key: 'qty',
                  title: '数量',
                  align: 'right',
                  width: 85,
                  render: (row) => (
                    <span className="tabular-nums text-foreground">
                      {row.quantity} {row.unit || ''}
                    </span>
                  ),
                },
                {
                  key: 'price',
                  title: '单价',
                  align: 'right',
                  width: 110,
                  render: (row) => <span className="tabular-nums text-muted-foreground">{formatMoney(row.unitPrice)}</span>,
                },
                {
                  key: 'amount',
                  title: '小计',
                  align: 'right',
                  width: 120,
                  render: (row) => (
                    <span className="font-medium tabular-nums text-foreground">
                      {formatMoney(row.amount ?? row.quantity * row.unitPrice)}
                    </span>
                  ),
                },
              ]}
              data={purchaseDetail.items ?? []}
              rowKey={(row, idx) => row.id ?? idx}
              emptyTitle="暂无采购行项目"
              emptyDescription="编辑申请单以添加采购明细"
            />
          </div>
        ) : null}
      </DetailDrawer>

      {/* 询价比价与定标抽屉 */}
      <DetailDrawer
        open={drawerRfq !== null}
        onOpenChange={(open) => {
          if (!open) setDrawerRfq(null);
        }}
        title={drawerRfq?.title || '询价比价与定标'}
        description={
          drawerRfq
            ? `${drawerRfq.rfqNo || `RFQ-${drawerRfq.rfqId}`} · 截止 ${drawerRfq.deadlineTime || '-'}`
            : ''
        }
        size="xl"
        headerExtra={
          drawerRfq ? (
            <Badge tone={mapTone(getStatusMeta(drawerRfq.status, PROCUREMENT_STATUS_META).tone)} dot>
              {getStatusMeta(drawerRfq.status, PROCUREMENT_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          drawerRfq ? (
            <>
              {(drawerRfq.status || 'DRAFT').toUpperCase() === 'DRAFT' ? (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={publishRfqMutation.isPending}
                  onClick={() => publishRfqMutation.mutate(drawerRfq.rfqId)}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  发布询价单
                </Button>
              ) : null}
              <Button
                type="button"
                size="sm"
                disabled={(drawerRfq.status || '').toUpperCase() === 'AWARDED'}
                onClick={() => {
                  setAwardForm({
                    supplierId: '',
                    supplierName: drawerRfq.awardedSupplierName ?? '',
                    awardedAmount:
                      drawerRfq.awardedAmount !== undefined && drawerRfq.awardedAmount !== null
                        ? String(drawerRfq.awardedAmount)
                        : '',
                    reason: '',
                  });
                  setAwardDialogOpen(true);
                }}
              >
                <IconGavel className="size-3.5" stroke={1.75} />
                {(drawerRfq.status || '').toUpperCase() === 'AWARDED' ? '已完成定标' : '执行定标'}
              </Button>
            </>
          ) : null
        }
      >
        {rfqDetailQuery.isLoading || rfqComparisonQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载询价比价视图...</div>
        ) : drawerRfq ? (
          <div className="space-y-4">
            <div className="grid grid-cols-3 gap-2.5">
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">报价供应商数</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-foreground">
                    {comparisonQuotations.length}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">中标供应商</div>
                  <div className="mt-1 truncate text-sm font-semibold text-foreground">
                    {drawerRfq.awardedSupplierName ||
                      pickStr(rfqDetailQuery.data ?? {}, ['awardedSupplierName'], '待定标')}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">中标金额</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-primary">
                    {drawerRfq.awardedAmount !== undefined && drawerRfq.awardedAmount !== null
                      ? formatMoney(drawerRfq.awardedAmount)
                      : '-'}
                  </div>
                </CardContent>
              </Card>
            </div>

            <Card>
              <CardHeader>
                <CardTitle>供应商报价对比表</CardTitle>
              </CardHeader>
              <CardContent className="p-0">
                <DataTablePro
                  className="border-0 rounded-none"
                  columns={comparisonColumns}
                  data={comparisonQuotations}
                  rowKey={(_, idx) => idx}
                  emptyTitle="暂无供应商报价"
                  emptyDescription="发布询价单并收集供应商报价后可在此进行比价与定标"
                />
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>

      {/* 新建 / 编辑采购申请 Dialog（含动态行项目） */}
      <Dialog open={purchaseDialogOpen} onOpenChange={setPurchaseDialogOpen}>
        <DialogContent className="w-[740px]">
          <DialogHeader>
            <DialogTitle>{purchaseForm.id ? '编辑采购申请' : '新建采购申请'}</DialogTitle>
            <DialogDescription>填写采购基本信息与动态物品行项目，系统自动汇总申请总额。</DialogDescription>
          </DialogHeader>
          <div className="space-y-4 overflow-y-auto px-5 py-4 text-xs">
            <div className="grid grid-cols-3 gap-3">
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-foreground">采购申请主题 *</label>
                <Input
                  value={purchaseForm.title}
                  onChange={(e) => setPurchaseForm((p) => ({ ...p, title: e.target.value }))}
                  placeholder="如：研发中心 Q4 笔记本电脑采购"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">期望交付日期</label>
                <Input
                  type="date"
                  value={purchaseForm.expectedDate}
                  onChange={(e) => setPurchaseForm((p) => ({ ...p, expectedDate: e.target.value }))}
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-foreground">意向供应商（选填）</label>
                <Select
                  value={purchaseForm.supplierId || '__NONE__'}
                  onValueChange={(v) => {
                    const val = String(v ?? '');
                    setPurchaseForm((p) => ({ ...p, supplierId: val === '__NONE__' ? '' : val }));
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {supplierOptions.find((s) => String(s.supplierId) === purchaseForm.supplierId)
                        ?.supplierName || '不指定意向供应商'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不指定意向供应商</SelectItem>
                    {supplierOptions.map((s) => (
                      <SelectItem key={s.supplierId} value={String(s.supplierId)}>
                        {s.supplierName}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">预计总金额</label>
                <div className="flex h-8 items-center rounded-[6px] border border-border bg-muted/30 px-2.5 font-semibold tabular-nums text-primary">
                  {formatMoney(computedPurchaseTotal)}
                </div>
              </div>
            </div>

            {/* 动态行项目网格（禁用原生 table） */}
            <div className="space-y-2 rounded-[8px] border border-border bg-muted/20 p-3">
              <div className="flex items-center justify-between">
                <span className="font-semibold text-foreground">采购物品明细</span>
                <Button
                  type="button"
                  variant="outline"
                  size="xs"
                  onClick={() =>
                    setPurchaseForm((p) => ({ ...p, items: [...p.items, createLineItem()] }))
                  }
                >
                  <IconPlus className="size-3" stroke={1.75} />
                  添加行项
                </Button>
              </div>

              <div className="grid grid-cols-12 gap-2 px-1 text-[11px] font-medium text-muted-foreground">
                <div className="col-span-2">采购类目</div>
                <div className="col-span-3">物品/服务名称 *</div>
                <div className="col-span-2">规格型号</div>
                <div className="col-span-1">单位</div>
                <div className="col-span-1">数量</div>
                <div className="col-span-2">单价（元）</div>
                <div className="col-span-1 text-right">操作</div>
              </div>

              <div className="space-y-2">
                {purchaseForm.items.map((item) => (
                  <div key={item.key} className="grid grid-cols-12 items-center gap-2">
                    <div className="col-span-2">
                      <Select
                        value={item.itemType || 'GOODS'}
                        onValueChange={(v) => updateLineItem(item.key, 'itemType', String(v ?? 'GOODS'))}
                      >
                        <SelectTrigger>
                          <SelectValue>
                            {item.itemType === 'ASSET'
                              ? '固定资产'
                              : item.itemType === 'SERVICE'
                                ? '外包服务'
                                : '通用物资'}
                          </SelectValue>
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="GOODS">通用物资</SelectItem>
                          <SelectItem value="ASSET">固定资产</SelectItem>
                          <SelectItem value="SERVICE">外包服务</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>
                    <div className="col-span-3">
                      <Input
                        value={item.itemName}
                        onChange={(e) => updateLineItem(item.key, 'itemName', e.target.value)}
                        placeholder="物品或服务名称"
                      />
                    </div>
                    <div className="col-span-2">
                      <Input
                        value={item.specification}
                        onChange={(e) => updateLineItem(item.key, 'specification', e.target.value)}
                        placeholder="规格说明"
                      />
                    </div>
                    <div className="col-span-1">
                      <Input
                        value={item.unit}
                        onChange={(e) => updateLineItem(item.key, 'unit', e.target.value)}
                        placeholder="件"
                      />
                    </div>
                    <div className="col-span-1">
                      <Input
                        type="number"
                        min={1}
                        value={item.quantity}
                        onChange={(e) => updateLineItem(item.key, 'quantity', e.target.value)}
                      />
                    </div>
                    <div className="col-span-2">
                      <Input
                        type="number"
                        min={0}
                        step="0.01"
                        value={item.unitPrice}
                        onChange={(e) => updateLineItem(item.key, 'unitPrice', e.target.value)}
                      />
                    </div>
                    <div className="col-span-1 flex justify-end">
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-xs"
                        className="text-destructive hover:text-destructive"
                        onClick={() => removeLineItem(item.key)}
                        title="移除行项"
                      >
                        <IconTrash className="size-3.5" stroke={1.75} />
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">申请说明 / 备注</label>
              <Textarea
                value={purchaseForm.remark}
                onChange={(e) => setPurchaseForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写采购用途及预算说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setPurchaseDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={
                !purchaseForm.title.trim() ||
                !purchaseForm.items.some((i) => i.itemName.trim()) ||
                savePurchaseMutation.isPending
              }
              onClick={() => savePurchaseMutation.mutate(purchaseForm)}
            >
              {savePurchaseMutation.isPending ? '保存中...' : '保存采购申请'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建询价单 Dialog */}
      <Dialog open={rfqCreateOpen} onOpenChange={setRfqCreateOpen}>
        <DialogContent className="w-[500px]">
          <DialogHeader>
            <DialogTitle>新建采购询价单（RFQ）</DialogTitle>
            <DialogDescription>创建询价单后可向供应商发布并开展保密比价定标。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">询价单标题 *</label>
              <Input
                value={rfqForm.title}
                onChange={(e) => setRfqForm((p) => ({ ...p, title: e.target.value }))}
                placeholder="如：数据中心机柜采购询价"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">关联采购申请（选填）</label>
              <Select
                value={rfqForm.purchaseRequestId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '');
                  setRfqForm((p) => ({ ...p, purchaseRequestId: val === '__NONE__' ? '' : val }));
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {purchaseList.find((item) => String(item.id) === rfqForm.purchaseRequestId)?.title ||
                      '不关联采购申请'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">不关联采购申请</SelectItem>
                  {purchaseList.map((item) => (
                    <SelectItem key={item.id} value={String(item.id)}>
                      {item.purchaseNo || `PR-${item.id}`} · {item.title}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">报价截止日期</label>
              <Input
                type="date"
                value={rfqForm.deadlineTime}
                onChange={(e) => setRfqForm((p) => ({ ...p, deadlineTime: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">询价说明</label>
              <Textarea
                value={rfqForm.remark}
                onChange={(e) => setRfqForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写商务条款、交付周期及验收要求"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setRfqCreateOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!rfqForm.title.trim() || createRfqMutation.isPending}
              onClick={() => createRfqMutation.mutate()}
            >
              {createRfqMutation.isPending ? '创建中...' : '创建询价单'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 定标确认 Dialog */}
      <Dialog open={awardDialogOpen} onOpenChange={setAwardDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>确认询价定标</DialogTitle>
            <DialogDescription>确定中标供应商及最终定标金额并记录评审结论。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">中标供应商 *</label>
              <Select
                value={awardForm.supplierId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '');
                  const found = supplierOptions.find((s) => String(s.supplierId) === val);
                  setAwardForm((p) => ({
                    ...p,
                    supplierId: val === '__NONE__' ? '' : val,
                    supplierName: found?.supplierName ?? p.supplierName,
                  }));
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {awardForm.supplierName ||
                      supplierOptions.find((s) => String(s.supplierId) === awardForm.supplierId)
                        ?.supplierName ||
                      '请选择中标供应商'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">请选择供应商</SelectItem>
                  {supplierOptions.map((s) => (
                    <SelectItem key={s.supplierId} value={String(s.supplierId)}>
                      {s.supplierName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">最终中标金额（元）*</label>
              <Input
                type="number"
                step="0.01"
                value={awardForm.awardedAmount}
                onChange={(e) => setAwardForm((p) => ({ ...p, awardedAmount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">定标理由</label>
              <Textarea
                value={awardForm.reason}
                onChange={(e) => setAwardForm((p) => ({ ...p, reason: e.target.value }))}
                placeholder="说明综合性价比、交期或服务优势"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setAwardDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={
                (!awardForm.supplierId && !awardForm.supplierName.trim()) ||
                awardRfqMutation.isPending
              }
              onClick={() => awardRfqMutation.mutate()}
            >
              <IconCheck className="size-3.5" stroke={1.75} />
              {awardRfqMutation.isPending ? '定标中...' : '确认定标'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除采购申请确认 Dialog */}
      <Dialog
        open={deletePurchaseTarget !== null}
        onOpenChange={(open) => {
          if (!open) setDeletePurchaseTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>确认删除采购申请</DialogTitle>
            <DialogDescription>
              即将删除「{deletePurchaseTarget?.title}」，删除后不可恢复。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setDeletePurchaseTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={deletePurchaseMutation.isPending}
              onClick={() => {
                if (deletePurchaseTarget) deletePurchaseMutation.mutate(deletePurchaseTarget.id);
              }}
            >
              {deletePurchaseMutation.isPending ? '删除中...' : '确认删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <PrintPreviewModal
        open={printPurchaseId !== null}
        onOpenChange={(open) => {
          if (!open) setPrintPurchaseId(null);
        }}
        bizType="PURCHASE_ORDER"
        bizId={printPurchaseId ?? undefined}
        title="采购申请单套打预览"
      />
    </div>
  );
}
