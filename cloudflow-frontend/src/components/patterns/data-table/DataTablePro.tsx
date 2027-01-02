import * as React from 'react';
import { IconInbox } from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { Pagination } from '@/components/ui/pagination';
import { Skeleton } from '@/components/ui/skeleton';
import { Checkbox } from '@/components/ui/checkbox';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { MobileListCard, type MobileListCardField } from '@/components/mobile';

export interface DataTableColumn<T> {
  key: string;
  title: React.ReactNode;
  width?: number | string;
  align?: 'left' | 'center' | 'right';
  className?: string;
  render: (row: T, index: number) => React.ReactNode;
}

export interface DataTableProProps<T> {
  columns: DataTableColumn<T>[];
  data: T[];
  rowKey: (row: T, index: number) => string | number;
  loading?: boolean;
  emptyTitle?: string;
  emptyDescription?: string;
  pageNum?: number;
  pageSize?: number;
  total?: number;
  onPageChange?: (pageNum: number) => void;
  onPageSizeChange?: (pageSize: number) => void;
  selectedKeys?: Array<string | number>;
  onSelectedKeysChange?: (keys: Array<string | number>) => void;
  onRowClick?: (row: T) => void;
  activeRowKey?: string | number | null;
  className?: string;
  tableContainerClassName?: string;
  skeletonRows?: number;
  mobileMode?: 'card' | 'scroll';
  mobileCardRender?: (row: T, index: number) => React.ReactNode;
}

export function DataTablePro<T>({
  columns,
  data,
  rowKey,
  loading = false,
  emptyTitle = '暂无数据',
  emptyDescription = '尝试调整筛选条件或新建记录',
  pageNum,
  pageSize,
  total,
  onPageChange,
  onPageSizeChange,
  selectedKeys,
  onSelectedKeysChange,
  onRowClick,
  activeRowKey,
  className,
  tableContainerClassName,
  skeletonRows = 6,
  mobileMode = 'card',
  mobileCardRender,
}: DataTableProProps<T>) {
  const breakpoint = useBreakpoint();
  const useMobileCards = breakpoint === 'mobile' && mobileMode === 'card';
  const safeData: T[] = React.useMemo(
    () => (Array.isArray(data) ? data : ((data as { items?: T[] } | null | undefined)?.items ?? [])),
    [data],
  );
  const selectable = Boolean(selectedKeys && onSelectedKeysChange);
  const allRowKeys = React.useMemo(
    () => safeData.map((item, index) => rowKey(item, index)),
    [safeData, rowKey],
  );
  const selectedSet = React.useMemo(
    () => new Set(selectedKeys ?? []),
    [selectedKeys],
  );
  const allChecked =
    selectable && allRowKeys.length > 0 && allRowKeys.every((key) => selectedSet.has(key));

  const toggleAll = (checked: boolean) => {
    if (!onSelectedKeysChange) return;
    if (checked) {
      onSelectedKeysChange(allRowKeys);
    } else {
      onSelectedKeysChange([]);
    }
  };

  const toggleOne = (key: string | number, checked: boolean) => {
    if (!onSelectedKeysChange) return;
    if (checked) {
      onSelectedKeysChange(Array.from(new Set([...(selectedKeys ?? []), key])));
    } else {
      onSelectedKeysChange((selectedKeys ?? []).filter((item) => item !== key));
    }
  };

  const alignClass = (align?: 'left' | 'center' | 'right') => {
    if (align === 'center') return 'text-center';
    if (align === 'right') return 'text-right';
    return 'text-left';
  };

  return (
    <div
      data-slot="data-table-pro"
      className={cn('cf-dt-tray flex min-h-0 flex-col', className)}
    >
      {useMobileCards ? (
        <div className="space-y-2.5 px-1 py-1">
          {selectable && safeData.length > 0 ? (
            <div className="flex items-center justify-between rounded-[10px] border border-border bg-card px-3 py-2 text-xs">
              <label className="flex min-h-8 cursor-pointer items-center gap-2 text-foreground">
                <Checkbox
                  checked={allChecked}
                  onCheckedChange={(value) => toggleAll(Boolean(value))}
                  aria-label="全选当前页"
                />
                <span>全选当前页（已选 {selectedKeys?.length ?? 0} 项）</span>
              </label>
            </div>
          ) : null}

          {loading ? (
            Array.from({ length: Math.min(skeletonRows, 4) }).map((_, rIndex) => (
              <div key={`m-skeleton-${rIndex}`} className="rounded-[12px] border border-border bg-card p-3.5 space-y-2">
                <Skeleton className="h-4 w-2/3" />
                <div className="grid grid-cols-2 gap-2 pt-2">
                  <Skeleton className="h-3.5 w-full" />
                  <Skeleton className="h-3.5 w-full" />
                </div>
              </div>
            ))
          ) : safeData.length === 0 ? (
            <div className="rounded-[12px] border border-border bg-card py-4">
              <Empty>
                <EmptyIcon>
                  <IconInbox className="size-5" stroke={1.75} />
                </EmptyIcon>
                <EmptyTitle>{emptyTitle}</EmptyTitle>
                <EmptyDescription>{emptyDescription}</EmptyDescription>
              </Empty>
            </div>
          ) : (
            safeData.map((row, index) => {
              const key = rowKey(row, index);
              if (mobileCardRender) {
                return <React.Fragment key={key}>{mobileCardRender(row, index)}</React.Fragment>;
              }
              const isSelected = selectedSet.has(key);
              const isActive = activeRowKey !== undefined && activeRowKey !== null && activeRowKey === key;
              const actionCol = columns.find((col) => /action|op/i.test(col.key) || col.title === '操作');
              const dataCols = columns.filter((col) => col !== actionCol);
              const primaryCol = dataCols[0];
              const badgeCol = dataCols.find((col) => /status|state|stage|priority|level/i.test(col.key));
              const detailCols = dataCols
                .filter((col) => col !== primaryCol && col !== badgeCol)
                .slice(0, 4);
              const fields: MobileListCardField[] = detailCols.map((col) => ({
                key: col.key,
                label: col.title,
                value: col.render(row, index),
              }));

              return (
                <MobileListCard
                  key={key}
                  title={primaryCol ? primaryCol.render(row, index) : `#${key}`}
                  badge={badgeCol ? badgeCol.render(row, index) : undefined}
                  fields={fields}
                  actions={actionCol ? actionCol.render(row, index) : undefined}
                  selectable={selectable}
                  selected={isSelected}
                  onSelectedChange={(val) => toggleOne(key, val)}
                  active={isActive}
                  onClick={onRowClick ? () => onRowClick(row) : undefined}
                />
              );
            })
          )}
        </div>
      ) : (
      <div className={cn('cf-dt-card min-h-0 overflow-auto', tableContainerClassName)}>
        <table className="cf-dt-table">
          <thead className="sticky top-0 z-20">
            <tr>
              {selectable ? (
                <th className="w-10 text-center">
                  <div className="flex items-center justify-center">
                    <Checkbox
                      checked={allChecked}
                      onCheckedChange={(value) => toggleAll(Boolean(value))}
                      aria-label="全选当前页"
                    />
                  </div>
                </th>
              ) : null}
              {columns.map((col) => (
                <th
                  key={col.key}
                  style={col.width ? { width: col.width } : undefined}
                  className={cn(alignClass(col.align), col.className)}
                >
                  {col.title}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {loading ? (
              Array.from({ length: skeletonRows }).map((_, rIndex) => (
                <tr key={`skeleton-${rIndex}`}>
                  {selectable ? (
                    <td className="w-10 text-center">
                      <Skeleton className="mx-auto size-4" />
                    </td>
                  ) : null}
                  {columns.map((col) => (
                    <td key={col.key}>
                      <Skeleton className="h-3.5 w-full max-w-[180px]" />
                    </td>
                  ))}
                </tr>
              ))
            ) : safeData.length === 0 ? (
              <tr className="hover:bg-transparent!">
                <td colSpan={columns.length + (selectable ? 1 : 0)} className="p-0!">
                  <Empty>
                    <EmptyIcon>
                      <IconInbox className="size-5" stroke={1.75} />
                    </EmptyIcon>
                    <EmptyTitle>{emptyTitle}</EmptyTitle>
                    <EmptyDescription>{emptyDescription}</EmptyDescription>
                  </Empty>
                </td>
              </tr>
            ) : (
              safeData.map((row, index) => {
                const key = rowKey(row, index);
                const isSelected = selectedSet.has(key);
                const isActive = activeRowKey !== undefined && activeRowKey !== null && activeRowKey === key;
                return (
                  <tr
                    key={key}
                    data-state={isSelected || isActive ? 'selected' : undefined}
                    onClick={onRowClick ? () => onRowClick(row) : undefined}
                    className={cn(onRowClick && 'cursor-pointer')}
                  >
                    {selectable ? (
                      <td
                        className="w-10 text-center"
                        onClick={(event) => event.stopPropagation()}
                      >
                        <div className="flex items-center justify-center">
                          <Checkbox
                            checked={isSelected}
                            onCheckedChange={(value) => toggleOne(key, Boolean(value))}
                            aria-label={`选择第 ${index + 1} 行`}
                          />
                        </div>
                      </td>
                    ) : null}
                    {columns.map((col) => (
                      <td
                        key={col.key}
                        className={cn(alignClass(col.align), col.className)}
                      >
                        {col.render(row, index)}
                      </td>
                    ))}
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
      )}

      {typeof total === 'number' && typeof pageNum === 'number' && typeof pageSize === 'number' && onPageChange ? (
        <Pagination
          pageNum={pageNum}
          pageSize={pageSize}
          total={total}
          onPageChange={onPageChange}
          onPageSizeChange={onPageSizeChange}
          className="border-t-0 bg-transparent px-2.5 pt-2 pb-1"
        />
      ) : null}
    </div>
  );
}
