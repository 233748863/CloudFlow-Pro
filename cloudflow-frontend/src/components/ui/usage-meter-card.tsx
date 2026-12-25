import * as React from 'react';
import { NumberTicker } from '@/components/ui/number-ticker';
import { cn } from '@/lib/utils';

/* 预算与资源执行计量卡（参考 @affectui usage-meter，分段进度条 + 悬停分类占比 + 底部微指标条） */

export interface MeterSegment {
  id: string;
  label: string;
  value: number;
  colorToken: string;
}

export interface MeterSubLimit {
  id: string;
  label: string;
  used: number;
  total: number;
  unit?: string;
}

export interface UsageMeterCardProps {
  title: string;
  subtitle?: string;
  used: number;
  total: number;
  unit?: string;
  formatValue?: (val: number) => string;
  segments: MeterSegment[];
  subLimits?: MeterSubLimit[];
  actionLabel?: string;
  onAction?: () => void;
  className?: string;
}

function defaultFormat(v: number): string {
  return new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 0 }).format(Math.round(v));
}

export function UsageMeterCard({
  title,
  subtitle,
  used,
  total,
  unit = '',
  formatValue = defaultFormat,
  segments,
  subLimits = [],
  actionLabel,
  onAction,
  className,
}: UsageMeterCardProps) {
  const [activeSegId, setActiveSegId] = React.useState<string | null>(null);

  const safeTotal = Math.max(total, 0);
  const safeUsed = Math.max(used, 0);
  const ratio = safeTotal > 0 ? safeUsed / safeTotal : 0;
  const pct = Math.min(999, Math.round(ratio * 100));
  const state: 'ok' | 'warn' | 'limit' =
    ratio >= 0.95 ? 'limit' : ratio >= 0.78 ? 'warn' : 'ok';

  const denominator = Math.max(safeTotal, safeUsed, 1);
  const activeSeg = activeSegId ? segments.find((s) => s.id === activeSegId) : undefined;

  return (
    <div
      data-slot="usage-meter-card"
      className={cn(
        'cf-viz-card-rise flex flex-col rounded-[10px] border border-border bg-card shadow-[0_1px_2px_rgba(15,23,42,0.04)]',
        className,
      )}
      style={{ animationDelay: '130ms' }}
    >
      <div className="flex items-start justify-between gap-2 border-b border-border/70 px-3.5 py-2.5">
        <div className="min-w-0">
          <h3 className="truncate text-[13px] font-semibold text-foreground">{title}</h3>
          {subtitle ? (
            <p className="mt-0.5 truncate text-[11px] text-muted-foreground">{subtitle}</p>
          ) : null}
        </div>
        <span
          className={cn(
            'cf-viz-pop inline-flex shrink-0 items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold tabular-nums',
            state === 'limit'
              ? 'bg-[var(--error-soft)] text-[var(--error)]'
              : state === 'warn'
                ? 'bg-[var(--warning-soft)] text-[var(--warning)]'
                : 'bg-[var(--info-soft)] text-[var(--info)]',
          )}
        >
          <span
            className="cf-viz-live-dot size-1.5 rounded-full"
            style={{
              backgroundColor:
                state === 'limit'
                  ? 'var(--error)'
                  : state === 'warn'
                    ? 'var(--warning)'
                    : 'var(--info)',
              color:
                state === 'limit'
                  ? 'var(--error)'
                  : state === 'warn'
                    ? 'var(--warning)'
                    : 'var(--info)',
            }}
          />
          <NumberTicker value={pct} duration={650} />%
        </span>
      </div>

      <div className="flex flex-1 flex-col px-3.5 pt-3 pb-2.5">
        {/* 主用量滚轮数字 */}
        <div className="flex items-baseline justify-between gap-2">
          <div className="flex flex-wrap items-baseline gap-1.5">
            <span className="text-[22px] font-semibold leading-none tracking-tight text-foreground tabular-nums">
              <NumberTicker value={safeUsed} format={formatValue} duration={720} />
            </span>
            <span className="text-xs text-muted-foreground tabular-nums">
              / {formatValue(safeTotal)} {unit}
            </span>
          </div>
          {activeSeg ? (
            <span className="cf-viz-pop inline-flex items-center gap-1 text-[11px] font-medium text-foreground tabular-nums">
              <span
                className="size-2 rounded-[2px]"
                style={{ backgroundColor: activeSeg.colorToken }}
              />
              {activeSeg.label} {formatValue(activeSeg.value)}
            </span>
          ) : null}
        </div>

        {/* 多段进度条（平滑生长） */}
        <div
          role="meter"
          aria-label={title}
          aria-valuemin={0}
          aria-valuemax={safeTotal}
          aria-valuenow={Math.min(safeUsed, safeTotal)}
          onPointerLeave={() => setActiveSegId(null)}
          className="cf-viz-seg-grow mt-2.5 flex h-2.5 w-full overflow-hidden rounded-[5px] bg-[var(--chart-track)]"
        >
          {segments.map((seg) => {
            const widthPct = (Math.max(0, seg.value) / denominator) * 100;
            if (widthPct <= 0) return null;
            const dimmed = activeSegId !== null && activeSegId !== seg.id;
            return (
              <span
                key={seg.id}
                onPointerEnter={() => setActiveSegId(seg.id)}
                className="h-full border-r-2 border-card last:border-r-0 transition-opacity duration-200"
                style={{
                  width: `${widthPct}%`,
                  backgroundColor: seg.colorToken,
                  opacity: dimmed ? 0.3 : 1,
                }}
              />
            );
          })}
        </div>

        {/* 图例明细 */}
        <div
          className="mt-2.5 grid grid-cols-2 gap-x-3 gap-y-1 text-[11px]"
          onPointerLeave={() => setActiveSegId(null)}
        >
          {segments.map((seg) => {
            const isActive = activeSegId === seg.id;
            return (
              <div
                key={seg.id}
                onPointerEnter={() => setActiveSegId(seg.id)}
                className={cn(
                  'flex items-center justify-between gap-1.5 rounded-[5px] px-1.5 py-0.5 transition-colors',
                  isActive && 'bg-secondary',
                )}
              >
                <span className="inline-flex min-w-0 items-center gap-1.5 text-muted-foreground">
                  <span
                    className="size-2 shrink-0 rounded-[2px]"
                    style={{ backgroundColor: seg.colorToken }}
                  />
                  <span className="truncate">{seg.label}</span>
                </span>
                <span className="shrink-0 font-medium text-foreground tabular-nums">
                  {formatValue(seg.value)}
                </span>
              </div>
            );
          })}
        </div>

        {/* 子项微进度条（对齐 @affectui usage-meter 底部 limits 区） */}
        {subLimits.length > 0 ? (
          <div className="mt-3 grid grid-cols-2 gap-2.5 border-t border-border/70 pt-2.5">
            {subLimits.map((item) => {
              const subRatio = item.total > 0 ? Math.min(100, (item.used / item.total) * 100) : 0;
              return (
                <div key={item.id} className="min-w-0">
                  <div className="flex items-center justify-between gap-1 text-[11px]">
                    <span className="truncate text-muted-foreground">{item.label}</span>
                    <span className="shrink-0 font-medium text-foreground tabular-nums">
                      {item.used}/{item.total}
                      {item.unit ?? ''}
                    </span>
                  </div>
                  <div className="mt-1 h-1.5 w-full overflow-hidden rounded-full bg-[var(--chart-track)]">
                    <div
                      className="h-full rounded-full bg-[var(--chart-1)] transition-all duration-300"
                      style={{ width: `${subRatio}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        ) : null}
      </div>

      {/* 底部剩余额度与跳转入口 */}
      <div className="flex items-center justify-between border-t border-border/60 bg-background/50 px-3.5 py-2 text-[11px] text-muted-foreground">
        <span className="truncate tabular-nums">
          剩余可用：<strong className="font-medium text-foreground">{formatValue(Math.max(0, safeTotal - safeUsed))}</strong>{' '}
          {unit}
        </span>
        {actionLabel && onAction ? (
          <button
            type="button"
            onClick={onAction}
            className="shrink-0 cursor-pointer font-medium text-primary hover:underline"
          >
            {actionLabel}
          </button>
        ) : null}
      </div>
    </div>
  );
}
