import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCalendarTime,
  IconCheck,
  IconCoin,
  IconEdit,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent } from '@/components/ui/card';
import { SegmentedControl } from '@/components/ui/segmented-control';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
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
  oaProjectApi,
  type ActivityCatalogVO,
  type ProjectVO,
  type TimesheetVO,
} from '@/services/oa/project';

const TIMESHEET_STATUS_META: Record<string, StatusMeta> = {
  DRAFT: { label: '草稿', tone: 'neutral' },
  SUBMITTED: { label: '审批中', tone: 'info' },
  APPROVING: { label: '审批中', tone: 'info' },
  PENDING: { label: '审批中', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已撤回', tone: 'neutral' },
  ACTIVE: { label: '启用中', tone: 'success' },
  DISABLED: { label: '已停用', tone: 'neutral' },
};

const WEEKDAY_LABELS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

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

function formatDateISO(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function getCurrentMondayISO(): string {
  const now = new Date();
  const day = now.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() + diff);
  return formatDateISO(monday);
}

function getWeekDates(weekStartDate?: string | null): string[] {
  const safeStart = typeof weekStartDate === 'string' && weekStartDate.trim() ? weekStartDate.trim() : getCurrentMondayISO();
  const parts = safeStart.split('-').map(Number);
  const base =
    parts.length === 3 && parts.every((n) => Number.isFinite(n))
      ? new Date(parts[0], parts[1] - 1, parts[2])
      : new Date();
  return Array.from({ length: 7 }, (_, i) => {
    const d = new Date(base.getFullYear(), base.getMonth(), base.getDate() + i);
    return formatDateISO(d);
  });
}

interface MatrixRow {
  rowKey: string;
  projectId: string;
  activityCode: string;
  billableFlag: number;
  remark: string;
  hours: string[]; // length 7 for Mon..Sun
}

function createEmptyMatrixRow(defaultProjectId = '', defaultActivityCode = ''): MatrixRow {
  return {
    rowKey: `row-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    projectId: defaultProjectId,
    activityCode: defaultActivityCode,
    billableFlag: 1,
    remark: '',
    hours: ['', '', '', '', '', '', ''],
  };
}

function buildMatrixFromTimesheet(ts: TimesheetVO): MatrixRow[] {
  const entries = ts.entries ?? [];
  if (entries.length === 0) {
    return [createEmptyMatrixRow()];
  }
  const weekDates = getWeekDates(ts.weekStartDate || getCurrentMondayISO());
  const dateIndexMap = new Map(weekDates.map((d, idx) => [d, idx]));
  const grouped = new Map<string, MatrixRow>();

  for (const entry of entries) {
    const pid = String(entry.projectId ?? '');
    const act = entry.activityCode ?? '';
    const bill = entry.billableFlag ?? 1;
    const key = `${pid}__${act}__${bill}`;
    let row = grouped.get(key);
    if (!row) {
      row = {
        rowKey: `row-${key}-${Math.random().toString(36).slice(2, 6)}`,
        projectId: pid,
        activityCode: act,
        billableFlag: bill,
        remark: entry.remark ?? '',
        hours: ['', '', '', '', '', '', ''],
      };
      grouped.set(key, row);
    }
    const dayIdx = dateIndexMap.get(entry.workDate);
    if (dayIdx !== undefined) {
      const current = Number(row.hours[dayIdx] || 0);
      row.hours[dayIdx] = String(Number((current + (Number(entry.hours) || 0)).toFixed(2)));
    }
  }

  return Array.from(grouped.values());
}

interface CatalogFormState {
  catalogId?: number;
  id?: number;
  activityCode: string;
  activityName: string;
  defaultRate: string;
  billableFlag: string;
  status: string;
}

const EMPTY_CATALOG_FORM: CatalogFormState = {
  activityCode: '',
  activityName: '',
  defaultRate: '300',
  billableFlag: '1',
  status: 'ACTIVE',
};

export default function TimesheetCenterPage({ defaultTab = 'timesheet' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['timesheet', 'catalog']);

  // Timesheet list state
  const [statusFilter, setStatusFilter] = React.useState('');
  const [tsPageNum, setTsPageNum] = React.useState(1);
  const [tsPageSize, setTsPageSize] = React.useState(20);

  // Timesheet Matrix Drawer state
  const [drawerOpen, setDrawerOpen] = React.useState(false);
  const [editingTimesheetId, setEditingTimesheetId] = React.useState<number | null>(null);
  const [editingStatus, setEditingStatus] = React.useState<string>('DRAFT');
  const [weekStartDate, setWeekStartDate] = React.useState<string>(getCurrentMondayISO);
  const [matrixRows, setMatrixRows] = React.useState<MatrixRow[]>([createEmptyMatrixRow()]);

  // Catalog state
  const [catalogKeyword, setCatalogKeyword] = React.useState('');
  const [catalogPageNum, setCatalogPageNum] = React.useState(1);
  const [catalogDialogOpen, setCatalogDialogOpen] = React.useState(false);
  const [catalogForm, setCatalogForm] = React.useState<CatalogFormState>(EMPTY_CATALOG_FORM);

  // Queries
  const projectsQuery = useQuery({
    queryKey: ['oa', 'project', 'options'],
    queryFn: () => oaProjectApi.listProjects({ pageNum: 1, pageSize: 100 }),
  });
  const projectOptions = projectsQuery.data?.items ?? [];

  const catalogOptionsQuery = useQuery({
    queryKey: ['oa', 'activity-catalog', 'options'],
    queryFn: () => oaProjectApi.listActivityCatalog({ pageNum: 1, pageSize: 100 }),
  });
  const catalogOptions = catalogOptionsQuery.data?.items ?? [];

  const timesheetsQuery = useQuery({
    queryKey: ['oa', 'timesheets', 'list', statusFilter, tsPageNum, tsPageSize],
    queryFn: () =>
      oaProjectApi.listTimesheets({
        status: statusFilter || undefined,
        pageNum: tsPageNum,
        pageSize: tsPageSize,
      }),
  });

  const timesheetDetailQuery = useQuery({
    queryKey: ['oa', 'timesheets', 'detail', editingTimesheetId],
    queryFn: () => oaProjectApi.getTimesheet(editingTimesheetId!),
    enabled: drawerOpen && editingTimesheetId !== null,
  });

  React.useEffect(() => {
    if (timesheetDetailQuery.data && editingTimesheetId !== null) {
      const detail = timesheetDetailQuery.data;
      setWeekStartDate(detail.weekStartDate || getCurrentMondayISO());
      setEditingStatus(detail.status || 'DRAFT');
      setMatrixRows(buildMatrixFromTimesheet(detail));
    }
  }, [timesheetDetailQuery.data, editingTimesheetId]);

  const catalogListQuery = useQuery({
    queryKey: ['oa', 'activity-catalog', 'list', catalogKeyword, catalogPageNum],
    queryFn: () =>
      oaProjectApi.listActivityCatalog({
        keyword: catalogKeyword.trim() || undefined,
        activityName: catalogKeyword.trim() || undefined,
        pageNum: catalogPageNum,
        pageSize: 20,
      }),
    enabled: activeTab === 'catalog',
  });

  // Week calculations
  const weekDates = React.useMemo(() => getWeekDates(weekStartDate), [weekStartDate]);
  const weekEndDate = weekDates[6];

  const matrixTotals = React.useMemo(() => {
    const daily = [0, 0, 0, 0, 0, 0, 0];
    let total = 0;
    let billable = 0;
    for (const row of matrixRows) {
      for (let i = 0; i < 7; i += 1) {
        const h = Number(row.hours[i]) || 0;
        if (h > 0) {
          daily[i] += h;
          total += h;
          if (row.billableFlag === 1) {
            billable += h;
          }
        }
      }
    }
    return {
      daily: daily.map((n) => Number(n.toFixed(2))),
      total: Number(total.toFixed(2)),
      billable: Number(billable.toFixed(2)),
      nonBillable: Number((total - billable).toFixed(2)),
    };
  }, [matrixRows]);

  const isMatrixReadonly =
    editingTimesheetId !== null &&
    !['DRAFT', 'REJECTED', 'CANCELLED'].includes((editingStatus || 'DRAFT').toUpperCase());

  // Mutations - Timesheet
  const saveTimesheetMutation = useMutation({
    mutationFn: async () => {
      const entries: NonNullable<TimesheetVO['entries']> = [];
      for (const row of matrixRows) {
        if (!row.projectId) continue;
        const proj = projectOptions.find((p) => String(p.projectId) === row.projectId);
        for (let i = 0; i < 7; i += 1) {
          const h = Number(row.hours[i]);
          if (Number.isFinite(h) && h > 0) {
            entries.push({
              projectId: Number(row.projectId),
              projectName: proj?.projectName,
              activityCode: row.activityCode || undefined,
              workDate: weekDates[i],
              hours: Number(h.toFixed(2)),
              billableFlag: row.billableFlag,
              remark: row.remark.trim() || undefined,
            });
          }
        }
      }
      if (entries.length === 0) {
        throw new Error('请至少选择项目并填写一条大于 0 的工时记录');
      }
      return oaProjectApi.saveTimesheet({
        timesheetId: editingTimesheetId ?? undefined,
        weekStartDate,
        weekEndDate,
        totalHours: matrixTotals.total,
        billableHours: matrixTotals.billable,
        entries,
      });
    },
    onSuccess: () => {
      toast.success('周工时已保存');
      setDrawerOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'timesheets'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存周工时失败')),
  });

  const submitTimesheetMutation = useMutation({
    mutationFn: (id: number) => oaProjectApi.submitTimesheet(id),
    onSuccess: () => {
      toast.success('周工时已提交审批');
      queryClient.invalidateQueries({ queryKey: ['oa', 'timesheets'] });
      setDrawerOpen(false);
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交周工时失败')),
  });

  const cancelTimesheetMutation = useMutation({
    mutationFn: (id: number) => oaProjectApi.cancelTimesheet(id),
    onSuccess: () => {
      toast.success('周工时已撤回');
      queryClient.invalidateQueries({ queryKey: ['oa', 'timesheets'] });
      setDrawerOpen(false);
    },
    onError: (err) => toast.error(getErrorMessage(err, '撤回周工时失败')),
  });

  // Mutations - Activity Catalog
  const saveCatalogMutation = useMutation({
    mutationFn: async (form: CatalogFormState) => {
      const payload: Partial<ActivityCatalogVO> = {
        catalogId: form.catalogId,
        id: form.id,
        activityCode: form.activityCode.trim(),
        activityName: form.activityName.trim(),
        defaultRate: form.defaultRate ? Number(form.defaultRate) : 0,
        billableFlag: Number(form.billableFlag),
        status: form.status,
      };
      if (form.catalogId || form.id) {
        return oaProjectApi.updateActivityCatalog(payload);
      }
      return oaProjectApi.saveActivityCatalog(payload);
    },
    onSuccess: () => {
      toast.success(catalogForm.catalogId || catalogForm.id ? '活动费率已更新' : '活动费率已创建');
      setCatalogDialogOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'activity-catalog'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存活动费率失败')),
  });

  // Handlers
  const openNewTimesheet = () => {
    setEditingTimesheetId(null);
    setEditingStatus('DRAFT');
    setWeekStartDate(getCurrentMondayISO());
    setMatrixRows([
      createEmptyMatrixRow(
        projectOptions[0] ? String(projectOptions[0].projectId) : '',
        catalogOptions[0]?.activityCode ?? '',
      ),
    ]);
    setDrawerOpen(true);
  };

  const openEditTimesheet = (row: TimesheetVO) => {
    setEditingTimesheetId(row.timesheetId);
    setEditingStatus(row.status || 'DRAFT');
    setWeekStartDate(row.weekStartDate || getCurrentMondayISO());
    if (row.entries && row.entries.length > 0) {
      setMatrixRows(buildMatrixFromTimesheet(row));
    } else {
      setMatrixRows([createEmptyMatrixRow()]);
    }
    setDrawerOpen(true);
  };

  const updateMatrixRow = (rowKey: string, patch: Partial<MatrixRow>) => {
    setMatrixRows((prev) => prev.map((r) => (r.rowKey === rowKey ? { ...r, ...patch } : r)));
  };

  const updateMatrixHour = (rowKey: string, dayIdx: number, val: string) => {
    setMatrixRows((prev) =>
      prev.map((r) => {
        if (r.rowKey !== rowKey) return r;
        const nextHours = [...r.hours];
        nextHours[dayIdx] = val;
        return { ...r, hours: nextHours };
      }),
    );
  };

  const removeMatrixRow = (rowKey: string) => {
    setMatrixRows((prev) => {
      const next = prev.filter((r) => r.rowKey !== rowKey);
      return next.length > 0 ? next : [createEmptyMatrixRow()];
    });
  };

  const openCreateCatalog = () => {
    setCatalogForm(EMPTY_CATALOG_FORM);
    setCatalogDialogOpen(true);
  };

  const openEditCatalog = (row: ActivityCatalogVO) => {
    setCatalogForm({
      catalogId: row.catalogId,
      id: row.id,
      activityCode: row.activityCode ?? '',
      activityName: row.activityName ?? '',
      defaultRate: row.defaultRate !== undefined && row.defaultRate !== null ? String(row.defaultRate) : '0',
      billableFlag: String(row.billableFlag ?? 1),
      status: row.status ?? 'ACTIVE',
    });
    setCatalogDialogOpen(true);
  };

  // Columns
  const timesheetColumns: DataTableColumn<TimesheetVO>[] = [
    {
      key: 'week',
      title: '工时周期',
      render: (row) => {
        const start = row.weekStartDate || row.startDate || '';
        const end = row.weekEndDate || row.endDate || (start ? getWeekDates(start)[6] : '-');
        return (
          <div className="min-w-0">
            <div className="font-medium tabular-nums text-foreground">
              {start || '-'} ~ {end}
            </div>
            <div className="text-[11px] text-muted-foreground">
              填报人：{row.userName || row.employeeName || '-'} · 单号 {row.timesheetNo || `#${row.timesheetId}`}
            </div>
          </div>
        );
      },
    },
    {
      key: 'totalHours',
      title: '总工时',
      align: 'right',
      width: 110,
      render: (row) => (
        <span className="font-semibold tabular-nums text-foreground">{row.totalHours ?? 0} h</span>
      ),
    },
    {
      key: 'billableHours',
      title: '计费工时',
      align: 'right',
      width: 110,
      render: (row) => (
        <span className="tabular-nums text-primary">{row.billableHours ?? 0} h</span>
      ),
    },
    {
      key: 'billableRatio',
      title: '计费占比',
      align: 'right',
      width: 100,
      render: (row) => {
        const total = Number(row.totalHours ?? 0);
        const bill = Number(row.billableHours ?? 0);
        const ratio = total > 0 ? ((bill / total) * 100).toFixed(0) : '0';
        return <Badge tone="neutral">{ratio}%</Badge>;
      },
    },
    {
      key: 'status',
      title: '审批状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, TIMESHEET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 185,
      align: 'right',
      render: (row) => {
        const st = (row.status || 'DRAFT').toUpperCase();
        const canSubmit = st === 'DRAFT' || st === 'REJECTED' || st === 'CANCELLED';
        const canCancel = st === 'SUBMITTED' || st === 'APPROVING' || st === 'PENDING';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button
              type="button"
              variant="outline"
              size="xs"
              onClick={() => openEditTimesheet(row)}
            >
              {canSubmit ? '填报矩阵' : '查看矩阵'}
            </Button>
            {canSubmit ? (
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={submitTimesheetMutation.isPending}
                onClick={() => submitTimesheetMutation.mutate(row.timesheetId)}
              >
                <IconSend className="size-3" stroke={1.75} />
                提交
              </Button>
            ) : null}
            {canCancel ? (
              <Button
                type="button"
                variant="ghost"
                size="xs"
                disabled={cancelTimesheetMutation.isPending}
                onClick={() => cancelTimesheetMutation.mutate(row.timesheetId)}
              >
                <IconBan className="size-3" stroke={1.75} />
                撤回
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const catalogColumns: DataTableColumn<ActivityCatalogVO>[] = [
    {
      key: 'activityCode',
      title: '活动编码',
      width: 140,
      render: (row) => <Badge tone="neutral">{row.activityCode}</Badge>,
    },
    {
      key: 'activityName',
      title: '活动名称',
      render: (row) => <span className="font-medium text-foreground">{row.activityName}</span>,
    },
    {
      key: 'defaultRate',
      title: '默认小时费率',
      align: 'right',
      width: 140,
      render: (row) => (
        <span className="font-semibold tabular-nums text-foreground">
          {formatMoney(row.defaultRate)} / h
        </span>
      ),
    },
    {
      key: 'billableFlag',
      title: '默认计费属性',
      width: 120,
      render: (row) =>
        row.billableFlag === 1 ? (
          <Badge tone="success">可计费</Badge>
        ) : (
          <Badge tone="neutral">非计费</Badge>
        ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status || 'ACTIVE', TIMESHEET_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 90,
      align: 'right',
      render: (row) => (
        <Button
          type="button"
          variant="ghost"
          size="icon-xs"
          onClick={() => openEditCatalog(row)}
          title="编辑活动费率"
        >
          <IconEdit className="size-3.5" stroke={1.75} />
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="周工时矩阵与活动费率中心"
        subtitle="按周填报项目工时矩阵并统一维护活动计费标准"
        extraLeft={
          <SegmentedControl<'timesheet' | 'catalog'>
            size="sm"
            value={activeTab === 'catalog' ? 'catalog' : 'timesheet'}
            onChange={(v) => setActiveTab(v)}
            options={[
              { value: 'timesheet', label: '周工时矩阵与提交', icon: <IconCalendarTime className="size-3.5" stroke={1.75} />, count: timesheetsQuery.data?.total ?? 0 },
              { value: 'catalog', label: '活动费率目录', icon: <IconCoin className="size-3.5" stroke={1.75} />, count: catalogListQuery.data?.total ?? 0 },
            ]}
          />
        }
        actions={
          <>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => {
                queryClient.invalidateQueries({ queryKey: ['oa', 'timesheets'] });
                queryClient.invalidateQueries({ queryKey: ['oa', 'activity-catalog'] });
              }}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'timesheet' ? (
              <Button type="button" size="sm" onClick={openNewTimesheet}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建周工时
              </Button>
            ) : (
              <Button type="button" size="sm" onClick={openCreateCatalog}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建活动费率
              </Button>
            )}
          </>
        }
        filterBar={
          activeTab === 'timesheet' ? (
            <>
              <div className="w-40">
                <Select
                  value={statusFilter || '__ALL__'}
                  onValueChange={(v) => {
                    const next = String(v ?? '');
                    setStatusFilter(next === '__ALL__' ? '' : next);
                    setTsPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {statusFilter
                        ? getStatusMeta(statusFilter, TIMESHEET_STATUS_META).label
                        : '全部审批状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部审批状态</SelectItem>
                    <SelectItem value="DRAFT">草稿</SelectItem>
                    <SelectItem value="SUBMITTED">审批中</SelectItem>
                    <SelectItem value="APPROVED">已通过</SelectItem>
                    <SelectItem value="REJECTED">已驳回</SelectItem>
                    <SelectItem value="CANCELLED">已撤回</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="text-xs text-muted-foreground">
                点击周工时行打开周一至周日项目工时填报矩阵
              </div>
            </>
          ) : (
            <>
              <div className="relative w-60">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={catalogKeyword}
                  onChange={(e) => {
                    setCatalogKeyword(e.target.value);
                    setCatalogPageNum(1);
                  }}
                  placeholder="搜索活动编码 / 名称"
                  className="pl-8"
                />
              </div>
              <div className="text-xs text-muted-foreground">
                活动费率用于项目人工成本自动核算与毛利分析
              </div>
            </>
          )
        }
      />

      {activeTab === 'timesheet' ? (
        <div className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={timesheetColumns}
            data={timesheetsQuery.data?.items ?? []}
            rowKey={(row) => row.timesheetId}
            loading={timesheetsQuery.isLoading}
            pageNum={tsPageNum}
            pageSize={tsPageSize}
            total={timesheetsQuery.data?.total ?? 0}
            onPageChange={setTsPageNum}
            onPageSizeChange={(size) => {
              setTsPageSize(size);
              setTsPageNum(1);
            }}
            activeRowKey={drawerOpen ? editingTimesheetId : null}
            onRowClick={openEditTimesheet}
            emptyTitle="暂无周工时记录"
            emptyDescription="点击右上角新建周工时，按项目与活动类型填报本周工时"
          />
        </div>
      ) : (
        <div className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={catalogColumns}
            data={catalogListQuery.data?.items ?? []}
            rowKey={(row, idx) => row.catalogId ?? row.id ?? row.activityCode ?? idx}
            loading={catalogListQuery.isLoading}
            pageNum={catalogPageNum}
            pageSize={20}
            total={catalogListQuery.data?.total ?? 0}
            onPageChange={setCatalogPageNum}
            emptyTitle="暂无活动费率目录"
            emptyDescription="点击新建活动费率，配置研发、咨询、实施等标准工时单价"
          />
        </div>
      )}

      {/* 周工时矩阵填报抽屉（纯 CSS Grid 矩阵，禁用原生 table） */}
      <DetailDrawer
        open={drawerOpen}
        onOpenChange={setDrawerOpen}
        title={editingTimesheetId ? `周工时矩阵 #${editingTimesheetId}` : '新建周工时矩阵'}
        description={`周期：${weekStartDate} 至 ${weekEndDate}`}
        size="xl"
        headerExtra={
          <Badge tone={mapTone(getStatusMeta(editingStatus, TIMESHEET_STATUS_META).tone)} dot>
            {getStatusMeta(editingStatus, TIMESHEET_STATUS_META).label}
          </Badge>
        }
        footer={
          <>
            <Button type="button" variant="outline" size="sm" onClick={() => setDrawerOpen(false)}>
              关闭
            </Button>
            {editingTimesheetId &&
            ['SUBMITTED', 'APPROVING', 'PENDING'].includes(editingStatus.toUpperCase()) ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={cancelTimesheetMutation.isPending}
                onClick={() => cancelTimesheetMutation.mutate(editingTimesheetId)}
              >
                <IconBan className="size-3.5" stroke={1.75} />
                撤回审批
              </Button>
            ) : null}
            {!isMatrixReadonly ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={saveTimesheetMutation.isPending}
                onClick={() => saveTimesheetMutation.mutate()}
              >
                <IconCheck className="size-3.5" stroke={1.75} />
                {saveTimesheetMutation.isPending ? '保存中...' : '保存草稿'}
              </Button>
            ) : null}
            {editingTimesheetId && !isMatrixReadonly ? (
              <Button
                type="button"
                size="sm"
                disabled={submitTimesheetMutation.isPending}
                onClick={() => submitTimesheetMutation.mutate(editingTimesheetId)}
              >
                <IconSend className="size-3.5" stroke={1.75} />
                提交审批
              </Button>
            ) : null}
          </>
        }
      >
        {timesheetDetailQuery.isLoading && editingTimesheetId !== null ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载周工时明细...</div>
        ) : (
          <div className="space-y-4">
            {/* 顶部周期与统计卡 */}
            <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">周起始日（周一）</div>
                  <Input
                    type="date"
                    disabled={isMatrixReadonly}
                    value={weekStartDate}
                    onChange={(e) => setWeekStartDate(e.target.value)}
                    className="mt-1 h-7 text-xs"
                  />
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">本周总工时</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-foreground">
                    {matrixTotals.total} h
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">计费工时</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-primary">
                    {matrixTotals.billable} h
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="p-3">
                  <div className="text-[11px] text-muted-foreground">非计费工时</div>
                  <div className="mt-1 text-lg font-semibold tabular-nums text-muted-foreground">
                    {matrixTotals.nonBillable} h
                  </div>
                </CardContent>
              </Card>
            </div>

            {/* 矩阵操作栏 */}
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-foreground">项目 × 活动周工时明细</span>
              {!isMatrixReadonly ? (
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() =>
                    setMatrixRows((prev) => [
                      ...prev,
                      createEmptyMatrixRow(
                        projectOptions[0] ? String(projectOptions[0].projectId) : '',
                        catalogOptions[0]?.activityCode ?? '',
                      ),
                    ])
                  }
                >
                  <IconPlus className="size-3.5" stroke={1.75} />
                  添加工时行
                </Button>
              ) : null}
            </div>

            {/* 响应式横向滚动 CSS Grid 矩阵（手机端自动切为按日切换卡片录入） */}
            <MobileOrDesktopTimesheetGrid
              weekDates={weekDates}
              weekdayLabels={WEEKDAY_LABELS}
              matrixRows={matrixRows}
              matrixTotals={matrixTotals}
              projectOptions={projectOptions}
              catalogOptions={catalogOptions}
              isMatrixReadonly={isMatrixReadonly}
              updateMatrixRow={updateMatrixRow}
              updateMatrixHour={updateMatrixHour}
              removeMatrixRow={removeMatrixRow}
            >
            <div className="overflow-x-auto rounded-[8px] border border-border bg-card">
              <div className="min-w-[820px]">
                {/* 表头 */}
                <div className="grid grid-cols-[180px_130px_72px_repeat(7,1fr)_64px_36px] items-center gap-1.5 border-b border-border bg-muted/30 px-2.5 py-2 text-[11px] font-medium text-muted-foreground">
                  <div>归属项目 *</div>
                  <div>活动类型</div>
                  <div className="text-center">计费</div>
                  {weekDates.map((d, idx) => (
                    <div key={d} className="text-center tabular-nums">
                      <div className="text-foreground">{WEEKDAY_LABELS[idx]}</div>
                      <div className="text-[10px] text-muted-foreground">{d.slice(5)}</div>
                    </div>
                  ))}
                  <div className="text-right">小计</div>
                  <div />
                </div>

                {/* 矩阵行 */}
                <div className="divide-y divide-border">
                  {matrixRows.map((row) => {
                    const rowSum = Number(
                      row.hours.reduce((acc, v) => acc + (Number(v) || 0), 0).toFixed(2),
                    );
                    return (
                      <div
                        key={row.rowKey}
                        className="grid grid-cols-[180px_130px_72px_repeat(7,1fr)_64px_36px] items-center gap-1.5 px-2.5 py-2 text-xs"
                      >
                        <Select
                          disabled={isMatrixReadonly}
                          value={row.projectId || '__NONE__'}
                          onValueChange={(v) => {
                            const val = String(v ?? '');
                            updateMatrixRow(row.rowKey, { projectId: val === '__NONE__' ? '' : val });
                          }}
                        >
                          <SelectTrigger>
                            <SelectValue>
                              {projectOptions.find((p) => String(p.projectId) === row.projectId)
                                ?.projectName || '选择项目'}
                            </SelectValue>
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="__NONE__">选择项目</SelectItem>
                            {projectOptions.map((p) => (
                              <SelectItem key={p.projectId} value={String(p.projectId)}>
                                {p.projectName}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>

                        <Select
                          disabled={isMatrixReadonly}
                          value={row.activityCode || '__NONE__'}
                          onValueChange={(v) => {
                            const val = String(v ?? '');
                            const found = catalogOptions.find((c) => c.activityCode === val);
                            updateMatrixRow(row.rowKey, {
                              activityCode: val === '__NONE__' ? '' : val,
                              billableFlag: found?.billableFlag ?? row.billableFlag,
                            });
                          }}
                        >
                          <SelectTrigger>
                            <SelectValue>
                              {catalogOptions.find((c) => c.activityCode === row.activityCode)
                                ?.activityName ||
                                row.activityCode ||
                                '选择活动'}
                            </SelectValue>
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="__NONE__">默认活动</SelectItem>
                            {catalogOptions.map((c) => (
                              <SelectItem key={c.activityCode} value={c.activityCode}>
                                {c.activityName}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>

                        <div className="flex justify-center">
                          <Button
                            type="button"
                            size="xs"
                            variant={row.billableFlag === 1 ? 'default' : 'outline'}
                            disabled={isMatrixReadonly}
                            onClick={() =>
                              updateMatrixRow(row.rowKey, {
                                billableFlag: row.billableFlag === 1 ? 0 : 1,
                              })
                            }
                          >
                            {row.billableFlag === 1 ? '计费' : '内部'}
                          </Button>
                        </div>

                        {row.hours.map((val, dayIdx) => (
                          <Input
                            key={dayIdx}
                            type="number"
                            min={0}
                            max={24}
                            step="0.5"
                            disabled={isMatrixReadonly}
                            value={val}
                            onChange={(e) => updateMatrixHour(row.rowKey, dayIdx, e.target.value)}
                            placeholder="0"
                            className="h-7 px-1.5 text-center tabular-nums"
                          />
                        ))}

                        <div className="text-right font-semibold tabular-nums text-foreground">
                          {rowSum}h
                        </div>

                        <div className="flex justify-end">
                          {!isMatrixReadonly ? (
                            <Button
                              type="button"
                              variant="ghost"
                              size="icon-xs"
                              className="text-destructive hover:text-destructive"
                              onClick={() => removeMatrixRow(row.rowKey)}
                              title="删除行"
                            >
                              <IconTrash className="size-3.5" stroke={1.75} />
                            </Button>
                          ) : null}
                        </div>
                      </div>
                    );
                  })}
                </div>

                {/* 底部每日合计 */}
                <div className="grid grid-cols-[180px_130px_72px_repeat(7,1fr)_64px_36px] items-center gap-1.5 border-t border-border bg-muted/30 px-2.5 py-2 text-xs font-semibold">
                  <div className="col-span-3 text-muted-foreground">每日工时合计</div>
                  {matrixTotals.daily.map((sum, idx) => (
                    <div key={idx} className="text-center tabular-nums text-foreground">
                      {sum}h
                    </div>
                  ))}
                  <div className="text-right tabular-nums text-primary">{matrixTotals.total}h</div>
                  <div />
                </div>
              </div>
            </div>
            </MobileOrDesktopTimesheetGrid>
          </div>
        )}
      </DetailDrawer>

      {/* 新建 / 编辑活动费率 Dialog */}
      <Dialog open={catalogDialogOpen} onOpenChange={setCatalogDialogOpen}>
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>
              {catalogForm.catalogId || catalogForm.id ? '编辑活动费率' : '新建活动费率'}
            </DialogTitle>
            <DialogDescription>定义标准工时活动编码、小时费率及默认计费规则。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">活动编码 *</label>
              <Input
                value={catalogForm.activityCode}
                disabled={Boolean(catalogForm.catalogId || catalogForm.id)}
                onChange={(e) => setCatalogForm((p) => ({ ...p, activityCode: e.target.value }))}
                placeholder="如：DEV / ARCH / QA"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">活动名称 *</label>
              <Input
                value={catalogForm.activityName}
                onChange={(e) => setCatalogForm((p) => ({ ...p, activityName: e.target.value }))}
                placeholder="如：研发开发 / 架构咨询"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">默认小时费率（元/h）</label>
              <Input
                type="number"
                min={0}
                step="10"
                value={catalogForm.defaultRate}
                onChange={(e) => setCatalogForm((p) => ({ ...p, defaultRate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">计费属性</label>
              <Select
                value={catalogForm.billableFlag}
                onValueChange={(v) => setCatalogForm((p) => ({ ...p, billableFlag: String(v ?? '1') }))}
              >
                <SelectTrigger>
                  <SelectValue>{catalogForm.billableFlag === '1' ? '可计费' : '非计费'}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="1">可计费</SelectItem>
                  <SelectItem value="0">非计费</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">启用状态</label>
              <Select
                value={catalogForm.status}
                onValueChange={(v) => setCatalogForm((p) => ({ ...p, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {getStatusMeta(catalogForm.status, TIMESHEET_STATUS_META).label}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ACTIVE">启用中</SelectItem>
                  <SelectItem value="DISABLED">已停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setCatalogDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={
                !catalogForm.activityCode.trim() ||
                !catalogForm.activityName.trim() ||
                saveCatalogMutation.isPending
              }
              onClick={() => saveCatalogMutation.mutate(catalogForm)}
            >
              {saveCatalogMutation.isPending ? '保存中...' : '保存'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

interface MobileOrDesktopTimesheetGridProps {
  weekDates: string[];
  weekdayLabels: string[];
  matrixRows: MatrixRow[];
  matrixTotals: { daily: number[]; total: number };
  projectOptions: ProjectVO[];
  catalogOptions: ActivityCatalogVO[];
  isMatrixReadonly: boolean;
  updateMatrixRow: (rowKey: string, patch: Partial<MatrixRow>) => void;
  updateMatrixHour: (rowKey: string, dayIdx: number, value: string) => void;
  removeMatrixRow: (rowKey: string) => void;
  children: React.ReactNode;
}

function MobileOrDesktopTimesheetGrid({
  weekDates,
  weekdayLabels,
  matrixRows,
  matrixTotals,
  projectOptions,
  catalogOptions,
  isMatrixReadonly,
  updateMatrixRow,
  updateMatrixHour,
  removeMatrixRow,
  children,
}: MobileOrDesktopTimesheetGridProps) {
  const isMobile = useBreakpoint() === 'mobile';
  const [activeDayIdx, setActiveDayIdx] = React.useState<number>(0);

  if (!isMobile) {
    return <>{children}</>;
  }

  const safeDayIdx = Math.min(Math.max(activeDayIdx, 0), Math.max(weekDates.length - 1, 0));

  return (
    <div data-slot="timesheet-mobile-daily" className="space-y-3">
      <div className="grid grid-cols-7 gap-1 rounded-[12px] border border-border bg-card p-1.5">
        {weekDates.map((dateStr, idx) => {
          const active = idx === safeDayIdx;
          const daySum = matrixTotals.daily[idx] ?? 0;
          return (
            <button
              key={dateStr}
              type="button"
              onClick={() => setActiveDayIdx(idx)}
              className={`flex min-h-14 cursor-pointer flex-col items-center justify-center gap-0.5 rounded-[8px] px-0.5 py-1 text-center transition-colors ${
                active
                  ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                  : 'text-foreground hover:bg-muted/60'
              }`}
            >
              <span className="text-[10px] opacity-80">{(weekdayLabels[idx] || '').replace('周', '')}</span>
              <span className="text-xs font-semibold tabular-nums">{dateStr.slice(8)}</span>
              <span className="font-mono text-[10px] tabular-nums opacity-85">{daySum}h</span>
            </button>
          );
        })}
      </div>

      <div className="flex items-center justify-between rounded-[10px] border border-border bg-muted/25 px-3 py-2 text-xs">
        <span className="font-medium text-foreground">
          {weekdayLabels[safeDayIdx]}（{weekDates[safeDayIdx]}）当日合计：{matrixTotals.daily[safeDayIdx] ?? 0}h
        </span>
        <span className="font-semibold text-primary tabular-nums">整周：{matrixTotals.total}h</span>
      </div>

      <div className="space-y-2.5">
        {matrixRows.map((row, idx) => {
          const rowSum = Number(row.hours.reduce((acc, v) => acc + (Number(v) || 0), 0).toFixed(2));
          return (
            <div key={row.rowKey} className="space-y-2.5 rounded-[12px] border border-border bg-card p-3 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold text-foreground">工时项 #{idx + 1}（本周小计 {rowSum}h）</span>
                <div className="flex items-center gap-1.5">
                  <Button
                    type="button"
                    size="xs"
                    variant={row.billableFlag === 1 ? 'default' : 'outline'}
                    disabled={isMatrixReadonly}
                    onClick={() => updateMatrixRow(row.rowKey, { billableFlag: row.billableFlag === 1 ? 0 : 1 })}
                  >
                    {row.billableFlag === 1 ? '计费' : '内部'}
                  </Button>
                  {!isMatrixReadonly ? (
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      className="text-destructive"
                      aria-label="删除工时行"
                      onClick={() => removeMatrixRow(row.rowKey)}
                    >
                      <IconTrash className="size-3.5" stroke={1.75} />
                    </Button>
                  ) : null}
                </div>
              </div>

              <div className="space-y-1">
                <label className="text-[11px] text-muted-foreground">归属项目 *</label>
                <Select
                  disabled={isMatrixReadonly}
                  value={row.projectId || '__NONE__'}
                  onValueChange={(v) => {
                    const val = String(v ?? '');
                    updateMatrixRow(row.rowKey, { projectId: val === '__NONE__' ? '' : val });
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {projectOptions.find((p) => String(p.projectId) === row.projectId)?.projectName || '选择项目'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">选择项目</SelectItem>
                    {projectOptions.map((p) => (
                      <SelectItem key={p.projectId} value={String(p.projectId)}>
                        {p.projectName}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div className="space-y-1">
                  <label className="text-[11px] text-muted-foreground">活动类型</label>
                  <Select
                    disabled={isMatrixReadonly}
                    value={row.activityCode || '__NONE__'}
                    onValueChange={(v) => {
                      const val = String(v ?? '');
                      const found = catalogOptions.find((c) => c.activityCode === val);
                      updateMatrixRow(row.rowKey, {
                        activityCode: val === '__NONE__' ? '' : val,
                        billableFlag: found?.billableFlag ?? row.billableFlag,
                      });
                    }}
                  >
                    <SelectTrigger>
                      <SelectValue>
                        {catalogOptions.find((c) => c.activityCode === row.activityCode)?.activityName ||
                          row.activityCode ||
                          '选择活动'}
                      </SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="__NONE__">默认活动</SelectItem>
                      {catalogOptions.map((c) => (
                        <SelectItem key={c.activityCode} value={c.activityCode}>
                          {c.activityName}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>

                <div className="space-y-1">
                  <label className="text-[11px] text-muted-foreground">
                    {weekdayLabels[safeDayIdx]}工时 (小时)
                  </label>
                  <Input
                    type="number"
                    min={0}
                    max={24}
                    step="0.5"
                    disabled={isMatrixReadonly}
                    value={row.hours[safeDayIdx] ?? ''}
                    onChange={(e) => updateMatrixHour(row.rowKey, safeDayIdx, e.target.value)}
                    placeholder="0"
                    className="h-9 text-center font-mono text-sm tabular-nums"
                  />
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
