import * as React from 'react';
import { IconChevronDown, IconChevronRight, IconFolder, IconFolderOpen } from '@tabler/icons-react';
import { ContextMenu, type ContextMenuItemDef } from '@/components/ui/context-menu';
import { cn } from '@/lib/utils';

export interface TreeViewNode {
  id: string;
  label: string;
  count?: number;
  icon?: React.ReactNode;
  badge?: React.ReactNode;
  children?: TreeViewNode[];
}

export interface TreeViewCleanProps {
  nodes: TreeViewNode[];
  selectedId?: string | null;
  onSelect: (node: TreeViewNode) => void;
  getContextMenu?: (node: TreeViewNode) => ContextMenuItemDef[];
  renderActions?: (node: TreeViewNode) => React.ReactNode;
  defaultExpandedIds?: string[];
  className?: string;
}

export function TreeViewClean({
  nodes,
  selectedId,
  onSelect,
  getContextMenu,
  renderActions,
  defaultExpandedIds,
  className,
}: TreeViewCleanProps) {
  const [expanded, setExpanded] = React.useState<Set<string>>(() => {
    const initial = new Set<string>(defaultExpandedIds ?? []);
    if (!defaultExpandedIds) {
      nodes.forEach((n) => initial.add(n.id));
    }
    return initial;
  });

  const toggleExpand = (id: string) => {
    setExpanded((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const renderNode = (node: TreeViewNode, depth: number): React.ReactNode => {
    const hasChildren = Boolean(node.children && node.children.length > 0);
    const isExpanded = expanded.has(node.id);
    const isSelected = selectedId === node.id;
    const menuItems = getContextMenu ? getContextMenu(node) : [];

    const row = (
      <div
        style={{ paddingLeft: `${depth * 14 + 8}px` }}
        className={cn(
          'group flex items-center justify-between gap-1 rounded-[8px] py-1.5 pr-2 text-[13px] transition-colors',
          isSelected
            ? 'bg-primary/10 font-medium text-primary'
            : 'text-foreground/85 hover:bg-muted/60 hover:text-foreground',
        )}
      >
        <div className="flex min-w-0 flex-1 items-center gap-1.5">
          <button
            type="button"
            tabIndex={-1}
            onClick={(e) => {
              e.stopPropagation();
              if (hasChildren) toggleExpand(node.id);
            }}
            className={cn(
              'flex size-4 shrink-0 items-center justify-center rounded text-muted-foreground hover:bg-foreground/10',
              !hasChildren && 'invisible',
            )}
          >
            {isExpanded ? <IconChevronDown className="size-3.5" /> : <IconChevronRight className="size-3.5" />}
          </button>
          <button
            type="button"
            onClick={() => onSelect(node)}
            className="flex min-w-0 flex-1 items-center gap-1.5 text-left"
          >
            <span className="shrink-0 opacity-75">
              {node.icon ??
                (isExpanded && hasChildren ? (
                  <IconFolderOpen className="size-3.5" stroke={1.75} />
                ) : (
                  <IconFolder className="size-3.5" stroke={1.75} />
                ))}
            </span>
            <span className="truncate">{node.label}</span>
          </button>
        </div>

        <div className="flex shrink-0 items-center gap-1">
          {node.badge}
          {node.count !== undefined ? (
            <span className="font-mono text-[11px] text-muted-foreground">{node.count}</span>
          ) : null}
          {renderActions ? (
            <div className="flex items-center opacity-0 transition-opacity group-hover:opacity-100">
              {renderActions(node)}
            </div>
          ) : null}
        </div>
      </div>
    );

    return (
      <div key={node.id}>
        {menuItems.length > 0 ? <ContextMenu items={menuItems}>{row}</ContextMenu> : row}
        {hasChildren && isExpanded ? (
          <div className="mt-0.5 space-y-0.5">{node.children?.map((child) => renderNode(child, depth + 1))}</div>
        ) : null}
      </div>
    );
  };

  return <div className={cn('space-y-0.5', className)}>{nodes.map((n) => renderNode(n, 0))}</div>;
}
