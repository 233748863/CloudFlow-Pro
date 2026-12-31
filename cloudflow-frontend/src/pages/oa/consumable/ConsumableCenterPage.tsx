import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useAuth } from '@/context/AuthContext';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAdjustments,
  IconAlertTriangle,
  IconArrowBackUp,
  IconBan,
  IconBox,
  IconChartBar,
  IconEdit,
  IconEye,
  IconPackageImport,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconTrash,
  IconTruckDelivery,
  IconX,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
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
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type BadgeTone as OaBadgeTone, type StatusMeta } from '@/services/oa/common';
import {
  oaConsumableApi,
  type ConsumableLedgerVO,
  type ConsumableMaterialVO,
  type ConsumableReportRowVO,
  type ConsumableRequestVO,
} from '@/services/oa/consumable';

type MainTab = 'requests' | 'inventory' | 'materials';
type RequestMode = 'self' | 'department' | 'dispatch';
type MaterialSubView = 'master' | 'lowStock' | 'stockReport' | 'usageReport';
type StockOpKind = 'inbound' | 'adjust' | 'scrap';

const REQUEST_STATUS_META: Record<string, StatusMeta> = {
  DRAFT: { label: '草稿', tone: 'neutral' },
  PENDING: { label: '审批中', tone: 'info' },
  APPROVING: { label: '审批中', tone: 'info' },
  APPROVED: { label: '待发料', tone: 'warning' },
  PARTIAL_ISSUED: { label: '部分发料', tone: 'brand' },
  ISSUED: { label: '已发料', tone: 'success' },
  COMPLETED: { label: '已完成', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
};

const LEDGER_TYPE_LABELS: Record<string, { label: string; tone: BadgeTone }> = {
  INBOUND: { label: '采购入库', tone: 'success' },
  ADD_STOCK: { label: '入库补货', tone: 'success' },
  ISSUE: { label: '领用发料', tone: 'info' },
  ADJUST_IN: { label: '盘盈调整', tone: 'purple' },
  ADJUST_OUT: { label: '盘亏调整', tone: 'warning' },
  SCRAP: { label: '报废出库', tone: 'danger' },
  REVERSE: { label: '冲销红字', tone: 'neutral' },
};

function toBadgeTone(tone?: OaBadgeTone): BadgeTone {
  if (!tone) return 'neutral';
  return tone === 'brand' ? 'purple' : tone;
}

function upper(s?: string | null): string {
  return (s || '').toUpperCase();
}

function todayString(): string {
  return new Date().toISOString().slice(0, 10);
}

interface DraftRequestItem {
  key: string;
  consumableId: string;
  applyQuantity: string;
  remark: string;
}

export default function ConsumableCenterPage({
  defaultTab = 'requests',
  defaultMaterialSubView = 'master',
}: {
  defaultTab?: MainTab;
  defaultMaterialSubView?: MaterialSubView;
} = {}) {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuth();
  const canManageConsumables = hasPermission(['oa:consumable:list', 'oa:consumable-ledger:list', 'oa:consumable-report:list']);
  const allowedTabs = React.useMemo<readonly MainTab[]>(
    () => (canManageConsumables ? (['requests', 'inventory', 'materials'] as const) : (['requests'] as const)),
    [canManageConsumables],
  );
  const [tab, setTab] = useRouteTab<MainTab>(defaultTab, allowedTabs);
  const [requestMode, setRequestMode] = React.useState<RequestMode>('self');
  const [materialSubView, setMaterialSubView] = React.useState<MaterialSubView>(defaultMaterialSubView);

  React.useEffect(() => {
    setMaterialSubView(defaultMaterialSubView);
  }, [defaultMaterialSubView]);

  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('ALL');
  const [categoryFilter, setCategoryFilter] = React.useState('ALL');
  const [ledgerTypeFilter, setLedgerTypeFilter] = React.useState('ALL');
  const [startDate, setStartDate] = React.useState('');
  const [endDate, setEndDate] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // 领用单详情抽屉
  const [activeRequestId, setActiveRequestId] = React.useState<number | null>(null);

  // 新建领用申请弹窗
  const [requestDialogOpen, setRequestDialogOpen] = React.useState(false);
  const [requestForm, setRequestForm] = React.useState({
    purpose: '',
    applyDate: todayString(),
    expectDate: '',
  });
  const [requestItems, setRequestItems] = React.useState<DraftRequestItem[]>([
    { key: 'row-1', consumableId: '', applyQuantity: '1', remark: '' },
  ]);

  // 取消领用弹窗
  const [cancelTarget, setCancelTarget] = React.useState<ConsumableRequestVO | null>(null);
  const [cancelReason, setCancelReason] = React.useState('');

  // 发料弹窗
  const [issueTargetId, setIssueTargetId] = React.useState<number | null>(null);
  const [issueQuantities, setIssueQuantities] = React.useState<Record<number, string>>({});
  const [issueAllowPartial, setIssueAllowPartial] = React.useState(true);
  const [issueRemark, setIssueRemark] = React.useState('');

  // 库存操作弹窗（入库 / 盘点调整 / 报废；严格禁止旧版 reduce-stock）
  const [stockOpKind, setStockOpKind] = React.useState<StockOpKind | null>(null);
  const [stockOpForm, setStockOpForm] = React.useState({
    consumableId: '',
    direction: 'IN' as 'IN' | 'OUT',
    quantity: '1',
    unitPrice: '0',
    remark: '',
  });

  // 流水冲销弹窗
  const [reverseTarget, setReverseTarget] = React.useState<ConsumableLedgerVO | null>(null);
  const [reverseRemark, setReverseRemark] = React.useState('');

  // 耗材主数据 CRUD 弹窗
  const [materialDialogOpen, setMaterialDialogOpen] = React.useState(false);
  const [editingMaterial, setEditingMaterial] = React.useState<ConsumableMaterialVO | null>(null);
  const [materialForm, setMaterialForm] = React.useState({
    name: '',
    model: '',
    unit: '件',
    categoryId: '',
    brand: '',
    lowStockThreshold: '10',
    targetStock: '50',
    maxStock: '200',
    storageLocation: '',
    status: 'ACTIVE',
  });

  // 基础选项查询
  const categoriesQuery = useQuery({
    queryKey: ['oa-consumable-categories'],
    queryFn: () => oaConsumableApi.listCategories(),
  });

  const lowStockQuery = useQuery({
    queryKey: ['oa-consumable-low-stock'],
    queryFn: () => oaConsumableApi.listLowStock(),
  });

  const allMaterialsOptionsQuery = useQuery({
    queryKey: ['oa-consumable-material-options'],
    queryFn: () => oaConsumableApi.listMaterials({ pageNum: 1, pageSize: 100 }),
  });

  const commonParams = React.useMemo(
    () => ({
      pageNum,
      pageSize,
      keyword: keyword.trim() || undefined,
      status: statusFilter === 'ALL' ? undefined : statusFilter,
    }),
    [pageNum, pageSize, keyword, statusFilter],
  );

  const requestsQuery = useQuery({
    queryKey: ['oa-consumable-requests', requestMode, commonParams],
    queryFn: () => oaConsumableApi.listRequests(requestMode, commonParams),
    enabled: tab === 'requests',
  });

  const requestDetailQuery = useQuery({
    queryKey: ['oa-consumable-request-detail', activeRequestId ?? issueTargetId],
    queryFn: () => oaConsumableApi.getRequestDetail((activeRequestId ?? issueTargetId)!),
    enabled: Boolean(activeRequestId ?? issueTargetId),
  });

  // 打开独立发料弹窗时预填可发数量
  React.useEffect(() => {
    if (!issueTargetId || !requestDetailQuery.data?.items) return;
    const init: Record<number, string> = {};
    for (const item of requestDetailQuery.data.items) {
      const targetQty = item.approvedQuantity ?? item.applyQuantity;
      const remain = Math.max(0, targetQty - (item.issuedQuantity ?? 0));
      init[item.itemId] = String(remain);
    }
    setIssueQuantities(init);
  }, [issueTargetId, requestDetailQuery.data]);

  const ledgersQuery = useQuery({
    queryKey: ['oa-consumable-ledgers', pageNum, pageSize, keyword, ledgerTypeFilter],
    queryFn: () =>
      oaConsumableApi.listLedgers({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
        transactionType: ledgerTypeFilter === 'ALL' ? undefined : ledgerTypeFilter,
      }),
    enabled: tab === 'inventory',
  });

  const materialsQuery = useQuery({
    queryKey: ['oa-consumable-materials', pageNum, pageSize, keyword, categoryFilter, statusFilter],
    queryFn: () =>
      oaConsumableApi.listMaterials({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
        categoryId: categoryFilter === 'ALL' ? undefined : Number(categoryFilter),
        status: statusFilter === 'ALL' ? undefined : statusFilter,
      }),
    enabled: tab === 'materials' && materialSubView === 'master',
  });

  const reportParams = React.useMemo(
    () => ({
      pageNum,
      pageSize,
      keyword: keyword.trim() || undefined,
      startDate: startDate || undefined,
      endDate: endDate || undefined,
    }),
    [pageNum, pageSize, keyword, startDate, endDate],
  );

  const stockReportQuery = useQuery({
    queryKey: ['oa-consumable-stock-report', reportParams],
    queryFn: () => oaConsumableApi.stockReport(reportParams),
    enabled: tab === 'materials' && materialSubView === 'stockReport',
  });

  const usageReportQuery = useQuery({
    queryKey: ['oa-consumable-usage-report', reportParams],
    queryFn: () => oaConsumableApi.usageReport(reportParams),
    enabled: tab === 'materials' && materialSubView === 'usageReport',
  });

  const invalidateAll = React.useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-low-stock'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-material-options'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-requests'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-request-detail'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-ledgers'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-materials'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-stock-report'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-consumable-usage-report'] });
  }, [queryClient]);

  const actionMutation = useMutation({
    mutationFn: async (fn: () => Promise<unknown>) => fn(),
    onSuccess: () => invalidateAll(),
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const materialOptions = allMaterialsOptionsQuery.data?.items ?? [];
  const lowStockList = lowStockQuery.data ?? [];

  const openStockOp = (kind: StockOpKind, prefillConsumableId?: number) => {
    setStockOpKind(kind);
    setStockOpForm({
      consumableId: prefillConsumableId ? String(prefillConsumableId) : '',
      direction: 'IN',
      quantity: '1',
      unitPrice: '0',
      remark: '',
    });
  };

  const handleConfirmStockOp = () => {
    if (!stockOpKind) return;
    if (!stockOpForm.consumableId) {
      toast.warning('请选择耗材');
      return;
    }
    const qty = Number(stockOpForm.quantity);
    if (!Number.isFinite(qty) || qty <= 0) {
      toast.warning('请输入大于 0 的数量');
      return;
    }
    if (!stockOpForm.remark.trim()) {
      toast.warning('请填写操作原因/备注');
      return;
    }
    const id = Number(stockOpForm.consumableId);
    if (stockOpKind === 'inbound') {
      actionMutation.mutate(
        () =>
          oaConsumableApi.addStock(id, {
            quantity: qty,
            unitPrice: stockOpForm.unitPrice || '0',
            remark: stockOpForm.remark.trim(),
          }),
        {
          onSuccess: () => {
            toast.success('耗材入库成功');
            setStockOpKind(null);
          },
        },
      );
      return;
    }
    if (stockOpKind === 'adjust') {
      actionMutation.mutate(
        () =>
          oaConsumableApi.adjustStock(id, {
            direction: stockOpForm.direction,
            quantity: qty,
            unitPrice: stockOpForm.direction === 'IN' ? stockOpForm.unitPrice || undefined : undefined,
            remark: stockOpForm.remark.trim(),
          }),
        {
          onSuccess: () => {
            toast.success('盘点调整已入账');
            setStockOpKind(null);
          },
        },
      );
      return;
    }
    actionMutation.mutate(
      () => oaConsumableApi.scrapStock(id, { quantity: qty, remark: stockOpForm.remark.trim() }),
      {
        onSuccess: () => {
          toast.success('报废出库已登记');
          setStockOpKind(null);
        },
      },
    );
  };

  const handleCreateRequest = () => {
    if (!requestForm.purpose.trim()) {
      toast.warning('请填写领用事由');
      return;
    }
    const validItems = requestItems
      .filter((item) => item.consumableId && Number(item.applyQuantity) > 0)
      .map((item) => ({
        consumableId: Number(item.consumableId),
        applyQuantity: Number(item.applyQuantity),
        remark: item.remark.trim() || undefined,
      }));
    if (validItems.length === 0) {
      toast.warning('请至少添加一条有效的耗材明细');
      return;
    }
    actionMutation.mutate(
      () =>
        oaConsumableApi.createRequest({
          purpose: requestForm.purpose.trim(),
          applyDate: requestForm.applyDate || todayString(),
          expectDate: requestForm.expectDate || undefined,
          items: validItems,
        }),
      {
        onSuccess: () => {
          toast.success('领用单草稿已创建，请提交审批');
          setRequestDialogOpen(false);
          setRequestForm({ purpose: '', applyDate: todayString(), expectDate: '' });
          setRequestItems([{ key: `row-${Date.now()}`, consumableId: '', applyQuantity: '1', remark: '' }]);
        },
      },
    );
  };

  const handleConfirmIssue = () => {
    const detail = requestDetailQuery.data;
    if (!issueTargetId || !detail) return;
    const items = (detail.items ?? [])
      .map((item) => ({
        itemId: item.itemId,
        quantity: Number(issueQuantities[item.itemId] ?? 0),
      }))
      .filter((i) => i.quantity > 0);
    if (items.length === 0) {
      toast.warning('请至少填写一条大于 0 的实发数量');
      return;
    }
    actionMutation.mutate(
      () =>
        oaConsumableApi.issueRequest(issueTargetId, {
          version: detail.version ?? 0,
          remark: issueRemark.trim() || '正常发料',
          allowPartial: issueAllowPartial,
          items,
        }),
      {
        onSuccess: () => {
          toast.success('发料出库成功');
          setIssueTargetId(null);
          setIssueRemark('');
        },
      },
    );
  };

  const openMaterialEditor = (mat?: ConsumableMaterialVO) => {
    if (mat) {
      setEditingMaterial(mat);
      setMaterialForm({
        name: mat.name || '',
        model: mat.model || '',
        unit: mat.unit || '件',
        categoryId: mat.categoryId ? String(mat.categoryId) : '',
        brand: mat.brand || '',
        lowStockThreshold: mat.lowStockThreshold !== undefined ? String(mat.lowStockThreshold) : '10',
        targetStock: mat.targetStock !== undefined ? String(mat.targetStock) : '50',
        maxStock: mat.maxStock !== undefined ? String(mat.maxStock) : '200',
        storageLocation: mat.storageLocation || '',
        status: mat.status || 'ACTIVE',
      });
    } else {
      setEditingMaterial(null);
      setMaterialForm({
        name: '',
        model: '',
        unit: '件',
        categoryId: '',
        brand: '',
        lowStockThreshold: '10',
        targetStock: '50',
        maxStock: '200',
        storageLocation: '',
        status: 'ACTIVE',
      });
    }
    setMaterialDialogOpen(true);
  };

  const handleSaveMaterial = () => {
    if (!materialForm.name.trim()) {
      toast.warning('请输入耗材名称');
      return;
    }
    const payload: Record<string, unknown> = {
      ...(editingMaterial
        ? { consumableId: editingMaterial.consumableId, version: editingMaterial.version }
        : {}),
      name: materialForm.name.trim(),
      model: materialForm.model.trim() || undefined,
      unit: materialForm.unit.trim() || '件',
      categoryId: materialForm.categoryId ? Number(materialForm.categoryId) : undefined,
      brand: materialForm.brand.trim() || undefined,
      lowStockThreshold: Number(materialForm.lowStockThreshold) || 0,
      targetStock: Number(materialForm.targetStock) || 0,
      maxStock: Number(materialForm.maxStock) || 0,
      storageLocation: materialForm.storageLocation.trim() || undefined,
      status: materialForm.status,
    };
    actionMutation.mutate(
      () => (editingMaterial ? oaConsumableApi.updateMaterial(payload) : oaConsumableApi.createMaterial(payload)),
      {
        onSuccess: () => {
          toast.success(editingMaterial ? '耗材主数据已更新' : '耗材已新增');
          setMaterialDialogOpen(false);
        },
      },
    );
  };

  // 列定义：领用申请与发料
  const requestColumns: DataTableColumn<ConsumableRequestVO>[] = [
    {
      key: 'requestNo',
      title: '领用单号 / 事由',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.purpose || '办公耗材领用'}</div>
          <div className="truncate text-xs text-muted-foreground">{row.requestNo || `REQ-${row.requestId}`}</div>
        </div>
      ),
    },
    {
      key: 'applicant',
      title: '领用人 / 部门',
      width: 150,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.applicantName || '-'}</div>
          <div className="text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'dates',
      title: '申请 / 期望日期',
      width: 155,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>申请：{row.applyDate || '-'}</div>
          <div>期望：{row.expectDate || '-'}</div>
        </div>
      ),
    },
    {
      key: 'totalAmount',
      title: '预估金额',
      width: 115,
      align: 'right',
      render: (row) => <span className="text-xs font-medium tabular-nums">{formatMoney(row.totalAmount)}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, REQUEST_STATUS_META);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 220,
      align: 'right',
      render: (row) => {
        const st = upper(row.status);
        const canSub = st === 'DRAFT' || st === 'REJECTED';
        const canCancel = st === 'DRAFT' || st === 'PENDING' || st === 'APPROVING' || st === 'APPROVED';
        const canIssue = st === 'APPROVED' || st === 'PARTIAL_ISSUED';
        return (
          <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
            <Button size="xs" variant="ghost" onClick={() => setActiveRequestId(row.requestId)}>
              <IconEye className="size-3.5" stroke={1.75} />
            </Button>
            {canSub ? (
              <Button
                size="xs"
                variant="outline"
                onClick={() =>
                  actionMutation.mutate(
                    () => oaConsumableApi.submitRequest(row.requestId, row.version ?? 0),
                    { onSuccess: () => toast.success('领用单已提交审批') },
                  )
                }
              >
                <IconSend className="size-3.5" stroke={1.75} />
                提交
              </Button>
            ) : null}
            {canIssue ? (
              <Button
                size="xs"
                variant="outline"
                onClick={() => {
                  setIssueRemark('');
                  setIssueAllowPartial(true);
                  setIssueTargetId(row.requestId);
                }}
              >
                <IconTruckDelivery className="size-3.5" stroke={1.75} />
                发料
              </Button>
            ) : null}
            {canCancel ? (
              <Button
                size="xs"
                variant="ghost"
                onClick={() => {
                  setCancelReason('');
                  setCancelTarget(row);
                }}
              >
                <IconBan className="size-3.5" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  // 列定义：库存台账流水
  const ledgerColumns: DataTableColumn<ConsumableLedgerVO>[] = [
    {
      key: 'material',
      title: '耗材名称 / 规格',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.consumableName || `#${row.consumableId}`}</div>
          <div className="truncate text-xs text-muted-foreground">
            {row.model || '-'} · 单位：{row.unit || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'type',
      title: '事务类型',
      width: 110,
      render: (row) => {
        const meta = LEDGER_TYPE_LABELS[upper(row.transactionType)] ?? {
          label: row.transactionType || '-',
          tone: 'neutral' as BadgeTone,
        };
        return <Badge tone={meta.tone}>{meta.label}</Badge>;
      },
    },
    {
      key: 'qty',
      title: '变动 / 结存',
      width: 130,
      align: 'right',
      render: (row) => (
        <div className="text-xs tabular-nums">
          <div className="font-medium text-foreground">{row.quantity ?? 0}</div>
          <div className="text-muted-foreground">结存 {row.balanceAfter ?? '-'}</div>
        </div>
      ),
    },
    {
      key: 'amount',
      title: '单价 / 金额',
      width: 130,
      align: 'right',
      render: (row) => (
        <div className="text-xs tabular-nums">
          <div className="text-foreground">{formatMoney(row.amount)}</div>
          <div className="text-muted-foreground">单价 {formatMoney(row.unitPrice)}</div>
        </div>
      ),
    },
    {
      key: 'beneficiary',
      title: '使用人 / 部门',
      width: 140,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.beneficiaryName || '-'}</div>
          <div className="text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'operator',
      title: '操作人 / 时间',
      width: 155,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.operatorName || '-'}</div>
          <div className="tabular-nums text-muted-foreground">{row.operateTime || '-'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '冲销',
      width: 110,
      align: 'right',
      render: (row) =>
        row.reversed ? (
          <Badge tone="neutral">已冲销</Badge>
        ) : (
          <Button
            size="xs"
            variant="outline"
            onClick={() => {
              setReverseRemark('');
              setReverseTarget(row);
            }}
          >
            <IconArrowBackUp className="size-3.5" stroke={1.75} />
            冲销
          </Button>
        ),
    },
  ];

  // 列定义：耗材主数据
  const materialColumns: DataTableColumn<ConsumableMaterialVO>[] = [
    {
      key: 'name',
      title: '耗材名称 / 规格品牌',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.name}</div>
          <div className="truncate text-xs text-muted-foreground">
            {[row.model, row.brand, row.storageLocation].filter(Boolean).join(' · ') || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'stock',
      title: '当前库存 / 预警线',
      width: 150,
      align: 'right',
      render: (row) => {
        const isLow =
          row.lowStockThreshold !== undefined && (row.quantity ?? 0) <= row.lowStockThreshold;
        return (
          <div className="flex items-center justify-end gap-1.5 text-xs tabular-nums">
            <span className={cn('font-semibold', isLow ? 'text-destructive' : 'text-foreground')}>
              {row.quantity ?? 0} {row.unit || ''}
            </span>
            <Badge tone={isLow ? 'danger' : 'neutral'}>阈值 {row.lowStockThreshold ?? 0}</Badge>
          </div>
        );
      },
    },
    {
      key: 'cost',
      title: '均价 / 库存金额',
      width: 145,
      align: 'right',
      render: (row) => (
        <div className="text-xs tabular-nums">
          <div className="font-medium text-foreground">{formatMoney(row.stockAmount)}</div>
          <div className="text-muted-foreground">均价 {formatMoney(row.avgCost)}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 245,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => openStockOp('inbound', row.consumableId)}>
            入库
          </Button>
          <Button size="xs" variant="outline" onClick={() => openStockOp('adjust', row.consumableId)}>
            盘点
          </Button>
          <Button size="xs" variant="ghost" onClick={() => openStockOp('scrap', row.consumableId)}>
            报废
          </Button>
          <Button size="xs" variant="ghost" onClick={() => openMaterialEditor(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            size="xs"
            variant="ghost"
            onClick={() =>
              actionMutation.mutate(() => oaConsumableApi.deleteMaterials([row.consumableId]), {
                onSuccess: () => toast.success('耗材主数据已删除'),
              })
            }
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  // 列定义：收发存报表
  const stockReportColumns: DataTableColumn<ConsumableReportRowVO>[] = [
    { key: 'name', title: '耗材名称', render: (r) => <span className="font-medium">{r.name || '-'}</span> },
    { key: 'unit', title: '单位', width: 70, render: (r) => <span className="text-xs text-muted-foreground">{r.unit || '-'}</span> },
    { key: 'open', title: '期初', width: 95, align: 'right', render: (r) => <span className="tabular-nums">{r.openingQuantity ?? 0}</span> },
    { key: 'in', title: '本期入库', width: 100, align: 'right', render: (r) => <span className="tabular-nums text-primary">{r.inboundQuantity ?? 0}</span> },
    { key: 'out', title: '本期出库', width: 100, align: 'right', render: (r) => <span className="tabular-nums text-muted-foreground">{r.outboundQuantity ?? 0}</span> },
    { key: 'close', title: '期末结存', width: 100, align: 'right', render: (r) => <span className="font-semibold tabular-nums">{r.closingQuantity ?? 0}</span> },
    { key: 'amt', title: '期末金额', width: 130, align: 'right', render: (r) => <span className="font-medium tabular-nums">{formatMoney(r.closingAmount)}</span> },
  ];

  // 列定义：领用消耗报表
  const usageReportColumns: DataTableColumn<ConsumableReportRowVO>[] = [
    { key: 'dept', title: '部门 / 领用人', width: 180, render: (r) => <span className="text-xs font-medium">{[r.deptName, r.beneficiaryName].filter(Boolean).join(' · ') || '-'}</span> },
    { key: 'name', title: '耗材名称', render: (r) => <span className="font-medium">{r.name || '-'}</span> },
    { key: 'issued', title: '发料数量', width: 100, align: 'right', render: (r) => <span className="tabular-nums">{r.issuedQuantity ?? 0}</span> },
    { key: 'returned', title: '退回/冲销', width: 100, align: 'right', render: (r) => <span className="tabular-nums text-muted-foreground">{r.returnedQuantity ?? 0}</span> },
    { key: 'net', title: '净领用数', width: 100, align: 'right', render: (r) => <span className="font-semibold tabular-nums">{r.netQuantity ?? 0}</span> },
    { key: 'netAmt', title: '净消耗金额', width: 130, align: 'right', render: (r) => <span className="font-medium tabular-nums">{formatMoney(r.netAmount)}</span> },
  ];

  const activeRequestDetail = requestDetailQuery.data;

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-background">
      <PageHeader
        title="办公耗材中心"
        badge={
          <Badge tone={lowStockList.length > 0 ? 'danger' : 'success'}>
            低库存预警 {lowStockList.length}
          </Badge>
        }
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => openStockOp('inbound')}>
              <IconPackageImport className="size-3.5" stroke={1.75} />
              入库
            </Button>
            <Button size="sm" variant="outline" onClick={() => openStockOp('adjust')}>
              <IconAdjustments className="size-3.5" stroke={1.75} />
              盘点调整
            </Button>
            {tab === 'materials' && materialSubView === 'master' ? (
              <Button size="sm" onClick={() => openMaterialEditor()}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增耗材
              </Button>
            ) : (
              <Button size="sm" onClick={() => setRequestDialogOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建领用单
              </Button>
            )}
            <Button size="sm" variant="outline" onClick={invalidateAll}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch
                  className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  value={keyword}
                  onChange={(e) => {
                    setKeyword(e.target.value);
                    setPageNum(1);
                  }}
                  placeholder="搜索单号、耗材名称、规格、领用人…"
                  className="pl-8"
                />
              </div>

              {tab === 'requests' ? (
                <Select
                  value={statusFilter}
                  onValueChange={(v) => {
                    setStatusFilter(String(v ?? 'ALL'));
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger className="w-36">
                    <SelectValue placeholder="全部状态" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部状态</SelectItem>
                    <SelectItem value="DRAFT">草稿</SelectItem>
                    <SelectItem value="APPROVING">审批中</SelectItem>
                    <SelectItem value="APPROVED">待发料</SelectItem>
                    <SelectItem value="PARTIAL_ISSUED">部分发料</SelectItem>
                    <SelectItem value="ISSUED">已发料</SelectItem>
                    <SelectItem value="CANCELLED">已取消</SelectItem>
                  </SelectContent>
                </Select>
              ) : null}

              {tab === 'inventory' ? (
                <Select
                  value={ledgerTypeFilter}
                  onValueChange={(v) => {
                    setLedgerTypeFilter(String(v ?? 'ALL'));
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger className="w-36">
                    <SelectValue placeholder="全部事务" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部事务</SelectItem>
                    <SelectItem value="INBOUND">采购入库</SelectItem>
                    <SelectItem value="ISSUE">领用发料</SelectItem>
                    <SelectItem value="ADJUST_IN">盘盈调整</SelectItem>
                    <SelectItem value="ADJUST_OUT">盘亏调整</SelectItem>
                    <SelectItem value="SCRAP">报废出库</SelectItem>
                    <SelectItem value="REVERSE">冲销红字</SelectItem>
                  </SelectContent>
                </Select>
              ) : null}

              {tab === 'materials' && materialSubView === 'master' ? (
                <Select
                  value={categoryFilter}
                  onValueChange={(v) => {
                    setCategoryFilter(String(v ?? 'ALL'));
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger className="w-40">
                    <SelectValue placeholder="全部分类" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部分类</SelectItem>
                    {(categoriesQuery.data ?? []).map((cat) => (
                      <SelectItem key={cat.categoryId} value={String(cat.categoryId)}>
                        {cat.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              ) : null}

              {tab === 'materials' && (materialSubView === 'stockReport' || materialSubView === 'usageReport') ? (
                <div className="flex items-center gap-1.5">
                  <Input
                    type="date"
                    className="w-36"
                    value={startDate}
                    onChange={(e) => {
                      setStartDate(e.target.value);
                      setPageNum(1);
                    }}
                  />
                  <span className="text-xs text-muted-foreground">至</span>
                  <Input
                    type="date"
                    className="w-36"
                    value={endDate}
                    onChange={(e) => {
                      setEndDate(e.target.value);
                      setPageNum(1);
                    }}
                  />
                </div>
              ) : null}
            </div>

            <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
              <IconBox className="size-3.5" stroke={1.75} />
              <span>库存变动全部通过领用发料、入库、盘点、报废与红字冲销闭环追溯</span>
            </div>
          </div>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => {
          setTab(String(v) as MainTab);
          setPageNum(1);
        }}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="requests">领用申请与发料</TabsTrigger>
          {canManageConsumables ? <TabsTrigger value="inventory">库存台账与盘点调整</TabsTrigger> : null}
          {canManageConsumables ? <TabsTrigger value="materials">耗材主数据与统计报表</TabsTrigger> : null}
        </TabsList>

        {/* Tab 1: 领用申请与发料 */}
        <TabsContent value="requests" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-1.5">
              {(
                [
                  { key: 'self', label: '我的领用' },
                  { key: 'department', label: '部门领用' },
                  { key: 'dispatch', label: '发料队列' },
                ] as const
              ).map((m) => (
                <Button
                  key={m.key}
                  size="sm"
                  variant={requestMode === m.key ? 'default' : 'outline'}
                  onClick={() => {
                    setRequestMode(m.key);
                    setPageNum(1);
                  }}
                >
                  {m.label}
                </Button>
              ))}
            </div>
          </div>

          <DataTablePro
            className="min-h-0 flex-1"
            columns={requestColumns}
            data={requestsQuery.data?.items ?? []}
            rowKey={(row) => row.requestId}
            loading={requestsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={requestsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setActiveRequestId(row.requestId)}
            activeRowKey={activeRequestId}
            emptyTitle="暂无领用申请单"
            emptyDescription="发起办公耗材领用单，审批通过后进入发料队列出库"
          />
        </TabsContent>

        {/* Tab 2: 库存台账与盘点调整 */}
        <TabsContent value="inventory" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-1.5">
              <Button size="sm" variant="outline" onClick={() => openStockOp('inbound')}>
                <IconPackageImport className="size-3.5" stroke={1.75} />
                入库补货
              </Button>
              <Button size="sm" variant="outline" onClick={() => openStockOp('adjust')}>
                <IconAdjustments className="size-3.5" stroke={1.75} />
                盘盈 / 盘亏调整
              </Button>
              <Button size="sm" variant="outline" onClick={() => openStockOp('scrap')}>
                <IconAlertTriangle className="size-3.5" stroke={1.75} />
                报废出库
              </Button>
            </div>
            <span className="text-xs text-muted-foreground">每笔库存流水支持红字冲销更正</span>
          </div>

          <DataTablePro
            className="min-h-0 flex-1"
            columns={ledgerColumns}
            data={ledgersQuery.data?.items ?? []}
            rowKey={(row) => row.ledgerId}
            loading={ledgersQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={ledgersQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            emptyTitle="暂无库存台账流水"
            emptyDescription="入库、发料、盘点调整与报废操作均会沉淀完整流水记录"
          />
        </TabsContent>

        {/* Tab 3: 耗材主数据与统计报表 */}
        <TabsContent value="materials" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex shrink-0 flex-wrap items-center gap-1.5">
            {(
              [
                { key: 'master', label: '耗材主数据', icon: IconBox },
                { key: 'lowStock', label: `低库存预警 (${lowStockList.length})`, icon: IconAlertTriangle },
                { key: 'stockReport', label: '收发存报表', icon: IconChartBar },
                { key: 'usageReport', label: '领用消耗报表', icon: IconChartBar },
              ] as const
            ).map((sub) => {
              const IconComp = sub.icon;
              return (
                <Button
                  key={sub.key}
                  size="sm"
                  variant={materialSubView === sub.key ? 'default' : 'outline'}
                  onClick={() => {
                    setMaterialSubView(sub.key);
                    setPageNum(1);
                  }}
                >
                  <IconComp className="size-3.5" stroke={1.75} />
                  {sub.label}
                </Button>
              );
            })}
          </div>

          {materialSubView === 'master' ? (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={materialColumns}
              data={materialsQuery.data?.items ?? []}
              rowKey={(row) => row.consumableId}
              loading={materialsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={materialsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无耗材主数据"
            />
          ) : materialSubView === 'lowStock' ? (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={materialColumns}
              data={lowStockList}
              rowKey={(row) => row.consumableId}
              loading={lowStockQuery.isLoading}
              emptyTitle="当前无低库存预警"
              emptyDescription="所有启用的办公耗材库存均高于安全阈值"
            />
          ) : materialSubView === 'stockReport' ? (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={stockReportColumns}
              data={stockReportQuery.data?.items ?? []}
              rowKey={(row, idx) => `${row.consumableId || row.name || idx}-${idx}`}
              loading={stockReportQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={stockReportQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无收发存报表数据"
            />
          ) : (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={usageReportColumns}
              data={usageReportQuery.data?.items ?? []}
              rowKey={(row, idx) => `${row.deptName || ''}-${row.consumableId || idx}-${idx}`}
              loading={usageReportQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={usageReportQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无领用消耗报表数据"
            />
          )}
        </TabsContent>
      </Tabs>

      {/* 领用单详情抽屉 */}
      <DetailDrawer
        open={Boolean(activeRequestId)}
        onOpenChange={(open) => {
          if (!open) setActiveRequestId(null);
        }}
        approvalInstanceId={(activeRequestDetail as { instanceId?: string } | undefined)?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'consumable'] })}
        title={activeRequestDetail?.purpose || '领用单详情'}
        description={activeRequestDetail?.requestNo || (activeRequestId ? `领用单 #${activeRequestId}` : undefined)}
        headerExtra={
          activeRequestDetail ? (
            <Badge tone={toBadgeTone(getStatusMeta(activeRequestDetail.status, REQUEST_STATUS_META).tone)} dot>
              {getStatusMeta(activeRequestDetail.status, REQUEST_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          activeRequestDetail ? (
            <>
              {(upper(activeRequestDetail.status) === 'DRAFT' || upper(activeRequestDetail.status) === 'REJECTED') ? (
                <Button
                  size="sm"
                  onClick={() =>
                    actionMutation.mutate(
                      () =>
                        oaConsumableApi.submitRequest(
                          activeRequestDetail.requestId,
                          activeRequestDetail.version ?? 0,
                        ),
                      {
                        onSuccess: () => {
                          toast.success('已提交审批');
                          setActiveRequestId(null);
                        },
                      },
                    )
                  }
                >
                  提交审批
                </Button>
              ) : null}
              {(upper(activeRequestDetail.status) === 'APPROVED' ||
                upper(activeRequestDetail.status) === 'PARTIAL_ISSUED') ? (
                <Button
                  size="sm"
                  onClick={() => {
                    const reqId = activeRequestDetail.requestId;
                    setActiveRequestId(null);
                    setIssueRemark('');
                    setIssueAllowPartial(true);
                    setIssueTargetId(reqId);
                  }}
                >
                  去发料
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {requestDetailQuery.isLoading ? (
          <div className="py-6 text-center text-xs text-muted-foreground">正在加载领用明细…</div>
        ) : activeRequestDetail ? (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3 text-xs">
              <MetaBox label="申请人" value={activeRequestDetail.applicantName} />
              <MetaBox label="所属部门" value={activeRequestDetail.deptName} />
              <MetaBox label="申请日期" value={activeRequestDetail.applyDate} />
              <MetaBox label="期望领用日期" value={activeRequestDetail.expectDate} />
              <MetaBox label="预估总金额" value={formatMoney(activeRequestDetail.totalAmount)} />
              <MetaBox label="版本号" value={`v${activeRequestDetail.version ?? 0}`} />
            </div>

            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">
                耗材明细 ({activeRequestDetail.items?.length ?? 0})
              </div>
              {(activeRequestDetail.items ?? []).length === 0 ? (
                <div className="rounded border border-border bg-muted/30 p-3 text-xs text-muted-foreground">
                  暂无明细行
                </div>
              ) : (
                (activeRequestDetail.items ?? []).map((item) => (
                  <Card key={item.itemId}>
                    <CardContent className="flex items-center justify-between gap-3 p-3 text-xs">
                      <div className="min-w-0">
                        <div className="truncate font-medium text-foreground">
                          {item.consumableName || `耗材 #${item.consumableId}`}
                        </div>
                        <div className="text-muted-foreground">单位：{item.unit || '-'}</div>
                      </div>
                      <div className="flex shrink-0 items-center gap-2 tabular-nums">
                        <Badge tone="neutral">申请 {item.applyQuantity}</Badge>
                        {item.approvedQuantity !== undefined ? (
                          <Badge tone="info">核准 {item.approvedQuantity}</Badge>
                        ) : null}
                        <Badge tone="success">已发 {item.issuedQuantity ?? 0}</Badge>
                      </div>
                    </CardContent>
                  </Card>
                ))
              )}
            </div>
          </div>
        ) : null}
      </DetailDrawer>

      {/* 新建领用单弹窗 */}
      <Dialog open={requestDialogOpen} onOpenChange={setRequestDialogOpen}>
        <DialogContent className="w-[640px]">
          <DialogHeader>
            <DialogTitle>新建耗材领用申请</DialogTitle>
            <DialogDescription>填写领用用途与明细清单，保存后需提交审批并通过后发料</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 overflow-y-auto px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">领用事由 *</label>
                <Input
                  value={requestForm.purpose}
                  onChange={(e) => setRequestForm((prev) => ({ ...prev, purpose: e.target.value }))}
                  placeholder="例如：研发部日常打印纸与文具补充"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">申请日期</label>
                <Input
                  type="date"
                  value={requestForm.applyDate}
                  onChange={(e) => setRequestForm((prev) => ({ ...prev, applyDate: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">期望领用日期</label>
                <Input
                  type="date"
                  value={requestForm.expectDate}
                  onChange={(e) => setRequestForm((prev) => ({ ...prev, expectDate: e.target.value }))}
                />
              </div>
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-foreground">领用明细 *</span>
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() =>
                    setRequestItems((prev) => [
                      ...prev,
                      { key: `row-${Date.now()}-${prev.length}`, consumableId: '', applyQuantity: '1', remark: '' },
                    ])
                  }
                >
                  <IconPlus className="size-3.5" stroke={1.75} />
                  添加一行
                </Button>
              </div>
              {requestItems.map((row, index) => (
                <div
                  key={row.key}
                  className="grid grid-cols-12 items-center gap-2 rounded-[6px] border border-border bg-muted/30 p-2"
                >
                  <div className="col-span-5">
                    <Select
                      value={row.consumableId}
                      onValueChange={(v) =>
                        setRequestItems((prev) =>
                          prev.map((item, i) => (i === index ? { ...item, consumableId: String(v ?? '') } : item)),
                        )
                      }
                    >
                      <SelectTrigger>
                        <SelectValue placeholder="选择耗材" />
                      </SelectTrigger>
                      <SelectContent>
                        {materialOptions.map((m) => (
                          <SelectItem key={m.consumableId} value={String(m.consumableId)}>
                            {m.name} {m.model ? `(${m.model})` : ''} · 余{m.quantity ?? 0}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="col-span-2">
                    <Input
                      type="number"
                      min={1}
                      value={row.applyQuantity}
                      onChange={(e) =>
                        setRequestItems((prev) =>
                          prev.map((item, i) => (i === index ? { ...item, applyQuantity: e.target.value } : item)),
                        )
                      }
                      placeholder="数量"
                    />
                  </div>
                  <div className="col-span-4">
                    <Input
                      value={row.remark}
                      onChange={(e) =>
                        setRequestItems((prev) =>
                          prev.map((item, i) => (i === index ? { ...item, remark: e.target.value } : item)),
                        )
                      }
                      placeholder="行备注（选填）"
                    />
                  </div>
                  <div className="col-span-1 flex justify-end">
                    <Button
                      type="button"
                      size="icon-xs"
                      variant="ghost"
                      disabled={requestItems.length <= 1}
                      onClick={() => setRequestItems((prev) => prev.filter((_, i) => i !== index))}
                    >
                      <IconX className="size-3.5 text-muted-foreground" stroke={1.75} />
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRequestDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleCreateRequest} disabled={actionMutation.isPending}>
              保存领用单
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发料出库弹窗 */}
      <Dialog
        open={Boolean(issueTargetId)}
        onOpenChange={(open) => {
          if (!open) setIssueTargetId(null);
        }}
      >
        <DialogContent className="w-[580px]">
          <DialogHeader>
            <DialogTitle>领用发料确认</DialogTitle>
            <DialogDescription>
              {requestDetailQuery.data?.requestNo || `领用单 #${issueTargetId ?? ''}`} · 按实发数量扣减库存并生成台账
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 overflow-y-auto px-5 py-4">
            {requestDetailQuery.isLoading ? (
              <div className="py-4 text-center text-xs text-muted-foreground">正在加载可发明细…</div>
            ) : (
              (requestDetailQuery.data?.items ?? []).map((item) => (
                <div
                  key={item.itemId}
                  className="flex items-center justify-between gap-3 rounded-[6px] border border-border bg-muted/30 p-2.5 text-xs"
                >
                  <div className="min-w-0">
                    <div className="truncate font-medium text-foreground">
                      {item.consumableName || `耗材 #${item.consumableId}`}
                    </div>
                    <div className="text-muted-foreground">
                      核准 {item.approvedQuantity ?? item.applyQuantity} · 已发 {item.issuedQuantity ?? 0} {item.unit || ''}
                    </div>
                  </div>
                  <div className="flex shrink-0 items-center gap-2">
                    <span className="text-muted-foreground">本次实发</span>
                    <Input
                      type="number"
                      min={0}
                      className="w-24"
                      value={issueQuantities[item.itemId] ?? '0'}
                      onChange={(e) =>
                        setIssueQuantities((prev) => ({ ...prev, [item.itemId]: e.target.value }))
                      }
                    />
                  </div>
                </div>
              ))
            )}
            <div className="flex items-center justify-between rounded-[6px] border border-border bg-card px-3 py-2 text-xs">
              <span className="text-muted-foreground">允许部分发料（剩余数量保留在发料队列）</span>
              <Button
                type="button"
                size="xs"
                variant={issueAllowPartial ? 'default' : 'outline'}
                onClick={() => setIssueAllowPartial((prev) => !prev)}
              >
                {issueAllowPartial ? '已开启' : '已关闭'}
              </Button>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">发料备注</label>
              <Input
                value={issueRemark}
                onChange={(e) => setIssueRemark(e.target.value)}
                placeholder="例如：前台行政领料签收"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setIssueTargetId(null)}>
              取消
            </Button>
            <Button onClick={handleConfirmIssue} disabled={actionMutation.isPending}>
              确认发料
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 取消领用弹窗 */}
      <Dialog
        open={Boolean(cancelTarget)}
        onOpenChange={(open) => {
          if (!open) setCancelTarget(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>取消领用申请</DialogTitle>
            <DialogDescription>
              单号 {cancelTarget?.requestNo || `#${cancelTarget?.requestId ?? ''}`}
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-1 px-5 py-4">
            <label className="text-xs font-medium text-muted-foreground">取消原因 *</label>
            <Textarea
              value={cancelReason}
              onChange={(e) => setCancelReason(e.target.value)}
              placeholder="请填写取消领用的原因"
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCancelTarget(null)}>
              返回
            </Button>
            <Button
              variant="destructive"
              disabled={actionMutation.isPending}
              onClick={() => {
                if (!cancelTarget) return;
                if (!cancelReason.trim()) {
                  toast.warning('请填写取消原因');
                  return;
                }
                actionMutation.mutate(
                  () =>
                    oaConsumableApi.cancelRequest(
                      cancelTarget.requestId,
                      cancelTarget.version ?? 0,
                      cancelReason.trim(),
                    ),
                  {
                    onSuccess: () => {
                      toast.success('领用申请已取消');
                      setCancelTarget(null);
                    },
                  },
                );
              }}
            >
              确认取消
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 库存操作弹窗：入库 / 盘点调整 / 报废 */}
      <Dialog
        open={Boolean(stockOpKind)}
        onOpenChange={(open) => {
          if (!open) setStockOpKind(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {stockOpKind === 'inbound'
                ? '耗材采购入库'
                : stockOpKind === 'adjust'
                  ? '库存盘点调整'
                  : '耗材报废出库'}
            </DialogTitle>
            <DialogDescription>所有操作均携带幂等键并自动写入库存流水台账</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">选择耗材 *</label>
              <Select
                value={stockOpForm.consumableId}
                onValueChange={(v) => setStockOpForm((prev) => ({ ...prev, consumableId: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="请选择耗材" />
                </SelectTrigger>
                <SelectContent>
                  {materialOptions.map((m) => (
                    <SelectItem key={m.consumableId} value={String(m.consumableId)}>
                      {m.name} {m.model ? `(${m.model})` : ''} · 当前 {m.quantity ?? 0}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            {stockOpKind === 'adjust' ? (
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">调整方向</label>
                <Select
                  value={stockOpForm.direction}
                  onValueChange={(v) =>
                    setStockOpForm((prev) => ({
                      ...prev,
                      direction: String(v ?? 'IN') === 'OUT' ? 'OUT' : 'IN',
                    }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue placeholder="选择方向" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="IN">盘盈入账 (IN)</SelectItem>
                    <SelectItem value="OUT">盘亏核减 (OUT)</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            ) : null}

            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">数量 *</label>
              <Input
                type="number"
                min={1}
                value={stockOpForm.quantity}
                onChange={(e) => setStockOpForm((prev) => ({ ...prev, quantity: e.target.value }))}
              />
            </div>

            {stockOpKind === 'inbound' || (stockOpKind === 'adjust' && stockOpForm.direction === 'IN') ? (
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">单价 (元)</label>
                <Input
                  type="number"
                  step="0.01"
                  value={stockOpForm.unitPrice}
                  onChange={(e) => setStockOpForm((prev) => ({ ...prev, unitPrice: e.target.value }))}
                />
              </div>
            ) : null}

            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">原因 / 备注 *</label>
              <Textarea
                value={stockOpForm.remark}
                onChange={(e) => setStockOpForm((prev) => ({ ...prev, remark: e.target.value }))}
                placeholder="例如：月度盘点实盘校正 / 批次采购验收 / 过期损坏报废"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setStockOpKind(null)}>
              取消
            </Button>
            <Button onClick={handleConfirmStockOp} disabled={actionMutation.isPending}>
              确认入账
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 台账流水冲销弹窗 */}
      <Dialog
        open={Boolean(reverseTarget)}
        onOpenChange={(open) => {
          if (!open) setReverseTarget(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>库存流水红字冲销</DialogTitle>
            <DialogDescription>
              冲销流水 #{reverseTarget?.ledgerId} · {reverseTarget?.consumableName}（数量 {reverseTarget?.quantity}）
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-1 px-5 py-4">
            <label className="text-xs font-medium text-muted-foreground">冲销原因 *</label>
            <Textarea
              value={reverseRemark}
              onChange={(e) => setReverseRemark(e.target.value)}
              placeholder="请填写红字冲销原因，冲销后将生成反向更正流水"
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setReverseTarget(null)}>
              取消
            </Button>
            <Button
              variant="destructive"
              disabled={actionMutation.isPending}
              onClick={() => {
                if (!reverseTarget) return;
                if (!reverseRemark.trim()) {
                  toast.warning('请填写冲销原因');
                  return;
                }
                actionMutation.mutate(
                  () => oaConsumableApi.reverseLedger(reverseTarget.ledgerId, reverseRemark.trim()),
                  {
                    onSuccess: () => {
                      toast.success('库存流水已冲销');
                      setReverseTarget(null);
                    },
                  },
                );
              }}
            >
              确认冲销
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 耗材主数据 CRUD 弹窗 */}
      <Dialog open={materialDialogOpen} onOpenChange={setMaterialDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingMaterial ? '编辑耗材主数据' : '新增耗材主数据'}</DialogTitle>
            <DialogDescription>维护品名规格、计量单位及安全库存阈值</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">耗材名称 *</label>
              <Input
                value={materialForm.name}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, name: e.target.value }))}
                placeholder="例如：A4打印纸 70g"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规格型号</label>
              <Input
                value={materialForm.model}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, model: e.target.value }))}
                placeholder="例如：500张/包"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">计量单位</label>
              <Input
                value={materialForm.unit}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, unit: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">分类</label>
              <Select
                value={materialForm.categoryId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '__NONE__');
                  setMaterialForm((prev) => ({ ...prev, categoryId: val === '__NONE__' ? '' : val }));
                }}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择分类" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">未分类</SelectItem>
                  {(categoriesQuery.data ?? []).map((cat) => (
                    <SelectItem key={cat.categoryId} value={String(cat.categoryId)}>
                      {cat.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">品牌</label>
              <Input
                value={materialForm.brand}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, brand: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">存放库位</label>
              <Input
                value={materialForm.storageLocation}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, storageLocation: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">低库存预警线</label>
              <Input
                type="number"
                value={materialForm.lowStockThreshold}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, lowStockThreshold: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">目标库存</label>
              <Input
                type="number"
                value={materialForm.targetStock}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, targetStock: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">最大库存</label>
              <Input
                type="number"
                value={materialForm.maxStock}
                onChange={(e) => setMaterialForm((prev) => ({ ...prev, maxStock: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">状态</label>
              <Select
                value={materialForm.status}
                onValueChange={(v) => setMaterialForm((prev) => ({ ...prev, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ACTIVE">启用</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setMaterialDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveMaterial} disabled={actionMutation.isPending}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

function MetaBox({ label, value }: { label: string; value?: string | number | null }) {
  return (
    <div className="rounded-[6px] border border-border bg-muted/30 p-2.5">
      <div className="text-[11px] text-muted-foreground">{label}</div>
      <div className="mt-1 truncate text-xs font-medium text-foreground">
        {value !== null && value !== undefined && String(value).trim() !== '' ? String(value) : '-'}
      </div>
    </div>
  );
}
