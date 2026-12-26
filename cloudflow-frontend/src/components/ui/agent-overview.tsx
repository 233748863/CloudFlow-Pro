import * as React from 'react';
import { IconArrowRight, IconArrowUpRight } from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { NumberTicker } from '@/components/ui/number-ticker';

/* 1:1 移植 affectui Agent Overview（6 维实时监控卡片网格）：
 * 1) activity（业务调用/发起日分布堆叠柱图）
 * 2) timeSplit（耗时/状态占比色带）
 * 3) budget（批次处理量 vs 警戒水位）
 * 4) latency（响应耗时 P50 / P95 双轨区间 + SLA 目标线）
 * 5) transit（在途流转进度条 + 来源→目标）
 * 6) window（下次调度时间窗 + 实时红线指针）
 */

const SERIES_PALETTE = [
  'var(--aui-blue)',
  'var(--aui-indigo)',
  'var(--aui-teal)',
  'var(--aui-orange)',
  'var(--aui-purple)',
];

export interface OverviewActivityCard {
  title: string;
  unit?: string;
  series: Array<{ id: string; name: string }>;
  days: Array<{ label: string; counts: Record<string, number> }>;
  onAction?: () => void;
  actionLabel?: string;
}

export interface OverviewTimeSplitCard {
  title: string;
  live?: boolean;
  slices: Array<{ id: string; label: string; value: number; unit?: string; tone?: 'blue' | 'teal' | 'amber' | 'neutral' }>;
  onAction?: () => void;
  actionLabel?: string;
}

export interface OverviewBudgetCard {
  title: string;
  unit?: string;
  limit: number;
  limitLabel?: string;
  runs: Array<{ id: string; label: string; value: number }>;
  onAction?: () => void;
  actionLabel?: string;
}

export interface OverviewLatencyCard {
  title: string;
  targetMs: number;
  targetLabel?: string;
  points: Array<{ label: string; p50: number; p95: number; count?: number }>;
  onAction?: () => void;
  actionLabel?: string;
}

export interface OverviewTransitCard {
  title: string;
  from: { code: string; label: string };
  to: { code: string; label: string };
  progress: number;
  statusLabel: string;
  etaLabel: string;
  onAction?: () => void;
  actionLabel?: string;
}

export interface OverviewWindowCard {
  title: string;
  taskLabel: string;
  startLabel: string;
  endLabel: string;
  nowPercent: number;
  windowStartPercent: number;
  windowEndPercent: number;
  note?: string;
  onAction?: () => void;
  actionLabel?: string;
}

export interface AgentOverviewProps {
  title?: string;
  subtitle?: string;
  activity?: OverviewActivityCard;
  timeSplit?: OverviewTimeSplitCard;
  budget?: OverviewBudgetCard;
  latency?: OverviewLatencyCard;
  transit?: OverviewTransitCard;
  window?: OverviewWindowCard;
  className?: string;
}

function CardHeaderRow({
  title,
  actionLabel,
  onAction,
}: {
  title: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  return (
    <div className="flex items-center justify-between gap-2">
      <span className="truncate text-[13px] font-semibold text-[var(--aui-ink)]">{title}</span>
      {onAction ? (
        <button
          type="button"
          onClick={onAction}
          className="inline-flex shrink-0 cursor-pointer items-center gap-0.5 rounded-[6px] px-1.5 py-0.5 text-[11.5px] font-medium text-[var(--aui-muted)] transition-colors hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
        >
          <span>{actionLabel || '查看'}</span>
          <IconArrowUpRight className="size-3" stroke={1.8} />
        </button>
      ) : null}
    </div>
  );
}

function ActivityMiniCard({ cfg }: { cfg: OverviewActivityCard }) {
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const days = cfg.days.slice(-12);
  const totals = days.map((d) =>
    cfg.series.reduce((sum, s) => sum + (Number(d.counts[s.id]) || 0), 0),
  );
  const grandTotal = totals.reduce((a, b) => a + b, 0);
  const maxDay = Math.max(1, ...totals);
  const activeDay = hoverIdx !== null ? days[hoverIdx] : null;
  const activeTotal = hoverIdx !== null ? totals[hoverIdx] : grandTotal;

  return (
    <div className="ui-aov__card">
      <CardHeaderRow title={cfg.title} actionLabel={cfg.actionLabel} onAction={cfg.onAction} />
      <div className="flex items-baseline justify-between gap-2">
        <div className="flex items-baseline gap-1.5">
          <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
            <NumberTicker value={activeTotal} />
          </span>
          <span className="text-[11.5px] text-[var(--aui-muted)]">{cfg.unit || '次'}</span>
        </div>
        <span className="text-[11.5px] text-[var(--aui-muted)] tabular-nums">
          {activeDay ? `${activeDay.label} 合计` : `近 ${days.length} 期总计`}
        </span>
      </div>

      <div
        className="grid h-[82px] items-end gap-1.5 pt-2"
        style={{ gridTemplateColumns: `repeat(${Math.max(1, days.length)}, minmax(0, 1fr))` }}
        onMouseLeave={() => setHoverIdx(null)}
      >
        {days.map((d, idx) => {
          const daySum = totals[idx];
          const heightPct = Math.max(6, Math.round((daySum / maxDay) * 100));
          return (
            <div
              key={`${d.label}-${idx}`}
              onMouseEnter={() => setHoverIdx(idx)}
              className="flex h-full cursor-pointer flex-col items-center justify-end gap-1"
            >
              <div
                className={cn(
                  'flex w-full max-w-[18px] flex-col-reverse overflow-hidden rounded-[4px] bg-[var(--aui-subtle)] transition-opacity',
                  hoverIdx !== null && hoverIdx !== idx && 'opacity-45',
                )}
                style={{ height: `${heightPct}%` }}
              >
                {cfg.series.map((s, sIdx) => {
                  const val = Number(d.counts[s.id]) || 0;
                  if (val <= 0 || daySum <= 0) return null;
                  return (
                    <span
                      key={s.id}
                      style={{
                        height: `${(val / daySum) * 100}%`,
                        backgroundColor: SERIES_PALETTE[sIdx % SERIES_PALETTE.length],
                      }}
                    />
                  );
                })}
              </div>
              <span className="text-[10px] text-[var(--aui-muted)] tabular-nums">{d.label.slice(-2)}</span>
            </div>
          );
        })}
      </div>

      <div className="flex flex-wrap items-center gap-3 pt-1 text-[11px] text-[var(--aui-muted)]">
        {cfg.series.map((s, idx) => (
          <span key={s.id} className="inline-flex items-center gap-1.5">
            <span
              className="size-2 rounded-[2px]"
              style={{ backgroundColor: SERIES_PALETTE[idx % SERIES_PALETTE.length] }}
            />
            <span>{s.name}</span>
          </span>
        ))}
      </div>
    </div>
  );
}

function TimeSplitMiniCard({ cfg }: { cfg: OverviewTimeSplitCard }) {
  const total = Math.max(1, cfg.slices.reduce((sum, s) => sum + Math.max(0, s.value), 0));
  const toneColor = (tone?: string) => {
    if (tone === 'blue') return 'var(--aui-blue)';
    if (tone === 'teal') return 'var(--aui-success)';
    if (tone === 'amber') return 'var(--aui-orange)';
    return 'var(--aui-border-strong)';
  };

  return (
    <div className="ui-aov__card">
      <CardHeaderRow title={cfg.title} actionLabel={cfg.actionLabel} onAction={cfg.onAction} />
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-baseline gap-1.5">
          <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
            <NumberTicker value={cfg.slices.reduce((s, r) => s + r.value, 0)} />
          </span>
          <span className="text-[11.5px] text-[var(--aui-muted)]">{cfg.slices[0]?.unit || '项'}</span>
        </div>
        {cfg.live ? (
          <span className="inline-flex items-center gap-1.5 rounded-full bg-[var(--aui-success-soft)] px-2 py-0.5 text-[11px] font-medium text-[var(--aui-success)]">
            <span className="size-1.5 animate-pulse rounded-full bg-current" />
            实时采样
          </span>
        ) : null}
      </div>

      <div className="flex h-3 w-full overflow-hidden rounded-full bg-[var(--aui-subtle)]">
        {cfg.slices.map((s) => {
          const pct = (Math.max(0, s.value) / total) * 100;
          if (pct <= 0) return null;
          return (
            <span
              key={s.id}
              title={`${s.label}：${s.value}${s.unit || ''}（${Math.round(pct)}%）`}
              style={{ width: `${pct}%`, backgroundColor: toneColor(s.tone) }}
              className="h-full transition-all duration-500 first:rounded-l-full last:rounded-r-full"
            />
          );
        })}
      </div>

      <div className="grid grid-cols-2 gap-2 pt-1">
        {cfg.slices.map((s) => (
          <div key={s.id} className="flex items-center justify-between gap-2 rounded-[8px] bg-[var(--aui-subtle)] px-2.5 py-1.5 text-[11.5px]">
            <span className="inline-flex min-w-0 items-center gap-1.5 text-[var(--aui-muted)]">
              <span className="size-2 shrink-0 rounded-[2px]" style={{ backgroundColor: toneColor(s.tone) }} />
              <span className="truncate">{s.label}</span>
            </span>
            <span className="shrink-0 font-semibold text-[var(--aui-ink)] tabular-nums">
              {s.value}
              {s.unit || ''}
            </span>
          </div>
        ))}
      </div>
    </div>
  );
}

function BudgetMiniCard({ cfg }: { cfg: OverviewBudgetCard }) {
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const runs = cfg.runs.slice(-16);
  const peak = Math.max(cfg.limit * 1.15, ...runs.map((r) => r.value), 1);
  const limitBottomPct = Math.min(92, Math.max(12, Math.round((cfg.limit / peak) * 100)));
  const active = hoverIdx !== null ? runs[hoverIdx] : runs[runs.length - 1];
  const avg = runs.length > 0 ? Math.round(runs.reduce((s, r) => s + r.value, 0) / runs.length) : 0;

  return (
    <div className="ui-aov__card">
      <CardHeaderRow title={cfg.title} actionLabel={cfg.actionLabel} onAction={cfg.onAction} />
      <div className="flex items-baseline justify-between gap-2">
        <div className="flex items-baseline gap-1.5">
          <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
            <NumberTicker value={hoverIdx !== null && active ? active.value : avg} />
          </span>
          <span className="text-[11.5px] text-[var(--aui-muted)]">{cfg.unit || '单'}</span>
        </div>
        <span className="text-[11.5px] text-[var(--aui-muted)] tabular-nums">
          {hoverIdx !== null && active ? active.label : `${cfg.limitLabel || '预警线'} ${cfg.limit}${cfg.unit || ''}`}
        </span>
      </div>

      <div
        className="relative grid h-[82px] items-end gap-1 pt-2"
        style={{ gridTemplateColumns: `repeat(${Math.max(1, runs.length)}, minmax(0, 1fr))` }}
        onMouseLeave={() => setHoverIdx(null)}
      >
        <div
          className="pointer-events-none absolute inset-x-0 border-t border-dashed border-[var(--aui-orange)]/75"
          style={{ bottom: `${limitBottomPct}%` }}
        />
        {runs.map((r, idx) => {
          const over = r.value > cfg.limit;
          const hPct = Math.max(8, Math.round((r.value / peak) * 100));
          return (
            <div
              key={r.id}
              onMouseEnter={() => setHoverIdx(idx)}
              title={`${r.label}：${r.value}${cfg.unit || ''}`}
              className="flex h-full cursor-pointer items-end justify-center"
            >
              <span
                className={cn(
                  'w-full max-w-[14px] rounded-t-[3px] transition-all',
                  hoverIdx !== null && hoverIdx !== idx && 'opacity-45',
                )}
                style={{
                  height: `${hPct}%`,
                  backgroundColor: over ? 'var(--aui-red)' : 'var(--aui-ink)',
                }}
              />
            </div>
          );
        })}
      </div>

      <div className="flex items-center justify-between text-[11px] text-[var(--aui-muted)] tabular-nums">
        <span>样本 {runs.length} 组</span>
        <span>超阈值 {runs.filter((r) => r.value > cfg.limit).length} 组</span>
      </div>
    </div>
  );
}

function LatencyMiniCard({ cfg }: { cfg: OverviewLatencyCard }) {
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const pts = cfg.points.slice(-14);
  const maxMs = Math.max(cfg.targetMs * 1.2, ...pts.map((p) => p.p95), 100);
  const targetBottomPct = Math.min(92, Math.max(12, Math.round((cfg.targetMs / maxMs) * 100)));
  const active = hoverIdx !== null ? pts[hoverIdx] : pts[pts.length - 1];

  return (
    <div className="ui-aov__card">
      <CardHeaderRow title={cfg.title} actionLabel={cfg.actionLabel} onAction={cfg.onAction} />
      <div className="flex items-baseline justify-between gap-2">
        <div className="flex items-baseline gap-1.5">
          <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
            <NumberTicker value={active?.p50 ?? 0} />
          </span>
          <span className="text-[11.5px] text-[var(--aui-muted)]">ms 中位</span>
        </div>
        <span className="text-[11.5px] text-[var(--aui-muted)] tabular-nums">
          {active ? `${active.label} · 峰值 ${active.p95}ms` : `${cfg.targetLabel || 'SLA'} ${cfg.targetMs}ms`}
        </span>
      </div>

      <div
        className="relative grid h-[82px] items-end gap-1.5 pt-2"
        style={{ gridTemplateColumns: `repeat(${Math.max(1, pts.length)}, minmax(0, 1fr))` }}
        onMouseLeave={() => setHoverIdx(null)}
      >
        <div
          className="pointer-events-none absolute inset-x-0 border-t border-dashed border-[var(--aui-blue)]/65"
          style={{ bottom: `${targetBottomPct}%` }}
        />
        {pts.map((pt, idx) => {
          const p50Pct = Math.max(6, Math.round((pt.p50 / maxMs) * 100));
          const p95Pct = Math.max(p50Pct + 6, Math.round((pt.p95 / maxMs) * 100));
          const over = pt.p95 > cfg.targetMs;
          return (
            <div
              key={`${pt.label}-${idx}`}
              onMouseEnter={() => setHoverIdx(idx)}
              className={cn(
                'relative flex h-full cursor-pointer items-end justify-center transition-opacity',
                hoverIdx !== null && hoverIdx !== idx && 'opacity-45',
              )}
            >
              <span
                className="w-[6px] rounded-full"
                style={{
                  position: 'absolute',
                  bottom: `${p50Pct}%`,
                  height: `${Math.max(6, p95Pct - p50Pct)}%`,
                  backgroundColor: over ? 'var(--aui-red)' : 'var(--aui-blue)',
                  opacity: 0.72,
                }}
              />
              <span
                className="size-[6px] rounded-full bg-[var(--aui-ink)]"
                style={{ position: 'absolute', bottom: `calc(${p50Pct}% - 3px)` }}
              />
            </div>
          );
        })}
      </div>

      <div className="flex items-center justify-between text-[11px] text-[var(--aui-muted)] tabular-nums">
        <span>目标线 {cfg.targetMs}ms</span>
        <span>P50 黑点 · P95 区间杆</span>
      </div>
    </div>
  );
}

function TransitMiniCard({ cfg }: { cfg: OverviewTransitCard }) {
  const pct = Math.min(100, Math.max(0, Math.round(cfg.progress * 100)));
  return (
    <div className="ui-aov__card">
      <CardHeaderRow title={cfg.title} actionLabel={cfg.actionLabel} onAction={cfg.onAction} />
      <div className="flex items-center justify-between gap-2 rounded-[10px] bg-[var(--aui-subtle)] px-3 py-2">
        <div className="min-w-0">
          <div className="truncate text-[12.5px] font-semibold text-[var(--aui-ink)]">{cfg.from.code}</div>
          <div className="truncate text-[11px] text-[var(--aui-muted)]">{cfg.from.label}</div>
        </div>
        <IconArrowRight className="size-4 shrink-0 text-[var(--aui-muted)]" stroke={1.8} />
        <div className="min-w-0 text-right">
          <div className="truncate text-[12.5px] font-semibold text-[var(--aui-ink)]">{cfg.to.code}</div>
          <div className="truncate text-[11px] text-[var(--aui-muted)]">{cfg.to.label}</div>
        </div>
      </div>

      <div className="space-y-1.5">
        <div className="flex items-center justify-between text-[11.5px]">
          <span className="font-medium text-[var(--aui-ink)]">{cfg.statusLabel}</span>
          <span className="font-semibold text-[var(--aui-ink)] tabular-nums">{pct}%</span>
        </div>
        <div className="h-2 w-full overflow-hidden rounded-full bg-[var(--aui-subtle)]">
          <div
            className="h-full rounded-full bg-[var(--aui-ink)] transition-all duration-500"
            style={{ width: `${pct}%` }}
          />
        </div>
        <div className="text-[11px] text-[var(--aui-muted)]">{cfg.etaLabel}</div>
      </div>
    </div>
  );
}

function WindowMiniCard({ cfg }: { cfg: OverviewWindowCard }) {
  const nowPct = Math.min(98, Math.max(2, cfg.nowPercent));
  const leftPct = Math.min(90, Math.max(0, cfg.windowStartPercent));
  const widthPct = Math.min(100 - leftPct, Math.max(10, cfg.windowEndPercent - leftPct));

  return (
    <div className="ui-aov__card">
      <CardHeaderRow title={cfg.title} actionLabel={cfg.actionLabel} onAction={cfg.onAction} />
      <div className="flex items-baseline justify-between gap-2">
        <span className="truncate text-[13.5px] font-semibold text-[var(--aui-ink)]">{cfg.taskLabel}</span>
        <span className="shrink-0 text-[11.5px] text-[var(--aui-muted)] tabular-nums">
          {cfg.startLabel} — {cfg.endLabel}
        </span>
      </div>

      <div className="relative flex h-11 items-center rounded-[10px] bg-[var(--aui-subtle)] px-2">
        <div
          className="absolute h-7 rounded-[7px] bg-[var(--aui-surface)] shadow-[0_0_0_1px_var(--aui-border-strong)]"
          style={{ left: `${leftPct}%`, width: `${widthPct}%` }}
        />
        <div
          className="pointer-events-none absolute top-1 bottom-1 w-[2px] rounded-full bg-[var(--aui-red)]"
          style={{ left: `${nowPct}%` }}
        >
          <span className="absolute -top-1 -left-[3px] size-2 rounded-full bg-[var(--aui-red)]" />
        </div>
      </div>

      <div className="flex items-center justify-between text-[11px] text-[var(--aui-muted)]">
        <span>红线标示当前时间进度</span>
        <span>{cfg.note || '自动巡检窗口'}</span>
      </div>
    </div>
  );
}

export function AgentOverview({
  title,
  subtitle,
  activity,
  timeSplit,
  budget,
  latency,
  transit,
  window: runWindow,
  className,
}: AgentOverviewProps) {
  return (
    <section
      data-slot="agent-overview"
      aria-label={title || '运行指标总览'}
      className={cn('ui-aov', className)}
    >
      {title || subtitle ? (
        <header className="ui-aov__head">
          {title ? <h2 className="ui-aov__title">{title}</h2> : null}
          {subtitle ? <p className="ui-aov__sub">{subtitle}</p> : null}
        </header>
      ) : null}

      <div className="ui-aov__grid">
        {activity ? <ActivityMiniCard cfg={activity} /> : null}
        {timeSplit ? <TimeSplitMiniCard cfg={timeSplit} /> : null}
        {budget ? <BudgetMiniCard cfg={budget} /> : null}
        {latency ? <LatencyMiniCard cfg={latency} /> : null}
        {transit ? <TransitMiniCard cfg={transit} /> : null}
        {runWindow ? <WindowMiniCard cfg={runWindow} /> : null}
      </div>
    </section>
  );
}
