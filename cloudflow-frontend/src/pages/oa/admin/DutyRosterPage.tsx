import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowsExchange,
  IconChevronLeft,
  IconChevronRight,
  IconEdit,
  IconLayoutGrid,
  IconList,
  IconLogin,
  IconLogout,
  IconPlus,
  IconRefresh,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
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
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  getStatusMeta,
  type BadgeTone as OaBadgeTone,
  type StatusMeta,
} from '@/services/oa/common';
import { oaDutyApi, type DutyScheduleVO } from '@/services/oa/admin';

type RosterViewMode = 'calendar' | 'list';

const WEEKDAY_HEADERS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

const SHIFT_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'DAY', label: '白班' },
  { value: 'NIGHT', label: '夜班' },
  { value: 'FULL', label: '全天班' },
];

const DUTY_STATUS_META: Record<string, StatusMeta> = {
  SCHEDULED: { label: '已排班', tone: 'info' },
  CHECKED_IN: { label: '值班中', tone: 'brand' },
  COMPLETED: { label: '已完成', tone: 'success' },
  SWAPPED: { label: '已换班', tone: 'warning' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
};

const DUTY_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部状态' },
  { value: 'SCHEDULED', label: '已排班' },
  { value: 'CHECKED_IN', label: '值班中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'SWAPPED', label: '已换班' },
  { value: 'CANCELLED', label: '已取消' },
];

function toUiTone(tone: OaBadgeTone): BadgeTone {
  return tone === 'brand' ? 'purple' : tone;
}

function shiftLabel(shift?: string): string {
  const key = (shift || '').toUpperCase();
  if (key === 'DAY') return '白班';
  if (key === 'NIGHT') return '夜班';
  if (key === 'FULL') return '全天班';
  return shift || '常规班';
}

function pad2(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

function buildMonthGrid(year: number, month: number) {
  const firstDay = new Date(year, month - 1, 1);
  const daysInMonth = new Date(year, month, 0).getDate();
  const startWeekday = (firstDay.getDay() + 6) % 7;

  const cells: Array<{ dateStr: string | null; dayNum: number | null }> = [];
  for (let i = 0; i < startWeekday; i += 1) {
    cells.push({ dateStr: null, dayNum: null });
  }
  for (let d = 1; d <= daysInMonth; d += 1) {
    cells.push({
      dateStr: `${year}-${pad2(month)}-${pad2(d)}`,
      dayNum: d,
    });
  }
  while (cells.length % 7 !== 0) {
    cells.push({ dateStr: null, dayNum: null });
  }
  return cells;
}

interface DutyFormState {
  scheduleId?: number;
  dutyDate: string;
  shiftType: string;
  deptName: string;
  userId: string;
  userName: string;
  backupUserId: string;
  backupUserName: string;
  remark: string;
}

export default function DutyRosterPage() {
  const queryClient = useQueryClient();

  const now = React.useMemo(() => new Date(), []);
  const todayStr = React.useMemo(
    () => `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())}`,
    [now],
  );

  const [year, setYear] = React.useState<number>(now.getFullYear());
  const [month, setMonth] = React.useState<number>(now.getMonth() + 1);
  const [rosterView, setRosterView] = React.useState<RosterViewMode>('calendar');
  const [dutyStatusFilter, setDutyStatusFilter] = React.useState<string>('ALL');
  const [dutyPageNum, setDutyPageNum] = React.useState<number>(1);
  const [dutyPageSize] = React.useState<number>(15);

  const shiftMonth = (delta: number) => {
    const d = new Date(year, month - 1 + delta, 1);
    setYear(d.getFullYear());
    setMonth(d.getMonth() + 1);
  };

  const resetToCurrentMonth = () => {
    setYear(now.getFullYear());
    setMonth(now.getMonth() + 1);
  };

  const calendarQuery = useQuery({
    queryKey: ['oa', 'duty', 'calendar', year, month],
    queryFn: () => oaDutyApi.calendar(year, month),
    enabled: rosterView === 'calendar',
  });

  const dutyListQuery = useQuery({
    queryKey: ['oa', 'duty', 'list', dutyStatusFilter, dutyPageNum, dutyPageSize],
    queryFn: () =>
      oaDutyApi.list({
        status: dutyStatusFilter === 'ALL' ? undefined : dutyStatusFilter,
        pageNum: dutyPageNum,
        pageSize: dutyPageSize,
      }),
    enabled: rosterView === 'list',
    placeholderData: (prev) => prev,
  });

  const monthCells = React.useMemo(() => buildMonthGrid(year, month), [year, month]);

  const calendarByDate = React.useMemo(() => {
    const list: DutyScheduleVO[] = Array.isArray(calendarQuery.data) ? calendarQuery.data : [];
    const map = new Map<string, DutyScheduleVO[]>();
    for (const item of list) {
      if (
        dutyStatusFilter !== 'ALL' &&
        (item.status || '').toUpperCase() !== dutyStatusFilter
      ) {
        continue;
      }
      const key = (item.dutyDate || '').slice(0, 10);
      const bucket = map.get(key) ?? [];
      bucket.push(item);
      map.set(key, bucket);
    }
    return map;
  }, [calendarQuery.data, dutyStatusFilter]);

  const [selectedDuty, setSelectedDuty] = React.useState<DutyScheduleVO | null>(null);

  const [dutyDialogOpen, setDutyDialogOpen] = React.useState(false);
  const [dutyForm, setDutyForm] = React.useState<DutyFormState>({
    dutyDate: todayStr,
    shiftType: 'DAY',
    deptName: '',
    userId: '',
    userName: '',
    backupUserId: '',
    backupUserName: '',
    remark: '',
  });

  const openCreateDuty = (presetDate?: string) => {
    setDutyForm({
      dutyDate: presetDate || todayStr,
      shiftType: 'DAY',
      deptName: '',
      userId: '',
      userName: '',
      backupUserId: '',
      backupUserName: '',
      remark: '',
    });
    setDutyDialogOpen(true);
  };

  const openEditDuty = (row: DutyScheduleVO) => {
    setDutyForm({
      scheduleId: row.scheduleId,
      dutyDate: (row.dutyDate || todayStr).slice(0, 10),
      shiftType: (row.shiftType || 'DAY').toUpperCase(),
      deptName: row.deptName || '',
      userId: row.userId ? String(row.userId) : '',
      userName: row.userName || '',
      backupUserId: row.backupUserId ? String(row.backupUserId) : '',
      backupUserName: row.backupUserName || '',
      remark: row.remark || '',
    });
    setDutyDialogOpen(true);
  };

  const saveDutyMutation = useMutation({
    mutationFn: () => {
      if (!dutyForm.dutyDate) throw new Error('请选择值班日期');
      if (!dutyForm.userName.trim()) throw new Error('请选择值班人');
      const payload: Partial<DutyScheduleVO> = {
        scheduleId: dutyForm.scheduleId,
        dutyDate: dutyForm.dutyDate,
        shiftType: dutyForm.shiftType,
        deptName: dutyForm.deptName.trim() || undefined,
        userId: dutyForm.userId ? Number(dutyForm.userId) : undefined,
        userName: dutyForm.userName.trim(),
        backupUserId: dutyForm.backupUserId ? Number(dutyForm.backupUserId) : undefined,
        backupUserName: dutyForm.backupUserName.trim() || undefined,
        remark: dutyForm.remark.trim() || undefined,
      };
      return dutyForm.scheduleId ? oaDutyApi.update(payload) : oaDutyApi.create(payload);
    },
    onSuccess: () => {
      toast.success(dutyForm.scheduleId ? '值班排班已更新' : '值班排班已创建');
      setDutyDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存值班排班失败')),
  });

  const dutyCheckInMutation = useMutation({
    mutationFn: (id: number) => oaDutyApi.checkIn(id),
    onSuccess: () => {
      toast.success('值班签到成功');
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '值班签到失败')),
  });

  const dutyCheckOutMutation = useMutation({
    mutationFn: (id: number) => oaDutyApi.checkOut(id),
    onSuccess: () => {
      toast.success('值班签退成功');
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '值班签退失败')),
  });

  const [deleteDutyTarget, setDeleteDutyTarget] = React.useState<DutyScheduleVO | null>(null);
  const deleteDutyMutation = useMutation({
    mutationFn: (id: number) => oaDutyApi.remove([id]),
    onSuccess: () => {
      toast.success('排班已删除');
      setDeleteDutyTarget(null);
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除排班失败')),
  });

  const [swapTarget, setSwapTarget] = React.useState<DutyScheduleVO | null>(null);
  const [swapForm, setSwapForm] = React.useState({
    backupUserId: '',
    backupUserName: '',
    reason: '',
  });

  const openSwapDialog = (row: DutyScheduleVO) => {
    setSwapTarget(row);
    setSwapForm({
      backupUserId: row.backupUserId ? String(row.backupUserId) : '',
      backupUserName: row.backupUserName || '',
      reason: '',
    });
  };

  const swapDutyMutation = useMutation({
    mutationFn: () => {
      if (!swapTarget) throw new Error('未选择排班记录');
      const uid = Number(swapForm.backupUserId);
      if (!Number.isFinite(uid) || uid <= 0) throw new Error('请选择有效的替班人');
      if (!swapForm.backupUserName.trim()) throw new Error('请选择替班人');
      return oaDutyApi.swap(swapTarget.scheduleId, {
        backupUserId: uid,
        backupUserName: swapForm.backupUserName.trim(),
        reason: swapForm.reason.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('换班操作已完成');
      setSwapTarget(null);
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '换班申请失败')),
  });

  const dutyColumns: DataTableColumn<DutyScheduleVO>[] = [
    {
      key: 'dutyDate',
      title: '值班日期',
      width: 120,
      render: (row) => (
        <span className="font-medium tabular-nums text-foreground">
          {(row.dutyDate || '-').slice(0, 10)}
        </span>
      ),
    },
    {
      key: 'shiftType',
      title: '班次',
      width: 90,
      render: (row) => <Badge tone="info">{shiftLabel(row.shiftType)}</Badge>,
    },
    {
      key: 'deptName',
      title: '部门',
      width: 140,
      render: (row) => <span className="text-xs text-foreground">{row.deptName || '-'}</span>,
    },
    {
      key: 'userName',
      title: '值班人 / 替班人',
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">{row.userName || '-'}</div>
          {row.backupUserName ? (
            <div className="text-muted-foreground">替班：{row.backupUserName}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'checkTimes',
      title: '签到 / 签退',
      width: 170,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>签入：{row.checkInTime ? row.checkInTime.slice(11, 16) : '-'}</div>
          <div>签退：{row.checkOutTime ? row.checkOutTime.slice(11, 16) : '-'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const st = getStatusMeta(row.status || 'SCHEDULED', DUTY_STATUS_META);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 260,
      align: 'right',
      render: (row) => {
        const st = (row.status || 'SCHEDULED').toUpperCase();
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="xs" onClick={() => openEditDuty(row)}>
              编辑
            </Button>
            {st === 'SCHEDULED' || st === 'SWAPPED' ? (
              <Button
                variant="outline"
                size="xs"
                disabled={dutyCheckInMutation.isPending}
                onClick={() => dutyCheckInMutation.mutate(row.scheduleId)}
              >
                签到
              </Button>
            ) : null}
            {st === 'CHECKED_IN' ? (
              <Button
                variant="outline"
                size="xs"
                disabled={dutyCheckOutMutation.isPending}
                onClick={() => dutyCheckOutMutation.mutate(row.scheduleId)}
              >
                签退
              </Button>
            ) : null}
            {st !== 'COMPLETED' && st !== 'CANCELLED' ? (
              <Button variant="ghost" size="xs" onClick={() => openSwapDialog(row)}>
                换班
              </Button>
            ) : null}
            <Button
              variant="ghost"
              size="icon-xs"
              className="text-destructive hover:text-destructive"
              onClick={() => setDeleteDutyTarget(row)}
            >
              <IconTrash className="size-3.5" stroke={1.75} />
            </Button>
          </div>
        );
      },
    },
  ];

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="行政值班排班"
        badge={
          <Badge tone="info">
            {year}年{pad2(month)}月
          </Badge>
        }
        actions={
          <>
            <Button
              variant="outline"
              size="sm"
              onClick={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] })}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => openCreateDuty()}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新增排班
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
          <div className="flex flex-wrap items-center gap-2">
            <div className="flex items-center gap-1">
              <Button
                variant="outline"
                size="icon-sm"
                onClick={() => shiftMonth(-1)}
                aria-label="上个月"
              >
                <IconChevronLeft className="size-4" stroke={1.75} />
              </Button>
              <span className="min-w-24 text-center text-xs font-semibold tabular-nums text-foreground">
                {year} 年 {pad2(month)} 月
              </span>
              <Button
                variant="outline"
                size="icon-sm"
                onClick={() => shiftMonth(1)}
                aria-label="下个月"
              >
                <IconChevronRight className="size-4" stroke={1.75} />
              </Button>
              <Button variant="ghost" size="sm" onClick={resetToCurrentMonth}>
                本月
              </Button>
            </div>

            <div className="w-36">
              <Select
                value={dutyStatusFilter}
                onValueChange={(v) => {
                  setDutyStatusFilter(String(v ?? 'ALL'));
                  setDutyPageNum(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {DUTY_STATUS_OPTIONS.find((o) => o.value === dutyStatusFilter)?.label ??
                      '全部状态'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {DUTY_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <div className="inline-flex items-center rounded-[6px] border border-border bg-muted/40 p-0.5">
            <Button
              variant={rosterView === 'calendar' ? 'default' : 'ghost'}
              size="xs"
              onClick={() => setRosterView('calendar')}
            >
              <IconLayoutGrid className="size-3.5" stroke={1.75} />
              月历视图
            </Button>
            <Button
              variant={rosterView === 'list' ? 'default' : 'ghost'}
              size="xs"
              onClick={() => setRosterView('list')}
            >
              <IconList className="size-3.5" stroke={1.75} />
              排班列表
            </Button>
          </div>
        </div>

        {rosterView === 'calendar' ? (
          <div className="flex min-h-0 flex-1 flex-col overflow-hidden rounded-[8px] border border-border bg-card">
            <div className="grid grid-cols-7 border-b border-border bg-muted/40">
              {WEEKDAY_HEADERS.map((h) => (
                <div
                  key={h}
                  className="px-2 py-2 text-center text-xs font-semibold text-muted-foreground"
                >
                  {h}
                </div>
              ))}
            </div>

            <div className="grid min-h-0 flex-1 auto-rows-fr grid-cols-7 overflow-y-auto">
              {monthCells.map((cell, idx) => {
                const items = cell.dateStr ? calendarByDate.get(cell.dateStr) ?? [] : [];
                const isToday = cell.dateStr === todayStr;
                return (
                  <div
                    key={cell.dateStr ?? `empty-${idx}`}
                    className={cn(
                      'flex min-h-[108px] flex-col border-r border-b border-border/70 p-1.5',
                      !cell.dateStr && 'bg-muted/20',
                      isToday && 'bg-primary/[0.04]',
                    )}
                  >
                    {cell.dateStr ? (
                      <>
                        <div className="mb-1 flex items-center justify-between">
                          <span
                            className={cn(
                              'inline-flex size-5 items-center justify-center rounded-full text-xs tabular-nums',
                              isToday
                                ? 'bg-primary font-semibold text-primary-foreground'
                                : 'font-medium text-foreground',
                            )}
                          >
                            {cell.dayNum}
                          </span>
                          <button
                            type="button"
                            onClick={() => openCreateDuty(cell.dateStr!)}
                            className="inline-flex size-5 cursor-pointer items-center justify-center rounded text-muted-foreground opacity-60 transition-opacity hover:bg-muted hover:text-foreground hover:opacity-100"
                            aria-label={`在 ${cell.dateStr} 新增排班`}
                          >
                            <IconPlus className="size-3" stroke={2} />
                          </button>
                        </div>

                        <div className="space-y-1 overflow-y-auto">
                          {items.map((item) => {
                            const st = getStatusMeta(
                              item.status || 'SCHEDULED',
                              DUTY_STATUS_META,
                            );
                            return (
                              <button
                                key={item.scheduleId}
                                type="button"
                                onClick={() => setSelectedDuty(item)}
                                className="w-full cursor-pointer rounded-[5px] border border-border bg-muted/35 px-1.5 py-1 text-left transition-colors hover:border-primary/40 hover:bg-muted/70"
                              >
                                <div className="flex items-center justify-between gap-1">
                                  <span className="truncate text-[11px] font-semibold text-foreground">
                                    {item.userName || '待定'}
                                  </span>
                                  <Badge tone={toUiTone(st.tone)}>{shiftLabel(item.shiftType)}</Badge>
                                </div>
                                {item.deptName ? (
                                  <div className="truncate text-[10px] text-muted-foreground">
                                    {item.deptName}
                                  </div>
                                ) : null}
                              </button>
                            );
                          })}
                        </div>
                      </>
                    ) : null}
                  </div>
                );
              })}
            </div>
          </div>
        ) : (
          <DataTablePro
            columns={dutyColumns}
            data={dutyListQuery.data?.items ?? []}
            rowKey={(row) => row.scheduleId}
            loading={dutyListQuery.isLoading}
            pageNum={dutyPageNum}
            pageSize={dutyPageSize}
            total={dutyListQuery.data?.total ?? 0}
            onPageChange={setDutyPageNum}
            onRowClick={(row) => setSelectedDuty(row)}
            activeRowKey={selectedDuty?.scheduleId ?? null}
            emptyTitle="暂无值班排班"
            emptyDescription="点击右上角“新增排班”安排值班人员"
            className="min-h-0 flex-1"
          />
        )}
      </div>

      <DetailDrawer
        open={Boolean(selectedDuty)}
        onOpenChange={(open) => {
          if (!open) setSelectedDuty(null);
        }}
        title={`${selectedDuty?.dutyDate?.slice(0, 10) || ''} · ${shiftLabel(selectedDuty?.shiftType)}`}
        description={selectedDuty?.deptName || '值班排班详情'}
        size="md"
        headerExtra={
          selectedDuty ? (
            <Badge
              tone={toUiTone(
                getStatusMeta(selectedDuty.status || 'SCHEDULED', DUTY_STATUS_META).tone,
              )}
              dot
            >
              {getStatusMeta(selectedDuty.status || 'SCHEDULED', DUTY_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          selectedDuty ? (
            <div className="flex w-full flex-wrap items-center justify-between gap-2">
              <Button
                variant="ghost"
                size="sm"
                className="text-destructive hover:text-destructive"
                onClick={() => setDeleteDutyTarget(selectedDuty)}
              >
                <IconTrash className="size-3.5" stroke={1.75} />
                删除
              </Button>
              <div className="flex flex-wrap items-center gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    const target = selectedDuty;
                    setSelectedDuty(null);
                    openEditDuty(target);
                  }}
                >
                  <IconEdit className="size-3.5" stroke={1.75} />
                  编辑
                </Button>
                {(selectedDuty.status || 'SCHEDULED').toUpperCase() !== 'COMPLETED' &&
                (selectedDuty.status || 'SCHEDULED').toUpperCase() !== 'CANCELLED' ? (
                  <Button variant="outline" size="sm" onClick={() => openSwapDialog(selectedDuty)}>
                    <IconArrowsExchange className="size-3.5" stroke={1.75} />
                    申请换班
                  </Button>
                ) : null}
                {['SCHEDULED', 'SWAPPED'].includes(
                  (selectedDuty.status || 'SCHEDULED').toUpperCase(),
                ) ? (
                  <Button
                    size="sm"
                    disabled={dutyCheckInMutation.isPending}
                    onClick={() => dutyCheckInMutation.mutate(selectedDuty.scheduleId)}
                  >
                    <IconLogin className="size-3.5" stroke={1.75} />
                    值班签到
                  </Button>
                ) : null}
                {(selectedDuty.status || '').toUpperCase() === 'CHECKED_IN' ? (
                  <Button
                    size="sm"
                    disabled={dutyCheckOutMutation.isPending}
                    onClick={() => dutyCheckOutMutation.mutate(selectedDuty.scheduleId)}
                  >
                    <IconLogout className="size-3.5" stroke={1.75} />
                    值班签退
                  </Button>
                ) : null}
              </div>
            </div>
          ) : null
        }
      >
        {selectedDuty ? (
          <Card>
            <CardHeader>
              <CardTitle>排班与考勤详情</CardTitle>
            </CardHeader>
            <CardContent className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <div className="text-muted-foreground">值班日期</div>
                <div className="mt-1 font-medium tabular-nums text-foreground">
                  {selectedDuty.dutyDate?.slice(0, 10) || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">班次类型</div>
                <div className="mt-1 font-medium text-foreground">
                  {shiftLabel(selectedDuty.shiftType)}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">主值班人</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedDuty.userName || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">替班人</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedDuty.backupUserName || '未指定'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">所属部门</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedDuty.deptName || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">排班编号</div>
                <div className="mt-1 font-mono text-foreground">#{selectedDuty.scheduleId}</div>
              </div>
              <div>
                <div className="text-muted-foreground">签到时间</div>
                <div className="mt-1 tabular-nums text-foreground">
                  {selectedDuty.checkInTime?.slice(0, 16) || '未签到'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">签退时间</div>
                <div className="mt-1 tabular-nums text-foreground">
                  {selectedDuty.checkOutTime?.slice(0, 16) || '未签退'}
                </div>
              </div>
              <div className="col-span-2">
                <div className="text-muted-foreground">值班说明 / 备注</div>
                <div className="mt-1 whitespace-pre-wrap rounded-[6px] bg-muted/30 p-2.5 text-foreground">
                  {selectedDuty.remark || '暂无备注'}
                </div>
              </div>
            </CardContent>
          </Card>
        ) : null}
      </DetailDrawer>

      <Dialog open={dutyDialogOpen} onOpenChange={setDutyDialogOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>{dutyForm.scheduleId ? '编辑值班排班' : '新增值班排班'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">值班日期 *</label>
              <Input
                type="date"
                value={dutyForm.dutyDate}
                onChange={(e) => setDutyForm({ ...dutyForm, dutyDate: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">班次 *</label>
              <Select
                value={dutyForm.shiftType}
                onValueChange={(v) => setDutyForm({ ...dutyForm, shiftType: String(v ?? 'DAY') })}
              >
                <SelectTrigger>
                  <SelectValue>
                    {SHIFT_OPTIONS.find((o) => o.value === dutyForm.shiftType)?.label ?? '白班'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {SHIFT_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">主值班人 *</label>
              <UnifiedOrgPicker
                mode="user"
                value={dutyForm.userId ? Number(dutyForm.userId) : undefined}
                selectedLabel={dutyForm.userName}
                onChange={(val, items) => {
                  const picked = items[0];
                  setDutyForm({
                    ...dutyForm,
                    userId: typeof val === 'number' ? String(val) : '',
                    userName: picked?.name ?? '',
                    deptName: dutyForm.deptName || picked?.deptName || '',
                  });
                }}
                placeholder="搜索并选择值班人"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">替班人（选填）</label>
              <UnifiedOrgPicker
                mode="user"
                value={dutyForm.backupUserId ? Number(dutyForm.backupUserId) : undefined}
                selectedLabel={dutyForm.backupUserName}
                onChange={(val, items) => {
                  const picked = items[0];
                  setDutyForm({
                    ...dutyForm,
                    backupUserId: typeof val === 'number' ? String(val) : '',
                    backupUserName: picked?.name ?? '',
                  });
                }}
                placeholder="搜索并选择备选替班人"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">值班部门</label>
              <Input
                placeholder="例如：行政保卫部 / 运维中心"
                value={dutyForm.deptName}
                onChange={(e) => setDutyForm({ ...dutyForm, deptName: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">备注</label>
              <Textarea
                rows={2}
                placeholder="填写值班岗位要求或交接事项..."
                value={dutyForm.remark}
                onChange={(e) => setDutyForm({ ...dutyForm, remark: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDutyDialogOpen(false)}>
              取消
            </Button>
            <Button disabled={saveDutyMutation.isPending} onClick={() => saveDutyMutation.mutate()}>
              保存排班
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog
        open={Boolean(swapTarget)}
        onOpenChange={(open) => {
          if (!open) setSwapTarget(null);
        }}
      >
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>申请值班换班</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="rounded-[6px] bg-muted/30 px-3 py-2 text-muted-foreground">
              原值班：<strong className="text-foreground">{swapTarget?.dutyDate?.slice(0, 10)}</strong>{' '}
              · {shiftLabel(swapTarget?.shiftType)} ·{' '}
              <strong className="text-foreground">{swapTarget?.userName || '-'}</strong>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">替班人 *</label>
              <UnifiedOrgPicker
                mode="user"
                value={swapForm.backupUserId ? Number(swapForm.backupUserId) : undefined}
                selectedLabel={swapForm.backupUserName}
                onChange={(val, items) => {
                  const picked = items[0];
                  setSwapForm({
                    ...swapForm,
                    backupUserId: typeof val === 'number' ? String(val) : '',
                    backupUserName: picked?.name ?? '',
                  });
                }}
                placeholder="搜索并选择替班人"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">换班原因</label>
              <Textarea
                rows={3}
                placeholder="填写换班事由与交接说明..."
                value={swapForm.reason}
                onChange={(e) => setSwapForm({ ...swapForm, reason: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSwapTarget(null)}>
              取消
            </Button>
            <Button disabled={swapDutyMutation.isPending} onClick={() => swapDutyMutation.mutate()}>
              确认换班
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog
        open={Boolean(deleteDutyTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteDutyTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>删除值班排班</DialogTitle>
          </DialogHeader>
          <div className="px-5 py-4 text-xs text-muted-foreground">
            确认删除{' '}
            <strong className="text-foreground">
              {deleteDutyTarget?.dutyDate?.slice(0, 10)} ({deleteDutyTarget?.userName})
            </strong>{' '}
            的值班排班记录？
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDeleteDutyTarget(null)}>
              取消
            </Button>
            <Button
              variant="destructive"
              disabled={deleteDutyMutation.isPending}
              onClick={() => deleteDutyTarget && deleteDutyMutation.mutate(deleteDutyTarget.scheduleId)}
            >
              确认删除
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
