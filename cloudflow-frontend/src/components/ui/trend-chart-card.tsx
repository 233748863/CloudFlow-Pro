import * as React from 'react';
import { IconChartAreaLine, IconChartBar } from '@tabler/icons-react';
import { NumberTicker } from '@/components/ui/number-ticker';
import { cn } from '@/lib/utils';

/* 经营与协同趋势图表卡片（参考 @affectui metrics-dashboard + trend-chart，严格遵循 CSS 变量令牌） */

export interface TrendMetricOption {
  id: string;
  label: string;
  unit?: string;
  colorToken?: string;
  formatValue?: (value: number) => string;
  formatAxis?: (value: number) => string;
  values: number[];
}

export interface TrendChartCardProps {
  title: string;
  subtitle?: string;
  dates: string[];
  metrics: TrendMetricOption[];
  defaultMetricId?: string;
  defaultRange?: '7d' | '14d';
  className?: string;
}

const VIEW_WIDTH = 640;
const VIEW_HEIGHT = 186;

function computeNiceMax(maxVal: number): number {
  if (!(maxVal > 0)) return 4;
  const stepUnit = 10 ** Math.floor(Math.log10(maxVal / 4));
  const niceStep =
    [1, 2, 2.5, 5, 10].map((m) => m * stepUnit).find((s) => s * 4 >= maxVal * 1.1) ??
    stepUnit * 10;
  return niceStep * 4;
}

function buildMonotonePath(points: Array<readonly [number, number]>): string {
  if (points.length === 0) return '';
  if (points.length === 1) return `M${points[0][0].toFixed(1)},${points[0][1].toFixed(1)}`;
  const n = points.length;
  const slopes: number[] = [];
  for (let i = 0; i < n - 1; i++) {
    const dx = points[i + 1][0] - points[i][0] || 1;
    slopes.push((points[i + 1][1] - points[i][1]) / dx);
  }
  const tangents: number[] = [slopes[0]];
  for (let i = 1; i < n - 1; i++) {
    tangents.push(slopes[i - 1] * slopes[i] <= 0 ? 0 : (slopes[i - 1] + slopes[i]) / 2);
  }
  tangents.push(slopes[n - 2]);
  for (let i = 0; i < n - 1; i++) {
    if (slopes[i] === 0) {
      tangents[i] = 0;
      tangents[i + 1] = 0;
      continue;
    }
    const a = tangents[i] / slopes[i];
    const b = tangents[i + 1] / slopes[i];
    const h = a * a + b * b;
    if (h > 9) {
      const t = 3 / Math.sqrt(h);
      tangents[i] = t * a * slopes[i];
      tangents[i + 1] = t * b * slopes[i];
    }
  }

  let d = `M${points[0][0].toFixed(1)},${points[0][1].toFixed(1)}`;
  for (let i = 0; i < n - 1; i++) {
    const [x0, y0] = points[i];
    const [x1, y1] = points[i + 1];
    const dx = (x1 - x0) / 3;
    const cx1 = x0 + dx;
    const cy1 = y0 + tangents[i] * dx;
    const cx2 = x1 - dx;
    const cy2 = y1 - tangents[i + 1] * dx;
    d += ` C${cx1.toFixed(1)},${cy1.toFixed(1)} ${cx2.toFixed(1)},${cy2.toFixed(1)} ${x1.toFixed(1)},${y1.toFixed(1)}`;
  }
  return d;
}

function defaultFormatNumber(value: number): string {
  return new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 0 }).format(Math.round(value));
}

function defaultFormatAxis(value: number): string {
  if (value >= 10_000) {
    return `${(value / 10_000).toFixed(value % 10_000 === 0 ? 0 : 1)}万`;
  }
  return defaultFormatNumber(value);
}

export function TrendChartCard({
  title,
  subtitle,
  dates,
  metrics,
  defaultMetricId,
  defaultRange = '14d',
  className,
}: TrendChartCardProps) {
  const uid = React.useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const [range, setRange] = React.useState<'7d' | '14d'>(defaultRange);
  const [chartMode, setChartMode] = React.useState<'area' | 'bar'>('area');
  const [activeMetricId, setActiveMetricId] = React.useState<string>(
    defaultMetricId ?? metrics[0]?.id ?? '',
  );
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const plotRef = React.useRef<HTMLDivElement>(null);

  React.useEffect(() => {
    if (!metrics.some((m) => m.id === activeMetricId) && metrics[0]) {
      setActiveMetricId(metrics[0].id);
    }
  }, [metrics, activeMetricId]);

  const activeMetric = metrics.find((m) => m.id === activeMetricId) ?? metrics[0];
  const sliceCount = range === '7d' ? 7 : Math.min(14, dates.length || 14);
  const visibleDates = dates.slice(-sliceCount);
  const visibleValues = (activeMetric?.values ?? []).slice(-sliceCount);

  React.useEffect(() => {
    setHoverIdx(null);
  }, [range, activeMetricId, chartMode]);

  const maxData = visibleValues.length > 0 ? Math.max(...visibleValues, 0) : 0;
  const maxAxis = computeNiceMax(maxData);
  const ticks = [0, 1, 2, 3, 4].map((step) => (maxAxis / 4) * step);

  const accentColor = activeMetric?.colorToken ?? 'var(--chart-1)';
  const formatVal = activeMetric?.formatValue ?? defaultFormatNumber;
  const formatAxis = activeMetric?.formatAxis ?? defaultFormatAxis;

  const toRatio = (v: number) => (maxAxis > 0 ? Math.max(0, Math.min(1, v / maxAxis)) : 0);

  const coords = visibleValues.map((val, idx) => {
    const x =
      visibleValues.length > 1
        ? (idx / (visibleValues.length - 1)) * VIEW_WIDTH
        : VIEW_WIDTH / 2;
    const y = VIEW_HEIGHT - toRatio(val) * VIEW_HEIGHT;
    return [x, y] as const;
  });

  const linePath = buildMonotonePath(coords);
  const areaPath =
    linePath && coords.length > 0
      ? `${linePath} L${coords[coords.length - 1][0].toFixed(1)},${VIEW_HEIGHT} L${coords[0][0].toFixed(1)},${VIEW_HEIGHT} Z`
      : '';

  const totalSum = visibleValues.reduce((sum, v) => sum + v, 0);
  const avgVal = visibleValues.length > 0 ? totalSum / visibleValues.length : 0;
  const peakVal = visibleValues.length > 0 ? Math.max(...visibleValues) : 0;

  const handlePointer = (clientX: number) => {
    const el = plotRef.current;
    if (!el || visibleValues.length === 0) return;
    const rect = el.getBoundingClientRect();
    const ratio = (clientX - rect.left) / Math.max(rect.width, 1);
    const idx =
      chartMode === 'bar'
        ? Math.floor(ratio * visibleValues.length)
        : Math.round(ratio * (visibleValues.length - 1));
    setHoverIdx(Math.max(0, Math.min(visibleValues.length - 1, idx)));
  };

  const handleKeyDown = (event: React.KeyboardEvent<HTMLDivElement>) => {
    if (visibleValues.length === 0) return;
    const last = visibleValues.length - 1;
    const curr = hoverIdx ?? last;
    if (event.key === 'ArrowLeft') {
      event.preventDefault();
      setHoverIdx(Math.max(0, curr - 1));
    } else if (event.key === 'ArrowRight') {
      event.preventDefault();
      setHoverIdx(Math.min(last, curr + 1));
    } else if (event.key === 'Escape') {
      setHoverIdx(null);
    }
  };

  const xPercent = (idx: number) => {
    if (visibleValues.length <= 1) return 50;
    if (chartMode === 'bar') {
      return ((idx + 0.5) / visibleValues.length) * 100;
    }
    return (idx / (visibleValues.length - 1)) * 100;
  };

  const safeHoverIdx =
    hoverIdx !== null && hoverIdx >= 0 && hoverIdx < visibleValues.length ? hoverIdx : null;

  const labelStep = visibleDates.length > 8 ? 2 : 1;

  return (
    <div
      data-slot="trend-chart-card"
      className={cn(
        'cf-viz-card-rise flex flex-col rounded-[10px] border border-border bg-card shadow-[0_1px_2px_rgba(15,23,42,0.04)]',
        className,
      )}
    >
      {/* 头部标题 + 周期/图型切换 */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border/70 px-3.5 py-2.5">
        <div className="min-w-0">
          <div className="flex items-center gap-2">
            <h3 className="truncate text-[13px] font-semibold text-foreground">{title}</h3>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-[var(--success-soft)] px-2 py-0.5 text-[10px] font-medium text-[var(--success)]">
              <span className="cf-viz-live-dot size-1.5 rounded-full bg-[var(--success)] text-[var(--success)]" />
              实库同步
            </span>
          </div>
          {subtitle ? (
            <p className="mt-0.5 truncate text-[11px] text-muted-foreground">{subtitle}</p>
          ) : null}
        </div>

        <div className="flex items-center gap-2">
          {/* 7天 / 14天 弹簧滑块切换 */}
          <div
            role="group"
            aria-label="统计周期"
            className="relative grid grid-cols-2 rounded-[7px] bg-secondary p-0.5 text-[11px]"
          >
            <span
              aria-hidden="true"
              className="cf-viz-slide-pill pointer-events-none absolute top-0.5 bottom-0.5 left-0.5 w-[calc(50%-2px)] rounded-[5px] bg-card shadow-[0_1px_2px_rgba(15,23,42,0.1)]"
              style={{ transform: range === '14d' ? 'translateX(100%)' : 'translateX(0%)' }}
            />
            {(['7d', '14d'] as const).map((item) => {
              const selected = range === item;
              return (
                <button
                  key={item}
                  type="button"
                  onClick={() => setRange(item)}
                  className={cn(
                    'relative z-[1] cursor-pointer rounded-[5px] px-2.5 py-0.5 font-medium transition-colors',
                    selected ? 'text-foreground' : 'text-muted-foreground hover:text-foreground',
                  )}
                >
                  {item === '7d' ? '近7日' : '近14日'}
                </button>
              );
            })}
          </div>

          {/* 面积曲线 / 柱状图 弹簧滑块切换 */}
          <div
            role="group"
            aria-label="图表形态"
            className="relative grid grid-cols-2 rounded-[7px] bg-secondary p-0.5"
          >
            <span
              aria-hidden="true"
              className="cf-viz-slide-pill pointer-events-none absolute top-0.5 bottom-0.5 left-0.5 w-[calc(50%-2px)] rounded-[5px] bg-card shadow-[0_1px_2px_rgba(15,23,42,0.1)]"
              style={{ transform: chartMode === 'bar' ? 'translateX(100%)' : 'translateX(0%)' }}
            />
            <button
              type="button"
              aria-label="趋势曲线图"
              aria-pressed={chartMode === 'area'}
              onClick={() => setChartMode('area')}
              className={cn(
                'relative z-[1] flex size-6 cursor-pointer items-center justify-center rounded-[5px] transition-colors',
                chartMode === 'area' ? 'text-primary' : 'text-muted-foreground hover:text-foreground',
              )}
            >
              <IconChartAreaLine className="size-3.5" stroke={1.8} />
            </button>
            <button
              type="button"
              aria-label="计量柱状图"
              aria-pressed={chartMode === 'bar'}
              onClick={() => setChartMode('bar')}
              className={cn(
                'relative z-[1] flex size-6 cursor-pointer items-center justify-center rounded-[5px] transition-colors',
                chartMode === 'bar' ? 'text-primary' : 'text-muted-foreground hover:text-foreground',
              )}
            >
              <IconChartBar className="size-3.5" stroke={1.8} />
            </button>
          </div>
        </div>
      </div>

      {/* 维度切换 KPI Tab（带 NumberTicker 动态滚轮跳动） */}
      <div
        role="tablist"
        aria-label="趋势指标维度"
        className="grid grid-cols-3 gap-2 border-b border-border/60 bg-background/50 px-3.5 py-2"
      >
        {metrics.map((metric) => {
          const selected = metric.id === activeMetric?.id;
          const sliced = metric.values.slice(-sliceCount);
          const metricTotal = sliced.reduce((a, b) => a + b, 0);
          const metricFmt = metric.formatValue ?? defaultFormatNumber;
          const dotColor = metric.colorToken ?? 'var(--chart-1)';
          return (
            <button
              key={metric.id}
              type="button"
              role="tab"
              aria-selected={selected}
              onClick={() => setActiveMetricId(metric.id)}
              className={cn(
                'flex cursor-pointer flex-col items-start rounded-[7px] border px-2.5 py-1.5 text-left transition-all duration-200 active:scale-[0.98]',
                selected
                  ? 'border-primary/40 bg-card shadow-[0_1px_2px_rgba(37,99,235,0.08)]'
                  : 'border-transparent bg-transparent opacity-70 hover:border-border hover:bg-card/70 hover:opacity-100',
              )}
            >
              <span className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
                <span
                  className="size-2 shrink-0 rounded-full"
                  style={{ backgroundColor: dotColor }}
                />
                <span className="truncate">{metric.label}</span>
              </span>
              <span className="mt-0.5 flex items-baseline text-[16px] font-semibold leading-tight tracking-tight text-foreground tabular-nums">
                <NumberTicker value={metricTotal} format={metricFmt} duration={650} />
                {metric.unit ? (
                  <span className="ml-0.5 text-[11px] font-normal text-muted-foreground">
                    {metric.unit}
                  </span>
                ) : null}
              </span>
            </button>
          );
        })}
      </div>

      {/* 主绘图区 */}
      <div className="flex flex-1 flex-col px-3.5 pt-3 pb-2.5">
        <div className="mb-2 flex items-center justify-between text-[11px] text-muted-foreground">
          <span className="inline-flex items-center gap-1.5 font-medium text-foreground">
            <span
              className="h-0.5 w-3 rounded-full"
              style={{ backgroundColor: accentColor }}
            />
            <span>{activeMetric?.label ?? '指标趋势'}</span>
          </span>
          <div className="flex items-center gap-3 tabular-nums">
            <span>
              日均 <strong className="font-semibold text-foreground">{formatVal(avgVal)}</strong>
            </span>
            <span>
              峰值 <strong className="font-semibold text-foreground">{formatVal(peakVal)}</strong>
            </span>
          </div>
        </div>

        <div className="grid grid-cols-[auto_minmax(0,1fr)] grid-rows-[176px_auto] gap-x-2.5">
          {/* Y 轴刻度 */}
          <div
            aria-hidden="true"
            className="flex flex-col justify-between py-0.5 text-right text-[10px] text-muted-foreground tabular-nums"
          >
            {[...ticks].reverse().map((t) => (
              <span key={t}>{formatAxis(t)}</span>
            ))}
          </div>

          {/* 绘图画布 */}
          <div
            ref={plotRef}
            tabIndex={0}
            role="img"
            aria-label={`${activeMetric?.label ?? title}，最近 ${visibleDates.length} 天趋势`}
            onPointerMove={(e) => e.pointerType === 'mouse' && handlePointer(e.clientX)}
            onPointerDown={(e) => handlePointer(e.clientX)}
            onPointerLeave={(e) => e.pointerType === 'mouse' && setHoverIdx(null)}
            onKeyDown={handleKeyDown}
            onBlur={() => setHoverIdx(null)}
            className="relative h-[176px] w-full cursor-crosshair select-none rounded-[4px] outline-none focus-visible:ring-2 focus-visible:ring-ring"
          >
            <svg
              viewBox={`0 0 ${VIEW_WIDTH} ${VIEW_HEIGHT}`}
              preserveAspectRatio="none"
              className="block h-full w-full overflow-visible"
              aria-hidden="true"
            >
              <defs>
                <linearGradient id={`${uid}-grad`} x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor={accentColor} stopOpacity="0.22" />
                  <stop offset="100%" stopColor={accentColor} stopOpacity="0.01" />
                </linearGradient>
              </defs>

              {ticks.map((t) => {
                const y = VIEW_HEIGHT - toRatio(t) * VIEW_HEIGHT;
                return (
                  <line
                    key={t}
                    x1={0}
                    x2={VIEW_WIDTH}
                    y1={y}
                    y2={y}
                    stroke="var(--chart-grid)"
                    strokeWidth={1}
                    strokeDasharray={t === 0 ? undefined : '3 4'}
                    vectorEffect="non-scaling-stroke"
                  />
                );
              })}

              {chartMode === 'area' && visibleValues.length > 0 ? (
                <g key={`${activeMetric?.id}-${range}`} className="cf-viz-path-reveal">
                  <path d={areaPath} fill={`url(#${uid}-grad)`} />
                  <path
                    d={linePath}
                    fill="none"
                    stroke={accentColor}
                    strokeWidth={2}
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    vectorEffect="non-scaling-stroke"
                  />
                </g>
              ) : null}

              {chartMode === 'area' && safeHoverIdx !== null && coords[safeHoverIdx] ? (
                <line
                  x1={coords[safeHoverIdx][0]}
                  x2={coords[safeHoverIdx][0]}
                  y1={0}
                  y2={VIEW_HEIGHT}
                  stroke="var(--muted-foreground)"
                  strokeWidth={1}
                  strokeDasharray="2 3"
                  strokeOpacity={0.55}
                  vectorEffect="non-scaling-stroke"
                />
              ) : null}
            </svg>

            {/* 柱状图模式渲染（逐柱交错向上生长动画） */}
            {chartMode === 'bar' && visibleValues.length > 0 ? (
              <div
                key={`bars-${activeMetric?.id}-${range}`}
                aria-hidden="true"
                className="pointer-events-none absolute inset-0 flex items-end gap-1 px-0.5"
              >
                {visibleValues.map((val, idx) => {
                  const pct = Math.max(val > 0 ? 4 : 0, toRatio(val) * 100);
                  const dimmed = safeHoverIdx !== null && safeHoverIdx !== idx;
                  return (
                    <div
                      key={visibleDates[idx] ?? idx}
                      className="flex h-full flex-1 items-end justify-center"
                    >
                      <span
                        className="cf-viz-bar-grow w-[62%] max-w-[24px] rounded-t-[4px] transition-opacity duration-200"
                        style={{
                          height: `${pct}%`,
                          backgroundColor: accentColor,
                          opacity: dimmed ? 0.32 : 0.9,
                          animationDelay: `${idx * 28}ms`,
                        }}
                      />
                    </div>
                  );
                })}
              </div>
            ) : null}

            {/* 折线节点圆点 */}
            {chartMode === 'area' && safeHoverIdx !== null ? (
              <span
                aria-hidden="true"
                className="pointer-events-none absolute size-2.5 -translate-x-1/2 -translate-y-1/2 rounded-full border-2 border-card shadow-sm"
                style={{
                  left: `${xPercent(safeHoverIdx)}%`,
                  top: `${(1 - toRatio(visibleValues[safeHoverIdx])) * 100}%`,
                  backgroundColor: accentColor,
                }}
              />
            ) : null}

            {/* 空态 */}
            {visibleValues.length === 0 ? (
              <div className="absolute inset-0 flex items-center justify-center text-xs text-muted-foreground">
                当前统计周期暂无趋势数据
              </div>
            ) : null}

            {/* 悬停交互浮层 */}
            {safeHoverIdx !== null ? (
              <div
                role="status"
                className={cn(
                  'pointer-events-none absolute top-1.5 z-10 min-w-[136px] rounded-[8px] border border-border bg-foreground px-2.5 py-1.5 text-[11px] text-background shadow-md',
                  safeHoverIdx > (visibleValues.length - 1) / 2
                    ? '-translate-x-[calc(100%+10px)]'
                    : 'translate-x-[10px]',
                )}
                style={{ left: `${xPercent(safeHoverIdx)}%` }}
              >
                <div className="text-[10px] opacity-75">{visibleDates[safeHoverIdx]}</div>
                <div className="mt-1 flex items-center justify-between gap-3">
                  <span className="inline-flex items-center gap-1.5">
                    <span
                      className="size-2 rounded-full"
                      style={{ backgroundColor: accentColor }}
                    />
                    <span>{activeMetric?.label}</span>
                  </span>
                  <strong className="font-semibold tabular-nums">
                    {formatVal(visibleValues[safeHoverIdx])}
                    {activeMetric?.unit ?? ''}
                  </strong>
                </div>
              </div>
            ) : null}
          </div>

          {/* X 轴日期刻度 */}
          <div
            aria-hidden="true"
            className="relative col-start-2 mt-1.5 h-4 text-[10px] text-muted-foreground tabular-nums"
          >
            {visibleDates.map((d, idx) => {
              if (idx % labelStep !== 0 && idx !== visibleDates.length - 1) return null;
              const left = xPercent(idx);
              return (
                <span
                  key={d}
                  className={cn(
                    'absolute top-0 whitespace-nowrap',
                    idx === 0 && chartMode === 'area'
                      ? 'translate-x-0'
                      : left > 88
                        ? '-translate-x-full'
                        : '-translate-x-1/2',
                  )}
                  style={{ left: `${left}%` }}
                >
                  {d.slice(5)}
                </span>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
}
