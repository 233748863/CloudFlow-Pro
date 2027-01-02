import * as React from 'react';
import { useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAdjustmentsHorizontal,
  IconAlertTriangle,
  IconBuilding,
  IconChevronRight,
  IconClock,
  IconCoin,
  IconEye,
  IconEyeOff,
  IconFileInvoice,
  IconMail,
  IconMapPin,
  IconPhone,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSettings,
  IconShieldCheck,
  IconStar,
  IconTrendingUp,
  IconUser,
  IconUsers,
} from '@tabler/icons-react';
import {
  claimCrmCustomerFromPool,
  createCrmCustomer,
  deleteCrmContacts,
  deleteCrmCustomers,
  getCrmCustomerDrawer,
  getCrmCustomersPage,
  revealCrmContactSensitive,
  revealCrmCustomerSensitive,
  type CrmContactSavePayload,
  type CrmContactSensitiveData,
  type CrmCustomerCreatePayload,
  type CrmCustomerListItem,
  type CrmCustomerSensitiveData,
  type CustomerFilterView,
} from '@/services/crm/customers';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  CrmContactFormDialog,
  CrmCreditSubmitDialog,
  CrmCustomerEditDialog,
  CrmCustomerPoolActionDialog,
  CrmCustomerPoolLogsSheet,
  CrmTerritoryDialog,
} from './_components/CrmCustomerActionDialogs';
import {
  batchGetCrmRecordCustomFieldValues,
  filterCrmRecordsByCustomFields,
  getCrmWorkspaceMetadata,
  type CrmCustomFieldDefVO,
  type CrmSavedViewVO,
  type CustomFieldValueItem,
  type ViewFilterDsl,
} from '@/services/crm/metadataViews';
import { CustomFieldsManagerDrawer } from './_components/CustomFieldsManagerDrawer';
import {
  SavedViewsToolbar,
  type GroupByOption,
  type WorkspaceDisplayMode,
} from './_components/SavedViewsToolbar';
import { CustomFieldsFormSection } from './_components/CustomFieldsFormSection';
import { CrmDynamicKanbanView } from './_components/CrmDynamicKanbanView';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import {
  COMMON_STATUS_LABELS,
  CRM_ACTIVITY_TYPE_LABELS,
  CRM_CREDIT_STATUS_LABELS,
  CRM_CUSTOMER_LEVEL_LABELS,
  CRM_CUSTOMER_TYPE_LABELS,
  CRM_MARKET_SEGMENT_LABELS,
  CRM_SOURCE_LABELS,
  CRM_STAGE_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { FilterChips, type FilterChipOption } from '@/components/ui/filter-chips';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { ClientContext, type ClientContextItem } from '@/components/ui/client-context';
import { Pagination } from '@/components/ui/pagination';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Skeleton } from '@/components/ui/skeleton';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { toast } from '@/components/ui/toast';

function formatMoney(raw?: string | number | null): string {
  const num = Number(raw ?? 0);
  if (!Number.isFinite(num) || num === 0) return '¥0';
  if (Math.abs(num) >= 10000) {
    return `¥${(num / 10000).toFixed(2)}万`;
  }
  return `¥${num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`;
}

function healthTone(level?: string): { label: string; tone: BadgeTone } {
  const u = (level || '').toUpperCase();
  if (u === 'HEALTHY' || u === 'GREEN' || u === 'GOOD') return { label: '健康', tone: 'success' };
  if (u === 'WARNING' || u === 'YELLOW' || u === 'ATTENTION') return { label: '关注', tone: 'warning' };
  if (u === 'RISK' || u === 'HIGH_RISK' || u === 'RED' || u === 'DANGER') return { label: '风险', tone: 'danger' };
  return { label: level || '未评估', tone: 'neutral' };
}

function levelTone(level?: string): BadgeTone {
  const u = (level || '').toUpperCase();
  if (u === 'A' || u === 'S' || u === 'VIP' || u === 'KA') return 'purple';
  if (u === 'B') return 'info';
  return 'neutral';
}

function creditTone(status?: string): { label: string; tone: BadgeTone } {
  const u = (status || '').toUpperCase();
  if (!u) return { label: '未授信', tone: 'neutral' };
  if (u === 'ACTIVE' || u === 'NORMAL' || u === 'APPROVED' || u === 'ENABLED') {
    return { label: '正常', tone: 'success' };
  }
  if (u === 'WARNING') return { label: '预警', tone: 'warning' };
  if (u === 'PENDING' || u === 'APPROVING' || u === 'SUBMITTED') {
    return { label: '审批中', tone: 'info' };
  }
  if (u === 'DISABLED' || u === 'INACTIVE' || u === 'DRAFT' || u === 'EXPIRED') {
    return { label: labelOf(u, CRM_CREDIT_STATUS_LABELS, '已停用'), tone: 'neutral' };
  }
  if (u === 'FROZEN' || u === 'BLOCKED' || u === 'OVERDUE' || u === 'REJECTED') {
    return { label: labelOf(u, CRM_CREDIT_STATUS_LABELS, '冻结/逾期'), tone: 'danger' };
  }
  return { label: labelOf(u, CRM_CREDIT_STATUS_LABELS, labelOf(u, COMMON_STATUS_LABELS, '未授信')), tone: 'neutral' };
}

export function CrmCustomerWorkspacePage({
  defaultFilterView = 'ALL',
}: {
  defaultFilterView?: CustomerFilterView;
} = {}) {
  const params = useParams<{ customerId?: string }>();
  const queryClient = useQueryClient();

  const [filterView, setFilterView] = React.useState<CustomerFilterView>(defaultFilterView);
  React.useEffect(() => {
    setFilterView(defaultFilterView);
    setPageNum(1);
  }, [defaultFilterView]);
  const [viewMode, setViewMode] = React.useState<WorkspaceDisplayMode>('TABLE');
  const [fieldsManagerOpen, setFieldsManagerOpen] = React.useState(false);
  const [activeViewId, setActiveViewId] = React.useState<number | null>(null);
  const [defaultViewApplied, setDefaultViewApplied] = React.useState(false);
  const [groupByField, setGroupByField] = React.useState<string>('levelCode');
  const [visibleCustomFieldKeys, setVisibleCustomFieldKeys] = React.useState<string[]>([]);
  const [customFilterDsl, setCustomFilterDsl] = React.useState<ViewFilterDsl>({
    logic: 'AND',
    conditions: [],
  });
  const [contextClientId, setContextClientId] = React.useState<string | null>(null);
  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [levelCode, setLevelCode] = React.useState('');
  const [healthLevel, setHealthLevel] = React.useState('');
  const [territoryId, setTerritoryId] = React.useState<string>('');
  const [orderBy, setOrderBy] = React.useState<string>('updateTime');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  const [selectedCustomerId, setSelectedCustomerId] = React.useState<number | null>(() =>
    params.customerId ? Number(params.customerId) : null,
  );
  const [drawerTab, setDrawerTab] = React.useState('overview');
  const [createOpen, setCreateOpen] = React.useState(false);
  const [editOpen, setEditOpen] = React.useState(false);
  const [poolActionMode, setPoolActionMode] = React.useState<'RELEASE' | 'ASSIGN' | null>(null);
  const [poolLogsOpen, setPoolLogsOpen] = React.useState(false);
  const [territoryOpen, setTerritoryOpen] = React.useState(false);
  const [contactDialogOpen, setContactDialogOpen] = React.useState(false);
  const [editingContact, setEditingContact] = React.useState<Partial<CrmContactSavePayload> | null>(null);
  const [creditDialogOpen, setCreditDialogOpen] = React.useState(false);
  const [customerPlaintext, setCustomerPlaintext] = React.useState<CrmCustomerSensitiveData | null>(null);
  const [revealingCustomer, setRevealingCustomer] = React.useState(false);
  const [contactPlaintextMap, setContactPlaintextMap] = React.useState<Record<number, CrmContactSensitiveData>>({});
  const [revealingContactIds, setRevealingContactIds] = React.useState<Record<number, boolean>>({});

  React.useEffect(() => {
    setCustomerPlaintext(null);
    setContactPlaintextMap({});
    setRevealingCustomer(false);
    setRevealingContactIds({});
  }, [selectedCustomerId]);

  const handleToggleCustomerPlaintext = React.useCallback(async (customerId: number) => {
    if (customerPlaintext && customerPlaintext.customerId === customerId) {
      setCustomerPlaintext(null);
      return;
    }
    setRevealingCustomer(true);
    try {
      const data = await revealCrmCustomerSensitive(customerId, 'VIEW');
      setCustomerPlaintext(data);
      toast({ message: '已展示敏感字段明文，本次查看已记入审计日志', state: 'info' });
    } catch (err) {
      toast({ message: getErrorMessage(err, '无权查看客户敏感明文'), state: 'error' });
    } finally {
      setRevealingCustomer(false);
    }
  }, [customerPlaintext]);

  const handleToggleContactPlaintext = React.useCallback(async (contactId: number) => {
    if (contactPlaintextMap[contactId]) {
      setContactPlaintextMap((prev) => {
        const next = { ...prev };
        delete next[contactId];
        return next;
      });
      return;
    }
    setRevealingContactIds((prev) => ({ ...prev, [contactId]: true }));
    try {
      const data = await revealCrmContactSensitive(contactId, 'VIEW');
      setContactPlaintextMap((prev) => ({ ...prev, [contactId]: data }));
      toast({ message: '已展示联系人明文，本次查看已记入审计日志', state: 'info' });
    } catch (err) {
      toast({ message: getErrorMessage(err, '无权查看联系人敏感明文'), state: 'error' });
    } finally {
      setRevealingContactIds((prev) => {
        const next = { ...prev };
        delete next[contactId];
        return next;
      });
    }
  }, [contactPlaintextMap]);
  const [createForm, setCreateForm] = React.useState<CrmCustomerCreatePayload>({
    customerName: '',
    levelCode: 'A',
    industry: '',
    phone: '',
    province: '',
    city: '',
    customerTags: '',
    remark: '',
  });

  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setKeyword(keywordInput.trim());
      setPageNum(1);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [keywordInput]);

  // 工作台元数据（自定义扩展字段 + 当前用户可见的 Saved Views）
  const workspaceMetaQuery = useQuery({
    queryKey: ['crm-metadata-workspace', 'CUSTOMER'],
    queryFn: () => getCrmWorkspaceMetadata('CUSTOMER'),
  });

  const customFields: CrmCustomFieldDefVO[] = workspaceMetaQuery.data?.fields ?? [];
  const savedViews: CrmSavedViewVO[] = workspaceMetaQuery.data?.views ?? [];

  const applySavedView = React.useCallback(
    (view: CrmSavedViewVO | null) => {
      if (!view) {
        setActiveViewId(null);
        setViewMode('TABLE');
        setGroupByField('levelCode');
        setCustomFilterDsl({ logic: 'AND', conditions: [] });
        setVisibleCustomFieldKeys(
          customFields.filter((f) => f.defaultVisibleFlag).map((f) => f.fieldKey),
        );
        setPageNum(1);
        return;
      }
      setActiveViewId(view.viewId);
      setViewMode(view.viewType);
      if (view.groupByField) {
        setGroupByField(view.groupByField);
      }
      setCustomFilterDsl(
        view.filterDsl && Array.isArray(view.filterDsl.conditions)
          ? {
              logic: view.filterDsl.logic === 'OR' ? 'OR' : 'AND',
              conditions: view.filterDsl.conditions,
            }
          : { logic: 'AND', conditions: [] },
      );
      if (view.visibleColumns && view.visibleColumns.length > 0) {
        const cfKeys = view.visibleColumns
          .filter((c) => c.visible !== false && c.columnKey.startsWith('cf.'))
          .map((c) => c.columnKey.slice(3));
        setVisibleCustomFieldKeys(cfKeys);
      } else {
        setVisibleCustomFieldKeys(
          customFields.filter((f) => f.defaultVisibleFlag).map((f) => f.fieldKey),
        );
      }
      if (view.sortConfig?.field) {
        setOrderBy(view.sortConfig.field);
      }
      setPageNum(1);
    },
    [customFields],
  );

  React.useEffect(() => {
    const meta = workspaceMetaQuery.data;
    if (!meta || defaultViewApplied) return;
    setDefaultViewApplied(true);
    if (meta.defaultViewId) {
      const defView = meta.views.find((v) => v.viewId === meta.defaultViewId);
      if (defView) {
        applySavedView(defView);
        return;
      }
    }
    setVisibleCustomFieldKeys(
      meta.fields.filter((f) => f.defaultVisibleFlag).map((f) => f.fieldKey),
    );
  }, [workspaceMetaQuery.data, defaultViewApplied, applySavedView]);

  const hasCustomFilters = customFilterDsl.conditions.length > 0;
  const effectivePageSize =
    hasCustomFilters || viewMode === 'KANBAN' || viewMode === 'GROUPED'
      ? Math.max(pageSize, 100)
      : pageSize;

  // 自定义字段强类型索引列过滤（返回匹配的 customerId 集合）
  const customFilterQuery = useQuery({
    queryKey: ['crm-custom-field-filter', 'CUSTOMER', customFilterDsl],
    queryFn: () =>
      filterCrmRecordsByCustomFields('CUSTOMER', {
        logic: customFilterDsl.logic,
        conditions: customFilterDsl.conditions,
      }),
    enabled: hasCustomFilters,
  });

  // 单接口高密度分页查询（SQL LEFT JOIN 带出所有聚合字段与筛选胶囊实时计数）
  const listQuery = useQuery({
    queryKey: [
      'stage0',
      'crm-customers',
      filterView,
      keyword,
      levelCode,
      healthLevel,
      territoryId,
      orderBy,
      pageNum,
      effectivePageSize,
    ],
    queryFn: () =>
      getCrmCustomersPage({
        filterView,
        keyword: keyword || undefined,
        levelCode: levelCode || undefined,
        healthLevel: healthLevel || undefined,
        territoryId: territoryId ? Number(territoryId) : undefined,
        orderBy,
        orderDirection: 'DESC',
        pageNum,
        pageSize: effectivePageSize,
      }),
    placeholderData: (prev) => prev,
  });

  const displayedItems = React.useMemo<CrmCustomerListItem[]>(() => {
    const rawItems = listQuery.data?.items ?? [];
    if (!hasCustomFilters) {
      return rawItems;
    }
    if (!customFilterQuery.data?.filterApplied) {
      return rawItems;
    }
    const matchedSet = new Set<number>(customFilterQuery.data.matchedRecordIds);
    return rawItems.filter((item) => matchedSet.has(item.customerId));
  }, [listQuery.data?.items, hasCustomFilters, customFilterQuery.data]);

  const displayedCustomerIds = React.useMemo(
    () => displayedItems.map((item) => item.customerId),
    [displayedItems],
  );

  // 批量读取当前页客户自定义字段值矩阵，用于高密表格自定义列与动态看板分列
  const batchCustomValuesQuery = useQuery({
    queryKey: ['crm-custom-field-matrix', 'CUSTOMER', displayedCustomerIds],
    queryFn: () => batchGetCrmRecordCustomFieldValues('CUSTOMER', displayedCustomerIds),
    enabled: customFields.length > 0 && displayedCustomerIds.length > 0,
  });

  const customValueMatrix = React.useMemo<
    Record<number, Record<string, CustomFieldValueItem>>
  >(() => {
    const matrix: Record<number, Record<string, CustomFieldValueItem>> = {};
    for (const rec of batchCustomValuesQuery.data?.records ?? []) {
      const byKey: Record<string, CustomFieldValueItem> = {};
      for (const item of rec.items) {
        byKey[item.fieldKey] = item;
      }
      matrix[rec.recordId] = byKey;
    }
    return matrix;
  }, [batchCustomValuesQuery.data]);

  const standardGroupByOptions = React.useMemo<GroupByOption[]>(
    () => [
      { value: 'levelCode', label: '客户分层' },
      { value: 'healthLevel', label: '客户健康度' },
      { value: 'creditStatus', label: '信用状态' },
    ],
    [],
  );

  // 客户 360 详情抽屉单接口纯只读聚合查询（零写库副作用）
  const drawerQuery = useQuery({
    queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId],
    queryFn: () => getCrmCustomerDrawer(selectedCustomerId!),
    enabled: selectedCustomerId !== null,
  });

  const createMutation = useMutation({
    mutationFn: (payload: CrmCustomerCreatePayload) => createCrmCustomer(payload),
    onSuccess: (newId) => {
      toast({ message: '客户档案创建成功', state: 'success' });
      setCreateOpen(false);
      setCreateForm({
        customerName: '',
        levelCode: 'A',
        industry: '',
        phone: '',
        province: '',
        city: '',
        customerTags: '',
        remark: '',
      });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
      if (newId) setSelectedCustomerId(newId);
    },
    onError: (err) => {
      toast({
        message: err instanceof Error ? err.message : '新建客户失败',
        state: 'error',
      });
    },
  });

  const claimMutation = useMutation({
    mutationFn: (id: number) => claimCrmCustomerFromPool(id),
    onSuccess: () => {
      toast({ message: '已成功认领公海客户', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '认领失败', state: 'error' }),
  });

  const deleteCustomerMutation = useMutation({
    mutationFn: (id: number) => deleteCrmCustomers([id]),
    onSuccess: () => {
      toast({ message: '客户已删除', state: 'success' });
      setSelectedCustomerId(null);
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除客户失败', state: 'error' }),
  });

  const deleteContactMutation = useMutation({
    mutationFn: (contactId: number) => deleteCrmContacts([contactId]),
    onSuccess: () => {
      toast({ message: '联系人已删除', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除联系人失败', state: 'error' }),
  });

  const counts = listQuery.data?.counts;
  const territories = listQuery.data?.territories ?? [];

  const chipOptions: FilterChipOption<CustomerFilterView>[] = [
    { value: 'ALL', label: '全部客户', count: counts?.allCount },
    { value: 'MINE', label: '我负责的', count: counts?.mineCount },
    { value: 'KEY', label: '重点客户', count: counts?.keyCount },
    { value: 'POOL_RISK', label: '公海预警', count: counts?.poolRiskCount, tone: 'warning' },
    { value: 'CREDIT_WARN', label: '信用预警', count: counts?.creditWarnCount, tone: 'danger' },
    { value: 'POOL', label: '公海池', count: counts?.poolCount },
  ];

  const activeAdvancedCount = [levelCode, healthLevel, territoryId].filter(Boolean).length;
  const customerKpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'all',
        label: '客户档案总数',
        value: counts?.allCount ?? listQuery.data?.total ?? 0,
        unit: '家',
        tone: 'info',
        hint: `我负责 ${counts?.mineCount ?? 0} 家`,
        icon: <IconBuilding className="size-4" stroke={1.75} />,
        onClick: () => {
          setFilterView('ALL');
          setPageNum(1);
        },
      },
      {
        id: 'key',
        label: '战略与重点客户',
        value: counts?.keyCount ?? 0,
        unit: '家',
        tone: 'success',
        hint: '高价值核心客户群',
        icon: <IconStar className="size-4" stroke={1.75} />,
        onClick: () => {
          setFilterView('KEY');
          setPageNum(1);
        },
      },
      {
        id: 'pool-risk',
        label: '公海回收预警',
        value: counts?.poolRiskCount ?? 0,
        unit: '家',
        tone: (counts?.poolRiskCount ?? 0) > 0 ? 'warning' : 'default',
        hint: `公海池共 ${counts?.poolCount ?? 0} 家`,
        icon: <IconClock className="size-4" stroke={1.75} />,
        onClick: () => {
          setFilterView('POOL_RISK');
          setPageNum(1);
        },
      },
      {
        id: 'credit-warn',
        label: '信用风险预警',
        value: counts?.creditWarnCount ?? 0,
        unit: '家',
        tone: (counts?.creditWarnCount ?? 0) > 0 ? 'danger' : 'success',
        hint: '点击核查授信与逾期',
        icon: <IconAlertTriangle className="size-4" stroke={1.75} />,
        onClick: () => {
          setFilterView('CREDIT_WARN');
          setPageNum(1);
        },
      },
    ],
    [counts, listQuery.data?.total],
  );

  const columns = React.useMemo<CrmTableColumn<CrmCustomerListItem>[]>(
    () => [
      {
        key: 'customerName',
        title: '客户名称 / 编号',
        width: 240,
        minWidth: 180,
        pinned: 'left',
        render: (row) => (
          <div className="flex min-w-0 items-center gap-2">
            <span className="flex size-6 shrink-0 items-center justify-center rounded-[6px] bg-primary/10 text-xs font-semibold text-primary">
              {row.customerName.slice(0, 1)}
            </span>
            <div className="min-w-0">
              <div className="flex items-center gap-1.5">
                <span className="truncate font-medium text-foreground group-hover:text-primary">
                  {row.customerName}
                </span>
                {row.poolFlag === '1' ? <Badge tone="warning">公海</Badge> : null}
              </div>
              <div className="truncate text-[11px] text-slate-400">
                {row.customerCode || `#${row.customerId}`}
                {row.industry ? ` · ${row.industry}` : ''}
              </div>
            </div>
          </div>
        ),
      },
      {
        key: 'levelCode',
        title: '分层与标签',
        width: 150,
        render: (row) => (
          <div className="flex items-center gap-1">
            <Badge tone={levelTone(row.levelCode)}>
              {labelOf(row.levelCode, CRM_CUSTOMER_LEVEL_LABELS, '普通客户')}
            </Badge>
            {row.customerTags ? (
              <span className="max-w-[90px] truncate text-xs text-muted-foreground">
                {row.customerTags.split(',')[0]}
              </span>
            ) : null}
          </div>
        ),
      },
      {
        key: 'ownerName',
        title: '负责人 / 区域',
        width: 165,
        render: (row) => (
          <div className="min-w-0">
            <div className="truncate text-foreground">{row.ownerName || '公海未认领'}</div>
            <div className="truncate text-[11px] text-slate-400">
              {row.territoryName || row.deptName || '-'}
            </div>
          </div>
        ),
      },
      {
        key: 'contacts',
        title: '联系人',
        width: 82,
        align: 'right',
        render: (row) => (
          <span className="inline-flex items-center gap-1 text-slate-700 tabular-nums">
            <IconUsers className="size-3.5 text-slate-400" stroke={1.75} />
            {row.contactCount}
          </span>
        ),
      },
      {
        key: 'opportunity',
        title: '在跟商机',
        width: 135,
        align: 'right',
        render: (row) => (
          <div className="text-right tabular-nums">
            <div className="font-medium text-foreground">
              {formatMoney(row.openOpportunityAmount)}
            </div>
            <div className="text-[11px] text-slate-400">{row.openOpportunityCount} 个商机</div>
          </div>
        ),
      },
      {
        key: 'receivable',
        title: '待回款',
        width: 125,
        align: 'right',
        render: (row) => (
          <div className="text-right tabular-nums">
            <div className="font-medium text-foreground">
              {formatMoney(row.outstandingReceivableAmount)}
            </div>
            {row.overdueReceivableCount > 0 ? (
              <div className="text-[11px] font-medium text-[var(--error)]">
                {row.overdueReceivableCount} 笔逾期
              </div>
            ) : (
              <div className="text-[11px] text-slate-400">无逾期</div>
            )}
          </div>
        ),
      },
      {
        key: 'creditStatus',
        title: '信用状态',
        width: 118,
        render: (row) => {
          const ct = creditTone(row.creditStatus);
          return (
            <div className="flex flex-col items-start gap-0.5">
              <Badge tone={ct.tone} dot>
                {ct.label}
              </Badge>
              {row.creditLimit ? (
                <span className="text-[10px] text-slate-400 tabular-nums">
                  额度 {formatMoney(row.creditLimit)}
                </span>
              ) : null}
            </div>
          );
        },
      },
      {
        key: 'healthLevel',
        title: '健康度',
        width: 90,
        render: (row) => {
          const ht = healthTone(row.healthLevel);
          return (
            <Badge tone={ht.tone} dot>
              {ht.label}
            </Badge>
          );
        },
      },
      {
        key: 'lastFollowUpTime',
        title: '最近跟进',
        width: 130,
        render: (row) => (
          <span className="text-xs text-muted-foreground tabular-nums">
            {row.lastFollowUpTime ? row.lastFollowUpTime.slice(0, 16) : '暂无跟进'}
          </span>
        ),
      },
      {
        key: 'actions',
        title: '操作',
        width: 92,
        pinned: 'right',
        resizable: false,
        align: 'right',
        render: (row) => (
          <Button
            variant="ghost"
            size="xs"
            onClick={(event) => {
              event.stopPropagation();
              setDrawerTab('overview');
              setSelectedCustomerId(row.customerId);
            }}
          >
            <span>360 视图</span>
            <IconChevronRight className="size-3" stroke={1.75} />
          </Button>
        ),
      },
    ],
    [],
  );

  const tableColumns = React.useMemo<CrmTableColumn<CrmCustomerListItem>[]>(() => {
    const activeVisibleFields = customFields.filter((f) =>
      visibleCustomFieldKeys.includes(f.fieldKey),
    );
    if (activeVisibleFields.length === 0) {
      return columns;
    }
    const extraCols: CrmTableColumn<CrmCustomerListItem>[] = activeVisibleFields.map((field) => ({
      key: `cf_${field.fieldKey}`,
      title: field.fieldLabel,
      width: field.fieldType === 'TEXTAREA' ? 180 : 136,
      align: field.fieldType === 'NUMBER' || field.fieldType === 'CURRENCY' ? 'right' : 'left',
      render: (row) => {
        const cell = customValueMatrix[row.customerId]?.[field.fieldKey];
        if (!cell || !cell.displayValue) {
          return <span className="text-xs text-slate-400">-</span>;
        }
        if (field.fieldType === 'SELECT') {
          const opt = field.options.find((o) => o.value === cell.textValue);
          const tone =
            opt?.color === 'success' ||
            opt?.color === 'warning' ||
            opt?.color === 'danger' ||
            opt?.color === 'purple' ||
            opt?.color === 'info' ||
            opt?.color === 'neutral'
              ? opt.color
              : 'info';
          return <Badge tone={tone}>{cell.displayValue}</Badge>;
        }
        if (field.fieldType === 'BOOLEAN') {
          return (
            <Badge tone={cell.boolValue ? 'success' : 'neutral'}>
              {cell.boolValue ? '是' : '否'}
            </Badge>
          );
        }
        if (field.fieldType === 'MULTI_SELECT' && cell.multiValues && cell.multiValues.length > 0) {
          const labels = cell.multiValues.map(
            (v) => field.options.find((o) => o.value === v)?.label ?? v,
          );
          return (
            <div className="flex flex-wrap items-center gap-1">
              {labels.slice(0, 2).map((lbl) => (
                <Badge key={lbl} tone="neutral">
                  {lbl}
                </Badge>
              ))}
              {labels.length > 2 ? <Badge tone="neutral">+{labels.length - 2}</Badge> : null}
            </div>
          );
        }
        return (
          <span
            className={
              field.fieldType === 'NUMBER' || field.fieldType === 'CURRENCY'
                ? 'font-medium text-foreground tabular-nums'
                : 'block max-w-[168px] truncate text-foreground'
            }
          >
            {cell.displayValue}
          </span>
        );
      },
    }));
    const actionCol = columns[columns.length - 1];
    return [...columns.slice(0, -1), ...extraCols, actionCol];
  }, [columns, customFields, visibleCustomFieldKeys, customValueMatrix]);

  const drawer = drawerQuery.data;
  const creditPercent = React.useMemo(() => {
    const limit = Number(drawer?.credit?.creditLimit ?? 0);
    const used = Number(drawer?.credit?.usedAmount ?? 0);
    if (!Number.isFinite(limit) || limit <= 0) return 0;
    return Math.min(100, Math.max(0, Math.round((used / limit) * 100)));
  }, [drawer?.credit]);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="客户管理"
        badge={
          <Badge tone="info" size="md">
            共 {listQuery.data?.total ?? 0} 家
          </Badge>
        }
        actions={
          <>
            <Button variant="outline" size="default" onClick={() => setFieldsManagerOpen(true)}>
              <IconSettings className="size-3.5" stroke={1.75} />
              <span>扩展字段</span>
              {customFields.length > 0 ? <Badge tone="neutral" count={customFields.length} /> : null}
            </Button>
            <Button variant="outline" size="default" onClick={() => setTerritoryOpen(true)}>
              <span>销售区域</span>
            </Button>
            <Button variant="outline" size="default" onClick={() => setPoolLogsOpen(true)}>
              <span>公海日志</span>
            </Button>
            <Button
              variant="outline"
              size="default"
              disabled={listQuery.isFetching}
              onClick={() => void listQuery.refetch()}
            >
              <IconRefresh
                className={listQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'}
                stroke={1.75}
              />
              <span>刷新</span>
            </Button>
            <Button size="default" onClick={() => setCreateOpen(true)}>
              <IconPlus className="size-3.5" stroke={2} />
              <span>新建客户</span>
            </Button>
          </>
        }
        filterBar={
          <>
            <div className="flex min-w-0 flex-1 flex-wrap items-center gap-2">
              <div className="relative w-56 shrink-0">
                <IconSearch
                  className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400"
                  stroke={1.75}
                />
                <Input
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  placeholder="搜索客户名、编号、负责人…"
                  className="pl-8"
                />
              </div>

              <FilterChips
                options={chipOptions}
                value={filterView}
                onChange={(next) => {
                  setFilterView(next);
                  setPageNum(1);
                }}
              />
            </div>

            <div className="flex shrink-0 items-center gap-2">
              <Popover>
                <PopoverTrigger
                  render={
                    <Button variant="outline" size="default" className="gap-1.5" />
                  }
                >
                  <IconAdjustmentsHorizontal className="size-3.5" stroke={1.75} />
                  <span>高级筛选</span>
                  {activeAdvancedCount > 0 ? (
                    <Badge tone="info" count={activeAdvancedCount} />
                  ) : null}
                </PopoverTrigger>
                <PopoverContent align="end" className="w-72 space-y-3">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-foreground">多维筛选与排序</span>
                    <button
                      type="button"
                      onClick={() => {
                        setLevelCode('');
                        setHealthLevel('');
                        setTerritoryId('');
                        setOrderBy('updateTime');
                        setPageNum(1);
                      }}
                      className="cursor-pointer text-[11px] text-primary hover:underline"
                    >
                      重置条件
                    </button>
                  </div>

                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">销售区域</label>
                    <Select
                      value={territoryId || '__ALL__'}
                      onValueChange={(v) => {
                        setTerritoryId(v === '__ALL__' || !v ? '' : v);
                        setPageNum(1);
                      }}
                    >
                      <SelectTrigger>
                        <SelectValue>
                          {territories.find((t) => String(t.territoryId) === territoryId)
                            ?.territoryName || '全部区域'}
                        </SelectValue>
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="__ALL__">全部区域</SelectItem>
                        {territories.map((t) => (
                          <SelectItem key={t.territoryId} value={String(t.territoryId)}>
                            {t.territoryName}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>

                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">客户分层</label>
                    <Select
                      value={levelCode || '__ALL__'}
                      onValueChange={(v) => {
                        setLevelCode(v === '__ALL__' || !v ? '' : v);
                        setPageNum(1);
                      }}
                    >
                      <SelectTrigger>
                        <SelectValue>
                          {levelCode ? labelOf(levelCode, CRM_CUSTOMER_LEVEL_LABELS) : '全部分层'}
                        </SelectValue>
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="__ALL__">全部分层</SelectItem>
                        <SelectItem value="A">A 级（重点）</SelectItem>
                        <SelectItem value="B">B 级（成长）</SelectItem>
                        <SelectItem value="C">C 级（普通）</SelectItem>
                        <SelectItem value="VIP">VIP 战略客户</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>

                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">健康度状态</label>
                    <Select
                      value={healthLevel || '__ALL__'}
                      onValueChange={(v) => {
                        setHealthLevel(v === '__ALL__' || !v ? '' : v);
                        setPageNum(1);
                      }}
                    >
                      <SelectTrigger>
                        <SelectValue>{healthLevel ? healthTone(healthLevel).label : '全部健康度'}</SelectValue>
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="__ALL__">全部健康度</SelectItem>
                        <SelectItem value="HEALTHY">健康</SelectItem>
                        <SelectItem value="WARNING">关注</SelectItem>
                        <SelectItem value="RISK">风险</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>

                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">列表排序</label>
                    <Select
                      value={orderBy}
                      onValueChange={(v) => {
                        if (v) setOrderBy(v);
                      }}
                    >
                      <SelectTrigger>
                        <SelectValue>
                          {orderBy === 'openOpportunityAmount'
                            ? '按商机金额降序'
                            : orderBy === 'lastFollowUpTime'
                              ? '按最近跟进降序'
                              : '按最近更新降序'}
                        </SelectValue>
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="updateTime">按最近更新降序</SelectItem>
                        <SelectItem value="openOpportunityAmount">按商机金额降序</SelectItem>
                        <SelectItem value="lastFollowUpTime">按最近跟进降序</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                </PopoverContent>
              </Popover>
            </div>
          </>
        }
      />

      {/* 1:1 affectui 客户指标带 + 可保存共享多视图工具栏 + 表格/看板/分组/卡片多视图 */}
      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto p-5">
        <SavedViewsToolbar
          objectType="CUSTOMER"
          views={savedViews}
          fields={customFields}
          activeViewId={activeViewId}
          displayMode={viewMode}
          groupByField={groupByField}
          ownerScope={filterView === 'MINE' ? 'MINE' : 'ALL'}
          visibleCustomFieldKeys={visibleCustomFieldKeys}
          filterDsl={customFilterDsl}
          sortConfig={{ field: orderBy, direction: 'DESC' }}
          canManageViews={Boolean(workspaceMetaQuery.data?.canManageViews)}
          canShareViews={Boolean(workspaceMetaQuery.data?.canShareViews)}
          standardGroupByOptions={standardGroupByOptions}
          matchedCustomCount={
            hasCustomFilters && customFilterQuery.data?.filterApplied
              ? customFilterQuery.data.totalMatched
              : null
          }
          onSelectView={applySavedView}
          onDisplayModeChange={setViewMode}
          onGroupByFieldChange={setGroupByField}
          onOwnerScopeChange={(nextScope) => {
            setFilterView(nextScope);
            setPageNum(1);
          }}
          onVisibleCustomFieldKeysChange={setVisibleCustomFieldKeys}
          onFilterDslChange={(nextDsl) => {
            setCustomFilterDsl(nextDsl);
            setPageNum(1);
          }}
        />

        <KpiBoard items={customerKpis} />

        {viewMode === 'KANBAN' || viewMode === 'GROUPED' ? (
          <CrmDynamicKanbanView
            items={displayedItems}
            loading={listQuery.isLoading || (hasCustomFilters && customFilterQuery.isFetching)}
            layout={viewMode}
            groupByField={groupByField}
            fields={customFields}
            visibleCustomFieldKeys={visibleCustomFieldKeys}
            customValueMatrix={customValueMatrix}
            onSelectCustomer={(cid) => {
              setDrawerTab('overview');
              setSelectedCustomerId(cid);
            }}
          />
        ) : viewMode === 'CONTEXT' ? (
          <ClientContext
            clients={displayedItems.map<ClientContextItem>((row) => ({
              id: String(row.customerId),
              name: row.customerName,
              meta: `${row.customerCode || `#${row.customerId}`}${row.industry ? ` · ${row.industry}` : ''}${row.ownerName ? ` · 负责：${row.ownerName}` : ''}`,
              levelLabel: labelOf(row.levelCode, CRM_CUSTOMER_LEVEL_LABELS, '普通客户'),
              healthLabel: healthTone(row.healthLevel).label,
              kpis: [
                {
                  id: 'opp-amt',
                  label: '在途商机金额',
                  value: Number(row.openOpportunityAmount ?? 0),
                  format: (v) => formatMoney(v),
                  hint: `${row.openOpportunityCount ?? 0} 个推进中商机`,
                },
                {
                  id: 'credit',
                  label: '授信状态',
                  value: creditTone(row.creditStatus).label,
                  hint: row.city || row.province || '区域待补充',
                },
                {
                  id: 'contacts',
                  label: '联系人数量',
                  value: Number(row.contactCount ?? 0),
                  hint: row.phone || '联系电话待补充',
                },
                {
                  id: 'health',
                  label: '客户健康度',
                  value: healthTone(row.healthLevel).label,
                  hint: row.lastFollowUpTime ? `最近跟进 ${row.lastFollowUpTime.slice(5, 16)}` : '暂无跟进记录',
                },
              ],
              entries: [
                {
                  id: `opp-${row.customerId}`,
                  kind: 'opportunity',
                  title: `当前在途商机 ${row.openOpportunityCount ?? 0} 个（预计 ${formatMoney(row.openOpportunityAmount)}）`,
                  detail: `客户分层：${labelOf(row.levelCode, CRM_CUSTOMER_LEVEL_LABELS, '普通客户')} · 归属负责人：${row.ownerName || '公海池待领'}`,
                  time: row.updateTime?.slice(5, 16),
                  badge: '商机汇总',
                },
                {
                  id: `follow-${row.customerId}`,
                  kind: 'note',
                  title: row.lastFollowUpTime ? `最近一次客户跟进互动` : '尚未登记近期跟进记录',
                  detail: row.customerTags ? `客户标签：${row.customerTags}` : '可在上方速记框补充协同跟进备忘，或打开右侧 360 完整档案',
                  time: row.lastFollowUpTime?.slice(5, 16) || '待跟进',
                  badge: '跟进状态',
                },
              ],
            }))}
            selectedClientId={contextClientId}
            onSelectClient={setContextClientId}
            onCreateClient={() => setCreateOpen(true)}
            onOpenFullDrawer={(id) => {
              setDrawerTab('overview');
              setSelectedCustomerId(Number(id));
            }}
            onAddNote={(_cid, text) => toast({ message: `已记录协同速记：${text}`, state: 'success' })}
          />
        ) : viewMode === 'CARDS' ? (
          <div className="flex min-h-0 flex-1 flex-col gap-3">
            {listQuery.isLoading ? (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {Array.from({ length: 6 }).map((_, idx) => (
                  <Skeleton key={idx} className="h-[162px] rounded-[16px]" />
                ))}
              </div>
            ) : displayedItems.length === 0 ? (
              <div className="rounded-[16px] border border-border bg-card py-10">
                <Empty>
                  <EmptyIcon>
                    <IconBuilding className="size-5" stroke={1.75} />
                  </EmptyIcon>
                  <EmptyTitle>未找到匹配的客户档案</EmptyTitle>
                  <EmptyDescription>可尝试切换筛选胶囊、清空关键词，或点击右上角新建客户。</EmptyDescription>
                </Empty>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {displayedItems.map((row) => {
                  const ht = healthTone(row.healthLevel);
                  const ct = creditTone(row.creditStatus);
                  return (
                    <div
                      key={row.customerId}
                      onClick={() => {
                        setDrawerTab('overview');
                        setSelectedCustomerId(row.customerId);
                      }}
                      className="group cursor-pointer rounded-[18px] bg-[#F0F0F0] p-1 transition-colors hover:bg-[#E8E8E8] dark:bg-[#161618]"
                    >
                      <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                        <div className="flex items-start justify-between gap-2.5">
                          <div className="flex min-w-0 items-center gap-2.5">
                            <span className="flex size-8 shrink-0 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-xs font-semibold text-[#404040] dark:bg-[#26262A] dark:text-[#D4D4D8]">
                              {row.customerName.slice(0, 1)}
                            </span>
                            <div className="min-w-0">
                              <div className="truncate text-[13.5px] font-medium text-foreground">
                                {row.customerName}
                              </div>
                              <div className="truncate text-[11.5px] text-muted-foreground">
                                {row.customerCode || `#${row.customerId}`}
                                {row.industry ? ` · ${row.industry}` : ''}
                              </div>
                            </div>
                          </div>
                          <Badge tone={levelTone(row.levelCode)}>
                            {labelOf(row.levelCode, CRM_CUSTOMER_LEVEL_LABELS, '普通客户')}
                          </Badge>
                        </div>

                        <div className="mt-3 flex flex-wrap items-center gap-1.5">
                          <Badge tone={ht.tone} dot>{ht.label}</Badge>
                          <Badge tone={ct.tone} dot>信用：{ct.label}</Badge>
                          {row.poolFlag === '1' ? <Badge tone="warning">公海</Badge> : null}
                        </div>

                        <div className="mt-3 flex items-center justify-between border-t border-border pt-2.5 text-xs">
                          <div className="text-muted-foreground">
                            在途商机 <strong className="font-semibold text-foreground tabular-nums">{formatMoney(row.openOpportunityAmount)}</strong>
                          </div>
                          <span className="inline-flex items-center gap-0.5 font-medium text-foreground">
                            360 视图
                            <IconChevronRight className="size-3.5" stroke={1.75} />
                          </span>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
            <div className="rounded-[14px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
              <Pagination
                pageNum={listQuery.data?.pageNum ?? pageNum}
                pageSize={listQuery.data?.pageSize ?? pageSize}
                total={listQuery.data?.total ?? 0}
                onPageChange={setPageNum}
                onPageSizeChange={(nextSize) => {
                  setPageSize(nextSize);
                  setPageNum(1);
                }}
                className="border-t-0"
              />
            </div>
          </div>
        ) : (
          <CrmTable
            trayTitle={`客户档案清单（共 ${hasCustomFilters ? displayedItems.length : (listQuery.data?.total ?? 0)} 家）`}
            columns={tableColumns}
            data={displayedItems}
            rowKey={(row) => row.customerId}
            loading={listQuery.isLoading || (hasCustomFilters && customFilterQuery.isFetching)}
            selectedRowKey={selectedCustomerId}
            onRowClick={(row) => {
              setDrawerTab('overview');
              setSelectedCustomerId(row.customerId);
            }}
            emptyState={
              <Empty>
                <EmptyIcon>
                  <IconBuilding className="size-5" stroke={1.75} />
                </EmptyIcon>
                <EmptyTitle>未找到匹配的客户档案</EmptyTitle>
                <EmptyDescription>可尝试切换筛选胶囊、清空关键词，或点击右上角新建客户。</EmptyDescription>
              </Empty>
            }
            footer={
              <Pagination
                pageNum={listQuery.data?.pageNum ?? pageNum}
                pageSize={listQuery.data?.pageSize ?? pageSize}
                total={listQuery.data?.total ?? 0}
                onPageChange={setPageNum}
                onPageSizeChange={(nextSize) => {
                  setPageSize(nextSize);
                  setPageNum(1);
                }}
                className="border-t-0 px-2.5 pt-2 pb-1"
              />
            }
          />
        )}
      </div>

      {/* 右侧 860px 客户 360 详情抽屉（6 个紧凑 Tab） */}
      <Sheet
        open={selectedCustomerId !== null}
        onOpenChange={(open) => {
          if (!open) setSelectedCustomerId(null);
        }}
      >
        <SheetContent side="right" size="lg" className="p-0">
          {drawerQuery.isLoading ? (
            <div className="space-y-4 p-5">
              <Skeleton className="h-7 w-64" />
              <div className="grid grid-cols-4 gap-2.5">
                {Array.from({ length: 4 }).map((_, i) => (
                  <Skeleton key={i} className="h-14" />
                ))}
              </div>
              <Skeleton className="h-64 w-full" />
            </div>
          ) : drawer ? (
            <>
              <SheetHeader className="pb-3">
                <div className="flex flex-wrap items-center gap-2">
                  <SheetTitle className="text-[16px]">{drawer.overview.customerName}</SheetTitle>
                  <Badge tone={levelTone(drawer.overview.levelCode)}>
                    {labelOf(drawer.overview.levelCode, CRM_CUSTOMER_LEVEL_LABELS, '普通客户')}
                  </Badge>
                  <Badge tone={healthTone(drawer.overview.healthLevel).tone} dot>
                    {healthTone(drawer.overview.healthLevel).label}
                  </Badge>
                  {drawer.overview.poolFlag === '1' ? <Badge tone="warning">公海客户</Badge> : null}
                </div>
                <SheetDescription className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
                  <span>编号：{drawer.overview.customerCode || `#${drawer.overview.customerId}`}</span>
                  <span>负责人：{drawer.overview.ownerName || '未分配'}</span>
                  {drawer.overview.territoryName ? (
                    <span>区域：{drawer.overview.territoryName}</span>
                  ) : null}
                  {(customerPlaintext ? customerPlaintext.phone : drawer.overview.phone) ? (
                    <span className="inline-flex items-center gap-1.5">
                      <span>电话：{customerPlaintext ? customerPlaintext.phone : drawer.overview.phone}</span>
                      {customerPlaintext?.phone && !customerPlaintext.phone.includes('*') ? (
                        <a
                          href={`tel:${customerPlaintext.phone.replace(/\s+/g, '')}`}
                          className="inline-flex items-center gap-0.5 rounded bg-primary/10 px-1.5 py-0.5 text-[11px] font-medium text-primary hover:bg-primary/20"
                        >
                          <IconPhone className="size-3" stroke={1.75} />
                          拨号
                        </a>
                      ) : null}
                    </span>
                  ) : null}
                </SheetDescription>

                <div className="mt-2 flex flex-wrap items-center gap-1.5">
                  <Button size="xs" variant="outline" onClick={() => setEditOpen(true)}>
                    编辑档案
                  </Button>
                  {drawer.overview.canViewPlaintext ? (
                    <Button
                      size="xs"
                      variant="outline"
                      disabled={revealingCustomer}
                      onClick={() => void handleToggleCustomerPlaintext(drawer.overview.customerId)}
                    >
                      {customerPlaintext ? (
                        <IconEyeOff className="mr-1 size-3.5" stroke={1.75} />
                      ) : (
                        <IconEye className="mr-1 size-3.5" stroke={1.75} />
                      )}
                      {revealingCustomer ? '加载中…' : customerPlaintext ? '隐藏明文' : '查看明文'}
                    </Button>
                  ) : null}
                  {drawer.overview.poolFlag === '1' ? (
                    <Button
                      size="xs"
                      disabled={claimMutation.isPending}
                      onClick={() => claimMutation.mutate(drawer.overview.customerId)}
                    >
                      从公海认领
                    </Button>
                  ) : (
                    <>
                      <Button size="xs" variant="outline" onClick={() => setPoolActionMode('ASSIGN')}>
                        指派负责人
                      </Button>
                      <Button size="xs" variant="outline" onClick={() => setPoolActionMode('RELEASE')}>
                        退回公海
                      </Button>
                    </>
                  )}
                  <Button size="xs" variant="outline" onClick={() => setPoolLogsOpen(true)}>
                    流转日志
                  </Button>
                  <Button
                    size="xs"
                    variant="ghost"
                    className="text-destructive hover:text-destructive"
                    disabled={deleteCustomerMutation.isPending}
                    onClick={() => {
                      if (window.confirm(`确认删除客户「${drawer.overview.customerName}」？`)) {
                        deleteCustomerMutation.mutate(drawer.overview.customerId);
                      }
                    }}
                  >
                    删除客户
                  </Button>
                </div>

                {/* 顶部 4 格紧凑核心经营指标条 */}
                <div className="mt-2.5 grid grid-cols-2 gap-2 sm:grid-cols-4">
                  <div className="rounded-[6px] border border-border bg-slate-50/80 px-2.5 py-1.5">
                    <div className="text-[11px] text-muted-foreground">联系人 / 跟进</div>
                    <div className="mt-0.5 text-sm font-semibold text-foreground tabular-nums">
                      {drawer.metrics.contactCount} 人 · {drawer.metrics.activityCount} 次
                    </div>
                  </div>
                  <div className="rounded-[6px] border border-border bg-slate-50/80 px-2.5 py-1.5">
                    <div className="text-[11px] text-muted-foreground">在跟商机金额</div>
                    <div className="mt-0.5 text-sm font-semibold text-primary tabular-nums">
                      {formatMoney(drawer.metrics.openOpportunityAmount)}
                    </div>
                  </div>
                  <div className="rounded-[6px] border border-border bg-slate-50/80 px-2.5 py-1.5">
                    <div className="text-[11px] text-muted-foreground">报价 / 合同</div>
                    <div className="mt-0.5 text-sm font-semibold text-foreground tabular-nums">
                      {drawer.metrics.quoteCount} 份 · {drawer.metrics.contractCount} 份
                    </div>
                  </div>
                  <div className="rounded-[6px] border border-border bg-slate-50/80 px-2.5 py-1.5">
                    <div className="text-[11px] text-muted-foreground">待回款余额</div>
                    <div className="mt-0.5 text-sm font-semibold text-foreground tabular-nums">
                      {formatMoney(drawer.metrics.totalReceivableOutstanding)}
                    </div>
                  </div>
                </div>
              </SheetHeader>

              <Tabs value={drawerTab} onValueChange={setDrawerTab} className="min-h-0 flex-1">
                <TabsList>
                  <TabsTrigger value="overview">概览</TabsTrigger>
                  <TabsTrigger value="contacts">联系人 ({drawer.contacts.length})</TabsTrigger>
                  <TabsTrigger value="activities">跟进时间线 ({drawer.activities.length})</TabsTrigger>
                  <TabsTrigger value="deals">
                    商机与报价 ({drawer.opportunities.length + drawer.quotes.length})
                  </TabsTrigger>
                  <TabsTrigger value="finance">
                    合同与回款 ({drawer.contracts.length + drawer.receivables.length})
                  </TabsTrigger>
                  <TabsTrigger value="credit">信用额度</TabsTrigger>
                </TabsList>

                {/* Tab 1: 概览 */}
                <TabsContent value="overview" className="space-y-4 p-5">
                  <div className="grid grid-cols-1 gap-2.5 rounded-[8px] border border-border bg-slate-50/50 p-3.5 text-xs sm:grid-cols-2">
                    {[
                      ['客户类型', labelOf(drawer.overview.customerType, CRM_CUSTOMER_TYPE_LABELS, '-')],
                      ['所属行业', drawer.overview.industry || '-'],
                      ['客户来源', labelOf(drawer.overview.source, CRM_SOURCE_LABELS, '-')],
                      ['细分市场', labelOf(drawer.overview.marketSegment, CRM_MARKET_SEGMENT_LABELS, '-')],
                      ['人员规模', drawer.overview.employeeScale || '-'],
                      ['年营收规模', formatMoney(drawer.overview.annualRevenue)],
                      ['所在地区', [drawer.overview.province, drawer.overview.city].filter(Boolean).join(' / ') || '-'],
                      ['详细地址', (customerPlaintext ? customerPlaintext.address : drawer.overview.address) || '-'],
                      ['联系邮箱', (customerPlaintext ? customerPlaintext.email : drawer.overview.email) || '-'],
                      ['统一信用代码', (customerPlaintext ? customerPlaintext.creditCode : drawer.overview.creditCode) || '-'],
                      ['最近跟进时间', drawer.overview.lastFollowUpTime || '暂无'],
                      ['下次计划跟进', drawer.overview.nextFollowUpTime || '未安排'],
                      ['健康度说明', drawer.overview.healthReason || '运行正常'],
                      ['归属部门', drawer.overview.deptName || '-'],
                    ].map(([label, val]) => (
                      <div key={label} className="flex items-start justify-between gap-3 border-b border-border/50 pb-1.5 last:border-0">
                        <span className="shrink-0 text-muted-foreground">{label}</span>
                        <span className="text-right font-medium text-foreground">{val}</span>
                      </div>
                    ))}
                  </div>
                  {drawer.overview.remark ? (
                    <div className="rounded-[8px] border border-border bg-card p-3 text-xs">
                      <div className="mb-1 font-semibold text-foreground">备注信息</div>
                      <p className="leading-relaxed text-muted-foreground">{drawer.overview.remark}</p>
                    </div>
                  ) : null}

                  <CustomFieldsFormSection
                    objectType="CUSTOMER"
                    recordId={drawer.overview.customerId}
                    fields={customFields}
                    canManageFields={Boolean(workspaceMetaQuery.data?.canManageFields)}
                    onOpenFieldManager={() => setFieldsManagerOpen(true)}
                    onSaved={() => {
                      void queryClient.invalidateQueries({ queryKey: ['crm-custom-field-matrix'] });
                    }}
                  />
                </TabsContent>

                {/* Tab 2: 联系人 */}
                <TabsContent value="contacts" className="space-y-3 p-5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium text-muted-foreground">
                      共 {drawer.contacts.length} 位联系人
                    </span>
                    <Button
                      size="xs"
                      onClick={() => {
                        setEditingContact(null);
                        setContactDialogOpen(true);
                      }}
                    >
                      <IconPlus className="mr-1 size-3.5" />
                      新增联系人
                    </Button>
                  </div>
                  {drawer.contacts.length === 0 ? (
                    <div className="py-12 text-center text-xs text-muted-foreground">暂无关联联系人</div>
                  ) : (
                    <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                      {drawer.contacts.map((c) => {
                        const revealed = contactPlaintextMap[c.contactId];
                        const revealing = Boolean(revealingContactIds[c.contactId]);
                        const displayPhone = revealed ? (revealed.mobile || revealed.phone) : (c.mobile || c.phone);
                        const displayEmail = revealed ? revealed.email : c.email;
                        return (
                        <div
                          key={c.contactId}
                          className="rounded-[8px] border border-border bg-card p-3 text-xs"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <div className="flex items-center gap-2">
                              <IconUser className="size-4 text-primary" stroke={1.75} />
                              <span className="text-[13px] font-semibold text-foreground">
                                {c.contactName}
                              </span>
                            </div>
                            <div className="flex items-center gap-1">
                              {c.primaryFlag === 1 ? <Badge tone="info">主联系人</Badge> : null}
                              {drawer.overview.canViewContactPlaintext && (c.mobile || c.phone || c.email) ? (
                                <Button
                                  size="xs"
                                  variant="ghost"
                                  disabled={revealing}
                                  onClick={() => void handleToggleContactPlaintext(c.contactId)}
                                >
                                  {revealed ? (
                                    <IconEyeOff className="mr-0.5 size-3.5" stroke={1.75} />
                                  ) : (
                                    <IconEye className="mr-0.5 size-3.5" stroke={1.75} />
                                  )}
                                  {revealing ? '加载…' : revealed ? '隐藏' : '明文'}
                                </Button>
                              ) : null}
                              <Button
                                size="xs"
                                variant="ghost"
                                onClick={() => {
                                  setEditingContact({
                                    contactId: c.contactId,
                                    customerId: drawer.overview.customerId,
                                    contactName: c.contactName,
                                    department: c.department,
                                    position: c.position,
                                    mobile: revealed?.mobile ?? c.mobile,
                                    phone: revealed?.phone ?? c.phone,
                                    email: revealed?.email ?? c.email,
                                    primaryFlag: c.primaryFlag,
                                    version: revealed?.version ?? c.version,
                                  });
                                  setContactDialogOpen(true);
                                }}
                              >
                                编辑
                              </Button>
                              <Button
                                size="xs"
                                variant="ghost"
                                className="text-destructive"
                                disabled={deleteContactMutation.isPending}
                                onClick={() => deleteContactMutation.mutate(c.contactId)}
                              >
                                删除
                              </Button>
                            </div>
                          </div>
                          <div className="mt-1 text-muted-foreground">
                            {[c.department, c.position].filter(Boolean).join(' · ') || '未填写职级'}
                          </div>
                          <div className="mt-2 space-y-1 text-slate-600 tabular-nums">
                            {displayPhone ? (
                              <div className="flex items-center justify-between gap-2">
                                <div className="flex items-center gap-1.5">
                                  <IconPhone className="size-3.5 text-slate-400" stroke={1.75} />
                                  <span>{displayPhone}</span>
                                </div>
                                {!displayPhone.includes('*') ? (
                                  <a
                                    href={`tel:${displayPhone.replace(/\s+/g, '')}`}
                                    className="inline-flex min-h-7 items-center gap-1 rounded-[6px] bg-primary/10 px-2 text-[11px] font-medium text-primary hover:bg-primary/20"
                                  >
                                    <IconPhone className="size-3" stroke={1.75} />
                                    拨号
                                  </a>
                                ) : null}
                              </div>
                            ) : null}
                            {displayEmail ? (
                              <div className="flex items-center justify-between gap-2">
                                <div className="flex min-w-0 items-center gap-1.5">
                                  <IconMail className="size-3.5 shrink-0 text-slate-400" stroke={1.75} />
                                  <span className="truncate">{displayEmail}</span>
                                </div>
                                {!displayEmail.includes('*') ? (
                                  <a
                                    href={`mailto:${displayEmail.trim()}`}
                                    className="inline-flex min-h-7 shrink-0 items-center gap-1 rounded-[6px] bg-primary/10 px-2 text-[11px] font-medium text-primary hover:bg-primary/20"
                                  >
                                    <IconMail className="size-3" stroke={1.75} />
                                    发邮件
                                  </a>
                                ) : null}
                              </div>
                            ) : null}
                          </div>
                        </div>
                        );
                      })}
                    </div>
                  )}
                </TabsContent>

                {/* Tab 3: 跟进活动时间线 */}
                <TabsContent value="activities" className="p-5">
                  {drawer.activities.length === 0 ? (
                    <div className="py-12 text-center text-xs text-muted-foreground">暂无跟进活动记录</div>
                  ) : (
                    <ol className="relative space-y-3 border-l border-border pl-4">
                      {drawer.activities.map((act) => (
                        <li key={act.activityId} className="relative">
                          <span className="absolute -left-[21px] top-1.5 size-2.5 rounded-full border-2 border-primary bg-card" />
                          <div className="rounded-[8px] border border-border bg-card p-3 text-xs">
                            <div className="flex items-center justify-between gap-2">
                              <div className="flex items-center gap-1.5">
                                <Badge tone="info">
                                  {labelOf(act.activityType, CRM_ACTIVITY_TYPE_LABELS, '跟进活动')}
                                </Badge>
                                <span className="text-[13px] font-medium text-foreground">
                                  {act.subject}
                                </span>
                                {act.overdueFlag === 1 ? <Badge tone="danger">逾期</Badge> : null}
                              </div>
                              <span className="shrink-0 text-[11px] text-slate-400 tabular-nums">
                                <IconClock className="mr-0.5 inline size-3" stroke={1.75} />
                                {act.startTime?.slice(0, 16) || '-'}
                              </span>
                            </div>
                            {act.resultSummary || act.description ? (
                              <p className="mt-1.5 leading-relaxed text-muted-foreground">
                                {act.resultSummary || act.description}
                              </p>
                            ) : null}
                            <div className="mt-2 flex flex-wrap items-center gap-3 text-[11px] text-slate-400">
                              <span>负责人：{act.ownerName || '-'}</span>
                              {act.location ? (
                                <span className="inline-flex items-center gap-0.5">
                                  <IconMapPin className="size-3" stroke={1.75} />
                                  {act.location}
                                </span>
                              ) : null}
                              {act.nextAction ? (
                                <span className="text-primary">下一步：{act.nextAction}</span>
                              ) : null}
                            </div>
                          </div>
                        </li>
                      ))}
                    </ol>
                  )}
                </TabsContent>

                {/* Tab 4: 商机与报价 */}
                <TabsContent value="deals" className="space-y-4 p-5">
                  <div>
                    <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-foreground">
                      <IconTrendingUp className="size-4 text-primary" stroke={1.75} />
                      <span>关联商机（{drawer.opportunities.length}）</span>
                    </div>
                    {drawer.opportunities.length === 0 ? (
                      <div className="rounded-[8px] border border-dashed border-border py-6 text-center text-xs text-muted-foreground">
                        暂无商机
                      </div>
                    ) : (
                      <div className="divide-y divide-border rounded-[8px] border border-border">
                        {drawer.opportunities.map((opp) => (
                          <div
                            key={opp.opportunityId}
                            className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-xs"
                          >
                            <div className="min-w-0">
                              <div className="flex items-center gap-2">
                                <span className="truncate text-[13px] font-medium text-foreground">
                                  {opp.opportunityName}
                                </span>
                                <Badge tone={opp.stage === 'WON' ? 'success' : opp.stage === 'LOST' ? 'danger' : 'info'}>
                                  {labelOf(opp.stage, CRM_STAGE_LABELS, '-')}
                                </Badge>
                              </div>
                              <div className="mt-0.5 text-[11px] text-muted-foreground">
                                赢率 {opp.winRate ?? 0}% · 预计签约 {opp.expectedSignDate || '-'} · 负责人{' '}
                                {opp.ownerName || '-'}
                              </div>
                            </div>
                            <span className="shrink-0 text-[13px] font-semibold text-foreground tabular-nums">
                              {formatMoney(opp.expectedAmount)}
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  <div>
                    <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-foreground">
                      <IconFileInvoice className="size-4 text-primary" stroke={1.75} />
                      <span>历史报价单（{drawer.quotes.length}）</span>
                    </div>
                    {drawer.quotes.length === 0 ? (
                      <div className="rounded-[8px] border border-dashed border-border py-6 text-center text-xs text-muted-foreground">
                        暂无报价单
                      </div>
                    ) : (
                      <div className="divide-y divide-border rounded-[8px] border border-border">
                        {drawer.quotes.map((q) => (
                          <div
                            key={q.quoteId}
                            className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-xs"
                          >
                            <div className="min-w-0">
                              <div className="flex items-center gap-2">
                                <span className="truncate text-[13px] font-medium text-foreground">
                                  {q.quoteName}
                                </span>
                                <Badge tone="neutral">{labelOf(q.status, COMMON_STATUS_LABELS, '-')}</Badge>
                              </div>
                              <div className="mt-0.5 text-[11px] text-muted-foreground">
                                {q.quoteNo} · 有效期至 {q.validUntil || '-'}
                              </div>
                            </div>
                            <span className="shrink-0 text-[13px] font-semibold text-foreground tabular-nums">
                              {formatMoney(q.totalAmount)}
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </TabsContent>

                {/* Tab 5: 合同与回款 */}
                <TabsContent value="finance" className="space-y-4 p-5">
                  {drawer.degradedModules.includes('oa-contracts') ? (
                    <Alert variant="warning">
                      <AlertDescription>
                        OA 合同服务当前暂不可用，合同列表已降级展示；下方 CRM 回款计划为实时数据。
                      </AlertDescription>
                    </Alert>
                  ) : null}

                  <div>
                    <div className="mb-2 text-xs font-semibold text-foreground">
                      OA 关联合同（{drawer.contracts.length}）
                    </div>
                    {drawer.contracts.length === 0 ? (
                      <div className="rounded-[8px] border border-dashed border-border py-5 text-center text-xs text-muted-foreground">
                        暂无关联合同
                      </div>
                    ) : (
                      <div className="divide-y divide-border rounded-[8px] border border-border">
                        {drawer.contracts.map((c) => (
                          <div key={c.contractId} className="flex items-center justify-between px-3.5 py-2.5 text-xs">
                            <div className="min-w-0">
                              <div className="truncate text-[13px] font-medium text-foreground">
                                {c.contractName}
                              </div>
                              <div className="text-[11px] text-muted-foreground">{c.contractNo || '-'}</div>
                            </div>
                            <div className="flex items-center gap-2">
                              <Badge tone="info">{labelOf(c.status, COMMON_STATUS_LABELS, '-')}</Badge>
                              <span className="font-semibold tabular-nums">{formatMoney(c.amount)}</span>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  <div>
                    <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-foreground">
                      <IconCoin className="size-4 text-primary" stroke={1.75} />
                      <span>回款计划与实收（{drawer.receivables.length}）</span>
                    </div>
                    {drawer.receivables.length === 0 ? (
                      <div className="rounded-[8px] border border-dashed border-border py-6 text-center text-xs text-muted-foreground">
                        暂无回款计划
                      </div>
                    ) : (
                      <div className="divide-y divide-border rounded-[8px] border border-border">
                        {drawer.receivables.map((rec) => (
                          <div
                            key={rec.receivableId}
                            className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-xs"
                          >
                            <div className="min-w-0">
                              <div className="flex items-center gap-2">
                                <span className="truncate text-[13px] font-medium text-foreground">
                                  {rec.receivableName}
                                </span>
                                <Badge
                                  tone={
                                    Number(rec.outstandingAmount ?? 0) <= 0
                                      ? 'success'
                                      : rec.status === 'OVERDUE'
                                        ? 'danger'
                                        : 'warning'
                                  }
                                >
                                  {labelOf(rec.status, COMMON_STATUS_LABELS, '-')}
                                </Badge>
                              </div>
                              <div className="mt-0.5 text-[11px] text-muted-foreground tabular-nums">
                                应收日 {rec.dueDate || '-'} · 计划 {formatMoney(rec.plannedAmount)} · 已收{' '}
                                {formatMoney(rec.receivedAmount)}
                              </div>
                            </div>
                            <div className="text-right tabular-nums">
                              <div className="text-[11px] text-muted-foreground">待收</div>
                              <div className="font-semibold text-foreground">
                                {formatMoney(rec.outstandingAmount)}
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </TabsContent>

                {/* Tab 6: 信用额度 */}
                <TabsContent value="credit" className="space-y-3 p-5">
                  <div className="flex justify-end">
                    <Button size="xs" onClick={() => setCreditDialogOpen(true)}>
                      <IconShieldCheck className="mr-1 size-3.5" />
                      {drawer.credit ? '申请调整授信额度' : '申请开通授信额度'}
                    </Button>
                  </div>
                  {!drawer.credit ? (
                    <div className="rounded-[8px] border border-dashed border-border py-12 text-center text-xs text-muted-foreground">
                      该客户尚未配置信用授信额度
                    </div>
                  ) : (
                    <div className="space-y-4 rounded-[8px] border border-border bg-card p-4">
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          <IconShieldCheck className="size-5 text-primary" stroke={1.75} />
                          <span className="text-sm font-semibold text-foreground">客户信用授信概况</span>
                        </div>
                        <Badge tone={creditTone(drawer.credit.status).tone} dot size="md">
                          {creditTone(drawer.credit.status).label}
                        </Badge>
                      </div>

                      <div className="grid grid-cols-3 gap-2.5">
                        <div className="rounded-[6px] border border-border bg-slate-50/70 p-3">
                          <div className="text-[11px] text-muted-foreground">授信总额度</div>
                          <div className="mt-1 text-base font-semibold text-foreground tabular-nums">
                            {formatMoney(drawer.credit.creditLimit)}
                          </div>
                        </div>
                        <div className="rounded-[6px] border border-border bg-slate-50/70 p-3">
                          <div className="text-[11px] text-muted-foreground">当前已占用</div>
                          <div className="mt-1 text-base font-semibold text-[var(--warning)] tabular-nums">
                            {formatMoney(drawer.credit.usedAmount)}
                          </div>
                        </div>
                        <div className="rounded-[6px] border border-border bg-slate-50/70 p-3">
                          <div className="text-[11px] text-muted-foreground">剩余可用额度</div>
                          <div className="mt-1 text-base font-semibold text-[var(--success)] tabular-nums">
                            {formatMoney(drawer.credit.availableAmount)}
                          </div>
                        </div>
                      </div>

                      <div className="space-y-1.5">
                        <div className="flex justify-between text-xs text-muted-foreground tabular-nums">
                          <span>信用额度使用率</span>
                          <span className="font-semibold text-foreground">{creditPercent}%</span>
                        </div>
                        <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100">
                          <div
                            style={{ width: `${creditPercent}%` }}
                            className={
                              creditPercent >= 90
                                ? 'h-full rounded-full bg-[var(--error)]'
                                : creditPercent >= 70
                                  ? 'h-full rounded-full bg-[var(--warning)]'
                                  : 'h-full rounded-full bg-primary'
                            }
                          />
                        </div>
                      </div>

                      <div className="grid grid-cols-2 gap-2 border-t border-border pt-3 text-xs text-muted-foreground">
                        <div>逾期阈值：{formatMoney(drawer.credit.overdueThreshold)}</div>
                        <div>
                          有效周期：{drawer.credit.effectiveStart || '-'} 至 {drawer.credit.effectiveEnd || '-'}
                        </div>
                      </div>
                    </div>
                  )}
                </TabsContent>
              </Tabs>
            </>
          ) : (
            <div className="p-8 text-center text-xs text-muted-foreground">未加载到客户详情</div>
          )}
        </SheetContent>
      </Sheet>

      {/* 新建客户 Dialog（480~520px 短表单弹窗） */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>新建客户档案</DialogTitle>
            <DialogDescription>填写核心客户档案信息，创建后自动分配至您的私海客户列表</DialogDescription>
          </DialogHeader>
          <form
            onSubmit={(event) => {
              event.preventDefault();
              if (!createForm.customerName.trim()) {
                toast({ message: '请输入客户名称', state: 'warning' });
                return;
              }
              createMutation.mutate(createForm);
            }}
          >
            <div className="grid grid-cols-2 gap-3 p-5 text-xs">
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-foreground">客户名称 *</label>
                <Input
                  value={createForm.customerName}
                  onChange={(e) => setCreateForm((p) => ({ ...p, customerName: e.target.value }))}
                  placeholder="例如：上海星云数科有限公司"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">客户分层</label>
                <Select
                  value={createForm.levelCode || 'B'}
                  onValueChange={(v) => {
                    if (v) setCreateForm((p) => ({ ...p, levelCode: v }));
                  }}
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="A">A 级（重点）</SelectItem>
                    <SelectItem value="B">B 级（成长）</SelectItem>
                    <SelectItem value="C">C 级（普通）</SelectItem>
                    <SelectItem value="VIP">VIP 战略</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">所属行业</label>
                <Input
                  value={createForm.industry || ''}
                  onChange={(e) => setCreateForm((p) => ({ ...p, industry: e.target.value }))}
                  placeholder="如：企业软件 / 智能制造"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">联系电话</label>
                <Input
                  value={createForm.phone || ''}
                  onChange={(e) => setCreateForm((p) => ({ ...p, phone: e.target.value }))}
                  placeholder="联系电话"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">所在城市</label>
                <Input
                  value={createForm.city || ''}
                  onChange={(e) => setCreateForm((p) => ({ ...p, city: e.target.value }))}
                  placeholder="如：上海"
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-foreground">客户标签</label>
                <Input
                  value={createForm.customerTags || ''}
                  onChange={(e) => setCreateForm((p) => ({ ...p, customerTags: e.target.value }))}
                  placeholder="多个标签用逗号分隔，如：重点,年度大客户"
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-foreground">备注</label>
                <Textarea
                  value={createForm.remark || ''}
                  onChange={(e) => setCreateForm((p) => ({ ...p, remark: e.target.value }))}
                  placeholder="补充背景说明…"
                  className="min-h-16"
                />
              </div>
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                取消
              </Button>
              <Button type="submit" disabled={createMutation.isPending}>
                {createMutation.isPending ? '保存中…' : '确认创建'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <CrmCustomerEditDialog
        open={editOpen}
        onOpenChange={setEditOpen}
        overview={drawer?.overview ?? null}
        canViewPlaintext={Boolean(drawer?.overview.canViewPlaintext)}
        onSuccess={() => {
          setCustomerPlaintext(null);
          void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
          void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId] });
        }}
      />

      <CrmCustomerPoolActionDialog
        mode={poolActionMode}
        customerId={drawer?.overview.customerId ?? null}
        customerName={drawer?.overview.customerName}
        onClose={() => setPoolActionMode(null)}
        onSuccess={() => {
          void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
          void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId] });
        }}
      />

      <CrmCustomerPoolLogsSheet
        open={poolLogsOpen}
        onOpenChange={setPoolLogsOpen}
        customerId={selectedCustomerId ?? undefined}
      />

      {drawer?.overview.customerId ? (
        <>
          <CrmContactFormDialog
            open={contactDialogOpen}
            onOpenChange={setContactDialogOpen}
            customerId={drawer.overview.customerId}
            editing={editingContact}
            canViewPlaintext={Boolean(drawer.overview.canViewContactPlaintext)}
            onSuccess={() => {
              setContactPlaintextMap({});
              void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId] });
              void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
            }}
          />
          <CrmCreditSubmitDialog
            open={creditDialogOpen}
            onOpenChange={setCreditDialogOpen}
            customerId={drawer.overview.customerId}
            credit={drawer.credit}
            onSuccess={() => {
              void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customer-drawer', selectedCustomerId] });
              void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
            }}
          />
        </>
      ) : null}

      <CrmTerritoryDialog open={territoryOpen} onOpenChange={setTerritoryOpen} />

      <CustomFieldsManagerDrawer
        open={fieldsManagerOpen}
        onOpenChange={setFieldsManagerOpen}
        defaultObjectType="CUSTOMER"
        canManage={Boolean(workspaceMetaQuery.data?.canManageFields)}
        onChanged={() => {
          void queryClient.invalidateQueries({ queryKey: ['crm-metadata-workspace', 'CUSTOMER'] });
          void queryClient.invalidateQueries({ queryKey: ['crm-custom-field-matrix'] });
        }}
      />
    </div>
  );
}

export default CrmCustomerWorkspacePage;
