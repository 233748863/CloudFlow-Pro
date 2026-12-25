import * as React from 'react';
import { NumberTicker } from '@/components/ui/number-ticker';
import { cn } from '@/lib/utils';

/* 紧凑分类占比拆解卡（参考 @affectui compact-breakdown，带分段比例条与双向悬停联动） */

export interface BreakdownSegment {
  id: string;
  label: string;
  value: number;
  subValue?: string;
  colorToken?: string;
}

export interface BreakdownTab {
  id: string;
  label: string;
  totalLabel?: string;
  unit?: string;
  formatValue?: (val: number) => string;
  items: BreakdownSegment[];
}

export interface CompactBreakdownCardProps {
  title: string;
  tabs: BreakdownTab[];
  defaultTabId?: string;
  footerText?: string;
  className?: string;
}

const DEFAULT_TOKENS = [
  'var(--chart-1)',
  'var(--chart-2)',
  'var(--chart-4)',
  'var(--chart-5)',
  'var(--chart-6)',
  'var(--chart-neutral)',
];

function formatShare(share: number): string {
  if (share > 0 && share < 1) return '<1%';
  if (share > 99 && share < 100) return '>99%';
  return `${Math.round(share)}%`;
}

function defaultFormat(v: number): string {
  return new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 0 }).format(Math.round(v));
}

export function CompactBreakdownCard({
  title,
  tabs,
  defaultTabId,
  footerText,
  className,
}: CompactBreakdownCardProps) {
  const [activeTabId, setActiveTabId] = React.useState<string>(defaultTabId ?? tabs[0]?.id ?? '');
  const [hoveredId, setHoveredId] = React.useState<string | null>(null);

  React.useEffect(() => {
    if (!tabs.some((t) => t.id === activeTabId) && tabs[0]) {
      setActiveTabId(tabs[0].id);
    }
  }, [tabs, activeTabId]);

  React.useEffect(() => {
    setHoveredId(null);
  }, [activeTabId]);

  const activeTab = tabs.find((t) => t.id === activeTabId) ?? tabs[0];
  const items = activeTab?.items ?? [];
  const total = items.reduce((sum, item) => sum + Math.max(0, item.value), 0);
  const formatVal = activeTab?.formatValue ?? defaultFormat;

  const coloredItems = items.map((item, idx) => ({
    ...item,
    color: item.colorToken ?? DEFAULT_TOKENS[idx % DEFAULT_TOKENS.length],
    share: total > 0 ? (Math.max(0, item.value) / total) * 100 : 0,
  }));

  const hoveredItem = hoveredId ? coloredItems.find((i) => i.id === hoveredId) : undefined;
  const largestItem = coloredItems.reduce<typeof coloredItems[number] | undefined>(
    (best, curr) => (!best || curr.value > best.value ? curr : best),
    undefined,
  );

  const switchRef = React.useRef<HTMLDivElement>(null);
  const pillRef = React.useRef<HTMLSpanElement>(null);

  React.useLayoutEffect(() => {
    const root = switchRef.current;
    const pill = pillRef.current;
    if (!root || !pill) return;
    const checkedBtn = root.querySelector<HTMLElement>('[aria-checked="true"]');
    if (!checkedBtn) return;
    const sync = () => {
      pill.style.width = `${checkedBtn.offsetWidth}px`;
      pill.style.transform = `translateX(${checkedBtn.offsetLeft - 2}px)`;
      pill.style.opacity = '1';
    };
    sync();
    const ro = new ResizeObserver(sync);
    ro.observe(root);
    return () => ro.disconnect();
  }, [activeTab?.id, tabs.length]);

  return (
    <div
      data-slot="compact-breakdown-card"
      className={cn(
        'cf-viz-card-rise flex flex-col rounded-[10px] border border-border bg-card shadow-[0_1px_2px_rgba(15,23,42,0.04)]',
        className,
      )}
      style={{ animationDelay: '70ms' }}
    >
      {/* 头部标题与维度弹簧滑块切换 */}
      <div className="flex items-center justify-between gap-2 border-b border-border/70 px-3.5 py-2.5">
        <h3 className="truncate text-[13px] font-semibold text-foreground">{title}</h3>
        {tabs.length > 1 ? (
          <div
            ref={switchRef}
            role="radiogroup"
            aria-label={`${title} 维度切换`}
            className="relative inline-flex shrink-0 items-center rounded-[7px] bg-secondary p-0.5 text-[11px]"
          >
            <span
              ref={pillRef}
              aria-hidden="true"
              className="cf-viz-slide-pill pointer-events-none absolute top-0.5 bottom-0.5 left-0.5 rounded-[5px] bg-card opacity-0 shadow-[0_1px_2px_rgba(15,23,42,0.1)]"
            />
            {tabs.map((tab) => {
              const checked = tab.id === activeTab?.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="radio"
                  aria-checked={checked}
                  onClick={() => setActiveTabId(tab.id)}
                  className={cn(
                    'relative z-[1] cursor-pointer rounded-[5px] px-2 py-0.5 font-medium transition-colors',
                    checked ? 'text-foreground' : 'text-muted-foreground hover:text-foreground',
                  )}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
        ) : null}
      </div>

      {/* 主体：顶部滚动大数字 + 分段占比条 + 明细列表 */}
      <div className="flex flex-1 flex-col px-3.5 pt-3 pb-2.5">
        <div className="flex items-baseline justify-between gap-2">
          <div className="flex items-baseline gap-1.5">
            <span className="text-[24px] font-semibold leading-none tracking-tight text-foreground tabular-nums">
              <NumberTicker
                value={hoveredItem ? hoveredItem.value : total}
                format={formatVal}
                duration={520}
              />
            </span>
            {activeTab?.unit ? (
              <span className="text-xs text-muted-foreground">{activeTab.unit}</span>
            ) : null}
          </div>
          <span className="inline-flex items-center gap-1.5 truncate text-[11px] text-muted-foreground">
            {hoveredItem ? (
              <>
                <span
                  className="size-2 shrink-0 rounded-[2px]"
                  style={{ backgroundColor: hoveredItem.color }}
                />
                <span className="truncate font-medium text-foreground">{hoveredItem.label}</span>
                <span className="tabular-nums">· {formatShare(hoveredItem.share)}</span>
              </>
            ) : (
              <span>{activeTab?.totalLabel ?? '汇总统计'}</span>
            )}
          </span>
        </div>

        {/* 分段比例条（切换维度时弹性展开） */}
        <div
          key={`bar-${activeTab?.id}`}
          className="cf-viz-seg-grow mt-3 flex h-2.5 w-full gap-[2px] rounded-[5px]"
          onPointerLeave={() => setHoveredId(null)}
        >
          {coloredItems.length === 0 || total === 0 ? (
            <div className="h-full w-full rounded-[5px] bg-secondary" />
          ) : (
            coloredItems.map((item, idx) => {
              if (item.share <= 0) return null;
              const isActive = hoveredId === item.id;
              const dimmed = hoveredId !== null && !isActive;
              return (
                <span
                  key={item.id}
                  onPointerEnter={() => setHoveredId(item.id)}
                  className={cn(
                    'h-full min-w-[4px] transition-all duration-200',
                    idx === 0 ? 'rounded-l-[5px] rounded-r-[2px]' : '',
                    idx === coloredItems.length - 1 ? 'rounded-r-[5px] rounded-l-[2px]' : '',
                    idx > 0 && idx < coloredItems.length - 1 ? 'rounded-[2px]' : '',
                    isActive && 'scale-y-125',
                  )}
                  style={{
                    flexGrow: item.share,
                    backgroundColor: item.color,
                    opacity: dimmed ? 0.28 : 1,
                  }}
                />
              );
            })
          )}
        </div>

        {/* 分类列表 */}
        <ul
          className="mt-2.5 flex flex-1 flex-col gap-0.5"
          onPointerLeave={() => setHoveredId(null)}
        >
          {coloredItems.length === 0 ? (
            <li className="py-5 text-center text-xs text-muted-foreground">暂无分类分布数据</li>
          ) : (
            coloredItems.map((item) => {
              const isActive = hoveredId === item.id;
              const dimmed = hoveredId !== null && !isActive;
              return (
                <li
                  key={item.id}
                  onPointerEnter={() => setHoveredId(item.id)}
                  className={cn(
                    'flex h-7 items-center gap-2 rounded-[6px] px-1.5 text-xs transition-colors',
                    isActive && 'bg-secondary/80',
                    dimmed && 'opacity-50',
                  )}
                >
                  <span
                    className="size-2 shrink-0 rounded-[2px]"
                    style={{ backgroundColor: item.color }}
                  />
                  <span className="min-w-0 flex-1 truncate text-foreground">{item.label}</span>
                  {item.subValue ? (
                    <span className="shrink-0 text-[11px] text-muted-foreground tabular-nums">
                      {item.subValue}
                    </span>
                  ) : null}
                  <span className="shrink-0 font-medium text-foreground tabular-nums">
                    {formatVal(item.value)}
                  </span>
                  <span className="w-9 shrink-0 text-right text-[11px] text-muted-foreground tabular-nums">
                    {formatShare(item.share)}
                  </span>
                </li>
              );
            })
          )}
        </ul>
      </div>

      {/* 底部摘要条 */}
      <div className="flex items-center justify-between border-t border-border/60 bg-background/50 px-3.5 py-2 text-[11px] text-muted-foreground">
        {footerText ? (
          <span className="truncate">{footerText}</span>
        ) : largestItem ? (
          <span className="truncate">
            占比最高：<strong className="font-medium text-foreground">{largestItem.label}</strong>（
            {formatShare(largestItem.share)}）
          </span>
        ) : (
          <span>等待数据采集</span>
        )}
      </div>
    </div>
  );
}
