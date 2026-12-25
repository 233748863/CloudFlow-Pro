import * as React from 'react';
import { NumberTicker } from '@/components/ui/number-ticker';
import { cn } from '@/lib/utils';

/* 1:1 对齐 ui-vault affectui/compact-breakdown：灰托盘包白卡 + 蓝灰克制色阶 + 滚轮总数与悬停聚焦 */

export interface BreakdownSegment {
  id: string;
  label: string;
  value: number;
  color?: string;
  hint?: string;
}

export interface CompactBreakdownProps {
  title: string;
  subtitle?: string;
  unit?: string;
  totalOverride?: number;
  segments: BreakdownSegment[];
  activeId?: string | null;
  onSelect?: (id: string) => void;
  className?: string;
}

const AFFECTUI_RAMP = ['#2F6BFF', '#74A0FF', '#B4CBFF', '#A8A8AE', '#D4D4D8', '#E5E5E7'];

export function CompactBreakdown({
  title,
  subtitle,
  unit = '',
  totalOverride,
  segments,
  activeId,
  onSelect,
  className,
}: CompactBreakdownProps) {
  const [hoveredId, setHoveredId] = React.useState<string | null>(null);
  const focusId = hoveredId ?? activeId ?? null;
  const sum = React.useMemo(
    () => segments.reduce((acc, s) => acc + Math.max(0, s.value), 0),
    [segments],
  );
  const displayTotal = totalOverride ?? sum;

  return (
    <div
      data-slot="compact-breakdown"
      className={cn('rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]', className)}
    >
      <div className="flex h-full flex-col justify-between gap-2.5 rounded-[14px] bg-card px-4 py-3 shadow-[0_0_0_1px_#ECECEC,0_1px_2px_rgba(0,0,0,0.04)] dark:shadow-[0_0_0_1px_#2A2A2E]">
        <div className="flex items-baseline justify-between gap-3">
          <div className="min-w-0">
            <div className="text-[13px] font-semibold text-foreground">{title}</div>
            {subtitle ? (
              <div className="mt-0.5 truncate text-[11.5px] text-muted-foreground">{subtitle}</div>
            ) : null}
          </div>
          <div className="flex shrink-0 items-baseline gap-1">
            <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-foreground tabular-nums">
              <NumberTicker value={displayTotal} />
            </span>
            {unit ? <span className="text-[11.5px] text-muted-foreground">{unit}</span> : null}
          </div>
        </div>

        {/* affectui 蓝灰单色系分段条 */}
        <div className="flex h-2 w-full gap-[2px] rounded-[4px]">
          {sum <= 0 ? (
            <div className="h-full w-full rounded-[4px] bg-[#EFEFEF] dark:bg-[#26262A]" />
          ) : (
            segments
              .filter((s) => s.value > 0)
              .map((seg, idx) => {
                const pct = Math.max(3, (seg.value / sum) * 100);
                const dimmed = focusId !== null && focusId !== seg.id;
                const fill = AFFECTUI_RAMP[idx % AFFECTUI_RAMP.length];
                return (
                  <button
                    key={seg.id}
                    type="button"
                    title={`${seg.label}：${seg.value}${unit}`}
                    onMouseEnter={() => setHoveredId(seg.id)}
                    onMouseLeave={() => setHoveredId(null)}
                    onClick={() => onSelect?.(seg.id)}
                    style={{
                      width: `${pct}%`,
                      backgroundColor: fill,
                      opacity: dimmed ? 0.25 : 1,
                      transform: focusId === seg.id ? 'scaleY(1.35)' : undefined,
                    }}
                    className="cf-viz-seg-grow h-full cursor-pointer rounded-[2.5px] transition-all duration-200 first:rounded-l-[4px] last:rounded-r-[4px]"
                  />
                );
              })
          )}
        </div>

        {/* 细分图例行 */}
        <div className="grid grid-cols-2 gap-x-3 gap-y-1 sm:grid-cols-3">
          {segments.map((seg, idx) => {
            const share = sum > 0 ? Math.round((seg.value / sum) * 100) : 0;
            const highlighted = focusId === seg.id;
            const fill = AFFECTUI_RAMP[idx % AFFECTUI_RAMP.length];
            return (
              <button
                key={seg.id}
                type="button"
                onMouseEnter={() => setHoveredId(seg.id)}
                onMouseLeave={() => setHoveredId(null)}
                onClick={() => onSelect?.(seg.id)}
                className={cn(
                  'flex h-[28px] items-center justify-between gap-2 rounded-[7px] px-2 text-left text-[12px] transition-colors',
                  onSelect ? 'cursor-pointer' : 'cursor-default',
                  highlighted
                    ? 'bg-[#F4F4F5] dark:bg-[#26262A]'
                    : 'hover:bg-[#F8F8F8] dark:hover:bg-[#222225]',
                )}
              >
                <span className="flex min-w-0 items-center gap-2">
                  <span
                    className="size-2 shrink-0 rounded-[2.5px]"
                    style={{ backgroundColor: fill }}
                  />
                  <span className="truncate text-[#404040] dark:text-[#C8C8CC]">{seg.label}</span>
                </span>
                <span className="shrink-0 font-medium text-foreground tabular-nums">
                  {seg.value}
                  <span className="ml-1 text-[11px] font-normal text-[#8F8F8F]">{share}%</span>
                </span>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}
