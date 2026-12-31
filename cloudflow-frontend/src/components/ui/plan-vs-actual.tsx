import * as React from 'react';
import { IconClockExclamation } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export interface PlanVsActualItem {
  id: string;
  title: string;
  subtitle?: string;
  plannedMs: number;
  actualMs: number;
  overdueRatio?: number;
  sampleCount?: number;
}

export interface PlanVsActualProps {
  title?: string;
  items: PlanVsActualItem[];
  className?: string;
}

function fmtHours(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '0m';
  const min = ms / 60000;
  if (min < 60) return `${Math.round(min)}m`;
  return `${(min / 60).toFixed(1)}h`;
}

export function PlanVsActual({
  title = '高频节点 SLA 计划耗时 vs 实际平均耗时',
  items,
  className,
}: PlanVsActualProps) {
  const scaleMax = React.useMemo(
    () => Math.max(items.reduce((m, i) => Math.max(m, i.plannedMs, i.actualMs), 0) * 1.1, 60000),
    [items],
  );

  return (
    <div className={cn('rounded-[12px] border border-border bg-card p-4', className)}>
      <div className="mb-3 flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[13px] font-semibold text-foreground">
          <IconClockExclamation className="size-4 text-primary" stroke={1.8} />
          <span>{title}</span>
        </div>
        <div className="flex items-center gap-3 text-[11px] text-muted-foreground">
          <span className="inline-flex items-center gap-1">
            <span className="size-2 rounded-full bg-muted-foreground/35" /> SLA 计划
          </span>
          <span className="inline-flex items-center gap-1">
            <span className="size-2 rounded-full bg-primary" /> 实际达标
          </span>
          <span className="inline-flex items-center gap-1">
            <span className="size-2 rounded-full bg-red-500" /> 实际超期
          </span>
        </div>
      </div>

      {items.length === 0 ? (
        <div className="py-10 text-center text-xs text-muted-foreground">暂无瓶颈节点样本数据</div>
      ) : (
        <div className="space-y-3">
          {items.map((item) => {
            const planPct = Math.min(100, Math.max(4, (item.plannedMs / scaleMax) * 100));
            const actualPct = Math.min(100, Math.max(4, (item.actualMs / scaleMax) * 100));
            const overdue = item.actualMs > item.plannedMs;

            return (
              <div key={item.id} className="space-y-1.5">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <div className="min-w-0 truncate">
                    <span className="font-medium text-foreground">{item.title}</span>
                    {item.subtitle ? (
                      <span className="ml-1.5 text-muted-foreground">· {item.subtitle}</span>
                    ) : null}
                  </div>
                  <div className="flex shrink-0 items-center gap-2 font-mono text-[11px]">
                    <span className="text-muted-foreground">计划 {fmtHours(item.plannedMs)}</span>
                    <span className={cn('font-semibold', overdue ? 'text-red-600 dark:text-red-400' : 'text-foreground')}>
                      实际 {fmtHours(item.actualMs)}
                    </span>
                    {item.overdueRatio !== undefined && item.overdueRatio > 0 ? (
                      <Badge tone="neutral" className="h-4 bg-red-500/12 px-1 text-[10px] text-red-700 dark:text-red-400">
                        超期 {Math.round(item.overdueRatio * 100)}%
                      </Badge>
                    ) : null}
                  </div>
                </div>
                <div className="space-y-1">
                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted/60">
                    <div style={{ width: `${planPct}%` }} className="h-full rounded-full bg-muted-foreground/35" />
                  </div>
                  <div className="h-2 w-full overflow-hidden rounded-full bg-muted/60">
                    <div
                      style={{ width: `${actualPct}%` }}
                      className={cn('h-full rounded-full transition-all', overdue ? 'bg-red-500' : 'bg-primary')}
                    />
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
