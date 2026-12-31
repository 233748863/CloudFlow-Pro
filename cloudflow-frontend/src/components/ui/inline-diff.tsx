import * as React from 'react';
import { IconMinus, IconPencil, IconPlus } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export interface InlineDiffEntry {
  id: string;
  title: string;
  group?: string;
  changeType: 'ADDED' | 'REMOVED' | 'MODIFIED' | string;
  beforeSummary?: string;
  afterSummary?: string;
}

export interface InlineDiffProps {
  entries: InlineDiffEntry[];
  emptyText?: string;
  className?: string;
}

const CHANGE_META: Record<string, { label: string; badge: string; border: string; icon: React.ReactNode }> = {
  ADDED: {
    label: '新增',
    badge: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-400',
    border: 'border-l-emerald-500',
    icon: <IconPlus className="size-3" stroke={2.4} />,
  },
  REMOVED: {
    label: '删除',
    badge: 'bg-red-500/12 text-red-700 dark:text-red-400',
    border: 'border-l-red-500',
    icon: <IconMinus className="size-3" stroke={2.4} />,
  },
  MODIFIED: {
    label: '变更',
    badge: 'bg-amber-500/12 text-amber-700 dark:text-amber-400',
    border: 'border-l-amber-500',
    icon: <IconPencil className="size-3" stroke={2.2} />,
  },
};

export function InlineDiff({ entries, emptyText = '两个版本无结构差异', className }: InlineDiffProps) {
  if (entries.length === 0) {
    return (
      <div className={cn('rounded-[10px] border border-border bg-card py-10 text-center text-xs text-muted-foreground', className)}>
        {emptyText}
      </div>
    );
  }

  return (
    <div className={cn('space-y-2', className)}>
      {entries.map((entry) => {
        const meta = CHANGE_META[entry.changeType] ?? CHANGE_META.MODIFIED;
        return (
          <div
            key={`${entry.group ?? ''}_${entry.id}_${entry.changeType}`}
            className={cn('rounded-[10px] border border-border border-l-4 bg-card p-3', meta.border)}
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Badge tone="neutral" className={cn('h-5 gap-1 px-1.5 text-[10px]', meta.badge)}>
                  {meta.icon}
                  {meta.label}
                </Badge>
                {entry.group ? (
                  <span className="rounded bg-muted px-1.5 py-0.5 text-[10px] text-muted-foreground">
                    {entry.group}
                  </span>
                ) : null}
                <span className="text-xs font-semibold text-foreground">{entry.title}</span>
              </div>
              <span className="font-mono text-[11px] text-muted-foreground">{entry.id}</span>
            </div>

            <div className="mt-2 grid gap-2 sm:grid-cols-2">
              {entry.beforeSummary ? (
                <div className="rounded-[7px] bg-red-500/6 px-2.5 py-1.5 font-mono text-[11px] text-red-700 dark:text-red-300">
                  <span className="mr-1.5 font-bold">-</span>
                  {entry.beforeSummary}
                </div>
              ) : null}
              {entry.afterSummary ? (
                <div className="rounded-[7px] bg-emerald-500/6 px-2.5 py-1.5 font-mono text-[11px] text-emerald-700 dark:text-emerald-300">
                  <span className="mr-1.5 font-bold">+</span>
                  {entry.afterSummary}
                </div>
              ) : null}
            </div>
          </div>
        );
      })}
    </div>
  );
}
