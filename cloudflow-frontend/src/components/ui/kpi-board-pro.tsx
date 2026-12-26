import * as React from 'react';
import { IconArrowRight, IconTrendingDown, IconTrendingUp } from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { NumberTicker } from '@/components/ui/number-ticker';

/* 1:1 移植 affectui KPI Board (Pro)：
 * 顶部周期切换联动滚动数字 + 上排 3 张趋势小卡 + 下排左「当期 vs 上期对比主图」+ 右「焦点业务卡」。
 */

export interface KpiProStat {
  id: string;
  label: string;
  values: number[];
  labels: string[];
  previous?: number;
  lowerIsBetter?: boolean;
  format?: (val: number) => string;
}

export interface KpiBoardProRangeData {
  stats: KpiProStat[];
  overview: {
    title: string;
    labels: string[];
    current: number[];
    previous: number[];
    format?: (val: number) => string;
  };
  focus: {
    title: string;
    note?: string;
    metricLabel: string;
    value: number;
    previous?: number;
    unit?: string;
    format?: (val: number) => string;
    values: number[];
  };
}

export interface KpiBoardProProps {
  title?: string;
  ranges: Array<{ id: string; label: string }>;
  defaultRange?: string;
  dataByRange: Record<string, KpiBoardProRangeData>;
  compareLabel?: string;
  action?: { label: string; onClick: () => void };
  className?: string;
}

function MiniHoverSpark({
  values,
  labels,
  format,
}: {
  values: number[];
  labels: string[];
  format?: (v: number) => string;
}) {
  const [idx, setIdx] = React.useState<number | null>(null);
  const safe = values.length >= 2 ? values : [0, values[0] ?? 0];
  const w = 180;
  const h = 42;
  const max = Math.max(1, ...safe);
  const min = Math.min(0, ...safe);
  const span = Math.max(1, max - min);
  const pts = safe.map((v, i) => ({
    x: 4 + (i / Math.max(1, safe.length - 1)) * (w - 8),
    y: h - 4 - ((v - min) / span) * (h - 10),
    v,
    label: labels[i] ?? `#${i + 1}`,
  }));
  const d = pts.map((p, i) => `${i === 0 ? 'M' : 'L'}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ');
  const active = idx !== null ? pts[idx] : null;
  const fmt = format ?? ((v: number) => Math.round(v).toLocaleString('zh-CN'));

  return (
    <div className="space-y-1">
      <div className="flex h-4 items-center justify-between text-[11px] text-[var(--aui-muted)] tabular-nums">
        <span>{active ? active.label : '悬停查看分期明细'}</span>
        {active ? <strong className="font-semibold text-[var(--aui-ink)]">{fmt(active.v)}</strong> : null}
      </div>
      <svg
        viewBox={`0 0 ${w} ${h}`}
        className="h-[42px] w-full overflow-visible"
        onMouseLeave={() => setIdx(null)}
      >
        <path d={d} fill="none" stroke="var(--aui-blue)" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" />
        {pts.map((p, i) => (
          <g key={i} className="cursor-pointer" onMouseEnter={() => setIdx(i)}>
            <rect x={p.x - 10} y={0} width={20} height={h} fill="transparent" />
            {idx === i ? <circle cx={p.x} cy={p.y} r="3.5" fill="var(--aui-blue)" stroke="var(--aui-surface)" strokeWidth="1.5" /> : null}
          </g>
        ))}
      </svg>
    </div>
  );
}

export function KpiBoardPro({
  title = '核心指标看板',
  ranges,
  defaultRange,
  dataByRange,
  compareLabel = '较上周期',
  action,
  className,
}: KpiBoardProProps) {
  const [rangeId, setRangeId] = React.useState(defaultRange || ranges[0]?.id || '');
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const gradId = React.useId().replace(/:/g, '');
  const currentData = dataByRange[rangeId] ?? Object.values(dataByRange)[0];

  if (!currentData) return null;

  const ov = currentData.overview;
  const ovFmt = ov.format ?? ((v: number) => Math.round(v).toLocaleString('zh-CN'));
  const count = Math.max(2, ov.current.length);
  const w = 540;
  const h = 152;
  const padX = 12;
  const padY = 16;
  const maxV = Math.max(1, ...ov.current, ...ov.previous);

  const curPts = Array.from({ length: count }, (_, i) => ({
    x: padX + (i / Math.max(1, count - 1)) * (w - padX * 2),
    y: h - padY - ((ov.current[i] ?? 0) / maxV) * (h - padY * 2),
    v: ov.current[i] ?? 0,
    prevV: ov.previous[i] ?? 0,
    label: ov.labels[i] ?? `#${i + 1}`,
  }));
  const prevPts = Array.from({ length: count }, (_, i) => ({
    x: padX + (i / Math.max(1, count - 1)) * (w - padX * 2),
    y: h - padY - ((ov.previous[i] ?? 0) / maxV) * (h - padY * 2),
  }));

  const smooth = (pts: Array<{ x: number; y: number }>) =>
    pts.reduce((acc, pt, idx) => {
      if (idx === 0) return `M${pt.x.toFixed(1)},${pt.y.toFixed(1)}`;
      const prev = pts[idx - 1];
      const cx = ((prev.x + pt.x) / 2).toFixed(1);
      return `${acc} C${cx},${prev.y.toFixed(1)} ${cx},${pt.y.toFixed(1)} ${pt.x.toFixed(1)},${pt.y.toFixed(1)}`;
    }, '');

  const curD = smooth(curPts);
  const prevD = smooth(prevPts);
  const areaD = `${curD} L${curPts[curPts.length - 1].x.toFixed(1)},${h - padY} L${curPts[0].x.toFixed(1)},${h - padY} Z`;
  const activePt = hoverIdx !== null ? curPts[hoverIdx] : curPts[curPts.length - 1];

  const focus = currentData.focus;
  const focusDelta =
    focus.previous && focus.previous > 0
      ? ((focus.value - focus.previous) / focus.previous) * 100
      : null;

  return (
    <section
      data-slot="kpi-board-pro"
      aria-label={title}
      className={cn('ui-kbp', className)}
    >
      <div className="flex flex-wrap items-center justify-between gap-2 px-2.5 pt-1 pb-0.5">
        <h2 className="text-[14px] font-semibold text-[var(--aui-ink)]">{title}</h2>
        <div className="inline-flex rounded-[9px] bg-black/[0.05] p-0.5 dark:bg-white/[0.06]">
          {ranges.map((r) => {
            const active = r.id === rangeId;
            return (
              <button
                key={r.id}
                type="button"
                aria-pressed={active}
                onClick={() => {
                  setRangeId(r.id);
                  setHoverIdx(null);
                }}
                className={cn(
                  'h-7 cursor-pointer rounded-[7px] px-2.5 text-[12px] font-medium transition-all',
                  active
                    ? 'bg-[var(--aui-surface)] text-[var(--aui-ink)] shadow-[var(--aui-shadow-card)]'
                    : 'text-[var(--aui-muted)] hover:text-[var(--aui-ink)]',
                )}
              >
                {r.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* 上排 3 张趋势统计卡 */}
      <div className="ui-kbp__top">
        {currentData.stats.slice(0, 3).map((st) => {
          const sum = st.values.reduce((a, b) => a + (Number.isFinite(b) ? b : 0), 0);
          const pct =
            st.previous && st.previous > 0
              ? ((sum - st.previous) / st.previous) * 100
              : null;
          const good = pct === null ? null : st.lowerIsBetter ? pct <= 0 : pct >= 0;
          return (
            <div key={st.id} className="flex flex-col justify-between gap-2 rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)]">
              <div className="space-y-1">
                <div className="text-[12px] font-medium text-[var(--aui-muted)]">{st.label}</div>
                <div className="text-[23px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
                  <NumberTicker value={sum} format={st.format} />
                </div>
                {pct !== null ? (
                  <div className="flex items-center gap-1 text-[11.5px] tabular-nums">
                    <span className={cn('inline-flex items-center gap-0.5 font-medium', good ? 'text-[var(--aui-success)]' : 'text-[var(--aui-danger)]')}>
                      {pct >= 0 ? <IconTrendingUp className="size-3" stroke={2} /> : <IconTrendingDown className="size-3" stroke={2} />}
                      {pct >= 0 ? '+' : ''}
                      {pct.toFixed(1)}%
                    </span>
                    <span className="text-[var(--aui-muted)]">{compareLabel}</span>
                  </div>
                ) : null}
              </div>
              <MiniHoverSpark values={st.values} labels={st.labels} format={st.format} />
            </div>
          );
        })}
      </div>

      {/* 下排：左对比总览图 + 右焦点卡 */}
      <div className="ui-kbp__bottom">
        <div className="rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)]">
          <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
            <div>
              <div className="text-[13px] font-semibold text-[var(--aui-ink)]">{ov.title}</div>
              {activePt ? (
                <div className="mt-0.5 flex items-center gap-3 text-[12px] text-[var(--aui-muted)] tabular-nums">
                  <span>{activePt.label}</span>
                  <span className="inline-flex items-center gap-1">
                    <span className="size-1.5 rounded-full bg-[var(--aui-blue)]" />
                    本期 <strong className="font-semibold text-[var(--aui-ink)]">{ovFmt(activePt.v)}</strong>
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <span className="size-1.5 rounded-full bg-[var(--aui-border-strong)]" />
                    上期 {ovFmt(activePt.prevV)}
                  </span>
                </div>
              ) : null}
            </div>
          </div>

          <svg
            viewBox={`0 0 ${w} ${h}`}
            className="h-[152px] w-full overflow-visible"
            onMouseLeave={() => setHoverIdx(null)}
          >
            <defs>
              <linearGradient id={`kbp-grad-${gradId}`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="var(--aui-blue)" stopOpacity="0.18" />
                <stop offset="100%" stopColor="var(--aui-blue)" stopOpacity="0" />
              </linearGradient>
            </defs>
            <path d={prevD} fill="none" stroke="var(--aui-border-strong)" strokeWidth="1.5" strokeDasharray="4 4" />
            <path d={areaD} fill={`url(#kbp-grad-${gradId})`} />
            <path d={curD} fill="none" stroke="var(--aui-blue)" strokeWidth="2" strokeLinecap="round" />
            {curPts.map((pt, i) => (
              <g key={i} className="cursor-pointer" onMouseEnter={() => setHoverIdx(i)}>
                <rect x={pt.x - 16} y={0} width={32} height={h} fill="transparent" />
                {hoverIdx === i ? (
                  <circle cx={pt.x} cy={pt.y} r="4" fill="var(--aui-blue)" stroke="var(--aui-surface)" strokeWidth="1.5" />
                ) : null}
              </g>
            ))}
          </svg>
        </div>

        {/* 焦点业务卡 */}
        <div className="flex flex-col justify-between gap-3 rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)]">
          <div className="space-y-1.5">
            <div className="flex items-center justify-between gap-2">
              <span className="truncate text-[13px] font-semibold text-[var(--aui-ink)]">{focus.title}</span>
              {focus.note ? (
                <span className="shrink-0 rounded-full bg-[var(--aui-subtle)] px-2 py-0.5 text-[11px] font-medium text-[var(--aui-muted)]">
                  {focus.note}
                </span>
              ) : null}
            </div>
            <div className="text-[12px] text-[var(--aui-muted)]">{focus.metricLabel}</div>
            <div className="flex items-baseline gap-1.5">
              <span className="text-[26px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
                <NumberTicker value={focus.value} format={focus.format} />
              </span>
              {focus.unit ? <span className="text-[12px] text-[var(--aui-muted)]">{focus.unit}</span> : null}
            </div>
            {focusDelta !== null ? (
              <div className="text-[11.5px] font-medium text-[var(--aui-success)] tabular-nums">
                {focusDelta >= 0 ? '+' : ''}
                {focusDelta.toFixed(1)}% {compareLabel}
              </div>
            ) : null}
          </div>

          <MiniHoverSpark values={focus.values} labels={ov.labels} format={focus.format} />

          {action ? (
            <button
              type="button"
              onClick={action.onClick}
              className="inline-flex h-8 w-full cursor-pointer items-center justify-center gap-1.5 rounded-[9px] bg-[var(--aui-primary)] px-3 text-[12.5px] font-medium text-[var(--aui-on-primary)] transition-opacity hover:opacity-90"
            >
              <span>{action.label}</span>
              <IconArrowRight className="size-3.5" stroke={1.8} />
            </button>
          ) : null}
        </div>
      </div>
    </section>
  );
}
