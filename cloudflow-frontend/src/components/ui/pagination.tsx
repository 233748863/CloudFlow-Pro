import * as React from 'react';
import { IconChevronLeft, IconChevronRight } from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';

/* 源自 ui-vault kobra/pagination：激活页码带平滑滑动高亮块 + 修复每页选择框宽度避免 20... 截断 */

export interface PaginationProps {
  pageNum: number;
  pageSize: number;
  total: number;
  onPageChange: (pageNum: number) => void;
  onPageSizeChange?: (pageSize: number) => void;
  pageSizeOptions?: number[];
  className?: string;
}

export function Pagination({
  pageNum,
  pageSize,
  total,
  onPageChange,
  onPageSizeChange,
  pageSizeOptions = [20, 50, 100],
  className,
}: PaginationProps) {
  const breakpoint = useBreakpoint();
  const isMobile = breakpoint === 'mobile';
  const totalPages = Math.max(1, Math.ceil(total / Math.max(1, pageSize)));
  const start = total === 0 ? 0 : (pageNum - 1) * pageSize + 1;
  const end = Math.min(total, pageNum * pageSize);

  const visiblePages = React.useMemo(() => {
    const pages: (number | 'ellipsis')[] = [];
    if (totalPages <= 7) {
      for (let i = 1; i <= totalPages; i += 1) pages.push(i);
      return pages;
    }
    pages.push(1);
    if (pageNum > 3) pages.push('ellipsis');
    const from = Math.max(2, pageNum - 1);
    const to = Math.min(totalPages - 1, pageNum + 1);
    for (let i = from; i <= to; i += 1) pages.push(i);
    if (pageNum < totalPages - 2) pages.push('ellipsis');
    pages.push(totalPages);
    return pages;
  }, [pageNum, totalPages]);

  const trackRef = React.useRef<HTMLDivElement>(null);
  const [highlight, setHighlight] = React.useState<{ x: number; w: number; h: number } | null>(null);

  const syncHighlight = React.useCallback(() => {
    const track = trackRef.current;
    if (!track) return;
    const active = track.querySelector<HTMLButtonElement>('[data-active="true"]');
    if (!active) {
      setHighlight(null);
      return;
    }
    const next = { x: active.offsetLeft, w: active.offsetWidth, h: active.offsetHeight };
    setHighlight((prev) =>
      prev && prev.x === next.x && prev.w === next.w && prev.h === next.h ? prev : next,
    );
  }, []);

  React.useLayoutEffect(() => {
    syncHighlight();
  }, [pageNum, totalPages, visiblePages.length, syncHighlight]);

  React.useEffect(() => {
    const track = trackRef.current;
    if (!track || typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(syncHighlight);
    ro.observe(track);
    return () => ro.disconnect();
  }, [syncHighlight]);

  if (isMobile) {
    return (
      <nav
        data-slot="pagination"
        aria-label="移动端分页导航"
        className={cn(
          'flex items-center justify-between gap-2 border-t border-border/80 bg-transparent px-2 py-2 text-xs text-muted-foreground',
          className,
        )}
      >
        <Button
          variant="outline"
          size="sm"
          disabled={pageNum <= 1}
          onClick={() => onPageChange(pageNum - 1)}
          className="min-h-10 px-3 text-xs"
        >
          <IconChevronLeft className="mr-1 size-4" stroke={1.75} />
          上一页
        </Button>

        <span className="tabular-nums text-xs text-foreground">
          第 <strong>{pageNum}</strong> / {totalPages} 页（共 {total} 条）
        </span>

        <Button
          variant="outline"
          size="sm"
          disabled={pageNum >= totalPages}
          onClick={() => onPageChange(pageNum + 1)}
          className="min-h-10 px-3 text-xs"
        >
          下一页
          <IconChevronRight className="ml-1 size-4" stroke={1.75} />
        </Button>
      </nav>
    );
  }

  return (
    <nav
      data-slot="pagination"
      aria-label="分页导航"
      className={cn(
        'flex flex-wrap items-center justify-between gap-2.5 border-t border-border/80 bg-transparent px-3.5 py-2 text-xs text-muted-foreground',
        className,
      )}
    >
      <div className="flex flex-wrap items-center gap-3 tabular-nums">
        <span>
          显示第 <strong className="font-semibold text-foreground">{start}</strong>-
          <strong className="font-semibold text-foreground">{end}</strong> 条，共{' '}
          <strong className="font-semibold text-foreground">{total}</strong> 条
        </span>
        {onPageSizeChange ? (
          <div className="flex items-center gap-1.5">
            <span>每页</span>
            <Select
              value={String(pageSize)}
              onValueChange={(next) => {
                if (next) onPageSizeChange(Number(next));
              }}
            >
              <SelectTrigger className="h-7 min-w-[90px] w-auto px-2.5 text-xs">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {pageSizeOptions.map((size) => (
                  <SelectItem key={size} value={String(size)}>
                    {size} 条
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        ) : null}
      </div>

      <div data-slot="pagination-content" className="flex items-center gap-1">
        <Button
          variant="outline"
          size="icon-sm"
          disabled={pageNum <= 1}
          onClick={() => onPageChange(pageNum - 1)}
          aria-label="上一页"
        >
          <IconChevronLeft className="size-3.5" stroke={1.75} />
        </Button>

        <div ref={trackRef} className="relative flex items-center gap-0.5">
          {highlight ? (
            <span
              aria-hidden="true"
              data-slot="pagination-highlight"
              className="cf-pag-highlight"
              style={{
                transform: `translateX(${highlight.x}px)`,
                width: highlight.w,
                height: highlight.h,
              }}
            />
          ) : null}

          {visiblePages.map((item, idx) =>
            item === 'ellipsis' ? (
              <span key={`e-${idx}`} className="px-1.5 text-slate-400">
                …
              </span>
            ) : (
              <button
                key={item}
                type="button"
                data-active={item === pageNum ? 'true' : undefined}
                onClick={() => onPageChange(item)}
                aria-current={item === pageNum ? 'page' : undefined}
                className={cn(
                  'relative z-10 inline-flex h-7 min-w-7 cursor-pointer items-center justify-center rounded-[7px] px-2 text-xs font-medium tabular-nums transition-colors duration-200',
                  item === pageNum
                    ? 'text-white dark:text-[#121213]'
                    : 'text-foreground hover:bg-black/[0.045] dark:hover:bg-white/[0.06]',
                )}
              >
                {item}
              </button>
            ),
          )}
        </div>

        <Button
          variant="outline"
          size="icon-sm"
          disabled={pageNum >= totalPages}
          onClick={() => onPageChange(pageNum + 1)}
          aria-label="下一页"
        >
          <IconChevronRight className="size-3.5" stroke={1.75} />
        </Button>
      </div>
    </nav>
  );
}
