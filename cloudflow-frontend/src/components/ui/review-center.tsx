import * as React from 'react';
import {
  IconAlertTriangle,
  IconArrowRight,
  IconCheck,
  IconClock,
  IconExternalLink,
  IconX,
} from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Empty, EmptyDescription, EmptyTitle } from '@/components/ui/empty';
import { Kbd } from '@/components/ui/kbd';
import { cn } from '@/lib/utils';

export interface ReviewCenterItem {
  id: string;
  title: string;
  processName: string;
  nodeName: string;
  starterName: string;
  businessModule?: string;
  risk: 'high' | 'medium' | 'low';
  slaText?: string;
  isTimeout?: boolean;
  isHandling?: boolean;
  createdAt?: string;
  summaryFields?: Array<{ label: string; value: string }>;
}

export interface ReviewCenterProps {
  items: ReviewCenterItem[];
  activeId: string | null;
  onSelect: (item: ReviewCenterItem) => void;
  onApprove: (item: ReviewCenterItem) => void;
  onReject: (item: ReviewCenterItem) => void;
  onSkip: (item: ReviewCenterItem) => void;
  onOpenDetail: (item: ReviewCenterItem) => void;
  renderDetail?: (item: ReviewCenterItem) => React.ReactNode;
  busy?: boolean;
  className?: string;
}

const RISK_META: Record<ReviewCenterItem['risk'], { label: string; cls: string }> = {
  high: { label: '高紧急 / 超时', cls: 'bg-red-500/12 text-red-700 dark:text-red-400' },
  medium: { label: '较紧急', cls: 'bg-amber-500/12 text-amber-700 dark:text-amber-400' },
  low: { label: '常规', cls: 'bg-muted text-muted-foreground' },
};

export function ReviewCenter({
  items,
  activeId,
  onSelect,
  onApprove,
  onReject,
  onSkip,
  onOpenDetail,
  renderDetail,
  busy = false,
  className,
}: ReviewCenterProps) {
  const activeItem = React.useMemo(
    () => items.find((i) => i.id === activeId) ?? items[0] ?? null,
    [activeId, items],
  );

  React.useEffect(() => {
    if (!activeItem || busy) return;
    const handler = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable)) {
        return;
      }
      const key = e.key.toLowerCase();
      if (key === 'a') {
        e.preventDefault();
        onApprove(activeItem);
      } else if (key === 'r') {
        e.preventDefault();
        onReject(activeItem);
      } else if (key === 's') {
        e.preventDefault();
        onSkip(activeItem);
      }
    };
    window.addEventListener('keydown', handler);
    return () => window.removeEventListener('keydown', handler);
  }, [activeItem, busy, onApprove, onReject, onSkip]);

  if (items.length === 0) {
    return (
      <div className={cn('rounded-[12px] border border-border bg-card py-16', className)}>
        <Empty>
          <EmptyTitle>待办队列已清空</EmptyTitle>
          <EmptyDescription>当前没有需要快速批阅的待审批事项</EmptyDescription>
        </Empty>
      </div>
    );
  }

  return (
    <div
      className={cn(
        'grid min-h-[540px] grid-cols-1 overflow-hidden rounded-[12px] border border-border bg-card lg:grid-cols-[340px_1fr]',
        className,
      )}
    >
      <div className="flex flex-col border-b border-border lg:border-b-0 lg:border-r">
        <div className="flex items-center justify-between border-b border-border bg-muted/30 px-3.5 py-2.5 text-xs">
          <span className="font-semibold text-foreground">快速批阅队列</span>
          <Badge tone="neutral" className="h-5 px-1.5 font-mono text-[11px]">
            剩余 {items.length} 条
          </Badge>
        </div>
        <div className="max-h-[520px] divide-y divide-border/70 overflow-y-auto">
          {items.map((item) => {
            const selected = activeItem?.id === item.id;
            const risk = RISK_META[item.risk];
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelect(item)}
                className={cn(
                  'flex w-full flex-col gap-1.5 px-3.5 py-3 text-left transition-colors',
                  selected ? 'bg-primary/8' : 'hover:bg-muted/40',
                )}
              >
                <div className="flex items-start justify-between gap-2">
                  <span className="line-clamp-1 text-[13px] font-medium text-foreground">{item.title}</span>
                  {item.isTimeout ? (
                    <IconAlertTriangle className="size-4 shrink-0 text-red-500" />
                  ) : null}
                </div>
                <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-muted-foreground">
                  <Badge tone="neutral" className={cn('h-4 px-1.5 text-[10px]', risk.cls)}>
                    {risk.label}
                  </Badge>
                  <span>{item.processName}</span>
                  <span>·</span>
                  <span>{item.starterName}</span>
                </div>
                <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                  <span className="truncate">{item.nodeName}</span>
                  {item.slaText ? (
                    <span className="flex shrink-0 items-center gap-1 font-mono">
                      <IconClock className="size-3" />
                      {item.slaText}
                    </span>
                  ) : null}
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {activeItem ? (
        <div className="flex min-w-0 flex-col">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border px-5 py-3">
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <h3 className="truncate text-sm font-semibold text-foreground">{activeItem.title}</h3>
                <Badge tone="neutral" className="shrink-0 text-[11px]">
                  {activeItem.nodeName}
                </Badge>
              </div>
              <div className="mt-0.5 text-xs text-muted-foreground">
                {activeItem.processName} · 发起人：{activeItem.starterName}
                {activeItem.createdAt ? ` · ${activeItem.createdAt}` : ''}
              </div>
            </div>
            <Button type="button" variant="outline" size="sm" onClick={() => onOpenDetail(activeItem)}>
              <IconExternalLink className="mr-1.5 size-3.5" />
              完整工作台
            </Button>
          </div>

          <div className="flex-1 overflow-y-auto p-5">
            {renderDetail ? (
              renderDetail(activeItem)
            ) : (
              <div className="grid gap-3 sm:grid-cols-2">
                {(activeItem.summaryFields ?? []).map((f) => (
                  <div key={f.label} className="rounded-[10px] border border-border bg-muted/20 p-3">
                    <div className="text-[11px] text-muted-foreground">{f.label}</div>
                    <div className="mt-1 text-[13px] font-medium text-foreground">{f.value || '-'}</div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border bg-muted/20 px-5 py-3">
            <div className="flex items-center gap-2 text-xs text-muted-foreground">
              <span>快捷键：</span>
              <span className="inline-flex items-center gap-1">
                <Kbd>A</Kbd> 同意
              </span>
              <span className="inline-flex items-center gap-1">
                <Kbd>R</Kbd> 驳回
              </span>
              <span className="inline-flex items-center gap-1">
                <Kbd>S</Kbd> 跳过
              </span>
            </div>
            <div className="flex items-center gap-2">
              <Button type="button" variant="ghost" size="sm" disabled={busy} onClick={() => onSkip(activeItem)}>
                跳过
                <IconArrowRight className="ml-1 size-3.5" />
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={busy}
                className="border-destructive/30 text-destructive hover:bg-destructive/10 hover:text-destructive"
                onClick={() => onReject(activeItem)}
              >
                <IconX className="mr-1 size-3.5" />
                驳回
              </Button>
              <Button type="button" size="sm" disabled={busy} onClick={() => onApprove(activeItem)}>
                <IconCheck className="mr-1 size-3.5" />
                {activeItem.isHandling ? '打开办理' : '同意'}
              </Button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}
