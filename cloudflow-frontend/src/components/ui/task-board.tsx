import * as React from 'react';
import {
  IconCheck,
  IconFilter,
  IconLayoutList,
  IconPlus,
  IconSearch,
  IconX,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';

/* 1:1 移植 affectui Task Board：
 * 支持拖拽换列、列内快速新建、搜索与标签过滤、紧凑视图切换，以及右侧滑出详情面板（免拖拽状态/优先级单选切换）。
 */

export interface TaskBoardStatus {
  id: string;
  label: string;
  dotColor?: string;
}

export interface TaskBoardLabel {
  id: string;
  label: string;
  color: string;
}

export interface TaskBoardCard {
  id: string;
  key?: string;
  title: string;
  status: string;
  priority?: 'URGENT' | 'HIGH' | 'MEDIUM' | 'LOW';
  labels?: string[];
  assignee?: string;
  metaText?: string;
  subText?: string;
  progress?: number;
  payload?: unknown;
}

export interface TaskBoardProps {
  path?: string[];
  statuses: TaskBoardStatus[];
  labels?: TaskBoardLabel[];
  tasks: TaskBoardCard[];
  onMoveStatus?: (task: TaskBoardCard, nextStatus: string) => void;
  onQuickAdd?: (statusId: string, title: string) => void;
  onCardAction?: (task: TaskBoardCard, action: 'edit' | 'delete' | 'primary') => void;
  primaryActionLabel?: string;
  emptyColumnText?: string;
  className?: string;
}

const PRIORITY_STYLE: Record<string, { label: string; color: string }> = {
  URGENT: { label: '紧急', color: 'var(--aui-danger)' },
  HIGH: { label: '高优', color: 'var(--aui-orange)' },
  MEDIUM: { label: '普通', color: 'var(--aui-blue)' },
  LOW: { label: '低优', color: 'var(--aui-muted)' },
};

export function TaskBoard({
  path = ['任务看板'],
  statuses,
  labels = [],
  tasks,
  onMoveStatus,
  onQuickAdd,
  onCardAction,
  primaryActionLabel = '查看详情',
  emptyColumnText = '暂无条目，可拖拽至此或点击 + 新建',
  className,
}: TaskBoardProps) {
  const [search, setSearch] = React.useState('');
  const [selectedLabel, setSelectedLabel] = React.useState<string>('ALL');
  const [compact, setCompact] = React.useState(false);
  const [draggingId, setDraggingId] = React.useState<string | null>(null);
  const [dragOverCol, setDragOverCol] = React.useState<string | null>(null);
  const [addingCol, setAddingCol] = React.useState<string | null>(null);
  const [draftTitle, setDraftTitle] = React.useState('');
  const [activeTaskId, setActiveTaskId] = React.useState<string | null>(null);

  const labelMap = React.useMemo(() => new Map(labels.map((l) => [l.id, l])), [labels]);

  const filteredTasks = React.useMemo(() => {
    const kw = search.trim().toLowerCase();
    return tasks.filter((t) => {
      if (selectedLabel !== 'ALL' && !(t.labels ?? []).includes(selectedLabel)) return false;
      if (!kw) return true;
      return (
        t.title.toLowerCase().includes(kw) ||
        (t.key || '').toLowerCase().includes(kw) ||
        (t.assignee || '').toLowerCase().includes(kw) ||
        (t.subText || '').toLowerCase().includes(kw)
      );
    });
  }, [tasks, search, selectedLabel]);

  const activeTask = React.useMemo(
    () => tasks.find((t) => t.id === activeTaskId) ?? null,
    [tasks, activeTaskId],
  );

  const submitQuickAdd = (statusId: string) => {
    const text = draftTitle.trim();
    if (!text) return;
    onQuickAdd?.(statusId, text);
    setDraftTitle('');
    setAddingCol(null);
  };

  return (
    <section
      data-slot="task-board"
      aria-label={path.join(' / ')}
      className={cn('ui-tb', className)}
    >
      {/* 顶部工具条 */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-2 pt-1 pb-0.5">
        <div className="flex min-w-0 items-center gap-1.5 text-[13px]">
          {path.map((seg, idx) => (
            <React.Fragment key={`${seg}-${idx}`}>
              {idx > 0 ? <span className="text-[var(--aui-placeholder)]">/</span> : null}
              <span
                className={cn(
                  'truncate',
                  idx === path.length - 1
                    ? 'font-semibold text-[var(--aui-ink)]'
                    : 'text-[var(--aui-muted)]',
                )}
              >
                {seg}
              </span>
            </React.Fragment>
          ))}
          <span className="ml-1 rounded-full bg-[var(--aui-surface)] px-2 py-0.5 text-[11px] font-medium text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)] tabular-nums">
            {filteredTasks.length}
          </span>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <label className="relative flex items-center">
            <IconSearch className="pointer-events-none absolute left-2.5 size-3.5 text-[var(--aui-muted)]" stroke={1.8} />
            <input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="搜索任务、编号或负责人…"
              className="h-7 w-44 rounded-[8px] bg-[var(--aui-surface)] pr-2.5 pl-8 text-[12px] text-[var(--aui-ink)] shadow-[var(--aui-shadow-card)] outline-none placeholder:text-[var(--aui-placeholder)] focus:shadow-[0_0_0_1.5px_var(--aui-focus)] sm:w-52"
            />
          </label>

          {labels.length > 0 ? (
            <div className="inline-flex items-center gap-1 rounded-[8px] bg-[var(--aui-surface)] px-1.5 py-0.5 shadow-[var(--aui-shadow-card)]">
              <IconFilter className="size-3 text-[var(--aui-muted)]" stroke={1.8} />
              <button
                type="button"
                onClick={() => setSelectedLabel('ALL')}
                className={cn(
                  'h-6 cursor-pointer rounded-[6px] px-1.5 text-[11px] font-medium',
                  selectedLabel === 'ALL'
                    ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                    : 'text-[var(--aui-muted)] hover:text-[var(--aui-ink)]',
                )}
              >
                全部
              </button>
              {labels.slice(0, 4).map((lb) => (
                <button
                  key={lb.id}
                  type="button"
                  onClick={() => setSelectedLabel(selectedLabel === lb.id ? 'ALL' : lb.id)}
                  className={cn(
                    'inline-flex h-6 cursor-pointer items-center gap-1 rounded-[6px] px-1.5 text-[11px] font-medium',
                    selectedLabel === lb.id
                      ? 'bg-[var(--aui-subtle)] text-[var(--aui-ink)]'
                      : 'text-[var(--aui-muted)] hover:text-[var(--aui-ink)]',
                  )}
                >
                  <span className="size-1.5 rounded-full" style={{ backgroundColor: lb.color }} />
                  <span>{lb.label}</span>
                </button>
              ))}
            </div>
          ) : null}

          <button
            type="button"
            aria-pressed={compact}
            onClick={() => setCompact((v) => !v)}
            className={cn(
              'inline-flex h-7 cursor-pointer items-center gap-1 rounded-[8px] px-2.5 text-[11.5px] font-medium shadow-[var(--aui-shadow-card)] transition-colors',
              compact
                ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                : 'bg-[var(--aui-surface)] text-[var(--aui-ink)] hover:bg-[var(--aui-subtle)]',
            )}
          >
            <IconLayoutList className="size-3.5" stroke={1.8} />
            <span>紧凑视图</span>
          </button>
        </div>
      </div>

      {/* 多列拖拽看板 */}
      <div className="ui-tb__cols">
        {statuses.map((col) => {
          const colTasks = filteredTasks.filter((t) => t.status === col.id);
          return (
            <div
              key={col.id}
              className="ui-tb__col"
              data-drag-over={dragOverCol === col.id ? 'true' : undefined}
              onDragOver={(e) => {
                if (!onMoveStatus) return;
                e.preventDefault();
                if (dragOverCol !== col.id) setDragOverCol(col.id);
              }}
              onDragLeave={() => {
                if (dragOverCol === col.id) setDragOverCol(null);
              }}
              onDrop={(e) => {
                e.preventDefault();
                setDragOverCol(null);
                const id = e.dataTransfer.getData('text/plain') || draggingId;
                setDraggingId(null);
                if (!id || !onMoveStatus) return;
                const hit = tasks.find((t) => t.id === id);
                if (hit && hit.status !== col.id) {
                  onMoveStatus(hit, col.id);
                }
              }}
            >
              <div className="flex items-center justify-between gap-2 px-1.5 py-0.5">
                <div className="flex min-w-0 items-center gap-2">
                  <span
                    className="size-2 shrink-0 rounded-full"
                    style={{ backgroundColor: col.dotColor || 'var(--aui-ink)' }}
                  />
                  <span className="truncate text-[12.5px] font-semibold text-[var(--aui-ink)]">
                    {col.label}
                  </span>
                  <span className="text-[11px] font-medium text-[var(--aui-muted)] tabular-nums">
                    {colTasks.length > 999 ? '999+' : colTasks.length}
                  </span>
                </div>
                {onQuickAdd ? (
                  <button
                    type="button"
                    title={`在「${col.label}」下快速新建`}
                    onClick={() => {
                      setAddingCol(addingCol === col.id ? null : col.id);
                      setDraftTitle('');
                    }}
                    className="grid size-6 cursor-pointer place-items-center rounded-[6px] text-[var(--aui-muted)] transition-colors hover:bg-[var(--aui-surface)] hover:text-[var(--aui-ink)]"
                  >
                    <IconPlus className="size-3.5" stroke={2} />
                  </button>
                ) : null}
              </div>

              {addingCol === col.id && onQuickAdd ? (
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    submitQuickAdd(col.id);
                  }}
                  className="space-y-1.5 rounded-[10px] bg-[var(--aui-surface)] p-2 shadow-[var(--aui-shadow-card)]"
                >
                  <input
                    autoFocus
                    value={draftTitle}
                    onChange={(e) => setDraftTitle(e.target.value)}
                    placeholder="输入标题后按回车创建…"
                    onKeyDown={(e) => {
                      if (e.key === 'Escape') setAddingCol(null);
                    }}
                    className="h-7 w-full rounded-[6px] bg-[var(--aui-subtle)] px-2 text-[12px] text-[var(--aui-ink)] outline-none"
                  />
                  <div className="flex justify-end gap-1">
                    <Button type="button" size="xs" variant="ghost" onClick={() => setAddingCol(null)}>
                      取消
                    </Button>
                    <Button type="submit" size="xs" disabled={!draftTitle.trim()}>
                      添加
                    </Button>
                  </div>
                </form>
              ) : null}

              <div className="flex flex-1 flex-col gap-1.5">
                {colTasks.length === 0 ? (
                  <div className="flex flex-1 items-center justify-center rounded-[10px] border border-dashed border-[var(--aui-border-strong)] px-3 py-8 text-center text-[11.5px] text-[var(--aui-muted)]">
                    {emptyColumnText}
                  </div>
                ) : (
                  colTasks.map((card) => {
                    const prio = card.priority ? PRIORITY_STYLE[card.priority] : undefined;
                    const cardLabels = (card.labels ?? [])
                      .map((id) => labelMap.get(id))
                      .filter((x): x is TaskBoardLabel => Boolean(x));
                    return (
                      <div
                        key={card.id}
                        draggable={Boolean(onMoveStatus)}
                        data-compact={compact ? 'true' : undefined}
                        data-dragging={draggingId === card.id ? 'true' : undefined}
                        className="ui-tb__card"
                        onDragStart={(e) => {
                          setDraggingId(card.id);
                          e.dataTransfer.setData('text/plain', card.id);
                        }}
                        onDragEnd={() => {
                          setDraggingId(null);
                          setDragOverCol(null);
                        }}
                        onClick={() => setActiveTaskId(card.id)}
                      >
                        <div className="flex items-center justify-between gap-2 text-[11px] text-[var(--aui-muted)]">
                          <span className="truncate font-mono">{card.key || `#${card.id.slice(-4)}`}</span>
                          {prio ? (
                            <span className="shrink-0 font-medium" style={{ color: prio.color }}>
                              {prio.label}
                            </span>
                          ) : null}
                        </div>

                        <div className="line-clamp-2 text-[13px] font-medium leading-[1.35] text-[var(--aui-ink)]">
                          {card.title}
                        </div>

                        {!compact && card.subText ? (
                          <div className="truncate text-[11.5px] text-[var(--aui-muted)]">
                            {card.subText}
                          </div>
                        ) : null}

                        {!compact && cardLabels.length > 0 ? (
                          <div className="flex flex-wrap items-center gap-1">
                            {cardLabels.slice(0, 3).map((lb) => (
                              <span
                                key={lb.id}
                                className="inline-flex items-center gap-1 rounded-full bg-[var(--aui-subtle)] px-2 py-0.5 text-[10.5px] font-medium text-[var(--aui-ink)]"
                              >
                                <span className="size-1.5 rounded-full" style={{ backgroundColor: lb.color }} />
                                {lb.label}
                              </span>
                            ))}
                          </div>
                        ) : null}

                        <div className="flex items-center justify-between gap-2 pt-0.5 text-[11px] text-[var(--aui-muted)]">
                          <span className="truncate tabular-nums">{card.metaText || ''}</span>
                          {card.assignee ? (
                            <span className="inline-flex shrink-0 items-center gap-1">
                              <Avatar size="xs">
                                <AvatarFallback seed={card.assignee}>
                                  {card.assignee.slice(0, 1)}
                                </AvatarFallback>
                              </Avatar>
                              {!compact ? <span className="max-w-[64px] truncate">{card.assignee}</span> : null}
                            </span>
                          ) : null}
                        </div>
                      </div>
                    );
                  })
                )}
              </div>
            </div>
          );
        })}
      </div>

      {/* 右侧滑出详情与无拖拽换列面板 */}
      {activeTask ? (
        <div className="fixed inset-y-3 right-3 z-40 flex w-[340px] max-w-[calc(100vw-24px)] flex-col overflow-hidden rounded-[16px] bg-[var(--aui-overlay)] shadow-[var(--aui-shadow-popover)]">
          <div className="flex items-center justify-between gap-2 border-b border-[var(--aui-border)] px-4 py-3">
            <span className="truncate font-mono text-[12px] text-[var(--aui-muted)]">
              {activeTask.key || activeTask.id}
            </span>
            <button
              type="button"
              onClick={() => setActiveTaskId(null)}
              aria-label="关闭详情面板"
              className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-[var(--aui-muted)] hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
            >
              <IconX className="size-4" stroke={1.8} />
            </button>
          </div>

          <div className="flex-1 space-y-4 overflow-y-auto p-4 text-[12.5px]">
            <div>
              <h3 className="text-[15px] font-semibold leading-snug text-[var(--aui-ink)]">
                {activeTask.title}
              </h3>
              {activeTask.subText ? (
                <p className="mt-1 text-[12.5px] text-[var(--aui-muted)]">{activeTask.subText}</p>
              ) : null}
            </div>

            {onMoveStatus ? (
              <div className="space-y-1.5">
                <div className="text-[11.5px] font-medium text-[var(--aui-muted)]">切换状态列</div>
                <div className="grid grid-cols-2 gap-1.5" role="radiogroup" aria-label="任务状态">
                  {statuses.map((st) => {
                    const checked = activeTask.status === st.id;
                    return (
                      <button
                        key={st.id}
                        type="button"
                        role="radio"
                        aria-checked={checked}
                        onClick={() => {
                          if (!checked) onMoveStatus(activeTask, st.id);
                        }}
                        className={cn(
                          'flex h-8 cursor-pointer items-center justify-between gap-1.5 rounded-[8px] px-2.5 text-[12px] font-medium transition-all',
                          checked
                            ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                            : 'bg-[var(--aui-subtle)] text-[var(--aui-ink)] hover:opacity-85',
                        )}
                      >
                        <span className="truncate">{st.label}</span>
                        {checked ? <IconCheck className="size-3.5 shrink-0" stroke={2.2} /> : null}
                      </button>
                    );
                  })}
                </div>
              </div>
            ) : null}

            <div className="grid grid-cols-2 gap-2 rounded-[10px] bg-[var(--aui-subtle)] p-3 text-[12px]">
              <div>
                <div className="text-[11px] text-[var(--aui-muted)]">负责人</div>
                <div className="mt-0.5 font-medium text-[var(--aui-ink)]">
                  {activeTask.assignee || '未指派'}
                </div>
              </div>
              <div>
                <div className="text-[11px] text-[var(--aui-muted)]">核心信息</div>
                <div className="mt-0.5 font-medium text-[var(--aui-ink)] tabular-nums">
                  {activeTask.metaText || '—'}
                </div>
              </div>
            </div>
          </div>

          {onCardAction ? (
            <div className="flex items-center justify-end gap-2 border-t border-[var(--aui-border)] px-4 py-3">
              <Button
                size="sm"
                variant="outline"
                onClick={() => {
                  onCardAction(activeTask, 'edit');
                  setActiveTaskId(null);
                }}
              >
                编辑
              </Button>
              <Button
                size="sm"
                onClick={() => {
                  onCardAction(activeTask, 'primary');
                  setActiveTaskId(null);
                }}
              >
                {primaryActionLabel}
              </Button>
            </div>
          ) : null}
        </div>
      ) : null}
    </section>
  );
}
