import * as React from 'react';
import { IconEye, IconGitBranch, IconGitCommit, IconHistory } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface CheckpointItem {
  id: string;
  versionLabel: string;
  semanticVersion?: string;
  status: string;
  isActive?: boolean;
  isRollback?: boolean;
  rollbackFromLabel?: string;
  changeType?: string;
  changeLog?: string;
  authorName?: string;
  publishedAt?: string;
  runningCount?: number;
}

export interface AgentCheckpointsProps {
  items: CheckpointItem[];
  onPreview?: (item: CheckpointItem) => void;
  onRollback?: (item: CheckpointItem) => void;
  canRollback?: boolean;
  emptyText?: string;
  className?: string;
}

const CHANGE_TYPE_BADGE: Record<string, { label: string; cls: string }> = {
  major: { label: '重大变更', cls: 'bg-red-500/12 text-red-700 dark:text-red-400' },
  minor: { label: '功能迭代', cls: 'bg-blue-500/12 text-blue-700 dark:text-blue-400' },
  patch: { label: '修复微调', cls: 'bg-muted text-muted-foreground' },
};

export function AgentCheckpoints({
  items,
  onPreview,
  onRollback,
  canRollback = false,
  emptyText = '暂无版本记录',
  className,
}: AgentCheckpointsProps) {
  if (items.length === 0) {
    return (
      <div className={cn('rounded-[12px] border border-border bg-card py-10 text-center text-xs text-muted-foreground', className)}>
        {emptyText}
      </div>
    );
  }

  return (
    <div className={cn('space-y-0', className)}>
      {items.map((item, idx) => {
        const isLast = idx === items.length - 1;
        const changeBadge = item.changeType ? CHANGE_TYPE_BADGE[item.changeType.toLowerCase()] : undefined;

        return (
          <div key={item.id} className="relative flex gap-3 pb-4 last:pb-0">
            {!isLast ? (
              <div className="absolute left-[11px] top-6 bottom-0 w-px bg-border" />
            ) : null}

            <div
              className={cn(
                'relative z-10 mt-1 flex size-6 shrink-0 items-center justify-center rounded-full border',
                item.isActive
                  ? 'border-primary bg-primary text-primary-foreground'
                  : 'border-border bg-card text-muted-foreground',
              )}
            >
              {item.isRollback ? (
                <IconGitBranch className="size-3.5" stroke={2} />
              ) : (
                <IconGitCommit className="size-3.5" stroke={2} />
              )}
            </div>

            <div
              className={cn(
                'min-w-0 flex-1 rounded-[10px] border p-3 transition-colors',
                item.isActive ? 'border-primary/40 bg-primary/5' : 'border-border bg-card',
              )}
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="font-mono text-[13px] font-semibold text-foreground">{item.versionLabel}</span>
                  {item.semanticVersion ? (
                    <Badge tone="neutral" className="h-5 font-mono text-[10px]">
                      {item.semanticVersion}
                    </Badge>
                  ) : null}
                  {item.isActive ? (
                    <Badge className="h-5 bg-emerald-500/15 px-1.5 text-[10px] text-emerald-700 hover:bg-emerald-500/20 dark:text-emerald-400">
                      当前线上
                    </Badge>
                  ) : null}
                  {item.isRollback ? (
                    <Badge tone="neutral" className="h-5 bg-amber-500/12 px-1.5 text-[10px] text-amber-700 dark:text-amber-400">
                      回滚自 {item.rollbackFromLabel ?? '历史版本'}
                    </Badge>
                  ) : null}
                  {changeBadge ? (
                    <Badge tone="neutral" className={cn('h-5 px-1.5 text-[10px]', changeBadge.cls)}>
                      {changeBadge.label}
                    </Badge>
                  ) : null}
                </div>

                <div className="flex items-center gap-1.5">
                  {item.runningCount !== undefined && item.runningCount > 0 ? (
                    <Badge tone="neutral" className="h-5 font-mono text-[10px]">
                      在途 {item.runningCount}
                    </Badge>
                  ) : null}
                  {onPreview ? (
                    <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs" onClick={() => onPreview(item)}>
                      <IconEye className="mr-1 size-3.5" />
                      查看
                    </Button>
                  ) : null}
                  {canRollback && onRollback && !item.isActive && item.status !== 'DRAFT' ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      className="h-7 px-2 text-xs"
                      onClick={() => onRollback(item)}
                    >
                      <IconHistory className="mr-1 size-3.5" />
                      回滚
                    </Button>
                  ) : null}
                </div>
              </div>

              <p className="mt-1.5 text-xs leading-relaxed text-foreground/85">
                {item.changeLog || '未填写版本变更说明'}
              </p>

              <div className="mt-2 flex flex-wrap items-center gap-3 text-[11px] text-muted-foreground">
                {item.authorName ? <span>发布人：{item.authorName}</span> : null}
                {item.publishedAt ? <span className="font-mono">{item.publishedAt}</span> : null}
              </div>
            </div>
          </div>
        );
      })}
    </div>
  );
}
