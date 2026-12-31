import * as React from 'react';
import { IconActivity } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export interface LatencyRangePoint {
  label: string;
  p50Ms: number;
  p95Ms: number;
  avgMs?: number;
  sampleCount?: number;
}

export interface LatencyRangeProps {
  title?: string;
  points: LatencyRangePoint[];
  slaLineMs?: number;
  className?: string;
}

function formatDuration(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '0s';
  if (ms < 1000) return `${Math.round(ms)}ms`;
  const sec = ms / 1000;
  if (sec < 60) return `${sec.toFixed(1)}s`;
  const min = sec / 60;
  if (min < 60) return `${min.toFixed(1)}m`;
  const hr = min / 60;
  return `${hr.toFixed(1)}h`;
}

export function LatencyRange({
  title = '审批耗时 P50 – P95 区间分布',
  points,
  slaLineMs,
  className,
}: LatencyRangeProps) {
  const [hoveredIdx, setHoveredIdx] = React.useState<number | null>(null);

  const maxVal = React.useMemo(() => {
    const dataMax = points.reduce((acc, p) => Math.max(acc, p.p95Ms, p.p50Ms), 0);
    return Math.max(dataMax * 1.15, (slaLineMs ?? 0) * 1.15, 1000);
  }, [points, slaLineMs]);

  const activePoint = hoveredIdx !== null ? points[hoveredIdx] : points[points.length - 1];
  const slaPct = slaLineMs && slaLineMs > 0 ? Math.min(96, (slaLineMs / maxVal) * 100) : null;
  const isAboveSla = Boolean(activePoint && slaLineMs && activePoint.p95Ms > slaLineMs);

  return (
    <div className={cn('flex flex-col rounded-[12px] border border-border bg-card p-4', className)}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[13px] font-semibold text-foreground">
          <IconActivity className="size-4 text-primary" stroke={1.8} />
          <span>{title}</span>
        </div>
        {slaLineMs ? (
          <Badge tone="neutral" className="h-5 font-mono text-[10px]">
            SLA 红线 {formatDuration(slaLineMs)}
          </Badge>
        ) : null}
      </div>

      <div className="mt-2.5 flex flex-wrap items-baseline justify-between gap-2 rounded-[9px] bg-muted/35 px-3 py-2">
        <div className="flex items-baseline gap-2">
          <span className="text-[11px] text-muted-foreground">{activePoint?.label ?? '最新'}</span>
          <span className="font-mono text-sm font-semibold tabular-nums text-foreground">
            {activePoint ? `${formatDuration(activePoint.p50Ms)} – ${formatDuration(activePoint.p95Ms)}` : '暂无样本'}
          </span>
        </div>
        <div className="flex items-center gap-2 text-[11px]">
          {activePoint?.sampleCount !== undefined ? (
            <span className="font-mono text-muted-foreground">样本 {activePoint.sampleCount}</span>
          ) : null}
          {activePoint ? (
            <span
              className={cn(
                'font-medium',
                isAboveSla ? 'text-red-600 dark:text-red-400' : 'text-emerald-600 dark:text-emerald-400',
              )}
            >
              {isAboveSla ? '超出 SLA 红线' : '处于达标区间'}
            </span>
          ) : null}
        </div>
      </div>

      {points.length === 0 ? (
        <div className="flex h-44 items-center justify-center text-xs text-muted-foreground">
          暂无真实聚合耗时样本
        </div>
      ) : (
        <div className="relative mt-4 h-44 select-none pt-2">
          {slaPct !== null ? (
            <div
              style={{ bottom: `${slaPct}%` }}
              className="pointer-events-none absolute inset-x-0 z-10 border-t border-dashed border-red-500/70"
            />
          ) : null}

          <div className="flex h-full items-end gap-1.5 pb-6">
            {points.map((pt, idx) => {
              const p50Bottom = Math.max(2, (pt.p50Ms / maxVal) * 100);
              const p95Top = Math.max(p50Bottom + 4, (pt.p95Ms / maxVal) * 100);
              const barHeight = Math.max(4, p95Top - p50Bottom);
              const over = Boolean(slaLineMs && pt.p95Ms > slaLineMs);
              const active = hoveredIdx === idx;

              return (
                <button
                  key={`${pt.label}_${idx}`}
                  type="button"
                  onMouseEnter={() => setHoveredIdx(idx)}
                  onMouseLeave={() => setHoveredIdx(null)}
                  onFocus={() => setHoveredIdx(idx)}
                  className="group relative flex h-full flex-1 flex-col items-center justify-end focus:outline-none"
                >
                  <div
                    className={cn(
                      'relative h-full w-full rounded-[4px] transition-colors',
                      active ? 'bg-muted/70' : 'hover:bg-muted/40',
                    )}
                  >
                    <div
                      style={{ bottom: `${p50Bottom}%`, height: `${barHeight}%` }}
                      className={cn(
                        'absolute inset-x-1 rounded-full transition-all',
                        over ? 'bg-red-500/75' : 'bg-primary/70',
                        active && 'ring-2 ring-primary/40',
                      )}
                    />
                    <div
                      style={{ bottom: `${p50Bottom}%` }}
                      className="absolute inset-x-0.5 h-[2px] rounded-full bg-foreground"
                    />
                  </div>
                  <span className="mt-1.5 w-full truncate text-center font-mono text-[10px] text-muted-foreground">
                    {pt.label}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
