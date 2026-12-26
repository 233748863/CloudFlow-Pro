import * as React from 'react';
import { IconTrendingDown, IconTrendingUp } from '@tabler/icons-react';
import { NumberTicker } from '@/components/ui/number-ticker';
import { cn } from '@/lib/utils';

/* 1:1 对齐 ui-vault affectui/kpi-board：纯白极细灰框 + 炭黑滚轮数字 + 克制中性图标块，零多余彩边光晕 */

export interface KpiStatItem {
  id: string;
  label: string;
  value: string | number;
  unit?: string;
  delta?: string;
  trend?: 'up' | 'down' | 'neutral';
  tone?: 'default' | 'info' | 'success' | 'warning' | 'danger';
  hint?: string;
  sparkline?: number[];
  icon?: React.ReactNode;
  onClick?: () => void;
}

const sparkToneColor: Record<NonNullable<KpiStatItem['tone']>, string> = {
  default: '#A4A4AC',
  info: 'var(--aui-blue, #2F6BFF)',
  success: '#12A36B',
  warning: '#B25E00',
  danger: '#D6453D',
};

function MiniSparkline({
  data,
  tone = 'info',
  id,
}: {
  data: number[];
  tone?: KpiStatItem['tone'];
  id: string;
}) {
  const safe = data.filter((v) => Number.isFinite(v));
  if (safe.length < 2) return null;
  const width = 72;
  const height = 24;
  const pad = 2;
  const min = Math.min(...safe);
  const max = Math.max(...safe);
  const span = max - min || 1;
  const pts = safe.map((v, idx) => {
    const x = pad + (idx / (safe.length - 1)) * (width - pad * 2);
    const y = height - pad - ((v - min) / span) * (height - pad * 2);
    return [x, y] as const;
  });
  const linePath = pts.map(([x, y], i) => `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`).join(' ');
  const areaPath = `${linePath} L${pts[pts.length - 1][0].toFixed(1)},${height} L${pts[0][0].toFixed(1)},${height} Z`;
  const strokeColor = sparkToneColor[tone ?? 'info'];
  const gradId = `kpi-spark-${id.replace(/[^a-zA-Z0-9_-]/g, '')}`;

  return (
    <svg
      viewBox={`0 0 ${width} ${height}`}
      className="cf-viz-path-reveal h-6 w-[72px] shrink-0 overflow-visible"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id={gradId} x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor={strokeColor} stopOpacity="0.16" />
          <stop offset="100%" stopColor={strokeColor} stopOpacity="0" />
        </linearGradient>
      </defs>
      <path d={areaPath} fill={`url(#${gradId})`} />
      <path
        d={linePath}
        fill="none"
        stroke={strokeColor}
        strokeWidth="1.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx={pts[pts.length - 1][0]} cy={pts[pts.length - 1][1]} r="2" fill={strokeColor} />
    </svg>
  );
}

export function KpiBoard({
  items,
  className,
}: {
  items: KpiStatItem[];
  className?: string;
}) {
  return (
    <div
      data-slot="kpi-board"
      className={cn('grid grid-cols-2 gap-2.5 lg:grid-cols-4', className)}
    >
      {items.map((item, idx) => {
        const clickable = Boolean(item.onClick);
        return (
          <div
            key={item.id}
            role={clickable ? 'button' : undefined}
            tabIndex={clickable ? 0 : undefined}
            onClick={item.onClick}
            onKeyDown={
              clickable
                ? (event) => {
                    if (event.key === 'Enter' || event.key === ' ') {
                      event.preventDefault();
                      item.onClick?.();
                    }
                  }
                : undefined
            }
            style={{ animationDelay: `${idx * 45}ms` }}
            className={cn(
              'cf-viz-card-rise flex items-center justify-between gap-3 rounded-[12px] border border-[#E7E7EA] bg-card px-4 py-3 shadow-[0_1px_2px_rgba(16,16,24,0.04)] transition-colors dark:border-[#2A2A2E]',
              clickable &&
                'cursor-pointer hover:border-[#CFCFD6] hover:bg-[#FAFAFA] dark:hover:border-[#45454C] dark:hover:bg-[#1E1E21]',
            )}
          >
            <div className="min-w-0 flex-1">
              <div className="truncate text-[12.5px] text-[#737373] dark:text-[#8F8F96]">{item.label}</div>
              <div className="mt-1.5 flex items-baseline gap-1.5">
                <span className="text-[22px] font-semibold leading-none tracking-[-0.02em] text-foreground tabular-nums">
                  {typeof item.value === 'number' ? (
                    <NumberTicker value={item.value} delay={idx * 50} />
                  ) : (
                    item.value
                  )}
                </span>
                {item.unit ? (
                  <span className="text-xs text-[#8F8F8F]">{item.unit}</span>
                ) : null}
                {item.delta ? (
                  <span
                    className={cn(
                      'inline-flex items-center gap-0.5 text-[11px] font-medium tabular-nums',
                      item.trend === 'up'
                        ? 'text-[#12A36B]'
                        : item.trend === 'down'
                          ? 'text-[#D6453D]'
                          : 'text-[#8F8F8F]',
                    )}
                  >
                    {item.trend === 'up' ? (
                      <IconTrendingUp className="size-3" stroke={2} />
                    ) : item.trend === 'down' ? (
                      <IconTrendingDown className="size-3" stroke={2} />
                    ) : null}
                    {item.delta}
                  </span>
                ) : null}
              </div>
              {item.hint ? (
                <div className="mt-1 truncate text-[11px] text-[#96969E]">{item.hint}</div>
              ) : null}
            </div>

            <div className="flex shrink-0 flex-col items-end justify-between gap-1.5 self-stretch">
              {item.icon ? (
                <div className="flex size-8 shrink-0 items-center justify-center rounded-[9px] border border-[#E7E7EA] bg-card text-[#55555C] shadow-[0_1px_1px_rgba(16,16,24,0.03)] dark:border-[#2A2A2E] dark:text-[#A1A1AA]">
                  {item.icon}
                </div>
              ) : null}
              {item.sparkline && item.sparkline.length >= 2 ? (
                <MiniSparkline data={item.sparkline} tone={item.tone} id={item.id} />
              ) : null}
            </div>
          </div>
        );
      })}
    </div>
  );
}
