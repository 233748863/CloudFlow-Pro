import * as React from 'react';
import * as echarts from 'echarts';
import type { ECharts, EChartsOption } from 'echarts';
import { cn } from '@/lib/utils';

export type StandardChartType = 'BAR' | 'LINE' | 'AREA' | 'PIE' | 'FUNNEL' | 'GAUGE';

export interface StandardChartProps {
  chartType: StandardChartType;
  rows: Record<string, unknown>[];
  dimensionKey?: string;
  metricKeys?: string[];
  option?: EChartsOption;
  height?: number | string;
  className?: string;
}

function readTokenColor(varName: string, fallback: string): string {
  if (typeof window === 'undefined') return fallback;
  const val = getComputedStyle(document.documentElement).getPropertyValue(varName).trim();
  return val || fallback;
}

function resolvePalette(): string[] {
  return [
    readTokenColor('--primary', 'rgb(37, 99, 235)'),
    readTokenColor('--chart-2', 'rgb(22, 163, 74)'),
    readTokenColor('--chart-3', 'rgb(217, 119, 6)'),
    readTokenColor('--chart-4', 'rgb(124, 58, 237)'),
    readTokenColor('--chart-5', 'rgb(220, 38, 38)'),
  ];
}

export function StandardChart({
  chartType,
  rows,
  dimensionKey,
  metricKeys,
  option: customOption,
  height = 280,
  className,
}: StandardChartProps) {
  const containerRef = React.useRef<HTMLDivElement>(null);
  const instanceRef = React.useRef<ECharts | null>(null);

  const builtOption = React.useMemo<EChartsOption>(() => {
    if (customOption) return customOption;

    const palette = resolvePalette();
    const borderColor = readTokenColor('--border', 'rgb(226, 232, 240)');
    const textMuted = readTokenColor('--muted-foreground', 'rgb(100, 116, 139)');
    const textPrimary = readTokenColor('--foreground', 'rgb(15, 23, 42)');

    const sample = rows[0] ?? {};
    const keys = Object.keys(sample);
    const dim = dimensionKey || keys[0] || 'name';
    const metrics = metricKeys && metricKeys.length > 0 ? metricKeys : [keys[1] || keys[0] || 'value'];

    const categories = rows.map((r) => String(r[dim] ?? '-'));

    if (chartType === 'PIE' || chartType === 'FUNNEL') {
      const mKey = metrics[0];
      const pieData = rows.map((r) => ({
        name: String(r[dim] ?? '-'),
        value: Number(r[mKey] ?? 0) || 0,
      }));
      return {
        color: palette,
        tooltip: { trigger: 'item' },
        legend: {
          type: 'scroll',
          bottom: 4,
          left: 12,
          right: 12,
          itemWidth: 12,
          itemHeight: 8,
          textStyle: { color: textMuted, fontSize: 11 },
        },
        series: [
          chartType === 'PIE'
            ? {
                type: 'pie',
                radius: ['40%', '62%'],
                center: ['50%', '43%'],
                avoidLabelOverlap: true,
                labelLayout: { hideOverlap: true },
                label: { color: textPrimary, fontSize: 11 },
                labelLine: { length: 10, length2: 8 },
                data: pieData,
              }
            : {
                type: 'funnel',
                left: '12%',
                top: 16,
                bottom: 40,
                width: '76%',
                label: { color: textPrimary, fontSize: 11 },
                data: pieData,
              },
        ],
      };
    }

    if (chartType === 'GAUGE') {
      const mKey = metrics[0];
      const val = Number(rows[0]?.[mKey] ?? 0) || 0;
      return {
        color: palette,
        series: [
          {
            type: 'gauge',
            progress: { show: true, width: 10 },
            axisLine: { lineStyle: { width: 10 } },
            detail: { valueAnimation: true, fontSize: 20, color: textPrimary },
            data: [{ value: val, name: String(rows[0]?.[dim] ?? mKey) }],
          },
        ],
      };
    }

    const seriesType = chartType === 'BAR' ? 'bar' : 'line';
    return {
      color: palette,
      tooltip: { trigger: 'axis' },
      legend: metrics.length > 1 ? { top: 0, textStyle: { color: textMuted, fontSize: 11 } } : undefined,
      grid: { top: metrics.length > 1 ? 32 : 16, right: 16, bottom: 28, left: 44, containLabel: true },
      xAxis: {
        type: 'category',
        data: categories,
        axisLine: { lineStyle: { color: borderColor } },
        axisLabel: { color: textMuted, fontSize: 11 },
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: borderColor, type: 'dashed' } },
        axisLabel: { color: textMuted, fontSize: 11 },
      },
      series: metrics.map((mKey) => ({
        name: mKey,
        type: seriesType,
        smooth: seriesType === 'line',
        barMaxWidth: 28,
        areaStyle: chartType === 'AREA' ? { opacity: 0.16 } : undefined,
        data: rows.map((r) => Number(r[mKey] ?? 0) || 0),
      })),
    };
  }, [chartType, customOption, dimensionKey, metricKeys, rows]);

  React.useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    if (!instanceRef.current) {
      instanceRef.current = echarts.init(el);
    }
    instanceRef.current.setOption(builtOption, true);

    const observer = new ResizeObserver(() => {
      instanceRef.current?.resize();
    });
    observer.observe(el);
    return () => {
      observer.disconnect();
    };
  }, [builtOption]);

  React.useEffect(() => {
    return () => {
      instanceRef.current?.dispose();
      instanceRef.current = null;
    };
  }, []);

  return (
    <div
      ref={containerRef}
      className={cn('w-full', className)}
      style={{ height: typeof height === 'number' ? `${height}px` : height }}
    />
  );
}
