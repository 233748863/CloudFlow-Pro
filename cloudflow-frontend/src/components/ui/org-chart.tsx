import * as React from 'react';
import { IconBuilding, IconEdit, IconPlus, IconUsers } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

/* 1:1 移植 affectui Agent Org Chart：
 * 自顶向下组织汇报关系动态层级图；悬停任意节点高亮完整上级汇报链、柔和退隐其余分支，支持一键筛选/新增子部门/编辑。
 */

export interface OrgChartNode {
  id: string;
  parentId?: string | null;
  name: string;
  subtitle?: string;
  badgeText?: string;
  status?: 'active' | 'inactive';
  payload?: unknown;
}

export interface OrgChartProps {
  title?: string;
  nodes: OrgChartNode[];
  selectedId?: string | null;
  onSelect?: (node: OrgChartNode) => void;
  onAddChild?: (node: OrgChartNode) => void;
  onEdit?: (node: OrgChartNode) => void;
  className?: string;
}

export function OrgChart({
  title = '组织架构层级图',
  nodes,
  selectedId,
  onSelect,
  onAddChild,
  onEdit,
  className,
}: OrgChartProps) {
  const [hoverId, setHoverId] = React.useState<string | null>(null);

  const { roots, childrenMap, parentMap } = React.useMemo(() => {
    const idSet = new Set(nodes.map((n) => n.id));
    const cMap = new Map<string, OrgChartNode[]>();
    const pMap = new Map<string, string>();
    const rootList: OrgChartNode[] = [];

    for (const n of nodes) {
      if (n.parentId && idSet.has(n.parentId) && n.parentId !== n.id) {
        pMap.set(n.id, n.parentId);
        const list = cMap.get(n.parentId) ?? [];
        list.push(n);
        cMap.set(n.parentId, list);
      } else {
        rootList.push(n);
      }
    }
    return { roots: rootList, childrenMap: cMap, parentMap: pMap };
  }, [nodes]);

  const highlightedChain = React.useMemo(() => {
    if (!hoverId) return null;
    const set = new Set<string>();
    let cur: string | undefined = hoverId;
    while (cur && !set.has(cur)) {
      set.add(cur);
      cur = parentMap.get(cur);
    }
    return set;
  }, [hoverId, parentMap]);

  const renderBranch = (node: OrgChartNode, depth: number): React.ReactNode => {
    const kids = childrenMap.get(node.id) ?? [];
    const active = selectedId === node.id;
    const dimmed = highlightedChain !== null && !highlightedChain.has(node.id);
    const inChain = highlightedChain !== null && highlightedChain.has(node.id);

    return (
      <div key={node.id} className="flex flex-col items-center">
        <div
          onMouseEnter={() => setHoverId(node.id)}
          onMouseLeave={() => setHoverId(null)}
          onClick={() => onSelect?.(node)}
          className={cn(
            'group relative w-[212px] cursor-pointer rounded-[14px] bg-[var(--aui-surface)] p-3 text-left transition-all duration-200',
            active
              ? 'shadow-[0_0_0_1.5px_var(--aui-primary),0_8px_20px_-10px_rgba(0,0,0,0.16)]'
              : inChain
                ? 'shadow-[0_0_0_1.5px_var(--aui-blue),0_6px_16px_-10px_rgba(0,0,0,0.14)]'
                : 'shadow-[var(--aui-shadow-card)] hover:shadow-[0_0_0_1px_var(--aui-border-strong),0_6px_14px_-8px_rgba(0,0,0,0.12)]',
            dimmed && 'opacity-40',
          )}
        >
          <div className="flex items-start justify-between gap-2">
            <div className="flex min-w-0 items-center gap-2">
              <span className="grid size-7 shrink-0 place-items-center rounded-[8px] bg-[var(--aui-subtle)] text-[var(--aui-ink)]">
                {depth === 0 ? <IconBuilding className="size-3.5" stroke={1.8} /> : <IconUsers className="size-3.5" stroke={1.8} />}
              </span>
              <div className="min-w-0">
                <div className="truncate text-[13px] font-semibold text-[var(--aui-ink)]">
                  {node.name}
                </div>
                {node.subtitle ? (
                  <div className="truncate text-[11px] text-[var(--aui-muted)]">{node.subtitle}</div>
                ) : null}
              </div>
            </div>
            {node.badgeText ? (
              <span className="shrink-0 rounded-full bg-[var(--aui-subtle)] px-2 py-0.5 text-[10.5px] font-medium text-[var(--aui-muted)] tabular-nums">
                {node.badgeText}
              </span>
            ) : null}
          </div>

          {onAddChild || onEdit ? (
            <div className="mt-2.5 flex items-center justify-end gap-1 border-t border-[var(--aui-border)] pt-2">
              {onAddChild ? (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onAddChild(node);
                  }}
                  className="inline-flex h-6 cursor-pointer items-center gap-0.5 rounded-[6px] px-2 text-[11px] font-medium text-[var(--aui-muted)] hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                >
                  <IconPlus className="size-3" stroke={1.9} />
                  <span>子部门</span>
                </button>
              ) : null}
              {onEdit ? (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onEdit(node);
                  }}
                  className="inline-flex h-6 cursor-pointer items-center gap-0.5 rounded-[6px] px-2 text-[11px] font-medium text-[var(--aui-muted)] hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
                >
                  <IconEdit className="size-3" stroke={1.8} />
                  <span>编辑</span>
                </button>
              ) : null}
            </div>
          ) : null}
        </div>

        {kids.length > 0 && depth < 4 ? (
          <div className="flex flex-col items-center">
            <span className="h-5 w-[1.5px] bg-[var(--aui-border-strong)]" />
            <div className="relative flex flex-wrap justify-center gap-4 pt-4">
              {kids.length > 1 ? (
                <span
                  aria-hidden="true"
                  className="pointer-events-none absolute top-0 right-[106px] left-[106px] h-[1.5px] bg-[var(--aui-border-strong)]"
                />
              ) : null}
              {kids.map((child) => (
                <div key={child.id} className="relative flex flex-col items-center">
                  <span className="absolute -top-4 h-4 w-[1.5px] bg-[var(--aui-border-strong)]" />
                  {renderBranch(child, depth + 1)}
                </div>
              ))}
            </div>
          </div>
        ) : null}
      </div>
    );
  };

  return (
    <section
      data-slot="org-chart"
      aria-label={title}
      className={cn('ui-oc', className)}
    >
      <div className="mb-2 flex items-center justify-between px-2.5 pt-1">
        <span className="text-[13.5px] font-semibold text-[var(--aui-ink)]">{title}</span>
        <span className="text-[11.5px] text-[var(--aui-muted)] tabular-nums">
          共 {nodes.length} 个组织节点 · 悬停高亮汇报链路，点击按部门筛选成员
        </span>
      </div>

      <div className="overflow-x-auto rounded-[14px] bg-[var(--aui-surface)] px-6 py-6 shadow-[var(--aui-shadow-card)]">
        {roots.length === 0 ? (
          <div className="py-10 text-center text-[13px] text-[var(--aui-muted)]">暂无组织架构数据</div>
        ) : (
          <div className="flex min-w-max justify-center gap-8">
            {roots.map((r) => renderBranch(r, 0))}
          </div>
        )}
      </div>
    </section>
  );
}
