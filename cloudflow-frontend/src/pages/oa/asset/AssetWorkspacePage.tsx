import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBuildingWarehouse,
  IconCalculator,
  IconCheck,
  IconChevronDown,
  IconChevronRight,
  IconClipboardCheck,
  IconEdit,
  IconFolder,
  IconFolderOpen,
  IconPlus,
  IconQrcode,
  IconRefresh,
  IconSearch,
  IconSend,
  IconTool,
  IconTransfer,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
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
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type StatusMeta } from '@/services/oa/common';
import {
  oaAssetApi,
  type AssetCategoryVO,
  type AssetDepreciationVO,
  type AssetMovementVO,
  type AssetRepairVO,
  type AssetStocktakeItemVO,
  type AssetStocktakeVO,
  type AssetVO,
} from '@/services/oa/asset';

const ASSET_STATUS_META: Record<string, StatusMeta> = {
  IDLE: { label: '闲置', tone: 'info' },
  IN_USE: { label: '使用中', tone: 'success' },
  BORROWED: { label: '借出中', tone: 'warning' },
  REPAIRING: { label: '维修中', tone: 'warning' },
  SCRAPPED: { label: '已报废', tone: 'danger' },
  DISPOSED: { label: '已处置', tone: 'neutral' },
  IN_PROGRESS: { label: '盘点中', tone: 'info' },
  MATCHED: { label: '盘平', tone: 'success' },
  SURPLUS: { label: '盘盈', tone: 'info' },
  LOSS: { label: '盘亏', tone: 'danger' },
  UNCHECKED: { label: '待盘点', tone: 'neutral' },
  POSTED: { label: '已过账', tone: 'success' },
};

const MOVEMENT_TYPE_LABELS: Record<string, string> = {
  ALLOCATE: '领用',
  TRANSFER: '调拨',
  RETURN: '退库',
  SCRAP: '报废',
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

function getCurrentMonth(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

function getTodayDate(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function flattenCategories(nodes: AssetCategoryVO[], depth = 0): Array<{ category: AssetCategoryVO; depth: number }> {
  const result: Array<{ category: AssetCategoryVO; depth: number }> = [];
  for (const node of nodes) {
    result.push({ category: node, depth });
    if (node.children && node.children.length > 0) {
      result.push(...flattenCategories(node.children, depth + 1));
    }
  }
  return result;
}

interface AssetFormState {
  assetId?: number;
  assetCode: string;
  name: string;
  categoryId: string;
  brand: string;
  model: string;
  serialNo: string;
  purchaseDate: string;
  purchasePrice: string;
  location: string;
  custodianName: string;
  deptName: string;
  status: string;
  remark: string;
  version?: number;
}

const EMPTY_ASSET_FORM: AssetFormState = {
  assetCode: '',
  name: '',
  categoryId: '',
  brand: '',
  model: '',
  serialNo: '',
  purchaseDate: getTodayDate(),
  purchasePrice: '',
  location: '',
  custodianName: '',
  deptName: '',
  status: 'IDLE',
  remark: '',
};

interface MovementFormState {
  assetId: string;
  movementType: string;
  targetUserName: string;
  reason: string;
}

interface RepairFormState {
  assetId: string;
  faultDescription: string;
  estimatedCost: string;
  vendorName: string;
}

interface StocktakeFormState {
  title: string;
  categoryId: string;
  planDate: string;
  remark: string;
}

interface ScanFormState {
  assetCode: string;
  resultStatus: string;
  actualLocation: string;
  remark: string;
}

export default function AssetWorkspacePage({ defaultTab = 'assets' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['assets', 'operations', 'depreciation', 'stocktake']);
  const [selectedCategoryId, setSelectedCategoryId] = React.useState<number | null>(null);
  const [expandedCatIds, setExpandedCatIds] = React.useState<Set<number>>(new Set());

  // Tab 1: Assets state
  const [assetKeyword, setAssetKeyword] = React.useState('');
  const [assetStatus, setAssetStatus] = React.useState('');
  const [assetPageNum, setAssetPageNum] = React.useState(1);
  const [assetPageSize, setAssetPageSize] = React.useState(20);
  const [drawerAssetId, setDrawerAssetId] = React.useState<number | null>(null);
  const [assetDrawerTab, setAssetDrawerTab] = React.useState('info');

  // Asset CRUD dialogs
  const [assetDialogOpen, setAssetDialogOpen] = React.useState(false);
  const [assetForm, setAssetForm] = React.useState<AssetFormState>(EMPTY_ASSET_FORM);
  const [deleteAssetTarget, setDeleteAssetTarget] = React.useState<AssetVO | null>(null);

  // Tab 2: Operations (Movements & Repairs)
  const [opsSection, setOpsSection] = React.useState<'movements' | 'repairs'>('movements');
  const [movementPageNum, setMovementPageNum] = React.useState(1);
  const [repairPageNum, setRepairPageNum] = React.useState(1);
  const [movementDialogOpen, setMovementDialogOpen] = React.useState(false);
  const [movementForm, setMovementForm] = React.useState<MovementFormState>({
    assetId: '',
    movementType: 'ALLOCATE',
    targetUserName: '',
    reason: '',
  });
  const [repairDialogOpen, setRepairDialogOpen] = React.useState(false);
  const [repairForm, setRepairForm] = React.useState<RepairFormState>({
    assetId: '',
    faultDescription: '',
    estimatedCost: '',
    vendorName: '',
  });

  // Tab 3: Depreciation
  const [periodMonth, setPeriodMonth] = React.useState(getCurrentMonth);
  const [depFilterMonth, setDepFilterMonth] = React.useState('');
  const [depPageNum, setDepPageNum] = React.useState(1);

  // Tab 4: Stocktake
  const [stocktakeStatus, setStocktakeStatus] = React.useState('');
  const [stocktakePageNum, setStocktakePageNum] = React.useState(1);
  const [stocktakeDialogOpen, setStocktakeDialogOpen] = React.useState(false);
  const [stocktakeForm, setStocktakeForm] = React.useState<StocktakeFormState>({
    title: '',
    categoryId: '',
    planDate: getTodayDate(),
    remark: '',
  });
  const [activeStocktakeId, setActiveStocktakeId] = React.useState<number | null>(null);
  const [scanForm, setScanForm] = React.useState<ScanFormState>({
    assetCode: '',
    resultStatus: 'MATCHED',
    actualLocation: '',
    remark: '',
  });

  // Queries
  const categoriesQuery = useQuery({
    queryKey: ['oa', 'asset', 'categories'],
    queryFn: () => oaAssetApi.listCategories(),
  });
  const categories = categoriesQuery.data ?? [];
  const flatCategories = React.useMemo(() => flattenCategories(categories), [categories]);
  const categoryNameMap = React.useMemo(() => {
    const map = new Map<number, string>();
    for (const item of flatCategories) {
      if (item?.category?.categoryId && item?.category?.categoryName) {
        map.set(item.category.categoryId, item.category.categoryName);
      }
    }
    return map;
  }, [flatCategories]);

  const assetsQuery = useQuery({
    queryKey: ['oa', 'asset', 'list', selectedCategoryId, assetKeyword, assetStatus, assetPageNum, assetPageSize],
    queryFn: () =>
      oaAssetApi.listAssets({
        categoryId: selectedCategoryId ?? undefined,
        name: assetKeyword.trim() || undefined,
        keyword: assetKeyword.trim() || undefined,
        status: assetStatus || undefined,
        pageNum: assetPageNum,
        pageSize: assetPageSize,
      }),
  });

  const assetDrawerQuery = useQuery({
    queryKey: ['oa', 'asset', 'drawer', drawerAssetId],
    queryFn: () => oaAssetApi.getAssetDrawer(drawerAssetId!),
    enabled: drawerAssetId !== null,
  });

  const movementsQuery = useQuery({
    queryKey: ['oa', 'asset', 'movements', movementPageNum],
    queryFn: () => oaAssetApi.listMovements({ pageNum: movementPageNum, pageSize: 20 }),
    enabled: activeTab === 'operations',
  });

  const repairsQuery = useQuery({
    queryKey: ['oa', 'asset', 'repairs', repairPageNum],
    queryFn: () => oaAssetApi.listRepairs({ pageNum: repairPageNum, pageSize: 20 }),
    enabled: activeTab === 'operations',
  });

  const depreciationsQuery = useQuery({
    queryKey: ['oa', 'asset', 'depreciations', depFilterMonth, depPageNum],
    queryFn: () =>
      oaAssetApi.listDepreciations({
        periodMonth: depFilterMonth || undefined,
        pageNum: depPageNum,
        pageSize: 20,
      }),
    enabled: activeTab === 'depreciation',
  });

  const stocktakesQuery = useQuery({
    queryKey: ['oa', 'asset', 'stocktakes', stocktakeStatus, stocktakePageNum],
    queryFn: () =>
      oaAssetApi.listStocktakes({
        status: stocktakeStatus || undefined,
        pageNum: stocktakePageNum,
        pageSize: 20,
      }),
    enabled: activeTab === 'stocktake',
  });

  const stocktakeDetailQuery = useQuery({
    queryKey: ['oa', 'asset', 'stocktake', activeStocktakeId],
    queryFn: () => oaAssetApi.getStocktakeDetail(activeStocktakeId!),
    enabled: activeStocktakeId !== null,
  });

  // Mutations
  const saveAssetMutation = useMutation({
    mutationFn: async (form: AssetFormState) => {
      const payload: Partial<AssetVO> = {
        assetId: form.assetId,
        assetCode: form.assetCode.trim() || undefined,
        name: form.name.trim(),
        categoryId: form.categoryId ? Number(form.categoryId) : undefined,
        brand: form.brand.trim() || undefined,
        model: form.model.trim() || undefined,
        serialNo: form.serialNo.trim() || undefined,
        purchaseDate: form.purchaseDate || undefined,
        purchasePrice: form.purchasePrice ? Number(form.purchasePrice) : undefined,
        location: form.location.trim() || undefined,
        custodianName: form.custodianName.trim() || undefined,
        deptName: form.deptName.trim() || undefined,
        status: form.status || 'IDLE',
        remark: form.remark.trim() || undefined,
        version: form.version,
      };
      if (form.assetId) {
        return oaAssetApi.updateAsset(payload);
      }
      return oaAssetApi.createAsset(payload);
    },
    onSuccess: () => {
      toast.success(assetForm.assetId ? '资产信息已更新' : '资产创建成功');
      setAssetDialogOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'list'] });
      if (drawerAssetId) {
        queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'drawer', drawerAssetId] });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存资产失败')),
  });

  const deleteAssetMutation = useMutation({
    mutationFn: (id: number) => oaAssetApi.deleteAssets([id]),
    onSuccess: () => {
      toast.success('资产已删除');
      if (deleteAssetTarget && drawerAssetId === deleteAssetTarget.assetId) {
        setDrawerAssetId(null);
      }
      setDeleteAssetTarget(null);
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除资产失败')),
  });

  const createMovementMutation = useMutation({
    mutationFn: () =>
      oaAssetApi.createMovement({
        assetId: Number(movementForm.assetId),
        movementType: movementForm.movementType,
        targetUserName: movementForm.targetUserName.trim() || undefined,
        reason: movementForm.reason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('异动申请已创建');
      setMovementDialogOpen(false);
      setMovementForm({ assetId: '', movementType: 'ALLOCATE', targetUserName: '', reason: '' });
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'movements'] });
      if (drawerAssetId) {
        queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'drawer', drawerAssetId] });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建异动申请失败')),
  });

  const submitMovementMutation = useMutation({
    mutationFn: (id: number) => oaAssetApi.submitMovement(id),
    onSuccess: () => {
      toast.success('异动单已提交审批');
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'movements'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交异动单失败')),
  });

  const createRepairMutation = useMutation({
    mutationFn: () =>
      oaAssetApi.createRepair({
        assetId: Number(repairForm.assetId),
        faultDescription: repairForm.faultDescription.trim(),
        estimatedCost: repairForm.estimatedCost ? Number(repairForm.estimatedCost) : undefined,
        vendorName: repairForm.vendorName.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('维保申请已创建');
      setRepairDialogOpen(false);
      setRepairForm({ assetId: '', faultDescription: '', estimatedCost: '', vendorName: '' });
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'repairs'] });
      if (drawerAssetId) {
        queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'drawer', drawerAssetId] });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建维保申请失败')),
  });

  const submitRepairMutation = useMutation({
    mutationFn: (id: number) => oaAssetApi.submitRepair(id),
    onSuccess: () => {
      toast.success('维保单已提交审批');
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'repairs'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交维保单失败')),
  });

  const runDepreciationMutation = useMutation({
    mutationFn: (month: string) => oaAssetApi.runDepreciation(month),
    onSuccess: () => {
      toast.success(`${periodMonth} 月度折旧过账完成`);
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'depreciations'] });
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '执行月度折旧失败')),
  });

  const createStocktakeMutation = useMutation({
    mutationFn: () =>
      oaAssetApi.createStocktake({
        title: stocktakeForm.title.trim(),
        categoryId: stocktakeForm.categoryId ? Number(stocktakeForm.categoryId) : undefined,
        planDate: stocktakeForm.planDate || undefined,
        remark: stocktakeForm.remark.trim() || undefined,
      }),
    onSuccess: (created) => {
      toast.success('盘点计划已创建');
      setStocktakeDialogOpen(false);
      setStocktakeForm({ title: '', categoryId: '', planDate: getTodayDate(), remark: '' });
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'stocktakes'] });
      if (created?.stocktakeId) {
        setActiveStocktakeId(created.stocktakeId);
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建盘点计划失败')),
  });

  const scanStocktakeMutation = useMutation({
    mutationFn: (payload: {
      stocktakeId: number;
      assetCode?: string;
      assetId?: number;
      resultStatus: string;
      actualLocation?: string;
      remark?: string;
    }) =>
      oaAssetApi.scanStocktakeItem(payload.stocktakeId, {
        assetCode: payload.assetCode,
        assetId: payload.assetId,
        resultStatus: payload.resultStatus,
        actualLocation: payload.actualLocation,
        remark: payload.remark,
      }),
    onSuccess: () => {
      toast.success('盘点结果已登记');
      setScanForm((prev) => ({ ...prev, assetCode: '', remark: '' }));
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'stocktake', activeStocktakeId] });
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'stocktakes'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记盘点结果失败')),
  });

  const completeStocktakeMutation = useMutation({
    mutationFn: (id: number) => oaAssetApi.completeStocktake(id),
    onSuccess: () => {
      toast.success('资产盘点已完成');
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'stocktake', activeStocktakeId] });
      queryClient.invalidateQueries({ queryKey: ['oa', 'asset', 'stocktakes'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '完成盘点失败')),
  });

  // Handlers
  const openCreateAsset = () => {
    setAssetForm({
      ...EMPTY_ASSET_FORM,
      categoryId: selectedCategoryId ? String(selectedCategoryId) : '',
    });
    setAssetDialogOpen(true);
  };

  const openEditAsset = (asset: AssetVO) => {
    setAssetForm({
      assetId: asset.assetId,
      assetCode: asset.assetCode ?? '',
      name: asset.name ?? '',
      categoryId: asset.categoryId ? String(asset.categoryId) : '',
      brand: asset.brand ?? '',
      model: asset.model ?? '',
      serialNo: asset.serialNo ?? '',
      purchaseDate: asset.purchaseDate ?? '',
      purchasePrice: asset.purchasePrice !== undefined && asset.purchasePrice !== null ? String(asset.purchasePrice) : '',
      location: asset.location ?? '',
      custodianName: asset.custodianName ?? '',
      deptName: asset.deptName ?? '',
      status: asset.status ?? 'IDLE',
      remark: asset.remark ?? '',
      version: asset.version,
    });
    setAssetDialogOpen(true);
  };

  const toggleExpandCategory = (catId: number) => {
    setExpandedCatIds((prev) => {
      const next = new Set(prev);
      if (next.has(catId)) next.delete(catId);
      else next.add(catId);
      return next;
    });
  };

  const renderCategoryTree = (nodes: AssetCategoryVO[], depth = 0): React.ReactNode => {
    return nodes.map((cat) => {
      const hasChildren = Boolean(cat.children && cat.children.length > 0);
      const isExpanded = expandedCatIds.has(cat.categoryId);
      const isSelected = selectedCategoryId === cat.categoryId;
      return (
        <div key={cat.categoryId}>
          <div
            className={cn(
              'flex cursor-pointer items-center gap-1.5 rounded-[6px] px-2 py-1.5 text-[13px] transition-colors',
              isSelected
                ? 'bg-primary/10 font-medium text-primary'
                : 'text-foreground hover:bg-muted/60',
            )}
            style={{ paddingLeft: `${8 + depth * 14}px` }}
            onClick={() => {
              setSelectedCategoryId(cat.categoryId);
              setAssetPageNum(1);
            }}
          >
            {hasChildren ? (
              <button
                type="button"
                className="inline-flex size-4 shrink-0 items-center justify-center rounded text-muted-foreground hover:bg-muted"
                onClick={(e) => {
                  e.stopPropagation();
                  toggleExpandCategory(cat.categoryId);
                }}
              >
                {isExpanded ? (
                  <IconChevronDown className="size-3.5" stroke={1.75} />
                ) : (
                  <IconChevronRight className="size-3.5" stroke={1.75} />
                )}
              </button>
            ) : (
              <span className="size-4 shrink-0" />
            )}
            {isSelected ? (
              <IconFolderOpen className="size-3.5 shrink-0 text-primary" stroke={1.75} />
            ) : (
              <IconFolder className="size-3.5 shrink-0 text-muted-foreground" stroke={1.75} />
            )}
            <span className="min-w-0 flex-1 truncate">{cat.categoryName}</span>
          </div>
          {hasChildren && isExpanded ? renderCategoryTree(cat.children!, depth + 1) : null}
        </div>
      );
    });
  };

  // Columns
  const assetColumns: DataTableColumn<AssetVO>[] = [
    {
      key: 'name',
      title: '资产名称 / 编码',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.name}</div>
          <div className="truncate text-[11px] text-muted-foreground">
            {row.assetCode || `#${row.assetId}`}
            {row.serialNo ? ` · SN:${row.serialNo}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'category',
      title: '资产分类',
      width: 130,
      render: (row) => (
        <span className="text-foreground">
          {row.categoryName || (row.categoryId ? categoryNameMap.get(row.categoryId) : undefined) || '-'}
        </span>
      ),
    },
    {
      key: 'spec',
      title: '品牌 / 型号',
      width: 150,
      render: (row) => (
        <div className="truncate text-muted-foreground">
          {[row.brand, row.model].filter(Boolean).join(' / ') || '-'}
        </div>
      ),
    },
    {
      key: 'location',
      title: '位置 / 保管人',
      width: 150,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.location || '-'}</div>
          <div className="truncate text-[11px] text-muted-foreground">
            {row.custodianName || '未分配'}
            {row.deptName ? ` · ${row.deptName}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'value',
      title: '原值 / 净值',
      align: 'right',
      width: 140,
      render: (row) => (
        <div className="tabular-nums">
          <div className="font-medium text-foreground">{formatMoney(row.purchasePrice)}</div>
          <div className="text-[11px] text-muted-foreground">
            净值 {formatMoney(row.netValue ?? row.purchasePrice)}
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, ASSET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <div
          className="flex items-center justify-end gap-1"
          onClick={(e) => e.stopPropagation()}
        >
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            onClick={() => openEditAsset(row)}
            title="编辑资产"
          >
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            className="text-destructive hover:text-destructive"
            onClick={() => setDeleteAssetTarget(row)}
            title="删除资产"
          >
            <IconTrash className="size-3.5" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const movementColumns: DataTableColumn<AssetMovementVO>[] = [
    {
      key: 'movementNo',
      title: '异动单号',
      width: 150,
      render: (row) => (
        <span className="font-medium tabular-nums text-foreground">
          {row.movementNo || `MV-${row.movementId ?? row.id}`}
        </span>
      ),
    },
    {
      key: 'assetName',
      title: '资产名称',
      render: (row) => <span className="text-foreground">{row.assetName || `#${row.assetId}`}</span>,
    },
    {
      key: 'movementType',
      title: '异动类型',
      width: 100,
      render: (row) => (
        <Badge tone="info">{MOVEMENT_TYPE_LABELS[row.movementType || ''] ?? row.movementType ?? '-'}</Badge>
      ),
    },
    {
      key: 'users',
      title: '申请人 / 接收人',
      width: 160,
      render: (row) => (
        <span className="text-muted-foreground">
          {row.applicantName || '-'} → {row.targetUserName || '-'}
        </span>
      ),
    },
    {
      key: 'reason',
      title: '原因说明',
      render: (row) => <span className="truncate text-muted-foreground">{row.reason || '-'}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status, ASSET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 100,
      align: 'right',
      render: (row) => {
        const id = row.movementId ?? row.id;
        const canSubmit = !row.status || row.status.toUpperCase() === 'DRAFT';
        return canSubmit && id ? (
          <Button
            type="button"
            variant="outline"
            size="xs"
            disabled={submitMovementMutation.isPending}
            onClick={() => submitMovementMutation.mutate(id)}
          >
            <IconSend className="size-3" stroke={1.75} />
            提交
          </Button>
        ) : (
          <span className="text-xs text-muted-foreground">-</span>
        );
      },
    },
  ];

  const repairColumns: DataTableColumn<AssetRepairVO>[] = [
    {
      key: 'repairNo',
      title: '维保单号',
      width: 150,
      render: (row) => (
        <span className="font-medium tabular-nums text-foreground">
          {row.repairNo || `RP-${row.repairId ?? row.id}`}
        </span>
      ),
    },
    {
      key: 'assetName',
      title: '资产名称',
      render: (row) => <span className="text-foreground">{row.assetName || `#${row.assetId}`}</span>,
    },
    {
      key: 'fault',
      title: '故障描述',
      render: (row) => <span className="truncate text-muted-foreground">{row.faultDescription || '-'}</span>,
    },
    {
      key: 'vendor',
      title: '服务商',
      width: 130,
      render: (row) => <span className="text-foreground">{row.vendorName || '-'}</span>,
    },
    {
      key: 'cost',
      title: '预估 / 实际费用',
      width: 150,
      align: 'right',
      render: (row) => (
        <div className="tabular-nums">
          <div className="text-foreground">{formatMoney(row.estimatedCost)}</div>
          {row.actualCost !== undefined && row.actualCost !== null ? (
            <div className="text-[11px] text-muted-foreground">实际 {formatMoney(row.actualCost)}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status, ASSET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 100,
      align: 'right',
      render: (row) => {
        const id = row.repairId ?? row.id;
        const canSubmit = !row.status || row.status.toUpperCase() === 'DRAFT';
        return canSubmit && id ? (
          <Button
            type="button"
            variant="outline"
            size="xs"
            disabled={submitRepairMutation.isPending}
            onClick={() => submitRepairMutation.mutate(id)}
          >
            <IconSend className="size-3" stroke={1.75} />
            提交
          </Button>
        ) : (
          <span className="text-xs text-muted-foreground">-</span>
        );
      },
    },
  ];

  const depreciationColumns: DataTableColumn<AssetDepreciationVO>[] = [
    {
      key: 'periodMonth',
      title: '折旧期次',
      width: 110,
      render: (row) => <Badge tone="neutral">{row.periodMonth || '-'}</Badge>,
    },
    {
      key: 'assetName',
      title: '资产名称',
      render: (row) => <span className="font-medium text-foreground">{row.assetName || `#${row.assetId}`}</span>,
    },
    {
      key: 'depreciationAmount',
      title: '本期折旧额',
      align: 'right',
      width: 130,
      render: (row) => <span className="font-medium tabular-nums text-foreground">{formatMoney(row.depreciationAmount)}</span>,
    },
    {
      key: 'accumulatedAmount',
      title: '累计折旧',
      align: 'right',
      width: 130,
      render: (row) => <span className="tabular-nums text-muted-foreground">{formatMoney(row.accumulatedAmount)}</span>,
    },
    {
      key: 'netValueAfter',
      title: '折旧后净值',
      align: 'right',
      width: 130,
      render: (row) => <span className="tabular-nums text-foreground">{formatMoney(row.netValueAfter)}</span>,
    },
    {
      key: 'status',
      title: '过账状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status || 'POSTED', ASSET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
  ];

  const stocktakeColumns: DataTableColumn<AssetStocktakeVO>[] = [
    {
      key: 'title',
      title: '盘点计划 / 单号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          <div className="truncate text-[11px] text-muted-foreground">
            {row.stocktakeNo || `ST-${row.stocktakeId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'planDate',
      title: '计划日期',
      width: 120,
      render: (row) => <span className="tabular-nums text-muted-foreground">{row.planDate || '-'}</span>,
    },
    {
      key: 'counts',
      title: '应盘 / 盘平 / 盘盈 / 盘亏',
      width: 220,
      render: (row) => (
        <div className="flex items-center gap-1.5 text-xs tabular-nums">
          <Badge tone="neutral">总 {row.totalCount ?? 0}</Badge>
          <Badge tone="success">平 {row.matchedCount ?? 0}</Badge>
          <Badge tone="info">盈 {row.surplusCount ?? 0}</Badge>
          <Badge tone="danger">亏 {row.lossCount ?? 0}</Badge>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, ASSET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <Button
          type="button"
          variant="outline"
          size="xs"
          onClick={(e) => {
            e.stopPropagation();
            setActiveStocktakeId(row.stocktakeId);
          }}
        >
          进入盘点
        </Button>
      ),
    },
  ];

  const stocktakeDetail = stocktakeDetailQuery.data;
  const stocktakeCompleted = (stocktakeDetail?.stocktake?.status || '').toUpperCase() === 'COMPLETED';

  const stocktakeItemColumns: DataTableColumn<AssetStocktakeItemVO>[] = [
    {
      key: 'asset',
      title: '资产名称 / 编码',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.assetName || `#${row.assetId}`}</div>
          <div className="truncate text-[11px] text-muted-foreground">{row.assetCode || '-'}</div>
        </div>
      ),
    },
    {
      key: 'expected',
      title: '账面位置 / 保管人',
      width: 150,
      render: (row) => (
        <div className="min-w-0 text-xs">
          <div className="truncate text-foreground">{row.expectedLocation || '-'}</div>
          <div className="truncate text-muted-foreground">{row.expectedCustodianName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'actualLocation',
      title: '实盘位置',
      width: 120,
      render: (row) => <span className="text-xs text-muted-foreground">{row.actualLocation || '-'}</span>,
    },
    {
      key: 'resultStatus',
      title: '盘点结果',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.resultStatus || 'UNCHECKED', ASSET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'mark',
      title: '快捷标记',
      width: 175,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          {(['MATCHED', 'SURPLUS', 'LOSS'] as const).map((code) => {
            const label = code === 'MATCHED' ? '盘平' : code === 'SURPLUS' ? '盘盈' : '盘亏';
            const isActive = (row.resultStatus || '').toUpperCase() === code;
            return (
              <Button
                key={code}
                type="button"
                variant={isActive ? 'default' : 'outline'}
                size="xs"
                disabled={stocktakeCompleted || scanStocktakeMutation.isPending}
                onClick={() => {
                  if (!activeStocktakeId) return;
                  scanStocktakeMutation.mutate({
                    stocktakeId: activeStocktakeId,
                    assetId: row.assetId,
                    assetCode: row.assetCode,
                    resultStatus: code,
                    actualLocation: row.actualLocation || row.expectedLocation,
                  });
                }}
              >
                {label}
              </Button>
            );
          })}
        </div>
      ),
    },
  ];

  const assetsList = assetsQuery.data?.items ?? [];
  const drawerData = assetDrawerQuery.data;
  const drawerAsset = drawerData?.asset;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="固定资产与盘点工作台"
        badge={
          <Badge tone="info" count={assetsQuery.data?.total ?? 0} max={9999} />
        }
        actions={
          <>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                queryClient.invalidateQueries({ queryKey: ['oa', 'asset'] });
              }}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                setActiveTab('stocktake');
                setStocktakeDialogOpen(true);
              }}
            >
              <IconClipboardCheck className="size-3.5" stroke={1.75} />
              发起盘点
            </Button>
            <Button type="button" size="sm" onClick={openCreateAsset}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建资产
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 overflow-hidden">
        {/* 左侧资产分类树 */}
        <aside className="flex w-[228px] shrink-0 flex-col border-r border-border bg-card">
          <div className="flex items-center justify-between border-b border-border px-3 py-2.5">
            <span className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
              <IconBuildingWarehouse className="size-3.5 text-primary" stroke={1.75} />
              资产分类
            </span>
            <Badge tone="neutral">{flatCategories.length}</Badge>
          </div>
          <div className="min-h-0 flex-1 space-y-0.5 overflow-y-auto p-2">
            <div
              className={cn(
                'flex cursor-pointer items-center gap-1.5 rounded-[6px] px-2 py-1.5 text-[13px] transition-colors',
                selectedCategoryId === null
                  ? 'bg-primary/10 font-medium text-primary'
                  : 'text-foreground hover:bg-muted/60',
              )}
              onClick={() => {
                setSelectedCategoryId(null);
                setAssetPageNum(1);
              }}
            >
              <IconFolderOpen className="size-3.5 shrink-0" stroke={1.75} />
              <span className="flex-1 truncate">全部资产</span>
            </div>
            {categories.length > 0 ? (
              renderCategoryTree(categories)
            ) : (
              <div className="px-2 py-6 text-center text-xs text-muted-foreground">
                {categoriesQuery.isLoading ? '加载分类中...' : '暂无分类数据'}
              </div>
            )}
          </div>
        </aside>

        {/* 右侧 4 Tabs */}
        <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
          <Tabs
            value={activeTab}
            onValueChange={(v) => setActiveTab(String(v))}
            className="flex min-h-0 flex-1 flex-col"
          >
            <TabsList>
              <TabsTrigger value="assets">
                <IconBuildingWarehouse className="size-3.5" stroke={1.75} />
                资产台账
              </TabsTrigger>
              <TabsTrigger value="operations">
                <IconTransfer className="size-3.5" stroke={1.75} />
                异动与维保
              </TabsTrigger>
              <TabsTrigger value="depreciation">
                <IconCalculator className="size-3.5" stroke={1.75} />
                折旧过账
              </TabsTrigger>
              <TabsTrigger value="stocktake">
                <IconClipboardCheck className="size-3.5" stroke={1.75} />
                资产盘点
              </TabsTrigger>
            </TabsList>

            {/* Tab 1: 资产台账 */}
            <TabsContent value="assets" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2">
                  <div className="relative w-60">
                    <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                    <Input
                      value={assetKeyword}
                      onChange={(e) => {
                        setAssetKeyword(e.target.value);
                        setAssetPageNum(1);
                      }}
                      placeholder="搜索资产名称 / 编码 / 序列号"
                      className="pl-8"
                    />
                  </div>
                  <div className="w-36">
                    <Select
                      value={assetStatus || '__ALL__'}
                      onValueChange={(v) => {
                        const next = String(v ?? '');
                        setAssetStatus(next === '__ALL__' ? '' : next);
                        setAssetPageNum(1);
                      }}
                    >
                      <SelectTrigger>
                        <SelectValue>
                          {assetStatus
                            ? getStatusMeta(assetStatus, ASSET_STATUS_META).label
                            : '全部状态'}
                        </SelectValue>
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="__ALL__">全部状态</SelectItem>
                        <SelectItem value="IDLE">闲置</SelectItem>
                        <SelectItem value="IN_USE">使用中</SelectItem>
                        <SelectItem value="BORROWED">借出中</SelectItem>
                        <SelectItem value="REPAIRING">维修中</SelectItem>
                        <SelectItem value="SCRAPPED">已报废</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                </div>
                <div className="text-xs text-muted-foreground">
                  点击资产行可查看全生命周期详情抽屉
                </div>
              </div>

              <DataTablePro
                className="min-h-0 flex-1"
                columns={assetColumns}
                data={assetsList}
                rowKey={(row) => row.assetId}
                loading={assetsQuery.isLoading}
                pageNum={assetPageNum}
                pageSize={assetPageSize}
                total={assetsQuery.data?.total ?? 0}
                onPageChange={setAssetPageNum}
                onPageSizeChange={(size) => {
                  setAssetPageSize(size);
                  setAssetPageNum(1);
                }}
                activeRowKey={drawerAssetId}
                onRowClick={(row) => {
                  setDrawerAssetId(row.assetId);
                  setAssetDrawerTab('info');
                }}
                emptyTitle="暂无固定资产"
                emptyDescription="切换左侧分类或点击右上角新建资产"
              />
            </TabsContent>

            {/* Tab 2: 异动与维保 */}
            <TabsContent value="operations" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="inline-flex items-center gap-1 rounded-[7px] border border-border bg-muted/30 p-0.5">
                  <Button
                    type="button"
                    size="xs"
                    variant={opsSection === 'movements' ? 'default' : 'ghost'}
                    onClick={() => setOpsSection('movements')}
                  >
                    <IconTransfer className="size-3.5" stroke={1.75} />
                    资产异动 ({movementsQuery.data?.total ?? 0})
                  </Button>
                  <Button
                    type="button"
                    size="xs"
                    variant={opsSection === 'repairs' ? 'default' : 'ghost'}
                    onClick={() => setOpsSection('repairs')}
                  >
                    <IconTool className="size-3.5" stroke={1.75} />
                    资产维保 ({repairsQuery.data?.total ?? 0})
                  </Button>
                </div>

                <div className="flex items-center gap-2">
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => setMovementDialogOpen(true)}
                  >
                    <IconPlus className="size-3.5" stroke={1.75} />
                    新建异动单
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    onClick={() => setRepairDialogOpen(true)}
                  >
                    <IconPlus className="size-3.5" stroke={1.75} />
                    新建维保单
                  </Button>
                </div>
              </div>

              {opsSection === 'movements' ? (
                <DataTablePro
                  className="min-h-0 flex-1"
                  columns={movementColumns}
                  data={movementsQuery.data?.items ?? []}
                  rowKey={(row, idx) => row.movementId ?? row.id ?? idx}
                  loading={movementsQuery.isLoading}
                  pageNum={movementPageNum}
                  pageSize={20}
                  total={movementsQuery.data?.total ?? 0}
                  onPageChange={setMovementPageNum}
                  emptyTitle="暂无异动记录"
                  emptyDescription="可点击右上角新建领用、调拨或退库异动单"
                />
              ) : (
                <DataTablePro
                  className="min-h-0 flex-1"
                  columns={repairColumns}
                  data={repairsQuery.data?.items ?? []}
                  rowKey={(row, idx) => row.repairId ?? row.id ?? idx}
                  loading={repairsQuery.isLoading}
                  pageNum={repairPageNum}
                  pageSize={20}
                  total={repairsQuery.data?.total ?? 0}
                  onPageChange={setRepairPageNum}
                  emptyTitle="暂无维保记录"
                  emptyDescription="可点击右上角发起资产报修与维保记录"
                />
              )}
            </TabsContent>

            {/* Tab 3: 折旧过账 */}
            <TabsContent value="depreciation" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-card p-3">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-xs font-medium text-muted-foreground">按期次筛选</span>
                  <Input
                    type="month"
                    value={depFilterMonth}
                    onChange={(e) => {
                      setDepFilterMonth(e.target.value);
                      setDepPageNum(1);
                    }}
                    className="w-40"
                  />
                  {depFilterMonth ? (
                    <Button
                      type="button"
                      variant="ghost"
                      size="xs"
                      onClick={() => setDepFilterMonth('')}
                    >
                      清空
                    </Button>
                  ) : null}
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-xs font-medium text-muted-foreground">计提期次</span>
                  <Input
                    type="month"
                    value={periodMonth}
                    onChange={(e) => setPeriodMonth(e.target.value)}
                    className="w-40"
                  />
                  <Button
                    type="button"
                    size="sm"
                    disabled={!periodMonth || runDepreciationMutation.isPending}
                    onClick={() => runDepreciationMutation.mutate(periodMonth)}
                  >
                    <IconCalculator className="size-3.5" stroke={1.75} />
                    {runDepreciationMutation.isPending ? '折旧过账中...' : '执行月度折旧'}
                  </Button>
                </div>
              </div>

              <DataTablePro
                className="min-h-0 flex-1"
                columns={depreciationColumns}
                data={depreciationsQuery.data?.items ?? []}
                rowKey={(row, idx) => row.recordId ?? row.id ?? idx}
                loading={depreciationsQuery.isLoading}
                pageNum={depPageNum}
                pageSize={20}
                total={depreciationsQuery.data?.total ?? 0}
                onPageChange={setDepPageNum}
                emptyTitle="暂无折旧过账记录"
                emptyDescription="选择计提期次并点击执行月度折旧"
              />
            </TabsContent>

            {/* Tab 4: 资产盘点 */}
            <TabsContent value="stocktake" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="w-40">
                  <Select
                    value={stocktakeStatus || '__ALL__'}
                    onValueChange={(v) => {
                      const next = String(v ?? '');
                      setStocktakeStatus(next === '__ALL__' ? '' : next);
                      setStocktakePageNum(1);
                    }}
                  >
                    <SelectTrigger>
                      <SelectValue>
                        {stocktakeStatus
                          ? getStatusMeta(stocktakeStatus, ASSET_STATUS_META).label
                          : '全部盘点状态'}
                      </SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="__ALL__">全部盘点状态</SelectItem>
                      <SelectItem value="DRAFT">草稿</SelectItem>
                      <SelectItem value="IN_PROGRESS">盘点中</SelectItem>
                      <SelectItem value="COMPLETED">已完成</SelectItem>
                    </SelectContent>
                  </Select>
                </div>

                <Button
                  type="button"
                  size="sm"
                  onClick={() => setStocktakeDialogOpen(true)}
                >
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建盘点计划
                </Button>
              </div>

              <DataTablePro
                className="min-h-0 flex-1"
                columns={stocktakeColumns}
                data={stocktakesQuery.data?.items ?? []}
                rowKey={(row) => row.stocktakeId}
                loading={stocktakesQuery.isLoading}
                pageNum={stocktakePageNum}
                pageSize={20}
                total={stocktakesQuery.data?.total ?? 0}
                onPageChange={setStocktakePageNum}
                activeRowKey={activeStocktakeId}
                onRowClick={(row) => setActiveStocktakeId(row.stocktakeId)}
                emptyTitle="暂无盘点计划"
                emptyDescription="点击新建盘点计划，按范围生成应盘资产清单"
              />
            </TabsContent>
          </Tabs>
        </div>
      </div>

      {/* 资产聚合详情抽屉 */}
      <DetailDrawer
        open={drawerAssetId !== null}
        onOpenChange={(open) => {
          if (!open) setDrawerAssetId(null);
        }}
        approvalInstanceId={(drawerAsset as { instanceId?: string } | undefined)?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'asset'] })}
        title={drawerAsset?.name || '资产详情'}
        description={
          drawerAsset
            ? `${drawerAsset.assetCode || `#${drawerAsset.assetId}`} · ${drawerAsset.categoryName || '未分类'}`
            : '正在加载资产全生命周期档案...'
        }
        size="lg"
        headerExtra={
          drawerAsset ? (
            <>
              <Badge tone={mapTone(getStatusMeta(drawerAsset.status, ASSET_STATUS_META).tone)} dot>
                {getStatusMeta(drawerAsset.status, ASSET_STATUS_META).label}
              </Badge>
              <Button type="button" size="xs" variant="outline" onClick={() => openEditAsset(drawerAsset)}>
                <IconEdit className="size-3.5" stroke={1.75} />
                编辑
              </Button>
            </>
          ) : null
        }
        footer={
          drawerAsset ? (
            <>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => {
                  setMovementForm((p) => ({ ...p, assetId: String(drawerAsset.assetId) }));
                  setMovementDialogOpen(true);
                }}
              >
                <IconTransfer className="size-3.5" stroke={1.75} />
                发起异动
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => {
                  setRepairForm((p) => ({ ...p, assetId: String(drawerAsset.assetId) }));
                  setRepairDialogOpen(true);
                }}
              >
                <IconTool className="size-3.5" stroke={1.75} />
                发起维保
              </Button>
            </>
          ) : null
        }
      >
        {assetDrawerQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载资产详情...</div>
        ) : drawerAsset ? (
          <div className="space-y-4">
            <div className="grid grid-cols-3 gap-2.5">
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">购置原值</div>
                  <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                    {formatMoney(drawerAsset.purchasePrice)}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">累计折旧</div>
                  <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                    {formatMoney(drawerAsset.accumulatedDepreciation)}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">账面净值</div>
                  <div className="mt-1 text-base font-semibold tabular-nums text-primary">
                    {formatMoney(drawerAsset.netValue ?? drawerAsset.purchasePrice)}
                  </div>
                </CardContent>
              </Card>
            </div>

            <Tabs value={assetDrawerTab} onValueChange={(v) => setAssetDrawerTab(String(v))}>
              <TabsList className="px-0">
                <TabsTrigger value="info">基本信息</TabsTrigger>
                <TabsTrigger value="movements">异动 ({drawerData?.movements?.length ?? 0})</TabsTrigger>
                <TabsTrigger value="repairs">维保 ({drawerData?.repairs?.length ?? 0})</TabsTrigger>
                <TabsTrigger value="depreciations">折旧 ({drawerData?.depreciations?.length ?? 0})</TabsTrigger>
              </TabsList>

              <TabsContent value="info" className="pt-3">
                <div className="grid grid-cols-2 gap-3 rounded-[8px] border border-border bg-muted/30 p-3.5 text-xs">
                  <div>
                    <span className="text-muted-foreground">品牌型号：</span>
                    <span className="font-medium text-foreground">
                      {[drawerAsset.brand, drawerAsset.model].filter(Boolean).join(' / ') || '-'}
                    </span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">序列号：</span>
                    <span className="font-medium text-foreground">{drawerAsset.serialNo || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">购置日期：</span>
                    <span className="font-medium tabular-nums text-foreground">{drawerAsset.purchaseDate || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">存放位置：</span>
                    <span className="font-medium text-foreground">{drawerAsset.location || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">保管人：</span>
                    <span className="font-medium text-foreground">{drawerAsset.custodianName || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">使用部门：</span>
                    <span className="font-medium text-foreground">{drawerAsset.deptName || '-'}</span>
                  </div>
                  <div className="col-span-2">
                    <span className="text-muted-foreground">备注：</span>
                    <span className="text-foreground">{drawerAsset.remark || '-'}</span>
                  </div>
                </div>
              </TabsContent>

              <TabsContent value="movements" className="pt-3">
                <DataTablePro
                  columns={movementColumns.slice(0, 6)}
                  data={drawerData?.movements ?? []}
                  rowKey={(row, idx) => row.movementId ?? row.id ?? idx}
                  emptyTitle="暂无异动记录"
                  emptyDescription="该资产尚无领用或调拨记录"
                />
              </TabsContent>

              <TabsContent value="repairs" className="pt-3">
                <DataTablePro
                  columns={repairColumns.slice(0, 6)}
                  data={drawerData?.repairs ?? []}
                  rowKey={(row, idx) => row.repairId ?? row.id ?? idx}
                  emptyTitle="暂无维保记录"
                  emptyDescription="该资产尚无维修保养记录"
                />
              </TabsContent>

              <TabsContent value="depreciations" className="pt-3">
                <DataTablePro
                  columns={depreciationColumns}
                  data={drawerData?.depreciations ?? []}
                  rowKey={(row, idx) => row.recordId ?? row.id ?? idx}
                  emptyTitle="暂无折旧明细"
                  emptyDescription="尚未生成折旧过账记录"
                />
              </TabsContent>
            </Tabs>
          </div>
        ) : (
          <div className="py-12 text-center text-xs text-muted-foreground">未获取到资产详情</div>
        )}
      </DetailDrawer>

      {/* 资产盘点工作台抽屉 */}
      <DetailDrawer
        open={activeStocktakeId !== null}
        onOpenChange={(open) => {
          if (!open) setActiveStocktakeId(null);
        }}
        title={stocktakeDetail?.stocktake?.title || '资产盘点工作台'}
        description={
          stocktakeDetail?.stocktake
            ? `${stocktakeDetail.stocktake.stocktakeNo || `ST-${stocktakeDetail.stocktake.stocktakeId}`} · 计划日期 ${stocktakeDetail.stocktake.planDate || '-'}`
            : '正在加载盘点明细...'
        }
        size="xl"
        headerExtra={
          stocktakeDetail?.stocktake ? (
            <Badge
              tone={mapTone(getStatusMeta(stocktakeDetail.stocktake.status, ASSET_STATUS_META).tone)}
              dot
            >
              {getStatusMeta(stocktakeDetail.stocktake.status, ASSET_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          stocktakeDetail?.stocktake ? (
            <>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setActiveStocktakeId(null)}
              >
                关闭
              </Button>
              <Button
                type="button"
                size="sm"
                disabled={stocktakeCompleted || completeStocktakeMutation.isPending}
                onClick={() => completeStocktakeMutation.mutate(stocktakeDetail.stocktake.stocktakeId)}
              >
                <IconCheck className="size-3.5" stroke={1.75} />
                {stocktakeCompleted
                  ? '盘点已完成'
                  : completeStocktakeMutation.isPending
                    ? '提交中...'
                    : '完成盘点并封账'}
              </Button>
            </>
          ) : null
        }
      >
        {stocktakeDetailQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载盘点清单...</div>
        ) : stocktakeDetail ? (
          <div className="space-y-4">
            {/* 盘点统计卡 */}
            <div className="grid grid-cols-4 gap-2.5">
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">应盘资产</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-foreground">
                    {stocktakeDetail.stocktake.totalCount ?? stocktakeDetail.items.length}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">盘平</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-foreground">
                    {stocktakeDetail.stocktake.matchedCount ?? 0}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">盘盈</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-primary">
                    {stocktakeDetail.stocktake.surplusCount ?? 0}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">盘亏</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-destructive">
                    {stocktakeDetail.stocktake.lossCount ?? 0}
                  </div>
                </CardContent>
              </Card>
            </div>

            {/* 扫码/编码快速登记区 */}
            {!stocktakeCompleted ? (
              <Card>
                <CardHeader className="py-2">
                  <CardTitle className="flex items-center gap-1.5 text-xs">
                    <IconQrcode className="size-3.5 text-primary" stroke={1.75} />
                    扫码 / 资产编码登记
                  </CardTitle>
                </CardHeader>
                <CardContent className="grid grid-cols-12 gap-2 p-3">
                  <div className="col-span-3">
                    <Input
                      value={scanForm.assetCode}
                      onChange={(e) => setScanForm((p) => ({ ...p, assetCode: e.target.value }))}
                      placeholder="输入或扫码资产编码"
                    />
                  </div>
                  <div className="col-span-2">
                    <Select
                      value={scanForm.resultStatus}
                      onValueChange={(v) => setScanForm((p) => ({ ...p, resultStatus: String(v ?? 'MATCHED') }))}
                    >
                      <SelectTrigger>
                        <SelectValue>
                          {getStatusMeta(scanForm.resultStatus, ASSET_STATUS_META).label}
                        </SelectValue>
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="MATCHED">盘平</SelectItem>
                        <SelectItem value="SURPLUS">盘盈</SelectItem>
                        <SelectItem value="LOSS">盘亏</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="col-span-3">
                    <Input
                      value={scanForm.actualLocation}
                      onChange={(e) => setScanForm((p) => ({ ...p, actualLocation: e.target.value }))}
                      placeholder="实盘位置（选填）"
                    />
                  </div>
                  <div className="col-span-2">
                    <Input
                      value={scanForm.remark}
                      onChange={(e) => setScanForm((p) => ({ ...p, remark: e.target.value }))}
                      placeholder="备注"
                    />
                  </div>
                  <div className="col-span-2 flex justify-end">
                    <Button
                      type="button"
                      size="sm"
                      className="w-full"
                      disabled={!scanForm.assetCode.trim() || scanStocktakeMutation.isPending}
                      onClick={() => {
                        if (!activeStocktakeId) return;
                        scanStocktakeMutation.mutate({
                          stocktakeId: activeStocktakeId,
                          assetCode: scanForm.assetCode.trim(),
                          resultStatus: scanForm.resultStatus,
                          actualLocation: scanForm.actualLocation.trim() || undefined,
                          remark: scanForm.remark.trim() || undefined,
                        });
                      }}
                    >
                      登记结果
                    </Button>
                  </div>
                </CardContent>
              </Card>
            ) : null}

            {/* 盘点明细表 */}
            <DataTablePro
              columns={stocktakeItemColumns}
              data={stocktakeDetail.items ?? []}
              rowKey={(row) => row.itemId}
              emptyTitle="暂无盘点明细"
              emptyDescription="当前盘点范围内未匹配到固定资产"
            />
          </div>
        ) : (
          <div className="py-12 text-center text-xs text-muted-foreground">未找到盘点计划详情</div>
        )}
      </DetailDrawer>

      {/* 新建 / 编辑资产 Dialog */}
      <Dialog open={assetDialogOpen} onOpenChange={setAssetDialogOpen}>
        <DialogContent className="w-[600px]">
          <DialogHeader>
            <DialogTitle>{assetForm.assetId ? '编辑固定资产' : '新建固定资产'}</DialogTitle>
            <DialogDescription>填写资产核心台账信息，保存后立即同步资产视图。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">资产名称 *</label>
              <Input
                value={assetForm.name}
                onChange={(e) => setAssetForm((p) => ({ ...p, name: e.target.value }))}
                placeholder="如：MacBook Pro 16"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">资产编码</label>
              <Input
                value={assetForm.assetCode}
                onChange={(e) => setAssetForm((p) => ({ ...p, assetCode: e.target.value }))}
                placeholder="留空可由系统自动生成"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">资产分类</label>
              <Select
                value={assetForm.categoryId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '');
                  setAssetForm((p) => ({ ...p, categoryId: val === '__NONE__' ? '' : val }));
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {flatCategories.find((item) => String(item.category.categoryId) === assetForm.categoryId)
                      ?.category.categoryName || '请选择分类'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">未分类</SelectItem>
                  {flatCategories.map(({ category, depth }) => (
                    <SelectItem key={category.categoryId} value={String(category.categoryId)}>
                      {'　'.repeat(depth)}
                      {category.categoryName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">资产状态</label>
              <Select
                value={assetForm.status}
                onValueChange={(v) => setAssetForm((p) => ({ ...p, status: String(v ?? 'IDLE') }))}
              >
                <SelectTrigger>
                  <SelectValue>{getStatusMeta(assetForm.status, ASSET_STATUS_META).label}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="IDLE">闲置</SelectItem>
                  <SelectItem value="IN_USE">使用中</SelectItem>
                  <SelectItem value="BORROWED">借出中</SelectItem>
                  <SelectItem value="REPAIRING">维修中</SelectItem>
                  <SelectItem value="SCRAPPED">已报废</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">品牌</label>
              <Input
                value={assetForm.brand}
                onChange={(e) => setAssetForm((p) => ({ ...p, brand: e.target.value }))}
                placeholder="如：Apple / Dell"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">型号</label>
              <Input
                value={assetForm.model}
                onChange={(e) => setAssetForm((p) => ({ ...p, model: e.target.value }))}
                placeholder="规格型号"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">序列号</label>
              <Input
                value={assetForm.serialNo}
                onChange={(e) => setAssetForm((p) => ({ ...p, serialNo: e.target.value }))}
                placeholder="SN 编码"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">购置日期</label>
              <Input
                type="date"
                value={assetForm.purchaseDate}
                onChange={(e) => setAssetForm((p) => ({ ...p, purchaseDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">购置原值（元）</label>
              <Input
                type="number"
                value={assetForm.purchasePrice}
                onChange={(e) => setAssetForm((p) => ({ ...p, purchasePrice: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">存放位置</label>
              <Input
                value={assetForm.location}
                onChange={(e) => setAssetForm((p) => ({ ...p, location: e.target.value }))}
                placeholder="如：总部 3F 研发区"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">保管人</label>
              <Input
                value={assetForm.custodianName}
                onChange={(e) => setAssetForm((p) => ({ ...p, custodianName: e.target.value }))}
                placeholder="保管人姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">所属部门</label>
              <Input
                value={assetForm.deptName}
                onChange={(e) => setAssetForm((p) => ({ ...p, deptName: e.target.value }))}
                placeholder="部门名称"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">备注</label>
              <Textarea
                value={assetForm.remark}
                onChange={(e) => setAssetForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="补充配置说明或验收备注"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setAssetDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!assetForm.name.trim() || saveAssetMutation.isPending}
              onClick={() => saveAssetMutation.mutate(assetForm)}
            >
              {saveAssetMutation.isPending ? '保存中...' : '保存'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除确认 Dialog */}
      <Dialog
        open={deleteAssetTarget !== null}
        onOpenChange={(open) => {
          if (!open) setDeleteAssetTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>确认删除固定资产</DialogTitle>
            <DialogDescription>
              即将删除「{deleteAssetTarget?.name}」，删除后不可恢复。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setDeleteAssetTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={deleteAssetMutation.isPending}
              onClick={() => {
                if (deleteAssetTarget) deleteAssetMutation.mutate(deleteAssetTarget.assetId);
              }}
            >
              {deleteAssetMutation.isPending ? '删除中...' : '确认删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建异动单 Dialog */}
      <Dialog open={movementDialogOpen} onOpenChange={setMovementDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>新建资产异动单</DialogTitle>
            <DialogDescription>发起固定资产领用、调拨、退库或报废流程。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">目标资产 *</label>
              <Select
                value={movementForm.assetId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '');
                  setMovementForm((p) => ({ ...p, assetId: val === '__NONE__' ? '' : val }));
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {assetsList.find((a) => String(a.assetId) === movementForm.assetId)?.name || '请选择资产'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">请选择资产</SelectItem>
                  {assetsList.map((a) => (
                    <SelectItem key={a.assetId} value={String(a.assetId)}>
                      {a.name} ({a.assetCode || `#${a.assetId}`})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">异动类型</label>
              <Select
                value={movementForm.movementType}
                onValueChange={(v) => setMovementForm((p) => ({ ...p, movementType: String(v ?? 'ALLOCATE') }))}
              >
                <SelectTrigger>
                  <SelectValue>{MOVEMENT_TYPE_LABELS[movementForm.movementType] ?? movementForm.movementType}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALLOCATE">领用</SelectItem>
                  <SelectItem value="TRANSFER">调拨</SelectItem>
                  <SelectItem value="RETURN">退库</SelectItem>
                  <SelectItem value="SCRAP">报废</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">接收人</label>
              <Input
                value={movementForm.targetUserName}
                onChange={(e) => setMovementForm((p) => ({ ...p, targetUserName: e.target.value }))}
                placeholder="目标使用人/保管人姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">异动原因</label>
              <Textarea
                value={movementForm.reason}
                onChange={(e) => setMovementForm((p) => ({ ...p, reason: e.target.value }))}
                placeholder="填写业务调拨或领用说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setMovementDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!movementForm.assetId || createMovementMutation.isPending}
              onClick={() => createMovementMutation.mutate()}
            >
              {createMovementMutation.isPending ? '提交中...' : '创建异动单'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建维保单 Dialog */}
      <Dialog open={repairDialogOpen} onOpenChange={setRepairDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>新建资产维保单</DialogTitle>
            <DialogDescription>登记故障现象及预计维修成本。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">报修资产 *</label>
              <Select
                value={repairForm.assetId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '');
                  setRepairForm((p) => ({ ...p, assetId: val === '__NONE__' ? '' : val }));
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {assetsList.find((a) => String(a.assetId) === repairForm.assetId)?.name || '请选择资产'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">请选择资产</SelectItem>
                  {assetsList.map((a) => (
                    <SelectItem key={a.assetId} value={String(a.assetId)}>
                      {a.name} ({a.assetCode || `#${a.assetId}`})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">故障描述 *</label>
              <Textarea
                value={repairForm.faultDescription}
                onChange={(e) => setRepairForm((p) => ({ ...p, faultDescription: e.target.value }))}
                placeholder="请详细描述故障表现"
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="font-medium text-foreground">预估费用（元）</label>
                <Input
                  type="number"
                  value={repairForm.estimatedCost}
                  onChange={(e) => setRepairForm((p) => ({ ...p, estimatedCost: e.target.value }))}
                  placeholder="0.00"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">维修服务商</label>
                <Input
                  value={repairForm.vendorName}
                  onChange={(e) => setRepairForm((p) => ({ ...p, vendorName: e.target.value }))}
                  placeholder="选填"
                />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setRepairDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!repairForm.assetId || !repairForm.faultDescription.trim() || createRepairMutation.isPending}
              onClick={() => createRepairMutation.mutate()}
            >
              {createRepairMutation.isPending ? '保存中...' : '创建维保单'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建盘点计划 Dialog */}
      <Dialog open={stocktakeDialogOpen} onOpenChange={setStocktakeDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>新建固定资产盘点计划</DialogTitle>
            <DialogDescription>创建盘点任务后系统将按范围快照生成应盘资产明细。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">盘点计划名称 *</label>
              <Input
                value={stocktakeForm.title}
                onChange={(e) => setStocktakeForm((p) => ({ ...p, title: e.target.value }))}
                placeholder="如：2026年Q4办公设备盘点"
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="font-medium text-foreground">盘点分类范围</label>
                <Select
                  value={stocktakeForm.categoryId || '__ALL__'}
                  onValueChange={(v) => {
                    const val = String(v ?? '');
                    setStocktakeForm((p) => ({ ...p, categoryId: val === '__ALL__' ? '' : val }));
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {flatCategories.find((c) => String(c.category.categoryId) === stocktakeForm.categoryId)
                        ?.category.categoryName || '全部分类'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部分类</SelectItem>
                    {flatCategories.map(({ category, depth }) => (
                      <SelectItem key={category.categoryId} value={String(category.categoryId)}>
                        {'　'.repeat(depth)}
                        {category.categoryName}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">计划日期</label>
                <Input
                  type="date"
                  value={stocktakeForm.planDate}
                  onChange={(e) => setStocktakeForm((p) => ({ ...p, planDate: e.target.value }))}
                />
              </div>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">备注说明</label>
              <Textarea
                value={stocktakeForm.remark}
                onChange={(e) => setStocktakeForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写盘点要求或负责区域"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setStocktakeDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!stocktakeForm.title.trim() || createStocktakeMutation.isPending}
              onClick={() => createStocktakeMutation.mutate()}
            >
              {createStocktakeMutation.isPending ? '创建中...' : '创建并开始盘点'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
