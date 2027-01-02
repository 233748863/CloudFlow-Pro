import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCalendar, IconChevronLeft, IconChevronRight, IconPlus, IconSearch } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import {
  batchSaveHolidayDates,
  getHolidayCalendarPage,
  getHolidayYearView,
  saveHolidayCalendar,
  type HolidayCalendarVO,
  type HolidayDateItemVO,
} from '@/services/system/holiday';
import { getErrorMessage } from '@/utils/errorMessage';

const MONTH_NAMES = ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'];
const WEEKDAY_HEADERS = ['日', '一', '二', '三', '四', '五', '六'];
const DAY_TYPE_LABELS: Record<string, string> = {
  HOLIDAY: '法定节假日',
  MAKEUP_WORKDAY: '调休补班',
  WEEKEND: '双休日',
  WORKDAY: '工作日',
};

export default function HolidayCalendarPage() {
  const queryClient = useQueryClient();
  const [year, setYear] = React.useState(() => new Date().getFullYear());
  const [calKeyword, setCalKeyword] = React.useState('');
  const [selectedCal, setSelectedCal] = React.useState<HolidayCalendarVO | null>(null);
  const [calDialogOpen, setCalDialogOpen] = React.useState(false);
  const [calForm, setCalForm] = React.useState({ calendarCode: '', calendarName: '', countryCode: 'CN', timezone: 'Asia/Shanghai', status: '0' });

  const [editDate, setEditDate] = React.useState<HolidayDateItemVO | null>(null);
  const [dateDayType, setDateDayType] = React.useState('HOLIDAY');
  const [dateName, setDateName] = React.useState('');

  const calendarsQuery = useQuery({
    queryKey: ['holiday', 'calendars'],
    queryFn: () => getHolidayCalendarPage({ pageNum: 1, pageSize: 50 }),
  });

  const calendars = calendarsQuery.data?.items ?? [];
  const filteredCalendars = React.useMemo(() => {
    const q = calKeyword.trim().toLowerCase();
    if (!q) return calendars;
    return calendars.filter(
      (c) =>
        c.calendarName.toLowerCase().includes(q)
        || c.calendarCode.toLowerCase().includes(q),
    );
  }, [calendars, calKeyword]);

  React.useEffect(() => {
    if (!selectedCal && calendars.length > 0) {
      setSelectedCal(calendars[0]);
    }
  }, [calendars, selectedCal]);

  const yearViewQuery = useQuery({
    queryKey: ['holiday', 'year-view', selectedCal?.id, year],
    queryFn: () => getHolidayYearView(selectedCal!.id, year),
    enabled: Boolean(selectedCal?.id),
  });

  const daysByMonth = React.useMemo(() => {
    const grouped: Record<number, HolidayDateItemVO[]> = {};
    for (let m = 1; m <= 12; m++) grouped[m] = [];
    for (const day of yearViewQuery.data?.days ?? []) {
      const m = Number(day.holidayDate.slice(5, 7));
      if (grouped[m]) grouped[m].push(day);
    }
    return grouped;
  }, [yearViewQuery.data]);

  const saveCalMutation = useMutation({
    mutationFn: () => saveHolidayCalendar(calForm, false),
    onSuccess: async () => {
      toast.success('节假日日历已创建');
      setCalDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['holiday', 'calendars'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建日历失败')),
  });

  const saveDateMutation = useMutation({
    mutationFn: () => {
      if (!selectedCal || !editDate) throw new Error('未选择日期');
      const backendDateType =
        dateDayType === 'HOLIDAY'
          ? 'HOLIDAY'
          : dateDayType === 'WEEKEND'
            ? 'REST'
            : 'WORKDAY';
      const existing = yearViewQuery.data?.overrides ?? [];
      const mergedMap = new Map<string, { holidayDate: string; dateType: string; holidayName?: string }>();
      for (const item of existing) {
        mergedMap.set(item.holidayDate, {
          holidayDate: item.holidayDate,
          dateType: item.dateType,
          holidayName: item.holidayName,
        });
      }
      mergedMap.set(editDate.holidayDate, {
        holidayDate: editDate.holidayDate,
        dateType: backendDateType,
        holidayName: dateName.trim() || undefined,
      });
      return batchSaveHolidayDates({
        calendarId: selectedCal.id,
        yearNo: year,
        dates: Array.from(mergedMap.values()),
      });
    },
    onSuccess: async () => {
      toast.success('日期类型已更新');
      setEditDate(null);
      await queryClient.invalidateQueries({ queryKey: ['holiday', 'year-view', selectedCal?.id, year] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存日期失败')),
  });

  const dayToneClass = (dayType: string) => {
    if (dayType === 'HOLIDAY') return 'bg-red-100 text-red-700 font-semibold dark:bg-red-950/60 dark:text-red-300';
    if (dayType === 'MAKEUP_WORKDAY') return 'bg-amber-100 text-amber-800 font-semibold dark:bg-amber-950/60 dark:text-amber-300';
    if (dayType === 'WEEKEND') return 'bg-muted/80 text-muted-foreground';
    return 'bg-card text-foreground hover:bg-muted';
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="节假日与工作日历"
        subtitle="按年度维护企业法定节假日、调休补班与考勤排班基准日历"
        badge={
          yearViewQuery.data ? (
            <div className="flex items-center gap-1.5">
              <Badge tone="info">工作日 {yearViewQuery.data.workdayCount}</Badge>
              <Badge tone="danger">法定假日 {yearViewQuery.data.holidayCount}</Badge>
              <Badge tone="warning">调休补班 {yearViewQuery.data.makeupWorkdayCount}</Badge>
            </div>
          ) : undefined
        }
        actions={
          <div className="flex items-center gap-2">
            <div className="flex items-center rounded-[6px] border border-border bg-card">
              <Button size="icon-sm" variant="ghost" onClick={() => setYear((y) => y - 1)}>
                <IconChevronLeft className="size-4" />
              </Button>
              <span className="px-2 text-xs font-semibold tabular-nums">{year} 年</span>
              <Button size="icon-sm" variant="ghost" onClick={() => setYear((y) => y + 1)}>
                <IconChevronRight className="size-4" />
              </Button>
            </div>
            <Button size="sm" onClick={() => setCalDialogOpen(true)}>
              <IconPlus className="size-3.5" />
              新建日历
            </Button>
          </div>
        }
      />

      <div className="grid min-h-0 flex-1 grid-cols-1 gap-3 overflow-hidden p-4 lg:grid-cols-[260px_minmax(0,1fr)]">
        <div className="flex min-h-0 flex-col rounded-[8px] border border-border bg-card">
          <div className="flex items-center justify-between border-b border-border px-3 py-2.5">
            <span className="text-xs font-semibold text-foreground">日历方案 ({calendars.length})</span>
            <Badge tone="neutral">{year} 年</Badge>
          </div>
          <div className="border-b border-border p-2.5">
            <div className="relative">
              <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
              <Input
                value={calKeyword}
                onChange={(e) => setCalKeyword(e.target.value)}
                placeholder="搜索日历名称或编码…"
                className="h-8 pl-8 text-xs"
              />
            </div>
          </div>
          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto p-2">
            {filteredCalendars.length === 0 ? (
              <div className="py-10 text-center text-xs text-muted-foreground">暂无匹配的日历方案</div>
            ) : (
              filteredCalendars.map((cal) => (
                <button
                  key={cal.id}
                  type="button"
                  onClick={() => setSelectedCal(cal)}
                  className={cn(
                    'flex w-full cursor-pointer items-center justify-between rounded-[6px] px-2.5 py-2 text-left text-xs transition-colors',
                    selectedCal?.id === cal.id
                      ? 'bg-primary/10 font-medium text-primary ring-1 ring-primary/20'
                      : 'text-foreground hover:bg-muted/80',
                  )}
                >
                  <div className="min-w-0">
                    <div className="truncate">{cal.calendarName}</div>
                    <div className="truncate font-mono text-[11px] text-muted-foreground">{cal.calendarCode}</div>
                  </div>
                  <IconCalendar className="size-3.5 shrink-0 opacity-60" />
                </button>
              ))
            )}
          </div>
        </div>

        <div className="flex min-h-0 flex-1 flex-col overflow-hidden rounded-[8px] border border-border bg-card">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border px-4 py-3">
            <div className="flex min-w-0 items-center gap-2">
              <IconCalendar className="size-4 shrink-0 text-primary" stroke={1.75} />
              <span className="truncate text-sm font-semibold text-foreground">
                {selectedCal ? `${selectedCal.calendarName} · ${year} 年度日历` : '请选择左侧日历方案'}
              </span>
              {selectedCal?.calendarCode ? (
                <Badge tone="neutral" className="font-mono">{selectedCal.calendarCode}</Badge>
              ) : null}
            </div>
            <div className="flex flex-wrap items-center gap-3 text-xs text-muted-foreground">
              <span className="inline-flex items-center gap-1.5"><span className="size-2.5 rounded-[2px] border border-border bg-card" />工作日</span>
              <span className="inline-flex items-center gap-1.5"><span className="size-2.5 rounded-[2px] bg-muted-foreground/30" />双休日</span>
              <span className="inline-flex items-center gap-1.5"><span className="size-2.5 rounded-[2px] bg-red-300 dark:bg-red-700" />法定节假日</span>
              <span className="inline-flex items-center gap-1.5"><span className="size-2.5 rounded-[2px] bg-amber-300 dark:bg-amber-600" />调休补班</span>
              <span className="hidden text-[11px] xl:inline">点击任意日期可调整标注</span>
            </div>
          </div>

          <div className="min-h-0 flex-1 overflow-y-auto p-3">
            <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3">
            {MONTH_NAMES.map((label, idx) => {
              const monthDays = daysByMonth[idx + 1] ?? [];
              const firstDow = new Date(year, idx, 1).getDay();
              return (
                <Card key={label}>
                  <CardHeader className="py-2">
                    <CardTitle className="text-xs">{year} 年 {label}</CardTitle>
                  </CardHeader>
                  <CardContent className="p-2.5">
                    <div className="mb-1 grid grid-cols-7 gap-1 text-center text-[10px] font-medium text-muted-foreground">
                      {WEEKDAY_HEADERS.map((w) => (
                        <div key={w}>{w}</div>
                      ))}
                    </div>
                    <div className="grid grid-cols-7 gap-1">
                      {Array.from({ length: firstDow }).map((_, blankIdx) => (
                        <div key={`blank-${idx}-${blankIdx}`} className="h-7" />
                      ))}
                      {monthDays.map((day) => (
                        <button
                          key={day.holidayDate}
                          type="button"
                          title={`${day.holidayDate} · ${day.holidayName || DAY_TYPE_LABELS[day.dayType] || day.dayType}`}
                          onClick={() => {
                            setEditDate(day);
                            setDateDayType(day.dayType);
                            setDateName(day.holidayName || '');
                          }}
                          className={cn(
                            'flex h-7 cursor-pointer items-center justify-center rounded-[4px] border border-border/50 text-[11px] tabular-nums transition-colors',
                            dayToneClass(day.dayType),
                          )}
                        >
                          {Number(day.holidayDate.slice(8, 10))}
                        </button>
                      ))}
                    </div>
                  </CardContent>
                </Card>
              );
            })}
            </div>
          </div>
        </div>
      </div>

      <Dialog open={Boolean(editDate)} onOpenChange={(open) => { if (!open) setEditDate(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>标注日期类型 - {editDate?.holidayDate}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">日期性质</label>
              <Select value={dateDayType} onValueChange={(v) => setDateDayType(v || 'HOLIDAY')}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="HOLIDAY">法定节假日</SelectItem>
                  <SelectItem value="MAKEUP_WORKDAY">调休补班工作日</SelectItem>
                  <SelectItem value="WORKDAY">常规工作日</SelectItem>
                  <SelectItem value="WEEKEND">常规双休日</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">节日名称（选填）</label>
              <Input value={dateName} onChange={(e) => setDateName(e.target.value)} placeholder="如：春节、国庆节" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setEditDate(null)}>取消</Button>
            <Button disabled={saveDateMutation.isPending} onClick={() => saveDateMutation.mutate()}>保存标注</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={calDialogOpen} onOpenChange={setCalDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建节假日日历</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">日历编码</label>
              <Input value={calForm.calendarCode} onChange={(e) => setCalForm((p) => ({ ...p, calendarCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">日历名称</label>
              <Input value={calForm.calendarName} onChange={(e) => setCalForm((p) => ({ ...p, calendarName: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCalDialogOpen(false)}>取消</Button>
            <Button disabled={saveCalMutation.isPending} onClick={() => saveCalMutation.mutate()}>创建</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
