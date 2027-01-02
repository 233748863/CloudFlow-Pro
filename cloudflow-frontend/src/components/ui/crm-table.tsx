import * as React from 'react';
import { cn } from '@/lib/utils';
import { Skeleton } from '@/components/ui/skeleton';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { MobileListCard, type MobileListCardField } from '@/components/mobile';

/* 1:1 还原 ui-vault affectui/data-table & crm：双层灰白托盘 + 细线单元格网格 + 弹性铺满防右侧留白 */

export interface CrmTableColumn<T> {
  key: string;
  title: React.ReactNode;
  width?: number;
  minWidth?: number;
  align?: 'left' | 'center' | 'right';
  pinned?: 'left' | 'right';
  resizable?: boolean;
  render: (row: T, index: number) => React.ReactNode;
}

export interface CrmTableProps<T> {
  columns: CrmTableColumn<T>[];
  data: T[];
  rowKey: (row: T) => string | number;
  loading?: boolean;
  skeletonRows?: number;
  selectedRowKey?: string | number | null;
  onRowClick?: (row: T) => void;
  emptyState?: React.ReactNode;
  /** 可选托盘标题（渲染在 #f0f0f0 外托盘顶沿，对齐 affectui DataTable） */
  trayTitle?: React.ReactNode;
  /** 可选托盘右上角工具区 */
  trayTools?: React.ReactNode;
  /** 可选托盘底栏（如 Pagination），渲染在 #f0f0f0 外托盘底沿 */
  footer?: React.ReactNode;
  /** 嵌入式无外托盘模式（供已包裹外框的局部场景使用） */
  bare?: boolean;
  className?: string;
  mobileMode?: 'card' | 'scroll';
  mobileCardRender?: (row: T, index: number) => React.ReactNode;
}

export function CrmTable<T>({
  columns,
  data,
  rowKey,
  loading = false,
  skeletonRows = 10,
  selectedRowKey,
  onRowClick,
  emptyState,
  trayTitle,
  trayTools,
  footer,
  bare = false,
  className,
  mobileMode = 'card',
  mobileCardRender,
}: CrmTableProps<T>) {
  const breakpoint = useBreakpoint();
  const useMobileCards = breakpoint === 'mobile' && mobileMode === 'card';
  const safeData: T[] = React.useMemo(
    () => (Array.isArray(data) ? data : ((data as { items?: T[] } | null | undefined)?.items ?? [])),
    [data],
  );

  const [resizedWidths, setResizedWidths] = React.useState<Record<string, number>>({});
  const [focusedCell, setFocusedCell] = React.useState<string | null>(null);

  // 首个非固定主列在未手动拖拽调宽时弹性撑满剩余宽度，彻底消除宽屏右侧空白断层
  const flexColumnKey = React.useMemo(() => {
    const candidate = columns.find((col) => !col.pinned) ?? columns[0];
    return candidate?.key;
  }, [columns]);

  const startResize = (key: string, minWidth: number, event: React.MouseEvent<HTMLDivElement>) => {
    event.preventDefault();
    event.stopPropagation();
    const startX = event.clientX;
    const th = event.currentTarget.parentElement;
    const startWidth = resizedWidths[key] ?? th?.getBoundingClientRect().width ?? 140;

    const onMove = (moveEvent: MouseEvent) => {
      const next = Math.max(minWidth, Math.round(startWidth + (moveEvent.clientX - startX)));
      setResizedWidths((prev) => ({ ...prev, [key]: next }));
    };

    const onUp = () => {
      window.removeEventListener('mousemove', onMove);
      window.removeEventListener('mouseup', onUp);
      document.body.style.cursor = '';
    };

    document.body.style.cursor = 'col-resize';
    window.addEventListener('mousemove', onMove);
    window.addEventListener('mouseup', onUp);
  };

  const getPinStyle = (col: CrmTableColumn<T>, idx: number): React.CSSProperties => {
    const style: React.CSSProperties = {};
    const manualW = resizedWidths[col.key];
    const baseW = manualW ?? col.width;
    const isFlexible = col.key === flexColumnKey && manualW === undefined;
    if (baseW) {
      style.minWidth = `${col.minWidth ?? Math.min(baseW, 90)}px`;
      if (!isFlexible) {
        style.width = `${baseW}px`;
      }
    }
    if (col.pinned === 'left') {
      let left = 0;
      for (let i = 0; i < idx; i += 1) {
        if (columns[i].pinned === 'left') {
          left += resizedWidths[columns[i].key] ?? columns[i].width ?? 160;
        }
      }
      style.position = 'sticky';
      style.left = `${left}px`;
    } else if (col.pinned === 'right') {
      let right = 0;
      for (let i = columns.length - 1; i > idx; i -= 1) {
        if (columns[i].pinned === 'right') {
          right += resizedWidths[columns[i].key] ?? columns[i].width ?? 120;
        }
      }
      style.position = 'sticky';
      style.right = `${right}px`;
    }
    return style;
  };

  const isBare = bare || (className?.includes('border-0') ?? false);

  const mobileCardsBody = (
    <div data-slot="crm-table-mobile-cards" className="flex-1 space-y-2.5 overflow-y-auto p-2.5">
      {loading ? (
        Array.from({ length: Math.min(skeletonRows, 4) }).map((_, rIdx) => (
          <div key={`m-sk-${rIdx}`} className="rounded-[12px] border border-border bg-card p-3.5 space-y-2">
            <Skeleton className="h-4 w-2/3" />
            <div className="grid grid-cols-2 gap-2 pt-2">
              <Skeleton className="h-3.5 w-full" />
              <Skeleton className="h-3.5 w-full" />
            </div>
          </div>
        ))
      ) : safeData.length === 0 ? (
        emptyState ?? (
          <div className="rounded-[12px] border border-border bg-card py-12 text-center text-xs text-muted-foreground">
            暂无符合条件的数据
          </div>
        )
      ) : (
        safeData.map((row, rowIdx) => {
          const key = rowKey(row);
          if (mobileCardRender) {
            return <React.Fragment key={key}>{mobileCardRender(row, rowIdx)}</React.Fragment>;
          }
          const selected =
            selectedRowKey !== undefined && selectedRowKey !== null && selectedRowKey === key;
          const actionCol = columns.find((col) => /action|op/i.test(col.key) || col.title === '操作');
          const dataCols = columns.filter((col) => col !== actionCol);
          const primaryCol = dataCols[0];
          const badgeCol = dataCols.find((col) => /status|state|stage|priority|level|result/i.test(col.key));
          const detailCols = dataCols
            .filter((col) => col !== primaryCol && col !== badgeCol)
            .slice(0, 4);
          const fields: MobileListCardField[] = detailCols.map((col) => ({
            key: col.key,
            label: col.title,
            value: col.render(row, rowIdx),
          }));

          return (
            <MobileListCard
              key={key}
              title={primaryCol ? primaryCol.render(row, rowIdx) : `#${key}`}
              badge={badgeCol ? badgeCol.render(row, rowIdx) : undefined}
              fields={fields}
              actions={actionCol ? actionCol.render(row, rowIdx) : undefined}
              active={selected}
              onClick={onRowClick ? () => onRowClick(row) : undefined}
            />
          );
        })
      )}
    </div>
  );

  const tableBody = (
    <div
      data-slot="crm-table-scroll-area"
      className="relative flex-1 overflow-auto"
    >
      <table className="cf-dt-table">
        <thead className="sticky top-0 z-20">
          <tr>
            {columns.map((col, idx) => {
              const isPinnedLeft = col.pinned === 'left';
              const isPinnedRight = col.pinned === 'right';
              return (
                <th
                  key={col.key}
                  style={getPinStyle(col, idx)}
                  className={cn(
                    col.align === 'right' && 'text-right',
                    col.align === 'center' && 'text-center',
                    isPinnedLeft && 'z-30 shadow-[1px_0_0_0_var(--border)]',
                    isPinnedRight && 'z-30 shadow-[-1px_0_0_0_var(--border)]',
                  )}
                >
                  <div
                    className={cn(
                      'flex items-center gap-1.5',
                      col.align === 'right' && 'justify-end',
                      col.align === 'center' && 'justify-center',
                    )}
                  >
                    {col.title}
                  </div>
                  {col.resizable !== false ? (
                    <div
                      role="separator"
                      aria-orientation="vertical"
                      onMouseDown={(event) => startResize(col.key, col.minWidth ?? 72, event)}
                      className="absolute inset-y-2 right-0 w-1 cursor-col-resize rounded-full transition-colors hover:bg-black/15 dark:hover:bg-white/20"
                    />
                  ) : null}
                </th>
              );
            })}
          </tr>
        </thead>

        <tbody>
          {loading ? (
            Array.from({ length: skeletonRows }).map((_, rIdx) => (
              <tr key={`sk-${rIdx}`}>
                {columns.map((col) => (
                  <td key={col.key}>
                    <Skeleton className="h-3.5 w-[68%]" />
                  </td>
                ))}
              </tr>
            ))
          ) : safeData.length === 0 ? (
            <tr className="hover:bg-transparent!">
              <td colSpan={columns.length} className="p-0!">
                {emptyState ?? (
                  <div className="py-12 text-center text-xs text-muted-foreground">
                    暂无符合条件的数据
                  </div>
                )}
              </td>
            </tr>
          ) : (
            safeData.map((row, rowIdx) => {
              const key = rowKey(row);
              const selected =
                selectedRowKey !== undefined && selectedRowKey !== null && selectedRowKey === key;
              return (
                <tr
                  key={key}
                  data-state={selected ? 'selected' : undefined}
                  onClick={onRowClick ? () => onRowClick(row) : undefined}
                  className={cn('group', onRowClick && 'cursor-pointer')}
                >
                  {columns.map((col, colIdx) => {
                    const isPinnedLeft = col.pinned === 'left';
                    const isPinnedRight = col.pinned === 'right';
                    const cellId = `${key}:${col.key}`;
                    const cellFocused = !onRowClick && focusedCell === cellId && col.key !== 'actions';
                    return (
                      <td
                        key={col.key}
                        style={getPinStyle(col, colIdx)}
                        onClick={() => {
                          if (!onRowClick && col.key !== 'actions') setFocusedCell(cellId);
                        }}
                        className={cn(
                          'relative',
                          col.align === 'right' && 'text-right',
                          col.align === 'center' && 'text-center',
                          cellFocused &&
                            'after:pointer-events-none after:absolute after:inset-0 after:border-[1.5px] after:border-[var(--aui-primary)] after:rounded-[2px]',
                          isPinnedLeft &&
                            cn(
                              'z-10 shadow-[1px_0_0_0_var(--border)]',
                              selected
                                ? 'bg-[#F5F8FF] dark:bg-[#192238]'
                                : 'bg-card group-hover:bg-[#FAFAFA] dark:group-hover:bg-[#202023]',
                            ),
                          isPinnedRight &&
                            cn(
                              'z-10 shadow-[-1px_0_0_0_var(--border)]',
                              selected
                                ? 'bg-[#F5F8FF] dark:bg-[#192238]'
                                : 'bg-card group-hover:bg-[#FAFAFA] dark:group-hover:bg-[#202023]',
                            ),
                        )}
                      >
                        {col.render(row, rowIdx)}
                      </td>
                    );
                  })}
                </tr>
              );
            })
          )}
        </tbody>
      </table>
    </div>
  );

  if (isBare) {
    return (
      <div
        data-slot="crm-table"
        className={cn('relative flex min-h-0 flex-1 flex-col overflow-hidden bg-card', className)}
      >
        {useMobileCards ? mobileCardsBody : tableBody}
        {footer}
      </div>
    );
  }

  return (
    <div
      data-slot="crm-table"
      className={cn('cf-dt-tray relative flex min-h-0 flex-1 flex-col', className)}
    >
      {trayTitle || trayTools ? (
        <div className="flex min-h-[38px] flex-wrap items-center justify-between gap-2 px-3 pb-1.5 pt-1">
          <div className="min-w-0 truncate text-[13.5px] font-medium tracking-[-0.01em] text-foreground">
            {trayTitle}
          </div>
          {trayTools ? <div className="flex shrink-0 flex-wrap items-center gap-1.5">{trayTools}</div> : null}
        </div>
      ) : null}

      {useMobileCards ? (
        mobileCardsBody
      ) : (
        <div className="cf-dt-card flex min-h-0 flex-1 flex-col overflow-hidden">
          {tableBody}
        </div>
      )}

      {footer ? <div className="pt-1">{footer}</div> : null}
    </div>
  );
}
