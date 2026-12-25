import * as React from 'react';
import {
  IconCheck,
  IconClock,
  IconArrowBackUp,
  IconSend,
  IconUserShare,
  IconCircleDot,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';

export interface TraceWaterfallSpan {
  id: string;
  nodeName: string;
  operatorName: string;
  action: string;
  actionLabel: string;
  comment?: string | null;
  status: 'completed' | 'active' | 'rejected' | 'pending';
  timestamp?: string | null;
  durationSeconds?: number | null;
}

function formatDuration(seconds?: number | null): string {
  if (seconds == null || seconds < 0) return '';
  if (seconds < 60) return `${seconds}秒`;
  if (seconds < 3600) return `${Math.round(seconds / 60)}分钟`;
  const hours = seconds / 3600;
  if (hours < 24) return `${hours.toFixed(1)}小时`;
  return `${(hours / 24).toFixed(1)}天`;
}

export function TraceWaterfall({
  spans,
  className,
}: {
  spans: TraceWaterfallSpan[];
  className?: string;
}) {
  const maxDuration = React.useMemo(
    () => Math.max(1, ...spans.map((s) => s.durationSeconds ?? 0)),
    [spans],
  );

  if (spans.length === 0) {
    return (
      <div
        data-slot="trace-waterfall"
        className={cn('py-8 text-center text-xs text-muted-foreground', className)}
      >
        暂无审批流转记录
      </div>
    );
  }

  return (
    <div data-slot="trace-waterfall" className={cn('flex flex-col', className)}>
      <ol className="relative space-y-0">
        {spans.map((span, idx) => {
          const isLast = idx === spans.length - 1;
          const barPct =
            span.durationSeconds && span.durationSeconds > 0
              ? Math.max(8, Math.min(100, Math.round((span.durationSeconds / maxDuration) * 100)))
              : 0;

          const dotClass =
            span.status === 'rejected'
              ? 'border-red-200 bg-red-50 text-red-600'
              : span.status === 'active'
                ? 'border-blue-300 bg-blue-50 text-primary ring-2 ring-blue-100'
                : span.status === 'pending'
                  ? 'border-slate-200 bg-slate-50 text-slate-400'
                  : 'border-emerald-200 bg-emerald-50 text-emerald-600';

          const barClass =
            span.status === 'rejected'
              ? 'bg-red-400'
              : span.status === 'active'
                ? 'bg-primary'
                : 'bg-emerald-500/80';

          return (
            <li key={span.id} className="relative flex gap-3 pb-4 last:pb-0">
              {!isLast ? (
                <span
                  aria-hidden
                  className="absolute left-[11px] top-6 bottom-0 w-px bg-border"
                />
              ) : null}

              <span
                className={cn(
                  'relative z-10 mt-0.5 flex size-6 shrink-0 items-center justify-center rounded-full border',
                  dotClass,
                )}
              >
                {span.status === 'rejected' ? (
                  <IconArrowBackUp className="size-3.5" stroke={2} />
                ) : span.status === 'active' ? (
                  <IconClock className="size-3.5" stroke={2} />
                ) : span.action === 'START' || span.action === 'SUBMIT' ? (
                  <IconSend className="size-3" stroke={2} />
                ) : span.action === 'TRANSFER' || span.action === 'DELEGATE' ? (
                  <IconUserShare className="size-3" stroke={2} />
                ) : span.status === 'pending' ? (
                  <IconCircleDot className="size-3" stroke={2} />
                ) : (
                  <IconCheck className="size-3.5" stroke={2.2} />
                )}
              </span>

              <div className="min-w-0 flex-1">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex min-w-0 items-center gap-1.5">
                    <span
                      data-slot="trace-waterfall-label"
                      className="truncate text-[13px] font-medium text-foreground"
                    >
                      {span.nodeName}
                    </span>
                    <span
                      className={cn(
                        'shrink-0 rounded-[4px] px-1.5 py-0.5 text-[11px] font-medium',
                        span.status === 'rejected'
                          ? 'bg-red-50 text-red-700'
                          : span.status === 'active'
                            ? 'bg-blue-50 text-primary'
                            : span.status === 'pending'
                              ? 'bg-slate-100 text-slate-500'
                              : 'bg-emerald-50 text-emerald-700',
                      )}
                    >
                      {span.actionLabel}
                    </span>
                  </div>
                  {span.durationSeconds != null && span.durationSeconds > 0 ? (
                    <span className="shrink-0 text-[11px] text-muted-foreground tabular-nums">
                      {formatDuration(span.durationSeconds)}
                    </span>
                  ) : null}
                </div>

                <div className="mt-0.5 flex items-center justify-between gap-2 text-xs text-muted-foreground">
                  <span className="truncate">{span.operatorName || '系统'}</span>
                  {span.timestamp ? (
                    <span className="shrink-0 text-[11px] text-slate-400 tabular-nums">
                      {span.timestamp}
                    </span>
                  ) : null}
                </div>

                {barPct > 0 ? (
                  <div className="mt-1.5 h-1.5 w-full overflow-hidden rounded-full bg-slate-100">
                    <div
                      className={cn('h-full rounded-full transition-all', barClass)}
                      style={{ width: `${barPct}%` }}
                    />
                  </div>
                ) : null}

                {span.comment ? (
                  <div className="mt-1.5 rounded-[6px] border border-border/80 bg-slate-50/90 px-2.5 py-1.5 text-xs text-slate-700">
                    {span.comment}
                  </div>
                ) : null}
              </div>
            </li>
          );
        })}
      </ol>
    </div>
  );
}
