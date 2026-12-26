import * as React from 'react';
import {
  IconChartAreaLine,
  IconChartBar,
  IconDownload,
  IconTrendingDown,
  IconTrendingUp,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { NumberTicker } from '@/components/ui/number-ticker';

/* 1:1 移植 affectui Metrics Dashboard：
 * 4 张可点选 KPI 卡片（选中高亮、其余退隐）+ 单一趋势主图（面积/柱图无缝切换 + 对比线）+ 双栏 TOP 占比排行。
 */

export interface MetricsKpiSeries {
  id: string;
  label: string;
  value: number;
  previous?: number;
  lowerIsBetter?: boolean;
  format?: (value: number) => string;
  points: Array<{ label: string; value: number; previous?: number }>;
}

export interface MetricsRankItem {
  name: string;
  valueText?: string;
  share: number;
}

export interface MetricsDashboardProps {
  title: string;
  subtitle?: string;
  metrics: MetricsKpiSeries[];
  defaultMetricId?: string;
  leftListTitle?: string;
  leftList?: MetricsRankItem[];
  rightListTitle?: string;
  rightList?: MetricsRankItem[];
  ranges?: Array<{ id: string; label: string }>;
  range?: string;
  onRangeChange?: (id: string) => void;
  onExport?: (metricId: string) => void;
  className?: string;
}

function calcDeltaPct(current: number, previous?: number): number | null {
  if (previous === undefined || previous === 0) return null;
  return ((current - previous) / Math.abs(previous)) * 100;
}

export function MetricsDashboard({
  title,
  subtitle,
  metrics,
  defaultMetricId,
  leftListTitle = '核心项目占比',
  leftList = [],
  rightListTitle = '渠道 / 结构拆解',
  rightList = [],
  ranges,
  range,
  onRangeChange,
  onExport,
  className,
}: MetricsDashboardProps) {
  const [selectedId, setSelectedId] = React.useState<string>(
    defaultMetricId || metrics[0]?.id || '',
  );
  const [chartMode, setChartMode] = React.useState<'area' | 'bar'>('area');
  const [showCompare, setShowCompare] = React.useState(true);
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const [exported, setExported] = React.useState(false);
  const gradId = React.useId().replace(/:/g, '');

  const activeMetric =
    metrics.find((m) => m.id === selectedId) ?? metrics[0];

  const points = activeMetric?.points ?? [];
  const fmt = activeMetric?.format ?? ((v: number) => Math.round(v).toLocaleString('zh-CN'));

  const svgModel = React.useMemo(() => {
    const safePts = points.length >= 2 ? points : [{ label: '前期', value: 0 }, { label: '当期', value: activeMetric?.value ?? 0 }];
    const width = 760;
    const height = 196;
    const padL = 14;
    const padR = 14;
    const padT = 18;
    const padB = 26;
    const innerW = width - padL - padR;
    const innerH = height - padT - padB;
    const allVals = safePts.flatMap((p) => (showCompare && p.previous !== undefined ? [p.value, p.previous] : [p.value]));
    const maxV = Math.max(1, ...allVals);

    const coords = safePts.map((p, idx) => {
      const x = padL + (idx / Math.max(1, safePts.length - 1)) * innerW;
      const y = padT + innerH - (Math.max(0, p.value) / maxV) * innerH;
      const prevY =
        p.previous !== undefined
          ? padT + innerH - (Math.max(0, p.previous) / maxV) * innerH
          : undefined;
      return { ...p, idx, x, y, prevY };
    });

    const buildSmooth = (ptsList: Array<{ x: number; y: number }>) =>
      ptsList.reduce((acc, pt, idx) => {
        if (idx === 0) return `M${pt.x.toFixed(1)},${pt.y.toFixed(1)}`;
        const prev = ptsList[idx - 1];
        const cx = ((prev.x + pt.x) / 2).toFixed(1);
        return `${acc} C${cx},${prev.y.toFixed(1)} ${cx},${pt.y.toFixed(1)} ${pt.x.toFixed(1)},${pt.y.toFixed(1)}`;
      }, '');

    const lineD = buildSmooth(coords);
    const areaD = `${lineD} L${coords[coords.length - 1].x.toFixed(1)},${padT + innerH} L${coords[0].x.toFixed(1)},${padT + innerH} Z`;
    const prevPts = coords.filter((c): c is typeof c & { prevY: number } => c.prevY !== undefined);
    const prevLineD = prevPts.length >= 2 ? buildSmooth(prevPts.map((p) => ({ x: p.x, y: p.prevY }))) : '';
    const barW = Math.max(8, Math.min(28, Math.floor(innerW / Math.max(1, safePts.length) - 8)));

    return { width, height, padL, padT, innerW, innerH, maxV, coords, lineD, areaD, prevLineD, barW };
  }, [points, showCompare, activeMetric?.value]);

  const activePoint = hoverIdx !== null ? svgModel.coords[hoverIdx] : svgModel.coords[svgModel.coords.length - 1];

  const renderRankList = (heading: string, rows: MetricsRankItem[]) => {
    const maxShare = Math.max(0.01, ...rows.map((r) => r.share));
    return (
      <div className="rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)]">
        <div className="mb-3 flex items-center justify-between">
          <span className="text-[13px] font-semibold text-[var(--aui-ink)]">{heading}</span>
          <span className="text-[11px] text-[var(--aui-muted)]">占比排行</span>
        </div>
        {rows.length === 0 ? (
          <div className="py-6 text-center text-[12px] text-[var(--aui-muted)]">暂无拆解明细</div>
        ) : (
          <div className="space-y-2.5">
            {rows.slice(0, 5).map((row) => {
              const barPct = Math.max(6, Math.round((row.share / maxShare) * 100));
              const pctText = `${Math.round(row.share * 100)}%`;
              return (
                <div key={row.name} className="space-y-1">
                  <div className="flex items-center justify-between gap-2 text-[12.5px]">
                    <span className="truncate font-medium text-[var(--aui-ink)]">{row.name}</span>
                    <span className="shrink-0 text-[12px] text-[var(--aui-muted)] tabular-nums">
                      {row.valueText ? `${row.valueText} · ` : ''}
                      <strong className="font-semibold text-[var(--aui-ink)]">{pctText}</strong>
                    </span>
                  </div>
                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--aui-subtle)]">
                    <div
                      className="h-full rounded-full bg-[var(--aui-primary)] transition-all duration-500"
                      style={{ width: `${barPct}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    );
  };

  return (
    <section
      data-slot="metrics-dashboard"
      aria-label={title}
      className={cn('ui-md', className)}
    >
      {/* 顶栏 */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-2.5 pt-1.5 pb-1">
        <div className="min-w-0">
          <h2 className="truncate text-[14px] font-semibold text-[var(--aui-ink)]">{title}</h2>
          {subtitle ? <p className="truncate text-[12px] text-[var(--aui-muted)]">{subtitle}</p> : null}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {ranges && ranges.length > 0 && onRangeChange ? (
            <div className="inline-flex rounded-[9px] bg-black/[0.05] p-0.5 dark:bg-white/[0.06]">
              {ranges.map((r) => {
                const active = r.id === range;
                return (
                  <button
                    key={r.id}
                    type="button"
                    aria-pressed={active}
                    onClick={() => onRangeChange(r.id)}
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
          ) : null}
          {onExport ? (
            <button
              type="button"
              onClick={() => {
                onExport(activeMetric?.id || '');
                setExported(true);
                window.setTimeout(() => setExported(false), 1800);
              }}
              className="inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-[9px] bg-[var(--aui-surface)] px-3 text-[12px] font-medium text-[var(--aui-ink)] shadow-[var(--aui-shadow-card)] transition-colors hover:bg-[var(--aui-subtle)]"
            >
              <IconDownload className="size-3.5" stroke={1.8} />
              <span>{exported ? '已导出摘要' : '导出指标'}</span>
            </button>
          ) : null}
        </div>
      </div>

      {/* 4 张可点选 KPI 卡片 */}
      <div className="ui-md__kpis" role="tablist" aria-label="核心指标切换">
        {metrics.slice(0, 4).map((m) => {
          const selected = m.id === activeMetric?.id;
          const delta = calcDeltaPct(m.value, m.previous);
          const good =
            delta === null ? null : m.lowerIsBetter ? delta <= 0 : delta >= 0;
          return (
            <button
              key={m.id}
              type="button"
              role="tab"
              aria-selected={selected}
              data-dimmed={!selected ? 'true' : undefined}
              className="ui-md__kpi"
              onClick={() => {
                setSelectedId(m.id);
                setHoverIdx(null);
              }}
            >
              <span className="truncate text-[12px] font-medium text-[var(--aui-muted)]">{m.label}</span>
              <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
                <NumberTicker value={m.value} format={m.format} />
              </span>
              <div className="flex items-center gap-1 text-[11.5px] tabular-nums">
                {delta !== null ? (
                  <span
                    className={cn(
                      'inline-flex items-center gap-0.5 font-medium',
                      good ? 'text-[var(--aui-success)]' : 'text-[var(--aui-danger)]',
                    )}
                  >
                    {delta >= 0 ? (
                      <IconTrendingUp className="size-3" stroke={2} />
                    ) : (
                      <IconTrendingDown className="size-3" stroke={2} />
                    )}
                    {delta >= 0 ? '+' : ''}
                    {delta.toFixed(1)}%
                  </span>
                ) : (
                  <span className="text-[var(--aui-muted)]">点击切换曲线</span>
                )}
              </div>
            </button>
          );
        })}
      </div>

      {/* 趋势主图卡（面积 / 柱状切换 + 同比对比） */}
      {activeMetric ? (
        <div className="rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)]">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <div>
              <div className="text-[13px] font-semibold text-[var(--aui-ink)]">
                {activeMetric.label} · 趋势剖析
              </div>
              {activePoint ? (
                <div className="mt-0.5 flex items-center gap-2 text-[12px] text-[var(--aui-muted)] tabular-nums">
                  <span>{activePoint.label}</span>
                  <strong className="font-semibold text-[var(--aui-ink)]">{fmt(activePoint.value)}</strong>
                  {showCompare && activePoint.previous !== undefined ? (
                    <span>上期 {fmt(activePoint.previous)}</span>
                  ) : null}
                </div>
              ) : null}
            </div>
            <div className="flex items-center gap-2">
              {svgModel.prevLineD ? (
                <button
                  type="button"
                  aria-pressed={showCompare}
                  onClick={() => setShowCompare((v) => !v)}
                  className={cn(
                    'h-7 cursor-pointer rounded-[8px] px-2.5 text-[11.5px] font-medium transition-colors',
                    showCompare
                      ? 'bg-[var(--aui-subtle)] text-[var(--aui-ink)]'
                      : 'text-[var(--aui-muted)] hover:text-[var(--aui-ink)]',
                  )}
                >
                  对比上期
                </button>
              ) : null}
              <div className="inline-flex rounded-[8px] bg-[var(--aui-subtle)] p-0.5">
                <button
                  type="button"
                  aria-pressed={chartMode === 'area'}
                  onClick={() => setChartMode('area')}
                  className={cn(
                    'inline-flex h-6 cursor-pointer items-center gap-1 rounded-[6px] px-2 text-[11.5px] font-medium',
                    chartMode === 'area'
                      ? 'bg-[var(--aui-surface)] text-[var(--aui-ink)] shadow-[var(--aui-shadow-card)]'
                      : 'text-[var(--aui-muted)]',
                  )}
                >
                  <IconChartAreaLine className="size-3.5" stroke={1.8} />
                  <span>面积</span>
                </button>
                <button
                  type="button"
                  aria-pressed={chartMode === 'bar'}
                  onClick={() => setChartMode('bar')}
                  className={cn(
                    'inline-flex h-6 cursor-pointer items-center gap-1 rounded-[6px] px-2 text-[11.5px] font-medium',
                    chartMode === 'bar'
                      ? 'bg-[var(--aui-surface)] text-[var(--aui-ink)] shadow-[var(--aui-shadow-card)]'
                      : 'text-[var(--aui-muted)]',
                  )}
                >
                  <IconChartBar className="size-3.5" stroke={1.8} />
                  <span>柱状</span>
                </button>
              </div>
            </div>
          </div>

          <svg
            viewBox={`0 0 ${svgModel.width} ${svgModel.height}`}
            className="h-[196px] w-full overflow-visible"
            onMouseLeave={() => setHoverIdx(null)}
          >
            <defs>
              <linearGradient id={`md-area-${gradId}`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="var(--aui-blue)" stopOpacity="0.2" />
                <stop offset="100%" stopColor="var(--aui-blue)" stopOpacity="0" />
              </linearGradient>
            </defs>

            {[0, 0.33, 0.66, 1].map((t, i) => {
              const y = svgModel.padT + svgModel.innerH * t;
              return (
                <line
                  key={i}
                  x1={svgModel.padL}
                  x2={svgModel.width - svgModel.padL}
                  y1={y}
                  y2={y}
                  stroke="var(--aui-border)"
                  strokeDasharray={i === 3 ? undefined : '3 3'}
                />
              );
            })}

            {chartMode === 'area' ? (
              <>
                {showCompare && svgModel.prevLineD ? (
                  <path
                    d={svgModel.prevLineD}
                    fill="none"
                    stroke="var(--aui-border-strong)"
                    strokeWidth="1.5"
                    strokeDasharray="4 4"
                  />
                ) : null}
                <path d={svgModel.areaD} fill={`url(#md-area-${gradId})`} />
                <path
                  d={svgModel.lineD}
                  fill="none"
                  stroke="var(--aui-blue)"
                  strokeWidth="2"
                  strokeLinecap="round"
                />
                {svgModel.coords.map((pt) => {
                  const active = hoverIdx === pt.idx;
                  return (
                    <g
                      key={pt.idx}
                      className="cursor-pointer"
                      onMouseEnter={() => setHoverIdx(pt.idx)}
                    >
                      <rect
                        x={pt.x - 16}
                        y={svgModel.padT}
                        width={32}
                        height={svgModel.innerH}
                        fill="transparent"
                      />
                      {active ? (
                        <line
                          x1={pt.x}
                          x2={pt.x}
                          y1={svgModel.padT}
                          y2={svgModel.padT + svgModel.innerH}
                          stroke="var(--aui-border-strong)"
                        />
                      ) : null}
                      <circle
                        cx={pt.x}
                        cy={pt.y}
                        r={active ? 4.5 : 2.2}
                        fill={active ? 'var(--aui-blue)' : 'var(--aui-surface)'}
                        stroke="var(--aui-blue)"
                        strokeWidth="1.8"
                      />
                    </g>
                  );
                })}
              </>
            ) : (
              svgModel.coords.map((pt) => {
                const barH = Math.max(4, svgModel.padT + svgModel.innerH - pt.y);
                const active = hoverIdx === pt.idx;
                return (
                  <g
                    key={pt.idx}
                    className="cursor-pointer"
                    onMouseEnter={() => setHoverIdx(pt.idx)}
                  >
                    <rect
                      x={pt.x - svgModel.barW / 2}
                      y={pt.y}
                      width={svgModel.barW}
                      height={barH}
                      rx={4}
                      fill={active ? 'var(--aui-blue)' : 'var(--aui-ink)'}
                      opacity={hoverIdx !== null && !active ? 0.35 : 0.88}
                    />
                  </g>
                );
              })
            )}

            {/* 底部稀疏横轴刻度 */}
            {svgModel.coords
              .filter((_, i, arr) => i === 0 || i === arr.length - 1 || i % Math.max(1, Math.ceil(arr.length / 6)) === 0)
              .map((pt) => (
                <text
                  key={`x-${pt.idx}`}
                  x={pt.x}
                  y={svgModel.height - 6}
                  textAnchor="middle"
                  fill="var(--aui-muted)"
                  fontSize="11"
                >
                  {pt.label}
                </text>
              ))}
          </svg>
        </div>
      ) : null}

      {/* 底部双栏 TOP 排行 */}
      {leftList.length > 0 || rightList.length > 0 ? (
        <div className="ui-md__lists">
          {renderRankList(leftListTitle, leftList)}
          {renderRankList(rightListTitle, rightList)}
        </div>
      ) : null}
    </section>
  );
}
