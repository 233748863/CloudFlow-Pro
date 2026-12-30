import * as React from 'react';
import {
  IconCheck,
  IconChevronRight,
  IconExternalLink,
  IconInbox,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { splitRichTextParagraphs, stripHtmlToText } from '@/utils/htmlText';

/* 1:1 移植 affectui Inbox（冷静双栏消息/待办阅读器）：
 * 左侧固定行高消息列表（支持键盘 ↑/↓ 与 J/K 极速切换），右侧居中冷静阅读区（一键已读 / 直达业务 / 跳转下一条）。
 */

export interface CalmInboxItem {
  id: string;
  title: string;
  content?: string;
  categoryLabel: string;
  unread: boolean;
  time?: string;
  linkUrl?: string;
  payload?: unknown;
}

export interface CalmInboxProps {
  items: CalmInboxItem[];
  loading?: boolean;
  selectedId?: string | null;
  onSelect: (item: CalmInboxItem) => void;
  onOpenLink?: (item: CalmInboxItem) => void;
  onMarkRead?: (item: CalmInboxItem) => void;
  className?: string;
}

export function CalmInbox({
  items,
  loading,
  selectedId,
  onSelect,
  onOpenLink,
  onMarkRead,
  className,
}: CalmInboxProps) {
  const activeItem =
    items.find((i) => i.id === selectedId) ?? items[0] ?? null;

  const activeIdx = activeItem ? items.findIndex((i) => i.id === activeItem.id) : -1;

  React.useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || items.length === 0) return;
      if (e.key === 'j' || e.key === 'ArrowDown') {
        e.preventDefault();
        const next = items[Math.min(items.length - 1, Math.max(0, activeIdx + 1))];
        if (next) onSelect(next);
      } else if (e.key === 'k' || e.key === 'ArrowUp') {
        e.preventDefault();
        const prev = items[Math.max(0, activeIdx - 1)];
        if (prev) onSelect(prev);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [items, activeIdx, onSelect]);

  return (
    <section
      data-slot="calm-inbox"
      aria-label="冷静收件箱视图"
      className={cn('ui-ci flex min-h-0 flex-1 flex-col', className)}
    >
      <div className="grid min-h-[420px] flex-1 grid-cols-1 gap-2 lg:grid-cols-12">
        {/* 左侧冷静列表 */}
        <div className="flex min-h-0 flex-col overflow-hidden rounded-[14px] bg-[var(--aui-surface)] shadow-[var(--aui-shadow-card)] lg:col-span-5">
          <div className="flex items-center justify-between border-b border-[var(--aui-border)] px-3.5 py-2.5 text-[12px] text-[var(--aui-muted)]">
            <span className="font-semibold text-[var(--aui-ink)]">消息流（{items.length}）</span>
            <span className="hidden sm:inline">快捷键 J / K 切换</span>
          </div>

          <div className="flex-1 divide-y divide-[var(--aui-border)] overflow-y-auto">
            {loading ? (
              <div className="space-y-3 p-3.5">
                {Array.from({ length: 6 }).map((_, i) => (
                  <Skeleton key={i} className="h-14 w-full rounded-[10px]" />
                ))}
              </div>
            ) : items.length === 0 ? (
              <div className="flex h-full flex-col items-center justify-center gap-1.5 px-6 py-14 text-center">
                <IconInbox className="size-6 text-[var(--aui-muted)]" stroke={1.6} />
                <div className="text-[13px] font-medium text-[var(--aui-ink)]">当前筛选下全部已清零</div>
                <div className="text-[12px] text-[var(--aui-muted)]">新到达的审批待办与公告将自动出现在这里</div>
              </div>
            ) : (
              items.map((item) => {
                const selected = item.id === activeItem?.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => onSelect(item)}
                    className={cn(
                      'flex w-full cursor-pointer items-start gap-2.5 px-3.5 py-3 text-left transition-colors',
                      selected ? 'bg-[var(--aui-subtle)]' : 'hover:bg-[var(--aui-subtle)]/50',
                    )}
                  >
                    <span
                      className={cn(
                        'mt-1.5 size-2 shrink-0 rounded-full',
                        item.unread ? 'bg-[var(--aui-blue)]' : 'bg-transparent',
                      )}
                    />
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center justify-between gap-2">
                        <span
                          className={cn(
                            'truncate text-[13px] text-[var(--aui-ink)]',
                            item.unread ? 'font-semibold' : 'font-medium',
                          )}
                        >
                          {item.title}
                        </span>
                        <span className="shrink-0 text-[11px] text-[var(--aui-muted)] tabular-nums">
                          {item.time?.slice(5, 16) || ''}
                        </span>
                      </div>
                      <div className="mt-0.5 flex items-center justify-between gap-2 text-[11.5px] text-[var(--aui-muted)]">
                        <span className="truncate">{stripHtmlToText(item.content) || '点击右侧查看完整内容'}</span>
                        <span className="shrink-0 rounded-[5px] bg-[var(--aui-surface)] px-1.5 py-0.5 text-[10.5px] shadow-[var(--aui-shadow-card)]">
                          {item.categoryLabel}
                        </span>
                      </div>
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </div>

        {/* 右侧居中冷静阅读区 */}
        <div className="flex min-h-0 flex-col justify-between rounded-[14px] bg-[var(--aui-surface)] p-6 shadow-[var(--aui-shadow-card)] lg:col-span-7">
          {!activeItem ? (
            <div className="flex h-full flex-col items-center justify-center gap-1.5 text-center">
              <IconCheck className="size-6 text-[var(--aui-success)]" stroke={2} />
              <div className="text-[14px] font-semibold text-[var(--aui-ink)]">已全部处理完毕</div>
              <div className="text-[12.5px] text-[var(--aui-muted)]">选择左侧任意消息即可在此处冷静阅读</div>
            </div>
          ) : (
            <>
              <div className="mx-auto w-full max-w-[580px] space-y-4">
                <div className="flex flex-wrap items-center gap-2 text-[11.5px] text-[var(--aui-muted)]">
                  <span className="rounded-full bg-[var(--aui-subtle)] px-2.5 py-0.5 font-medium text-[var(--aui-ink)]">
                    {activeItem.categoryLabel}
                  </span>
                  <span className="tabular-nums">{activeItem.time || '近期到达'}</span>
                  {activeItem.unread ? (
                    <span className="rounded-full bg-[var(--aui-info-soft)] px-2 py-0.5 font-medium text-[var(--aui-info)]">
                      未读
                    </span>
                  ) : null}
                </div>

                <h3 className="text-[18px] font-semibold leading-snug tracking-[-0.015em] text-[var(--aui-ink)]">
                  {activeItem.title}
                </h3>

                <div className="space-y-2 rounded-[12px] bg-[var(--aui-subtle)]/70 p-4 text-[13.5px] leading-relaxed text-[var(--aui-ink)]">
                  {(() => {
                    const paragraphs = splitRichTextParagraphs(activeItem.content);
                    if (paragraphs.length === 0) {
                      return <p className="text-[var(--aui-muted)]">该条消息无额外正文内容。</p>;
                    }
                    return paragraphs.map((line, index) => (
                      <p key={index} className="break-words">
                        {line}
                      </p>
                    ));
                  })()}
                </div>
              </div>

              <div className="mx-auto mt-6 flex w-full max-w-[580px] flex-wrap items-center justify-between gap-2 border-t border-[var(--aui-border)] pt-4">
                <div className="flex items-center gap-2">
                  {activeItem.unread && onMarkRead ? (
                    <Button size="sm" variant="outline" onClick={() => onMarkRead(activeItem)}>
                      <IconCheck className="size-3.5" stroke={2} />
                      <span>标为已读</span>
                    </Button>
                  ) : null}
                  {activeIdx >= 0 && activeIdx < items.length - 1 ? (
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => onSelect(items[activeIdx + 1])}
                    >
                      <span>下一条</span>
                      <IconChevronRight className="size-3.5" stroke={1.8} />
                    </Button>
                  ) : null}
                </div>

                {activeItem.linkUrl && onOpenLink ? (
                  <Button size="sm" onClick={() => onOpenLink(activeItem)}>
                    <IconExternalLink className="size-3.5" stroke={1.8} />
                    <span>前往关联业务处理</span>
                  </Button>
                ) : null}
              </div>
            </>
          )}
        </div>
      </div>
    </section>
  );
}
