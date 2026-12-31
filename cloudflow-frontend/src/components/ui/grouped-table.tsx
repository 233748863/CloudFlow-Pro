import * as React from 'react';
import { IconChevronDown, IconChevronRight } from '@tabler/icons-react';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Badge } from '@/components/ui/badge';
import { Empty, EmptyDescription, EmptyTitle } from '@/components/ui/empty';
import { cn } from '@/lib/utils';

export interface GroupedTableColumn<T> {
  key: string;
  title: React.ReactNode;
  width?: number | string;
  align?: 'left' | 'center' | 'right';
  render: (row: T, index: number) => React.ReactNode;
}

export interface GroupedTableGroup<T> {
  key: string;
  label: string;
  badge?: string | number;
  tone?: 'default' | 'warning' | 'danger' | 'success' | 'info';
  items: T[];
}

export interface GroupedTableProps<T> {
  columns: GroupedTableColumn<T>[];
  groups: GroupedTableGroup<T>[];
  rowKey: (row: T) => string;
  onRowClick?: (row: T) => void;
  emptyTitle?: string;
  emptyDescription?: string;
  className?: string;
}

const TONE_CLASS: Record<NonNullable<GroupedTableGroup<unknown>['tone']>, string> = {
  default: 'bg-muted text-muted-foreground',
  info: 'bg-blue-500/10 text-blue-600 dark:text-blue-400',
  success: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400',
  warning: 'bg-amber-500/10 text-amber-700 dark:text-amber-400',
  danger: 'bg-red-500/10 text-red-600 dark:text-red-400',
};

export function GroupedTable<T>({
  columns,
  groups,
  rowKey,
  onRowClick,
  emptyTitle = '暂无记录',
  emptyDescription = '当前分组下没有符合筛选条件的数据',
  className,
}: GroupedTableProps<T>) {
  const [collapsed, setCollapsed] = React.useState<Record<string, boolean>>({});

  const totalItems = groups.reduce((acc, g) => acc + g.items.length, 0);

  if (totalItems === 0) {
    return (
      <div className={cn('rounded-[12px] border border-border bg-card py-12', className)}>
        <Empty>
          <EmptyTitle>{emptyTitle}</EmptyTitle>
          <EmptyDescription>{emptyDescription}</EmptyDescription>
        </Empty>
      </div>
    );
  }

  return (
    <div className={cn('overflow-hidden rounded-[12px] border border-border bg-card', className)}>
      <Table>
        <TableHeader>
          <TableRow className="bg-muted/40 hover:bg-muted/40">
            {columns.map((col) => (
              <TableHead
                key={col.key}
                style={col.width ? { width: col.width } : undefined}
                className={cn(
                  'h-10 text-xs font-medium text-muted-foreground',
                  col.align === 'right' && 'text-right',
                  col.align === 'center' && 'text-center',
                )}
              >
                {col.title}
              </TableHead>
            ))}
          </TableRow>
        </TableHeader>
        <TableBody>
          {groups.map((group) => {
            if (group.items.length === 0) return null;
            const isCollapsed = Boolean(collapsed[group.key]);
            return (
              <React.Fragment key={group.key}>
                <TableRow
                  onClick={() => setCollapsed((prev) => ({ ...prev, [group.key]: !prev[group.key] }))}
                  className="cursor-pointer bg-muted/25 hover:bg-muted/50"
                >
                  <TableCell colSpan={columns.length} className="py-2">
                    <div className="flex items-center gap-2 text-xs font-semibold text-foreground">
                      {isCollapsed ? (
                        <IconChevronRight className="size-3.5 text-muted-foreground" />
                      ) : (
                        <IconChevronDown className="size-3.5 text-muted-foreground" />
                      )}
                      <span>{group.label}</span>
                      <Badge tone="neutral"
                        className={cn('h-5 px-1.5 text-[11px]', TONE_CLASS[group.tone ?? 'default'])}
                      >
                        {group.badge ?? group.items.length}
                      </Badge>
                    </div>
                  </TableCell>
                </TableRow>
                {!isCollapsed
                  ? group.items.map((item, idx) => (
                      <TableRow
                        key={rowKey(item)}
                        onClick={() => onRowClick?.(item)}
                        className={cn(onRowClick && 'cursor-pointer hover:bg-muted/35')}
                      >
                        {columns.map((col) => (
                          <TableCell
                            key={col.key}
                            className={cn(
                              'py-2.5 text-[13px]',
                              col.align === 'right' && 'text-right',
                              col.align === 'center' && 'text-center',
                            )}
                          >
                            {col.render(item, idx)}
                          </TableCell>
                        ))}
                      </TableRow>
                    ))
                  : null}
              </React.Fragment>
            );
          })}
        </TableBody>
      </Table>
    </div>
  );
}
