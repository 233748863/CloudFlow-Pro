import * as React from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCalendar,
  IconChevronLeft,
  IconChevronRight,
  IconClock,
  IconEdit,
  IconLayoutGrid,
  IconLink,
  IconList,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSparkles,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker, type OrgOptionItem } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { SegmentedControl } from '@/components/ui/segmented-control';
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
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { getErrorMessage } from '@/utils/errorMessage';
import { getStatusMeta, type BadgeTone as OaBadgeTone, type StatusMeta } from '@/services/oa/common';
import { oaScheduleApi, type ScheduleEventVO } from '@/services/oa/schedule';

type ViewMode = 'week' | 'list';

const WEEKDAY_LABELS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];

const EVENT_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部类型' },
  { value: 'WORK', label: '工作日程' },
  { value: 'PERSONAL', label: '个人日程' },
  { value: 'MEETING', label: '会议日程' },
];

const CREATE_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'WORK', label: '工作日程' },
  { value: 'PERSONAL', label: '个人日程' },
  { value: 'MEETING', label: '会议日程' },
];

const SCHEDULE_STATUS_META: Record<string, StatusMeta> = {
  PLANNED: { label: '计划中', tone: 'info' },
  CONFIRMED: { label: '已安排', tone: 'success' },
  ACTIVE: { label: '生效中', tone: 'success' },
  SCHEDULED: { label: '已排期', tone: 'info' },
  IN_PROGRESS: { label: '进行中', tone: 'info' },
  PENDING: { label: '待确认', tone: 'warning' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  DRAFT: { label: '草稿', tone: 'neutral' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
  COMPLETED: { label: '已完成', tone: 'success' },
};

function parseAttendeeIds(raw?: string): number[] {
  if (!raw || !raw.trim()) return [];
  const trimmed = raw.trim();
  if (trimmed.startsWith('[')) {
    try {
      const arr = JSON.parse(trimmed);
      if (Array.isArray(arr)) {
        return Array.from(
          new Set(arr.map((item) => Number(item)).filter((n) => Number.isFinite(n) && n > 0)),
        );
      }
    } catch {
      // 回退到分隔符解析
    }
  }
  return Array.from(
    new Set(
      trimmed
        .replace(/[\[\]]/g, '')
        .split(/[,，\s]+/)
        .map((s) => Number(s.trim()))
        .filter((n) => Number.isFinite(n) && n > 0),
    ),
  );
}

function toUiTone(tone: OaBadgeTone): BadgeTone {
  return tone === 'brand' ? 'purple' : tone;
}

function typeMeta(type?: string): { label: string; tone: BadgeTone; borderClass: string } {
  const key = (type || 'WORK').toUpperCase();
  if (key === 'PERSONAL') {
    return { label: '个人', tone: 'success', borderClass: 'border-l-emerald-500' };
  }
  if (key === 'MEETING') {
    return { label: '会议', tone: 'purple', borderClass: 'border-l-primary' };
  }
  return { label: '工作', tone: 'info', borderClass: 'border-l-sky-500' };
}

function pad2(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

function formatDate(d: Date): string {
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

function parseDate(dateStr: string): Date {
  const parts = dateStr.split('-').map(Number);
  return new Date(parts[0] || new Date().getFullYear(), (parts[1] || 1) - 1, parts[2] || 1);
}

function startOfWeekMonday(dateStr: string): Date {
  const d = parseDate(dateStr);
  const day = d.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  d.setDate(d.getDate() + diff);
  return d;
}

function addDays(date: Date, days: number): Date {
  const next = new Date(date.getTime());
  next.setDate(next.getDate() + days);
  return next;
}

function toDatetimeLocal(value?: string): string {
  if (!value) return '';
  return value.replace(' ', 'T').slice(0, 16);
}

function fromDatetimeLocal(value: string): string {
  if (!value) return '';
  const normalized = value.replace('T', ' ');
  return normalized.length === 16 ? `${normalized}:00` : normalized;
}

function extractDatePart(value?: string): string {
  if (!value) return '';
  return value.slice(0, 10);
}

function extractTimePart(value?: string): string {
  if (!value) return '--:--';
  const idx = value.indexOf(' ');
  if (idx >= 0) return value.slice(idx + 1, idx + 6);
  const tIdx = value.indexOf('T');
  if (tIdx >= 0) return value.slice(tIdx + 1, tIdx + 6);
  return '--:--';
}

interface EventFormState {
  eventId?: number;
  version?: number;
  title: string;
  type: string;
  isAllDay: boolean;
  startTime: string;
  endTime: string;
  meetingPlatform: string;
  joinUrl: string;
  attendeeIds: number[];
  initialAttendeeItems: OrgOptionItem[];
  description: string;
}

export default function ScheduleCalendarPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const isMobile = useBreakpoint() === 'mobile';
  const [selectedMobileDay, setSelectedMobileDay] = React.useState<string>(() => {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
  });

  const todayDate = React.useMemo(() => new Date(), []);
  const todayStr = React.useMemo(() => formatDate(todayDate), [todayDate]);

  const [viewMode, setViewMode] = React.useState<ViewMode>(() =>
    searchParams.get('view') === 'list' ? 'list' : 'week',
  );
  const [anchorDate, setAnchorDate] = React.useState<string>(todayStr);
  const [typeFilter, setTypeFilter] = React.useState<string>('ALL');
  const [keyword, setKeyword] = React.useState<string>('');

  const handleViewChange = (mode: ViewMode) => {
    setViewMode(mode);
    const next = new URLSearchParams(searchParams);
    next.set('view', mode);
    setSearchParams(next, { replace: true });
  };

  const weekDays = React.useMemo(() => {
    const monday = startOfWeekMonday(anchorDate);
    return Array.from({ length: 7 }, (_, i) => {
      const d = addDays(monday, i);
      const dateStr = formatDate(d);
      return {
        date: d,
        dateStr,
        label: WEEKDAY_LABELS[d.getDay()],
        dayNum: d.getDate(),
        monthNum: d.getMonth() + 1,
        isToday: dateStr === todayStr,
      };
    });
  }, [anchorDate, todayStr]);

  const rangeStart = weekDays[0]?.dateStr ?? todayStr;
  const rangeEnd = weekDays[6]?.dateStr ?? todayStr;

  const todayQuery = useQuery({
    queryKey: ['oa', 'schedule', 'today'],
    queryFn: () => oaScheduleApi.getToday(),
  });
  const todayEvents: ScheduleEventVO[] = React.useMemo(() => {
    const list = Array.isArray(todayQuery.data) ? todayQuery.data : [];
    return [...list].sort((a, b) => (a.startTime || '').localeCompare(b.startTime || ''));
  }, [todayQuery.data]);

  const eventsQuery = useQuery({
    queryKey: ['oa', 'schedule', 'events', rangeStart, rangeEnd],
    queryFn: () => oaScheduleApi.getMyEvents(rangeStart, rangeEnd),
  });

  const filteredEvents: ScheduleEventVO[] = React.useMemo(() => {
    const list = Array.isArray(eventsQuery.data) ? eventsQuery.data : [];
    const kw = keyword.trim().toLowerCase();
    return list
      .filter((ev) => {
        if (typeFilter !== 'ALL' && (ev.type || 'WORK').toUpperCase() !== typeFilter) {
          return false;
        }
        if (kw) {
          const text = `${ev.title || ''} ${ev.description || ''} ${ev.meetingPlatform || ''}`.toLowerCase();
          if (!text.includes(kw)) return false;
        }
        return true;
      })
      .sort((a, b) => (a.startTime || '').localeCompare(b.startTime || ''));
  }, [eventsQuery.data, typeFilter, keyword]);

  const eventsByDay = React.useMemo(() => {
    const map = new Map<string, ScheduleEventVO[]>();
    for (const day of weekDays) {
      map.set(day.dateStr, []);
    }
    for (const ev of filteredEvents) {
      const dKey = extractDatePart(ev.startTime);
      const bucket = map.get(dKey);
      if (bucket) {
        bucket.push(ev);
      }
    }
    return map;
  }, [weekDays, filteredEvents]);

  // 详情抽屉
  const [selectedEvent, setSelectedEvent] = React.useState<ScheduleEventVO | null>(null);

  // 新建/编辑弹窗
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [form, setForm] = React.useState<EventFormState>({
    title: '',
    type: 'WORK',
    isAllDay: false,
    startTime: `${todayStr}T09:00`,
    endTime: `${todayStr}T10:00`,
    meetingPlatform: '',
    joinUrl: '',
    attendeeIds: [],
    initialAttendeeItems: [],
    description: '',
  });

  const openCreateDialog = (presetDate?: string) => {
    const d = presetDate || todayStr;
    setForm({
      title: '',
      type: 'WORK',
      isAllDay: false,
      startTime: `${d}T09:00`,
      endTime: `${d}T10:00`,
      meetingPlatform: '',
      joinUrl: '',
      attendeeIds: [],
      initialAttendeeItems: [],
      description: '',
    });
    setDialogOpen(true);
  };

  const openEditDialog = (ev: ScheduleEventVO) => {
    const parsedIds =
      ev.attendeeUsers && ev.attendeeUsers.length > 0
        ? ev.attendeeUsers.map((u) => u.userId)
        : parseAttendeeIds(ev.attendees);
    const initialItems: OrgOptionItem[] = (ev.attendeeUsers ?? []).map((u) => ({
      id: u.userId,
      name: u.name,
    }));
    setForm({
      eventId: ev.eventId,
      version: ev.version ?? 0,
      title: ev.title || '',
      type: (ev.type || 'WORK').toUpperCase(),
      isAllDay: Boolean(ev.isAllDay),
      startTime: toDatetimeLocal(ev.startTime),
      endTime: toDatetimeLocal(ev.endTime),
      meetingPlatform: ev.meetingPlatform || '',
      joinUrl: ev.joinUrl || '',
      attendeeIds: parsedIds,
      initialAttendeeItems: initialItems,
      description: ev.description || '',
    });
    setDialogOpen(true);
  };

  const saveMutation = useMutation({
    mutationFn: () => {
      if (!form.title.trim()) throw new Error('请输入日程标题');
      if (!form.startTime || !form.endTime) throw new Error('请选择起止时间');
      const payload: Partial<ScheduleEventVO> = {
        eventId: form.eventId,
        version: form.version,
        title: form.title.trim(),
        type: form.type,
        isAllDay: form.isAllDay,
        startTime: fromDatetimeLocal(form.startTime),
        endTime: fromDatetimeLocal(form.endTime),
        meetingPlatform: form.meetingPlatform.trim() || undefined,
        joinUrl: form.joinUrl.trim() || undefined,
        attendees: form.attendeeIds.length > 0 ? JSON.stringify(form.attendeeIds) : undefined,
        description: form.description.trim() || undefined,
      };
      return form.eventId ? oaScheduleApi.update(payload) : oaScheduleApi.create(payload);
    },
    onSuccess: () => {
      toast.success(form.eventId ? '日程已更新' : '日程已创建');
      setDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'schedule'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存日程失败')),
  });

  // 取消 / 删除确认弹窗
  const [actionTarget, setActionTarget] = React.useState<{
    mode: 'cancel' | 'delete';
    event: ScheduleEventVO;
  } | null>(null);
  const [actionReason, setActionReason] = React.useState('');

  const confirmActionMutation = useMutation({
    mutationFn: () => {
      if (!actionTarget) throw new Error('未选择目标日程');
      const reason = actionReason.trim() || (actionTarget.mode === 'cancel' ? '用户主动取消' : '用户删除日程');
      const { event, mode } = actionTarget;
      return mode === 'cancel'
        ? oaScheduleApi.cancel(event.eventId, event.version ?? 0, reason)
        : oaScheduleApi.remove(event.eventId, event.version ?? 0, reason);
    },
    onSuccess: () => {
      toast.success(actionTarget?.mode === 'cancel' ? '日程已取消' : '日程已删除');
      setActionTarget(null);
      setActionReason('');
      setSelectedEvent(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'schedule'] });
    },
    onError: (err) =>
      toast.error(
        getErrorMessage(err, actionTarget?.mode === 'cancel' ? '取消日程失败' : '删除日程失败'),
      ),
  });

  const handleRefresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa', 'schedule'] });
  };

  const listColumns: DataTableColumn<ScheduleEventVO>[] = [
    {
      key: 'title',
      title: '日程主题',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          {row.description ? (
            <div className="mt-0.5 truncate text-xs text-muted-foreground">{row.description}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'type',
      title: '类型',
      width: 88,
      render: (row) => {
        const meta = typeMeta(row.type);
        return <Badge tone={meta.tone}>{meta.label}</Badge>;
      },
    },
    {
      key: 'time',
      title: '日程时间',
      width: 210,
      render: (row) => (
        <div className="text-xs tabular-nums text-foreground">
          {row.isAllDay ? (
            <span>{extractDatePart(row.startTime)} · 全天</span>
          ) : (
            <>
              <div>{row.startTime?.slice(0, 16) || '-'}</div>
              <div className="text-muted-foreground">至 {row.endTime?.slice(0, 16) || '-'}</div>
            </>
          )}
        </div>
      ),
    },
    {
      key: 'platform',
      title: '线上接入',
      width: 140,
      render: (row) =>
        row.meetingPlatform || row.joinUrl ? (
          <span className="inline-flex items-center gap-1 text-xs text-primary">
            <IconLink className="size-3 shrink-0" stroke={1.75} />
            <span className="truncate">{row.meetingPlatform || '会议链接'}</span>
          </span>
        ) : (
          <span className="text-xs text-muted-foreground">-</span>
        ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const st = getStatusMeta(row.status || 'SCHEDULED', SCHEDULE_STATUS_META);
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
      width: 200,
      align: 'right',
      render: (row) => {
        const isCancelled = (row.status || '').toUpperCase() === 'CANCELLED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="xs" onClick={() => setSelectedEvent(row)}>
              详情
            </Button>
            {!isCancelled ? (
              <Button variant="ghost" size="xs" onClick={() => openEditDialog(row)}>
                编辑
              </Button>
            ) : null}
            {!isCancelled ? (
              <Button
                variant="ghost"
                size="xs"
                onClick={() => {
                  setActionTarget({ mode: 'cancel', event: row });
                  setActionReason('');
                }}
              >
                取消
              </Button>
            ) : null}
            <Button
              variant="ghost"
              size="icon-xs"
              className="text-destructive hover:text-destructive"
              onClick={() => {
                setActionTarget({ mode: 'delete', event: row });
                setActionReason('');
              }}
            >
              <IconTrash className="size-3.5" stroke={1.75} />
            </Button>
          </div>
        );
      },
    },
  ];

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="个人日程"
        subtitle="周历排期、今日焦点与日程台账一体化协同"
        extraLeft={
          <SegmentedControl<ViewMode>
            size="sm"
            value={viewMode}
            onChange={handleViewChange}
            options={[
              { value: 'week', label: '周视图', icon: <IconLayoutGrid className="size-3.5" stroke={1.75} /> },
              { value: 'list', label: '列表视图', icon: <IconList className="size-3.5" stroke={1.75} />, count: filteredEvents.length },
            ]}
          />
        }
        actions={
          <>
            <Button variant="outline" size="sm" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => openCreateDialog()}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建日程
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="flex items-center gap-1">
                <Button
                  variant="outline"
                  size="icon-sm"
                  onClick={() => setAnchorDate(formatDate(addDays(parseDate(anchorDate), -7)))}
                  aria-label="上一周"
                >
                  <IconChevronLeft className="size-4" stroke={1.75} />
                </Button>
                <Button variant="outline" size="sm" onClick={() => setAnchorDate(todayStr)}>
                  回到本周
                </Button>
                <Button
                  variant="outline"
                  size="icon-sm"
                  onClick={() => setAnchorDate(formatDate(addDays(parseDate(anchorDate), 7)))}
                  aria-label="下一周"
                >
                  <IconChevronRight className="size-4" stroke={1.75} />
                </Button>
              </div>
              <span className="text-xs font-medium tabular-nums text-foreground">
                {rangeStart} ~ {rangeEnd}
              </span>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-52">
                <IconSearch
                  className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  placeholder="搜索日程标题或说明..."
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                  className="pl-8"
                />
              </div>
              <div className="w-32">
                <Select
                  value={typeFilter}
                  onValueChange={(v) => setTypeFilter(String(v ?? 'ALL'))}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {EVENT_TYPE_OPTIONS.find((o) => o.value === typeFilter)?.label ?? '全部类型'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {EVENT_TYPE_OPTIONS.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-4">
        {/* ==================== 今日日程焦点（ui-vault 双层托盘） ==================== */}
        <div className="shrink-0 rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
          <div className="rounded-[14px] border border-[#E5E5E5] bg-card shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
            <div className="flex items-center justify-between border-b border-border/70 px-4 py-2.5">
              <div className="flex items-center gap-2">
                <IconSparkles className="size-4 text-foreground/70" stroke={1.75} />
                <span className="text-[13px] font-semibold text-foreground">
                  今日日程焦点 · {todayStr} {WEEKDAY_LABELS[todayDate.getDay()]}
                </span>
                <Badge tone="neutral">{todayEvents.length} 项</Badge>
              </div>
              <Button variant="ghost" size="xs" onClick={() => openCreateDialog(todayStr)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                快速记今日事项
              </Button>
            </div>
            <div className="p-3">
              {todayQuery.isLoading ? (
                <div className="text-xs text-muted-foreground">正在加载今日日程...</div>
              ) : todayEvents.length === 0 ? (
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>今日暂无排期日程，保持专注或点击右侧新建事项。</span>
                </div>
              ) : (
                <div className="grid grid-cols-1 gap-2 md:grid-cols-2 xl:grid-cols-4">
                  {todayEvents.map((ev) => {
                    const tm = typeMeta(ev.type);
                    const st = getStatusMeta(ev.status || 'SCHEDULED', SCHEDULE_STATUS_META);
                    return (
                      <button
                        key={ev.eventId}
                        type="button"
                        onClick={() => setSelectedEvent(ev)}
                        className="flex cursor-pointer flex-col gap-1.5 rounded-[10px] border border-[#E5E5E5] bg-[#FAFAFA] p-2.5 text-left transition-colors hover:bg-muted/60 dark:border-[#2A2A2E] dark:bg-[#1E1E22]"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="inline-flex items-center gap-1 text-[11px] font-semibold tabular-nums text-foreground">
                            <IconClock className="size-3 text-muted-foreground" stroke={1.75} />
                            {ev.isAllDay
                              ? '全天'
                              : `${extractTimePart(ev.startTime)} - ${extractTimePart(ev.endTime)}`}
                          </span>
                          <div className="flex items-center gap-1">
                            <Badge tone={tm.tone}>{tm.label}</Badge>
                            <Badge tone={toUiTone(st.tone)}>{st.label}</Badge>
                          </div>
                        </div>
                        <div className="truncate text-xs font-medium text-foreground">{ev.title}</div>
                      </button>
                    );
                  })}
                </div>
              )}
            </div>
          </div>
        </div>

        {/* ==================== 周视图 / 列表视图 ==================== */}
        {viewMode === 'week' && isMobile ? (
          <div data-slot="schedule-mobile-timeline" className="space-y-3">
            <div className="grid grid-cols-7 gap-1 rounded-[12px] border border-border bg-card p-1.5">
              {weekDays.map((day) => {
                const count = (eventsByDay.get(day.dateStr) ?? []).length;
                const active = selectedMobileDay === day.dateStr || (!weekDays.some((d) => d.dateStr === selectedMobileDay) && day.isToday);
                return (
                  <button
                    key={day.dateStr}
                    type="button"
                    onClick={() => setSelectedMobileDay(day.dateStr)}
                    className={cn(
                      'flex min-h-14 cursor-pointer flex-col items-center justify-center gap-0.5 rounded-[9px] px-1 py-1.5 text-center transition-colors',
                      active
                        ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                        : day.isToday
                          ? 'bg-muted/70 text-foreground'
                          : 'text-foreground hover:bg-muted/50',
                    )}
                  >
                    <span className="text-[10px] opacity-80">{day.label.replace('周', '')}</span>
                    <span className="text-sm font-semibold tabular-nums">{day.dayNum}</span>
                    <span
                      className={cn(
                        'size-1.5 rounded-full',
                        count > 0 ? (active ? 'bg-current' : 'bg-[var(--aui-primary)]') : 'bg-transparent',
                      )}
                    />
                  </button>
                );
              })}
            </div>

            {(() => {
              const activeDayObj =
                weekDays.find((d) => d.dateStr === selectedMobileDay) ??
                weekDays.find((d) => d.isToday) ??
                weekDays[0];
              const activeDateStr = activeDayObj?.dateStr ?? todayStr;
              const dayItems = eventsByDay.get(activeDateStr) ?? [];
              return (
                <div className="rounded-[14px] border border-border bg-card p-3.5">
                  <div className="mb-3 flex items-center justify-between gap-2">
                    <div className="text-sm font-semibold text-foreground">
                      {activeDayObj ? `${activeDayObj.monthNum}月${activeDayObj.dayNum}日 ${activeDayObj.label}` : activeDateStr}
                      <span className="ml-2 text-xs font-normal text-muted-foreground">({dayItems.length} 项)</span>
                    </div>
                    <Button size="xs" onClick={() => openCreateDialog(activeDateStr)}>
                      <IconPlus className="mr-1 size-3.5" />
                      新建日程
                    </Button>
                  </div>

                  {eventsQuery.isLoading ? (
                    <div className="py-8 text-center text-xs text-muted-foreground">加载中…</div>
                  ) : dayItems.length === 0 ? (
                    <div className="rounded-[10px] border border-dashed border-border py-8 text-center text-xs text-muted-foreground">
                      当日暂无安排
                    </div>
                  ) : (
                    <ol className="relative space-y-2.5 border-l-2 border-border pl-4">
                      {dayItems.map((ev) => {
                        const tm = typeMeta(ev.type);
                        const isCancelled = (ev.status || '').toUpperCase() === 'CANCELLED';
                        return (
                          <li key={ev.eventId} className="relative">
                            <span className="absolute -left-[21px] top-3 size-2.5 rounded-full border-2 border-card bg-[var(--aui-primary)]" />
                            <button
                              type="button"
                              onClick={() => setSelectedEvent(ev)}
                              className={cn(
                                'flex w-full cursor-pointer flex-col gap-1.5 rounded-[10px] border border-border bg-muted/20 p-3 text-left transition-colors active:bg-muted/50',
                                isCancelled && 'opacity-60 line-through',
                              )}
                            >
                              <div className="flex items-center justify-between gap-2">
                                <span className="inline-flex items-center gap-1 font-mono text-xs font-semibold text-foreground tabular-nums">
                                  <IconClock className="size-3.5 text-muted-foreground" />
                                  {ev.isAllDay ? '全天' : `${extractTimePart(ev.startTime)} - ${extractTimePart(ev.endTime)}`}
                                </span>
                                <Badge tone={tm.tone}>{tm.label}</Badge>
                              </div>
                              <div className="text-sm font-medium text-foreground">{ev.title}</div>
                              {ev.meetingPlatform || ev.description ? (
                                <div className="truncate text-xs text-muted-foreground">
                                  {ev.meetingPlatform ? `会议平台：${ev.meetingPlatform}` : ev.description}
                                </div>
                              ) : null}
                            </button>
                          </li>
                        );
                      })}
                    </ol>
                  )}
                </div>
              );
            })()}
          </div>
        ) : viewMode === 'week' ? (
          <div className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
            <div className="grid min-h-[420px] grid-cols-1 gap-1.5 md:grid-cols-7">
              {weekDays.map((day) => {
                const items = eventsByDay.get(day.dateStr) ?? [];
                return (
                  <div
                    key={day.dateStr}
                    className={cn(
                      'flex min-h-0 flex-col rounded-[14px] border border-[#E5E5E5] bg-card shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#2A2A2E]',
                      day.isToday && 'ring-1 ring-foreground/20',
                    )}
                  >
                    <div className="flex items-center justify-between border-b border-border/70 px-2.5 py-2">
                      <div className="flex items-center gap-1.5">
                        <span className="text-xs font-semibold text-foreground">
                          {day.label}
                        </span>
                        <span className="text-xs tabular-nums text-muted-foreground">
                          {day.monthNum}/{day.dayNum}
                        </span>
                        {day.isToday ? <Badge tone="info">今</Badge> : null}
                      </div>
                      <Button
                        variant="ghost"
                        size="icon-xs"
                        onClick={() => openCreateDialog(day.dateStr)}
                        aria-label={`在 ${day.dateStr} 新建日程`}
                      >
                        <IconPlus className="size-3.5" stroke={1.75} />
                      </Button>
                    </div>

                    <div className="min-h-0 flex-1 space-y-2 overflow-y-auto p-2">
                      {eventsQuery.isLoading ? (
                        <div className="py-4 text-center text-[11px] text-muted-foreground">
                          加载中...
                        </div>
                      ) : items.length === 0 ? (
                        <div className="py-6 text-center text-[11px] text-muted-foreground">
                          无日程
                        </div>
                      ) : (
                        items.map((ev) => {
                          const tm = typeMeta(ev.type);
                          const isCancelled = (ev.status || '').toUpperCase() === 'CANCELLED';
                          return (
                            <button
                              key={ev.eventId}
                              type="button"
                              onClick={() => setSelectedEvent(ev)}
                              className={cn(
                                'w-full cursor-pointer rounded-[10px] border border-[#E5E5E5] bg-[#FAFAFA] p-2 text-left transition-colors hover:bg-muted/60 dark:border-[#2A2A2E] dark:bg-[#1E1E22]',
                                isCancelled && 'opacity-55',
                              )}
                            >
                              <div className="flex items-center justify-between gap-1">
                                <span className="text-[11px] font-medium tabular-nums text-muted-foreground">
                                  {ev.isAllDay
                                    ? '全天'
                                    : `${extractTimePart(ev.startTime)}-${extractTimePart(ev.endTime)}`}
                                </span>
                                <Badge tone={tm.tone}>{tm.label}</Badge>
                              </div>
                              <div
                                className={cn(
                                  'mt-1 line-clamp-2 text-xs font-medium text-foreground',
                                  isCancelled && 'line-through',
                                )}
                              >
                                {ev.title}
                              </div>
                            </button>
                          );
                        })
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        ) : (
          <DataTablePro
            columns={listColumns}
            data={filteredEvents}
            rowKey={(row) => row.eventId}
            loading={eventsQuery.isLoading}
            onRowClick={(row) => setSelectedEvent(row)}
            emptyTitle="本周暂无日程"
            emptyDescription="点击“新建日程”添加工作或个人安排"
            className="min-h-[360px] flex-1"
          />
        )}
      </div>

      {/* ==================== 日程详情抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedEvent)}
        onOpenChange={(open) => {
          if (!open) setSelectedEvent(null);
        }}
        title={selectedEvent?.title || '日程详情'}
        description={
          selectedEvent
            ? selectedEvent.isAllDay
              ? `${extractDatePart(selectedEvent.startTime)} 全天`
              : `${selectedEvent.startTime?.slice(0, 16) || ''} 至 ${selectedEvent.endTime?.slice(0, 16) || ''}`
            : undefined
        }
        headerExtra={
          selectedEvent ? (
            <div className="flex items-center gap-1.5">
              <Badge tone={typeMeta(selectedEvent.type).tone}>
                {typeMeta(selectedEvent.type).label}
              </Badge>
              <Badge
                tone={toUiTone(
                  getStatusMeta(selectedEvent.status || 'SCHEDULED', SCHEDULE_STATUS_META).tone,
                )}
                dot
              >
                {getStatusMeta(selectedEvent.status || 'SCHEDULED', SCHEDULE_STATUS_META).label}
              </Badge>
            </div>
          ) : null
        }
        footer={
          selectedEvent ? (
            <div className="flex items-center gap-2">
              {(selectedEvent.status || '').toUpperCase() !== 'CANCELLED' ? (
                <>
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      const target = selectedEvent;
                      setSelectedEvent(null);
                      openEditDialog(target);
                    }}
                  >
                    <IconEdit className="size-3.5" stroke={1.75} />
                    编辑
                  </Button>
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => {
                      setActionTarget({ mode: 'cancel', event: selectedEvent });
                      setActionReason('');
                    }}
                  >
                    <IconBan className="size-3.5" stroke={1.75} />
                    取消日程
                  </Button>
                </>
              ) : null}
              <Button
                variant="destructive"
                size="sm"
                onClick={() => {
                  setActionTarget({ mode: 'delete', event: selectedEvent });
                  setActionReason('');
                }}
              >
                <IconTrash className="size-3.5" stroke={1.75} />
                删除
              </Button>
            </div>
          ) : null
        }
      >
        {selectedEvent ? (
          <div className="space-y-4 text-xs">
            <Card>
              <CardHeader>
                <CardTitle>日程信息</CardTitle>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-3">
                <div>
                  <div className="text-muted-foreground">开始时间</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {selectedEvent.startTime?.slice(0, 16) || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">结束时间</div>
                  <div className="mt-1 font-medium tabular-nums text-foreground">
                    {selectedEvent.endTime?.slice(0, 16) || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">线上平台</div>
                  <div className="mt-1 font-medium text-foreground">
                    {selectedEvent.meetingPlatform || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">参会人 / 协作人</div>
                  <div className="mt-1 flex flex-wrap items-center gap-1.5 font-medium text-foreground">
                    {selectedEvent.attendeeUsers && selectedEvent.attendeeUsers.length > 0 ? (
                      selectedEvent.attendeeUsers.map((person) => (
                        <Badge key={person.userId} tone="neutral">
                          {person.name}
                        </Badge>
                      ))
                    ) : selectedEvent.attendeeNames && selectedEvent.attendeeNames.length > 0 ? (
                      selectedEvent.attendeeNames.map((name, idx) => (
                        <Badge key={`${name}-${idx}`} tone="neutral">
                          {name}
                        </Badge>
                      ))
                    ) : (
                      <span>{selectedEvent.attendees || '-'}</span>
                    )}
                  </div>
                </div>
                {selectedEvent.joinUrl ? (
                  <div className="col-span-2">
                    <div className="text-muted-foreground">线上链接</div>
                    <a
                      href={selectedEvent.joinUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="mt-1 block truncate font-medium text-primary underline"
                    >
                      {selectedEvent.joinUrl}
                    </a>
                  </div>
                ) : null}
                <div className="col-span-2">
                  <div className="text-muted-foreground">详细备注</div>
                  <div className="mt-1 whitespace-pre-wrap rounded-[6px] bg-muted/30 p-2.5 text-foreground">
                    {selectedEvent.description || '暂无详细说明'}
                  </div>
                </div>
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>

      {/* ==================== 新建/编辑日程弹窗 ==================== */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="w-[540px]">
          <DialogHeader>
            <DialogTitle>{form.eventId ? '编辑日程' : '新建日程'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">日程标题 *</label>
              <Input
                placeholder="例如：与客户对齐交付计划"
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">日程类型</label>
              <Select
                value={form.type}
                onValueChange={(v) => setForm({ ...form, type: String(v ?? 'WORK') })}
              >
                <SelectTrigger>
                  <SelectValue>
                    {CREATE_TYPE_OPTIONS.find((o) => o.value === form.type)?.label ?? '工作日程'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CREATE_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="flex items-end pb-1">
              <Button
                type="button"
                variant={form.isAllDay ? 'default' : 'outline'}
                size="sm"
                onClick={() => setForm({ ...form, isAllDay: !form.isAllDay })}
                className="w-full"
              >
                <IconCalendar className="size-3.5" stroke={1.75} />
                {form.isAllDay ? '已设为全天日程' : '设为全天日程'}
              </Button>
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">开始时间 *</label>
              <Input
                type="datetime-local"
                value={form.startTime}
                onChange={(e) => setForm({ ...form, startTime: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">结束时间 *</label>
              <Input
                type="datetime-local"
                value={form.endTime}
                onChange={(e) => setForm({ ...form, endTime: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">线上平台（可选）</label>
              <Input
                placeholder="例如：飞书 / 腾讯会议"
                value={form.meetingPlatform}
                onChange={(e) => setForm({ ...form, meetingPlatform: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">会议链接（可选）</label>
              <Input
                placeholder="https://..."
                value={form.joinUrl}
                onChange={(e) => setForm({ ...form, joinUrl: e.target.value })}
              />
            </div>

            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">参与人（可选）</label>
              <UnifiedOrgPicker
                mode="user"
                multiple
                placeholder="搜索并选择参与人…"
                value={form.attendeeIds}
                initialSelectedItems={form.initialAttendeeItems}
                onChange={(val, items) => {
                  const ids = Array.isArray(val) ? val : val ? [val] : [];
                  setForm({ ...form, attendeeIds: ids, initialAttendeeItems: items });
                }}
              />
            </div>

            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">日程说明</label>
              <Textarea
                rows={3}
                placeholder="填写日程备注与待办要点..."
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>
              取消
            </Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>
              {form.eventId ? '保存修改' : '创建日程'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 取消/删除确认弹窗 ==================== */}
      <Dialog
        open={Boolean(actionTarget)}
        onOpenChange={(open) => {
          if (!open) setActionTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>
              {actionTarget?.mode === 'cancel' ? '取消日程' : '删除日程'}
            </DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="text-muted-foreground">
              确认{actionTarget?.mode === 'cancel' ? '取消' : '删除'}日程{' '}
              <strong className="text-foreground">{actionTarget?.event.title}</strong>？
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">原因说明</label>
              <Textarea
                rows={3}
                placeholder="请输入原因（选填，默认记录操作备注）"
                value={actionReason}
                onChange={(e) => setActionReason(e.target.value)}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setActionTarget(null)}>
              返回
            </Button>
            <Button
              variant="destructive"
              disabled={confirmActionMutation.isPending}
              onClick={() => confirmActionMutation.mutate()}
            >
              确认{actionTarget?.mode === 'cancel' ? '取消' : '删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
