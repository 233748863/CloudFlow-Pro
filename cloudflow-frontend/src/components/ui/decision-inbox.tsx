import * as React from 'react';
import { IconAlertTriangle, IconChevronRight, IconCircleCheckFilled } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

/*
 * 源自 ui-vault affectui/decision-inbox：
 * 交互式快速决策箱——每条待决策项提供主/次一键动作，操作后展示绿色确认并平滑折叠收起，同时自动展开下一条。
 * 兼容工作台待办模式（items / onPrimaryAction / onSecondaryAction）与通用决策模式（decisions / onDecide）。
 */

export interface QuickDecisionItem {
  id: string;
  title: string;
  detail?: string;
  meta?: string;
  urgent?: boolean;
  badge?: string;
  primaryLabel?: string;
  secondaryLabel?: string;
  collapsed?: boolean;
}

export interface DecisionInboxItem {
  id: string;
  title: string;
  detail?: string;
  meta?: string;
  urgent?: boolean;
  badge?: string;
  primary: string;
  secondary: string;
  collapsed?: boolean;
}

export interface DecisionInboxProps {
  title?: string;
  emptyText?: string;
  /** 通用决策队列 */
  decisions?: DecisionInboxItem[];
  onDecide?: (decision: DecisionInboxItem, answer: 'primary' | 'secondary') => void | Promise<void>;
  /** 工作台待办审批兼容属性 */
  items?: QuickDecisionItem[];
  pendingTotal?: number;
  busyId?: string | null;
  onPrimaryAction?: (item: QuickDecisionItem) => void;
  onSecondaryAction?: (item: QuickDecisionItem) => void;
  onOpenAll?: () => void;
  className?: string;
}

interface RowState {
  open: boolean;
  answered?: string;
  gone?: boolean;
}

export function DecisionInbox({
  title,
  emptyText = '当前队列已全部处理完成',
  decisions,
  onDecide,
  items,
  pendingTotal,
  busyId,
  onPrimaryAction,
  onSecondaryAction,
  onOpenAll,
  className,
}: DecisionInboxProps) {
  const normalized = React.useMemo<DecisionInboxItem[]>(() => {
    if (decisions && decisions.length >= 0) return decisions;
    return (items ?? []).map((it, idx) => ({
      id: it.id,
      title: it.title,
      detail: it.detail,
      meta: it.meta,
      urgent: it.urgent,
      badge: it.badge ?? (it.urgent ? '紧急' : undefined),
      primary: it.primaryLabel ?? '同意',
      secondary: it.secondaryLabel ?? '查看详情',
      collapsed: it.collapsed ?? idx > 1,
    }));
  }, [decisions, items]);

  const [state, setState] = React.useState<Record<string, RowState>>(() =>
    Object.fromEntries(normalized.map((d, idx) => [d.id, { open: d.collapsed !== undefined ? !d.collapsed : idx === 0 }])),
  );

  React.useEffect(() => {
    setState((prev) => {
      let changed = false;
      const next = { ...prev };
      normalized.forEach((d, idx) => {
        if (!next[d.id]) {
          next[d.id] = { open: d.collapsed !== undefined ? !d.collapsed : idx === 0 };
          changed = true;
        }
      });
      return changed ? next : prev;
    });
  }, [normalized]);

  const patch = (id: string, next: Partial<RowState>) =>
    setState((prev) => ({ ...prev, [id]: { open: true, ...prev[id], ...next } }));

  const localOpenCount = normalized.filter((d) => !state[d.id]?.answered).length;
  const displayCount = pendingTotal !== undefined ? Math.max(0, pendingTotal - (normalized.length - localOpenCount)) : localOpenCount;

  const handleAction = (item: DecisionInboxItem, answer: 'primary' | 'secondary') => {
    // 兼容工作台：点击「查看详情」类次按钮不折叠当前行，直接跳转
    if (items && answer === 'secondary') {
      const origin = items.find((x) => x.id === item.id);
      if (origin) onSecondaryAction?.(origin);
      return;
    }

    const label = answer === 'primary' ? item.primary : item.secondary;
    patch(item.id, { answered: label });

    if (items && answer === 'primary') {
      const origin = items.find((x) => x.id === item.id);
      if (origin) onPrimaryAction?.(origin);
    } else {
      void onDecide?.(item, answer);
    }

    window.setTimeout(() => {
      setState((prev) => {
        const next: Record<string, RowState> = {
          ...prev,
          [item.id]: { open: true, ...prev[item.id], gone: true },
        };
        const nextFolded = normalized.find(
          (candidate) => candidate.id !== item.id && !next[candidate.id]?.open && !next[candidate.id]?.answered,
        );
        if (nextFolded) {
          next[nextFolded.id] = { ...next[nextFolded.id], open: true };
        }
        return next;
      });
    }, 880);
  };

  return (
    <section
      data-slot="decision-inbox"
      data-clear={displayCount === 0 || undefined}
      className={cn('cf-di', className)}
    >
      <header className="cf-di__head justify-between" aria-live="polite">
        <div className="flex min-w-0 items-center gap-1.5">
          {displayCount > 0 ? (
            <>
              <IconAlertTriangle className="size-4 shrink-0" stroke={2} />
              <span className="truncate">
                {title ? `${title} · ` : ''}
                <strong>{displayCount}</strong> 项待快速处理
              </span>
            </>
          ) : (
            <>
              <IconCircleCheckFilled className="size-4 shrink-0" />
              <span className="truncate">{title ? `${title} · ` : ''}已全部处理</span>
            </>
          )}
        </div>
        {onOpenAll ? (
          <button
            type="button"
            onClick={onOpenAll}
            className="inline-flex shrink-0 cursor-pointer items-center gap-0.5 text-[11.5px] font-medium text-primary hover:underline"
          >
            <span>查看全部</span>
            <IconChevronRight className="size-3.5" stroke={1.8} />
          </button>
        ) : null}
      </header>

      <div className="cf-di__card">
        {normalized.map((item) => {
          const s = state[item.id] ?? { open: true };
          const isBusy = busyId === item.id;
          return (
            <div key={item.id} className="cf-di__row" data-gone={s.gone || undefined}>
              <div className="cf-di__row-inner">
                <div className="cf-di__item" data-open={s.open || undefined}>
                  {s.open ? (
                    <div className="flex items-center justify-between gap-2">
                      <p className="cf-di__title">{item.title}</p>
                      <div className="flex shrink-0 items-center gap-1.5">
                        {item.meta ? (
                          <span className="text-[11px] text-muted-foreground tabular-nums">{item.meta}</span>
                        ) : null}
                        {item.badge ? (
                          <span
                            className={cn(
                              'shrink-0 rounded-full px-2 py-0.5 text-[10.5px] font-medium ring-1 ring-inset',
                              item.urgent
                                ? 'bg-rose-50 text-rose-700 ring-rose-200/80 dark:bg-rose-950/60 dark:text-rose-300 dark:ring-rose-800/60'
                                : 'bg-blue-50 text-blue-700 ring-blue-200/70 dark:bg-blue-950/60 dark:text-blue-300 dark:ring-blue-800/60',
                            )}
                          >
                            {item.badge}
                          </span>
                        ) : null}
                      </div>
                    </div>
                  ) : (
                    <button
                      type="button"
                      className="cf-di__title cf-di__title--folded"
                      title={item.title}
                      onClick={() => patch(item.id, { open: true })}
                    >
                      {item.title}
                    </button>
                  )}

                  <div className="cf-di__body" data-open={s.open || undefined}>
                    <div className="cf-di__body-inner">
                      {item.detail ? <p className="cf-di__detail">{item.detail}</p> : null}
                      <div className="cf-di__actions">
                        {s.answered ? (
                          <span className="cf-di__done" role="status">
                            <IconCircleCheckFilled className="size-4 shrink-0" />
                            <span>已执行：{s.answered}</span>
                          </span>
                        ) : (
                          <>
                            <button
                              type="button"
                              disabled={isBusy}
                              className="cf-di__btn cf-di__btn--primary disabled:opacity-60"
                              onClick={() => handleAction(item, 'primary')}
                            >
                              {isBusy ? '处理中…' : item.primary}
                            </button>
                            <button
                              type="button"
                              disabled={isBusy}
                              className="cf-di__btn disabled:opacity-60"
                              onClick={() => handleAction(item, 'secondary')}
                            >
                              {item.secondary}
                            </button>
                          </>
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          );
        })}
        <p className="cf-di__empty">{emptyText}</p>
      </div>
    </section>
  );
}
