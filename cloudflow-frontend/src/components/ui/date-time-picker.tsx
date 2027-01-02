import * as React from 'react';
import {
  IconCalendar,
  IconChevronLeft,
  IconChevronRight,
  IconClock,
  IconX,
} from '@tabler/icons-react';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { cn } from '@/lib/utils';

/* 1:1 对齐 affectui 极简黑白灰日期 / 日期时间 / 时间选择器：
 * 彻底替代浏览器原生丑陋的 <input type="datetime-local" / "date" / "time"> 弹窗，
 * 全面适配亮/暗模式、弹层门户（在 Dialog 内不裁切）及标准 HTML ISO 值格式。
 */

export type DateTimePickerMode = 'date' | 'datetime-local' | 'time';

export interface DateTimePickerProps {
  mode: DateTimePickerMode;
  value?: string;
  defaultValue?: string;
  onValueChange?: (next: string) => void;
  placeholder?: string;
  disabled?: boolean;
  controlSize?: 'default' | 'lg';
  className?: string;
  id?: string;
  name?: string;
  required?: boolean;
  'aria-label'?: string;
  'aria-invalid'?: boolean | 'true' | 'false' | 'grammar' | 'spelling';
}

const WEEKDAYS = ['一', '二', '三', '四', '五', '六', '日'];
const HOURS = Array.from({ length: 24 }, (_, i) => i);
const MINUTES = Array.from({ length: 60 }, (_, i) => i);
const QUICK_TIMES = [
  { label: '09:00', h: 9, m: 0 },
  { label: '12:00', h: 12, m: 0 },
  { label: '18:00', h: 18, m: 0 },
  { label: '23:59', h: 23, m: 59 },
];

const pad2 = (n: number) => String(n).padStart(2, '0');

interface ParsedValue {
  year: number;
  month: number; // 0..11
  day: number;
  hour: number;
  minute: number;
  hasDate: boolean;
  hasTime: boolean;
}

function parsePickerValue(raw: string | undefined, mode: DateTimePickerMode): ParsedValue {
  const now = new Date();
  const base: ParsedValue = {
    year: now.getFullYear(),
    month: now.getMonth(),
    day: now.getDate(),
    hour: now.getHours(),
    minute: now.getMinutes(),
    hasDate: false,
    hasTime: false,
  };
  const str = (raw || '').trim();
  if (!str) return base;

  if (mode === 'time') {
    const m = /^(\d{1,2}):(\d{2})/.exec(str);
    if (m) {
      return {
        ...base,
        hour: Math.min(23, Math.max(0, Number(m[1]))),
        minute: Math.min(59, Math.max(0, Number(m[2]))),
        hasTime: true,
      };
    }
    return base;
  }

  const normalized = str.replace(' ', 'T');
  const dm = /^(\d{4})-(\d{1,2})-(\d{1,2})(?:T(\d{1,2}):(\d{2}))?/.exec(normalized);
  if (!dm) return base;
  return {
    year: Number(dm[1]),
    month: Math.min(11, Math.max(0, Number(dm[2]) - 1)),
    day: Math.min(31, Math.max(1, Number(dm[3]))),
    hour: dm[4] !== undefined ? Math.min(23, Math.max(0, Number(dm[4]))) : 9,
    minute: dm[5] !== undefined ? Math.min(59, Math.max(0, Number(dm[5]))) : 0,
    hasDate: true,
    hasTime: dm[4] !== undefined,
  };
}

function formatIsoValue(v: ParsedValue, mode: DateTimePickerMode): string {
  const datePart = `${v.year}-${pad2(v.month + 1)}-${pad2(v.day)}`;
  const timePart = `${pad2(v.hour)}:${pad2(v.minute)}`;
  if (mode === 'date') return datePart;
  if (mode === 'time') return timePart;
  return `${datePart}T${timePart}`;
}

function formatDisplayText(raw: string | undefined, mode: DateTimePickerMode): string {
  const str = (raw || '').trim();
  if (!str) return '';
  const parsed = parsePickerValue(str, mode);
  if (mode === 'time') return parsed.hasTime ? `${pad2(parsed.hour)}:${pad2(parsed.minute)}` : str;
  if (mode === 'date') {
    return parsed.hasDate ? `${parsed.year}-${pad2(parsed.month + 1)}-${pad2(parsed.day)}` : str;
  }
  return parsed.hasDate
    ? `${parsed.year}-${pad2(parsed.month + 1)}-${pad2(parsed.day)} ${pad2(parsed.hour)}:${pad2(parsed.minute)}`
    : str;
}

function buildCalendarCells(year: number, month: number) {
  const firstDay = new Date(year, month, 1);
  // 转为周一为 0..周日为 6
  const startOffset = (firstDay.getDay() + 6) % 7;
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const prevMonthDays = new Date(year, month, 0).getDate();

  const cells: Array<{ year: number; month: number; day: number; outside: boolean }> = [];
  for (let i = startOffset - 1; i >= 0; i--) {
    const d = new Date(year, month - 1, prevMonthDays - i);
    cells.push({ year: d.getFullYear(), month: d.getMonth(), day: d.getDate(), outside: true });
  }
  for (let d = 1; d <= daysInMonth; d++) {
    cells.push({ year, month, day: d, outside: false });
  }
  while (cells.length < 42) {
    const nextDay = cells.length - startOffset - daysInMonth + 1;
    const d = new Date(year, month + 1, nextDay);
    cells.push({ year: d.getFullYear(), month: d.getMonth(), day: d.getDate(), outside: true });
  }
  return cells;
}

export function DateTimePicker({
  mode,
  value,
  defaultValue,
  onValueChange,
  placeholder,
  disabled,
  controlSize = 'default',
  className,
  id,
  name,
  required,
  'aria-label': ariaLabel,
  'aria-invalid': ariaInvalid,
}: DateTimePickerProps) {
  const isControlled = value !== undefined;
  const [internalVal, setInternalVal] = React.useState(defaultValue ?? '');
  const currentVal = isControlled ? value : internalVal;

  const parsed = React.useMemo(() => parsePickerValue(currentVal, mode), [currentVal, mode]);
  const [open, setOpen] = React.useState(false);
  const [viewYear, setViewYear] = React.useState(parsed.year);
  const [viewMonth, setViewMonth] = React.useState(parsed.month);

  React.useEffect(() => {
    if (open) {
      const p = parsePickerValue(currentVal, mode);
      setViewYear(p.year);
      setViewMonth(p.month);
    }
  }, [open, currentVal, mode]);

  const emitValue = React.useCallback(
    (next: string) => {
      if (!isControlled) setInternalVal(next);
      onValueChange?.(next);
    },
    [isControlled, onValueChange],
  );

  const today = React.useMemo(() => {
    const d = new Date();
    return { year: d.getFullYear(), month: d.getMonth(), day: d.getDate() };
  }, []);

  const cells = React.useMemo(() => buildCalendarCells(viewYear, viewMonth), [viewYear, viewMonth]);

  const stepMonth = (delta: number) => {
    const d = new Date(viewYear, viewMonth + delta, 1);
    setViewYear(d.getFullYear());
    setViewMonth(d.getMonth());
  };

  const handleSelectDate = (cell: { year: number; month: number; day: number }) => {
    const next: ParsedValue = {
      ...parsed,
      year: cell.year,
      month: cell.month,
      day: cell.day,
      hasDate: true,
    };
    setViewYear(cell.year);
    setViewMonth(cell.month);
    emitValue(formatIsoValue(next, mode));
    if (mode === 'date') setOpen(false);
  };

  const handleSelectHour = (hour: number) => {
    const next: ParsedValue = { ...parsed, hour, hasDate: true, hasTime: true };
    emitValue(formatIsoValue(next, mode));
  };

  const handleSelectMinute = (minute: number) => {
    const next: ParsedValue = { ...parsed, minute, hasDate: true, hasTime: true };
    emitValue(formatIsoValue(next, mode));
  };

  const handleNow = () => {
    const d = new Date();
    const next: ParsedValue = {
      year: d.getFullYear(),
      month: d.getMonth(),
      day: d.getDate(),
      hour: d.getHours(),
      minute: d.getMinutes(),
      hasDate: true,
      hasTime: true,
    };
    setViewYear(next.year);
    setViewMonth(next.month);
    emitValue(formatIsoValue(next, mode));
    if (mode === 'date') setOpen(false);
  };

  const isMobile = useBreakpoint() === 'mobile';
  const displayText = formatDisplayText(currentVal, mode);
  const fallbackPlaceholder =
    placeholder ||
    (mode === 'date'
      ? '选择日期'
      : mode === 'time'
        ? '选择时间'
        : '选择日期与时间');

  return (
    <div data-slot="date-time-picker" className={cn('relative w-full min-w-0', className)}>
      {name ? <input type="hidden" name={name} value={currentVal} required={required} /> : null}
      <Popover open={open} onOpenChange={disabled ? undefined : setOpen}>
        <PopoverTrigger
          render={
            <button
              id={id}
              type="button"
              disabled={disabled}
              aria-label={ariaLabel}
              aria-invalid={ariaInvalid}
              className={cn(
                'focus-field flex w-full min-w-0 cursor-pointer items-center justify-between gap-2 rounded-[8px] border border-[#E5E5E5] bg-card px-2.5 text-left text-[13px] text-foreground shadow-[0_1px_2px_rgba(0,0,0,0.04)] transition-colors hover:border-[#D4D4D4] disabled:pointer-events-none disabled:cursor-not-allowed disabled:bg-muted/60 disabled:opacity-60 aria-invalid:border-destructive aria-invalid:ring-2 aria-invalid:ring-destructive/20 dark:border-[#2E2E32] dark:hover:border-[#3E3E44]',
                controlSize === 'lg' ? 'h-9' : 'h-8',
              )}
            />
          }
        >
          <span
            className={cn(
              'min-w-0 flex-1 truncate tabular-nums',
              displayText ? 'text-foreground' : 'text-[#A3A3A3]',
            )}
          >
            {displayText || fallbackPlaceholder}
          </span>
          <span className="flex shrink-0 items-center gap-1 text-[#8F8F8F]">
            {displayText && !disabled ? (
              <span
                role="button"
                tabIndex={-1}
                title="清空"
                aria-label="清空时间"
                onPointerDown={(e) => e.stopPropagation()}
                onMouseDown={(e) => e.stopPropagation()}
                onClick={(e) => {
                  e.stopPropagation();
                  emitValue('');
                }}
                className="grid size-4 place-items-center rounded-full hover:bg-muted hover:text-foreground"
              >
                <IconX className="size-3" stroke={2} />
              </span>
            ) : null}
            {mode === 'time' ? (
              <IconClock className="size-3.5" stroke={1.75} />
            ) : (
              <IconCalendar className="size-3.5" stroke={1.75} />
            )}
          </span>
        </PopoverTrigger>

        <PopoverContent
          align="start"
          sideOffset={6}
          className={cn(
            'w-auto max-w-[calc(100vw-16px)] rounded-[16px] border-[#E5E5E5] bg-[var(--aui-overlay)] p-1.5 shadow-[var(--aui-shadow-popover)] dark:border-[#2E2E34]',
          )}
        >
          <div className="rounded-[12px] bg-[var(--aui-surface)] p-3">
            <div className={cn('flex gap-3', mode === 'datetime-local' ? 'flex-col sm:flex-row' : 'flex-col')}>
              {/* 日历网格面板（date / datetime-local） */}
              {mode !== 'time' ? (
                <div className={cn('shrink-0', isMobile ? 'w-[min(280px,calc(100vw-48px))]' : 'w-[244px]')}>
                  <div className="mb-2.5 flex items-center justify-between gap-1">
                    <button
                      type="button"
                      onClick={() => stepMonth(-1)}
                      aria-label="上个月"
                      className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-[var(--aui-muted)] transition-colors hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                    >
                      <IconChevronLeft className="size-4" stroke={1.8} />
                    </button>
                    <div className="flex items-center gap-1 text-[13px] font-semibold text-[var(--aui-ink)] tabular-nums">
                      <button
                        type="button"
                        onClick={() => setViewYear((y) => y - 1)}
                        title="上一年"
                        className="cursor-pointer rounded-[5px] px-1 py-0.5 text-[11px] text-[var(--aui-muted)] hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                      >
                        ‹
                      </button>
                      <span>{viewYear}年</span>
                      <button
                        type="button"
                        onClick={() => setViewYear((y) => y + 1)}
                        title="下一年"
                        className="cursor-pointer rounded-[5px] px-1 py-0.5 text-[11px] text-[var(--aui-muted)] hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                      >
                        ›
                      </button>
                      <span>{viewMonth + 1}月</span>
                    </div>
                    <button
                      type="button"
                      onClick={() => stepMonth(1)}
                      aria-label="下个月"
                      className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-[var(--aui-muted)] transition-colors hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                    >
                      <IconChevronRight className="size-4" stroke={1.8} />
                    </button>
                  </div>

                  <div className="mb-1 grid grid-cols-7 text-center text-[11px] font-medium text-[var(--aui-muted)]">
                    {WEEKDAYS.map((w) => (
                      <span key={w} className="py-1">
                        {w}
                      </span>
                    ))}
                  </div>

                  <div className="grid grid-cols-7 gap-0.5">
                    {cells.map((cell, idx) => {
                      const isSelected =
                        parsed.hasDate &&
                        cell.year === parsed.year &&
                        cell.month === parsed.month &&
                        cell.day === parsed.day;
                      const isToday =
                        cell.year === today.year &&
                        cell.month === today.month &&
                        cell.day === today.day;

                      return (
                        <button
                          key={`${cell.year}-${cell.month}-${cell.day}-${idx}`}
                          type="button"
                          onClick={() => handleSelectDate(cell)}
                          className={cn(
                            'grid size-8 cursor-pointer place-items-center rounded-[8px] text-[12.5px] tabular-nums transition-all',
                            isSelected
                              ? 'bg-[var(--aui-primary)] font-semibold text-[var(--aui-on-primary)] shadow-xs'
                              : isToday
                                ? 'bg-[var(--aui-subtle)] font-semibold text-[var(--aui-ink)] ring-1 ring-[var(--aui-border-strong)]'
                                : cell.outside
                                  ? 'text-[var(--aui-muted)]/45 hover:bg-[var(--aui-subtle)]'
                                  : 'text-[var(--aui-ink)] hover:bg-[var(--aui-subtle)]',
                          )}
                        >
                          {cell.day}
                        </button>
                      );
                    })}
                  </div>
                </div>
              ) : null}

              {/* 时间滚列面板（datetime-local / time） */}
              {mode !== 'date' ? (
                <div
                  className={cn(
                    'flex flex-col justify-between gap-2',
                    mode === 'datetime-local'
                      ? 'border-t border-[var(--aui-border)] pt-2.5 sm:w-[132px] sm:border-t-0 sm:border-l sm:pt-0 sm:pl-3'
                      : 'w-[168px]',
                  )}
                >
                  <div className="flex items-center justify-between text-[11.5px] font-medium text-[var(--aui-muted)]">
                    <span>时间</span>
                    <span className="font-mono text-[12px] font-semibold text-[var(--aui-ink)] tabular-nums">
                      {pad2(parsed.hour)}:{pad2(parsed.minute)}
                    </span>
                  </div>

                  <div className="grid h-[184px] grid-cols-2 gap-1.5">
                    <div className="space-y-0.5 overflow-y-auto rounded-[9px] bg-[var(--aui-subtle)]/65 p-1">
                      {HOURS.map((h) => {
                        const active = parsed.hour === h;
                        return (
                          <button
                            key={h}
                            type="button"
                            onClick={() => handleSelectHour(h)}
                            className={cn(
                              'flex h-7 w-full cursor-pointer items-center justify-center rounded-[6px] text-[12px] tabular-nums transition-colors',
                              active
                                ? 'bg-[var(--aui-primary)] font-semibold text-[var(--aui-on-primary)]'
                                : 'text-[var(--aui-ink)] hover:bg-[var(--aui-surface)]',
                            )}
                          >
                            {pad2(h)}
                          </button>
                        );
                      })}
                    </div>
                    <div className="space-y-0.5 overflow-y-auto rounded-[9px] bg-[var(--aui-subtle)]/65 p-1">
                      {MINUTES.map((m) => {
                        const active = parsed.minute === m;
                        return (
                          <button
                            key={m}
                            type="button"
                            onClick={() => handleSelectMinute(m)}
                            className={cn(
                              'flex h-7 w-full cursor-pointer items-center justify-center rounded-[6px] text-[12px] tabular-nums transition-colors',
                              active
                                ? 'bg-[var(--aui-primary)] font-semibold text-[var(--aui-on-primary)]'
                                : 'text-[var(--aui-ink)] hover:bg-[var(--aui-surface)]',
                            )}
                          >
                            {pad2(m)}
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-1">
                    {QUICK_TIMES.map((qt) => (
                      <button
                        key={qt.label}
                        type="button"
                        onClick={() => {
                          const next: ParsedValue = {
                            ...parsed,
                            hour: qt.h,
                            minute: qt.m,
                            hasDate: true,
                            hasTime: true,
                          };
                          emitValue(formatIsoValue(next, mode));
                        }}
                        className="h-6 cursor-pointer rounded-[6px] bg-[var(--aui-subtle)] text-[11px] font-medium text-[var(--aui-muted)] tabular-nums transition-colors hover:text-[var(--aui-ink)]"
                      >
                        {qt.label}
                      </button>
                    ))}
                  </div>
                </div>
              ) : null}
            </div>

            {/* 底部快捷栏 */}
            <div className="mt-3 flex items-center justify-between gap-2 border-t border-[var(--aui-border)] pt-2.5">
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => {
                    emitValue('');
                    setOpen(false);
                  }}
                  className="h-7 cursor-pointer rounded-[7px] px-2 text-[12px] font-medium text-[var(--aui-muted)] transition-colors hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                >
                  清空
                </button>
                <button
                  type="button"
                  onClick={handleNow}
                  className="h-7 cursor-pointer rounded-[7px] px-2 text-[12px] font-medium text-[var(--aui-ink)] transition-colors hover:bg-[var(--aui-subtle)]"
                >
                  {mode === 'date' ? '今天' : '此刻'}
                </button>
              </div>
              <button
                type="button"
                onClick={() => setOpen(false)}
                className="h-7 cursor-pointer rounded-[7px] bg-[var(--aui-primary)] px-3 text-[12px] font-medium text-[var(--aui-on-primary)] transition-opacity hover:opacity-90"
              >
                确定
              </button>
            </div>
          </div>
        </PopoverContent>
      </Popover>
    </div>
  );
}
