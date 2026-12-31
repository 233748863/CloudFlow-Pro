import * as React from 'react';
import { IconFilter } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export interface GuardrailFunnelStage {
  key: string;
  name: string;
  enteredCount: number;
  passedCount: number;
  rejectedCount: number;
  withdrawnCount: number;
  passRate: number;
}

export interface GuardrailFunnelProps {
  title?: string;
  stages: GuardrailFunnelStage[];
  className?: string;
}

export function GuardrailFunnel({
  title = '审批流转转化漏斗',
  stages,
  className,
}: GuardrailFunnelProps) {
  const maxEntered = Math.max(stages[0]?.enteredCount ?? 0, 1);

  return (
    <div className={cn('rounded-[12px] border border-border bg-card p-4', className)}>
      <div className="mb-3 flex items-center gap-2 text-[13px] font-semibold text-foreground">
        <IconFilter className="size-4 text-primary" stroke={1.8} />
        <span>{title}</span>
      </div>

      {stages.length === 0 ? (
        <div className="py-10 text-center text-xs text-muted-foreground">暂无转化漏斗统计数据</div>
      ) : (
        <div className="space-y-3">
          {stages.map((stage, idx) => {
            const widthPct = Math.max(8, Math.round((stage.enteredCount / maxEntered) * 100));
            const passPct = Math.round(stage.passRate * 100);
            return (
              <div key={stage.key} className="space-y-1.5">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <div className="flex items-center gap-2">
                    <span className="flex size-5 items-center justify-center rounded-full bg-muted font-mono text-[11px] font-semibold text-muted-foreground">
                      {idx + 1}
                    </span>
                    <span className="font-medium text-foreground">{stage.name}</span>
                  </div>
                  <div className="flex flex-wrap items-center gap-2 font-mono text-[11px]">
                    <span className="text-foreground">进入 {stage.enteredCount}</span>
                    <Badge tone="neutral" className="h-5 bg-emerald-500/12 px-1.5 text-[10px] text-emerald-700 dark:text-emerald-400">
                      通过 {stage.passedCount} ({passPct}%)
                    </Badge>
                    {stage.rejectedCount > 0 ? (
                      <Badge tone="neutral" className="h-5 bg-red-500/12 px-1.5 text-[10px] text-red-700 dark:text-red-400">
                        驳回 {stage.rejectedCount}
                      </Badge>
                    ) : null}
                    {stage.withdrawnCount > 0 ? (
                      <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                        撤回 {stage.withdrawnCount}
                      </Badge>
                    ) : null}
                  </div>
                </div>
                <div className="h-2.5 w-full overflow-hidden rounded-full bg-muted">
                  <div
                    style={{ width: `${widthPct}%` }}
                    className="h-full rounded-full bg-primary/80 transition-all duration-300"
                  />
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
