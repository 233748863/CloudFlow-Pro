import * as React from 'react';
import { IconClock, IconSearch, IconStar, IconStarFilled } from '@tabler/icons-react';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Empty, EmptyDescription, EmptyTitle } from '@/components/ui/empty';
import { cn } from '@/lib/utils';

export interface AppDirectoryCategory {
  id: string;
  name: string;
  count?: number;
  icon?: React.ReactNode;
  children?: AppDirectoryCategory[];
}

export interface AppDirectoryItem {
  id: string;
  name: string;
  description?: string;
  categoryId?: string;
  categoryName?: string;
  badge?: string;
  tags?: string[];
  metaText?: string;
  favorite?: boolean;
  icon?: React.ReactNode;
}

export interface AppDirectoryProps {
  categories: AppDirectoryCategory[];
  activeCategoryId: string;
  onSelectCategory: (categoryId: string) => void;
  items: AppDirectoryItem[];
  keyword: string;
  onKeywordChange: (keyword: string) => void;
  searchPlaceholder?: string;
  topSlot?: React.ReactNode;
  headerRight?: React.ReactNode;
  onItemClick: (item: AppDirectoryItem) => void;
  onToggleFavorite?: (item: AppDirectoryItem) => void;
  renderCardFooter?: (item: AppDirectoryItem) => React.ReactNode;
  emptyTitle?: string;
  emptyDescription?: string;
  className?: string;
}

export function AppDirectory({
  categories,
  activeCategoryId,
  onSelectCategory,
  items,
  keyword,
  onKeywordChange,
  searchPlaceholder = '搜索名称或拼音首字母…',
  topSlot,
  headerRight,
  onItemClick,
  onToggleFavorite,
  renderCardFooter,
  emptyTitle = '未找到匹配项',
  emptyDescription = '请尝试切换分类或更换搜索关键词',
  className,
}: AppDirectoryProps) {
  return (
    <div className={cn('grid min-h-0 flex-1 grid-cols-1 gap-4 lg:grid-cols-[224px_1fr]', className)}>
      <aside className="flex flex-col rounded-[12px] border border-border bg-card p-2">
        <div className="px-2.5 py-2 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
          业务分类
        </div>
        <div className="space-y-0.5 overflow-y-auto">
          {categories.map((cat) => {
            const active = activeCategoryId === cat.id;
            return (
              <div key={cat.id}>
                <button
                  type="button"
                  onClick={() => onSelectCategory(cat.id)}
                  className={cn(
                    'flex w-full items-center justify-between gap-2 rounded-[8px] px-2.5 py-2 text-left text-[13px] transition-colors',
                    active
                      ? 'bg-primary/10 font-medium text-primary'
                      : 'text-foreground/80 hover:bg-muted/60 hover:text-foreground',
                  )}
                >
                  <span className="flex min-w-0 items-center gap-2 truncate">
                    {cat.icon ? <span className="shrink-0 opacity-80">{cat.icon}</span> : null}
                    <span className="truncate">{cat.name}</span>
                  </span>
                  {cat.count !== undefined ? (
                    <span className="shrink-0 font-mono text-[11px] text-muted-foreground">{cat.count}</span>
                  ) : null}
                </button>
                {cat.children && cat.children.length > 0 ? (
                  <div className="mt-0.5 space-y-0.5 pl-4">
                    {cat.children.map((sub) => {
                      const subActive = activeCategoryId === sub.id;
                      return (
                        <button
                          key={sub.id}
                          type="button"
                          onClick={() => onSelectCategory(sub.id)}
                          className={cn(
                            'flex w-full items-center justify-between gap-2 rounded-[7px] px-2.5 py-1.5 text-left text-xs transition-colors',
                            subActive
                              ? 'bg-primary/10 font-medium text-primary'
                              : 'text-muted-foreground hover:bg-muted/60 hover:text-foreground',
                          )}
                        >
                          <span className="truncate">{sub.name}</span>
                          {sub.count !== undefined ? (
                            <span className="shrink-0 font-mono text-[11px]">{sub.count}</span>
                          ) : null}
                        </button>
                      );
                    })}
                  </div>
                ) : null}
              </div>
            );
          })}
        </div>
      </aside>

      <div className="flex min-w-0 flex-col gap-3">
        {topSlot}

        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="relative min-w-[240px] flex-1 max-w-md">
            <IconSearch className="pointer-events-none absolute left-3 top-2.5 size-4 text-muted-foreground" />
            <Input
              value={keyword}
              onChange={(e) => onKeywordChange(e.target.value)}
              placeholder={searchPlaceholder}
              className="pl-9"
            />
          </div>
          {headerRight}
        </div>

        {items.length === 0 ? (
          <div className="rounded-[12px] border border-border bg-card py-14">
            <Empty>
              <EmptyTitle>{emptyTitle}</EmptyTitle>
              <EmptyDescription>{emptyDescription}</EmptyDescription>
            </Empty>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {items.map((item) => (
              <div
                key={item.id}
                role="button"
                tabIndex={0}
                onClick={() => onItemClick(item)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    onItemClick(item);
                  }
                }}
                className="group flex cursor-pointer flex-col justify-between rounded-[12px] border border-border bg-card p-4 transition-all hover:-translate-y-0.5 hover:border-primary/40 hover:shadow-sm focus:border-primary focus:outline-none"
              >
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex min-w-0 items-center gap-2.5">
                      <div className="flex size-9 shrink-0 items-center justify-center rounded-[10px] border border-border bg-muted/40 text-foreground/85 group-hover:border-primary/30 group-hover:bg-primary/8 group-hover:text-primary">
                        {item.icon}
                      </div>
                      <div className="min-w-0">
                        <div className="truncate text-[13.5px] font-semibold text-foreground">{item.name}</div>
                        {item.categoryName ? (
                          <div className="truncate text-[11px] text-muted-foreground">{item.categoryName}</div>
                        ) : null}
                      </div>
                    </div>

                    {onToggleFavorite ? (
                      <button
                        type="button"
                        aria-label={item.favorite ? '取消收藏' : '收藏'}
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleFavorite(item);
                        }}
                        className="rounded-md p-1 text-muted-foreground transition-colors hover:bg-muted hover:text-amber-500"
                      >
                        {item.favorite ? (
                          <IconStarFilled className="size-4 text-amber-500" />
                        ) : (
                          <IconStar className="size-4" stroke={1.6} />
                        )}
                      </button>
                    ) : null}
                  </div>

                  {item.description ? (
                    <p className="mt-2.5 line-clamp-2 text-xs leading-relaxed text-muted-foreground">
                      {item.description}
                    </p>
                  ) : null}
                </div>

                <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-border/60 pt-2.5">
                  <div className="flex flex-wrap items-center gap-1">
                    {item.badge ? (
                      <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                        {item.badge}
                      </Badge>
                    ) : null}
                    {(item.tags ?? []).slice(0, 2).map((tag) => (
                      <Badge key={tag} tone="neutral" className="h-5 px-1.5 text-[10px] font-normal">
                        {tag}
                      </Badge>
                    ))}
                  </div>
                  {renderCardFooter ? (
                    renderCardFooter(item)
                  ) : item.metaText ? (
                    <span className="inline-flex items-center gap-1 font-mono text-[11px] text-muted-foreground">
                      <IconClock className="size-3" />
                      {item.metaText}
                    </span>
                  ) : null}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
