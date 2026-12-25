import * as React from 'react';
import { cn } from '@/lib/utils';

export type RunningNowState = 'running' | 'needs-you' | 'paused' | 'done';

export interface RunningNowTask {
  id: string;
  title: string;
  state: RunningNowState;
  done: number;
  total: number;
  step: string;
  actionLabel?: string;
}

export interface RunningNowLabels {
  title?: string;
  running?: string;
  needsYou?: string;
  needsYouBadge?: string;
  paused?: string;
  pausedCount?: string;
  done?: string;
  pause?: string;
  resume?: string;
  open?: string;
  openAll?: string;
  empty?: string;
  idle?: string;
}

export interface RunningNowProps {
  tasks: RunningNowTask[];
  onPause?: (id: string) => void;
  onResume?: (id: string) => void;
  onOpen?: (id: string) => void;
  onOpenAll?: () => void;
  defaultOpen?: boolean;
  open?: boolean;
  onOpenChange?: (open: boolean) => void;
  align?: 'start' | 'end';
  labels?: RunningNowLabels;
  className?: string;
}

const DEFAULT_LABELS: Required<RunningNowLabels> = {
  title: '实时协同动态',
  running: '运行中',
  needsYou: '待处理',
  needsYouBadge: '待您处理',
  paused: '已暂停',
  pausedCount: '已暂停',
  done: '已完成',
  pause: '暂停',
  resume: '恢复',
  open: '办理',
  openAll: '进入审批与流程中心',
  empty: '当前暂无运行中任务',
  idle: '协同引擎空闲',
};

function safeNum(val: number): number {
  return typeof val === 'number' && Number.isFinite(val) ? val : 0;
}

function progressRatio(task: RunningNowTask): number {
  if (task.state === 'done') return 1;
  const total = Math.max(0, safeNum(task.total));
  return total > 0 ? Math.min(1, Math.max(0, safeNum(task.done) / total)) : 0;
}

function ringColor(task: RunningNowTask, ratio: number): string {
  if (task.state === 'done') return 'var(--ui-rn-blue)';
  if (task.state === 'paused') return 'var(--ui-rn-muted)';
  if (task.state === 'needs-you') return 'var(--ui-rn-amber)';
  if (ratio <= 0.25) return 'var(--ui-rn-orange)';
  if (ratio <= 0.5) return 'var(--ui-rn-amber)';
  return 'var(--ui-rn-teal)';
}

function PieMark({ value, color }: { value: number; color: string }) {
  const circ = 2 * Math.PI * 2;
  return (
    <svg className="ui-rn__mark" viewBox="0 0 14 14" width="14" height="14" aria-hidden="true" style={{ color }}>
      <circle cx="7" cy="7" r="6" fill="none" stroke="currentColor" strokeWidth="1.5" />
      <circle
        className="ui-rn__pie"
        cx="7"
        cy="7"
        r={2}
        fill="none"
        stroke="currentColor"
        strokeWidth={4}
        style={{ strokeDasharray: `${circ * value} ${circ}` }}
        transform="rotate(-90 7 7)"
      />
    </svg>
  );
}

function SwapText({ value, className }: { value: string; className?: string }) {
  const [items, setItems] = React.useState<Array<{ k: number; v: string; fresh?: boolean; out?: boolean }>>([
    { k: 0, v: value },
  ]);
  const prevRef = React.useRef(value);
  const seqRef = React.useRef(0);

  React.useEffect(() => {
    if (value === prevRef.current) return;
    prevRef.current = value;
    const k = ++seqRef.current;
    setItems((curr) => [
      { k, v: value, fresh: true },
      ...curr
        .filter((x) => !x.out)
        .slice(0, 1)
        .map((x) => ({ ...x, out: true, fresh: false })),
    ]);
    const timer = window.setTimeout(() => {
      setItems((curr) => curr.filter((x) => !x.out));
    }, 360);
    return () => window.clearTimeout(timer);
  }, [value]);

  return (
    <span className={cn('ui-rn__swap', className)}>
      {items.map((item) => (
        <span
          key={item.k}
          data-out={item.out ? '' : undefined}
          data-fresh={item.fresh ? '' : undefined}
          aria-hidden={item.out || undefined}
          dir="auto"
          title={item.out ? undefined : item.v}
        >
          {item.v}
        </span>
      ))}
    </span>
  );
}

function PauseIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M4 7C4 5.59 4 4.88 4.44 4.44C4.88 4 5.59 4 7 4C8.41 4 9.12 4 9.56 4.44C10 4.88 10 5.59 10 7V17C10 18.41 10 19.12 9.56 19.56C9.12 20 8.41 20 7 20C5.59 20 4.88 20 4.44 19.56C4 19.12 4 18.41 4 17V7Z" />
      <path d="M14 7C14 5.59 14 4.88 14.44 4.44C14.88 4 15.59 4 17 4C18.41 4 19.12 4 19.56 4.44C20 4.88 20 5.59 20 7V17C20 18.41 20 19.12 19.56 19.56C19.12 20 18.41 20 17 20C15.59 20 14.88 20 14.44 19.56C14 19.12 14 18.41 14 17V7Z" />
    </svg>
  );
}

function PlayIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M18.89 12.85C18.54 14.19 16.87 15.14 13.53 17.04C10.3 18.87 8.68 19.79 7.38 19.42C6.84 19.27 6.35 18.98 5.96 18.58C5 17.61 5 15.74 5 12C5 8.26 5 6.39 5.96 5.42C6.35 5.02 6.84 4.73 7.38 4.58C8.68 4.21 10.3 5.13 13.53 6.96C16.87 8.86 18.54 9.81 18.89 11.15C19.04 11.71 19.04 12.29 18.89 12.85Z" />
    </svg>
  );
}

function CheckIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M5 14L8.5 17.5L19 6.5" />
    </svg>
  );
}

function ListIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M13.5 2H8.5C7.67 2 7 2.67 7 3.5C7 4.33 7.67 5 8.5 5H13.5C14.33 5 15 4.33 15 3.5C15 2.67 14.33 2 13.5 2Z" />
      <path d="M7 15H10.43M7 11H15" />
      <path d="M19 13.5V9.48C19 6.65 19 5.24 18.12 4.36C17.48 3.72 16.55 3.55 15 3.5M12 22L9 22C6.17 22 4.76 22 3.88 21.12C3 20.24 3 18.83 3 16L3 9.48C3 6.65 3 5.24 3.88 4.36C4.52 3.72 5.44 3.55 7 3.5" />
      <path d="M14 20C14 20 15 20 16 22C16 22 18.17 17 21 16" />
    </svg>
  );
}

function ChevronDown() {
  return (
    <svg className="ui-rn__chev" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M18 9C18 9 13.58 15 12 15C10.42 15 6 9 6 9" />
    </svg>
  );
}

function ChevronRight() {
  return (
    <svg className="ui-rn__chev" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M9 6C9 6 15 10.42 15 12C15 13.58 9 18 9 18" />
    </svg>
  );
}

export function RunningNow({
  tasks,
  onPause,
  onResume,
  onOpen,
  onOpenAll,
  defaultOpen = false,
  open: controlledOpen,
  onOpenChange,
  align = 'end',
  labels,
  className,
}: RunningNowProps) {
  const txt = { ...DEFAULT_LABELS, ...labels };
  const safeTasks = React.useMemo(
    () => (Array.isArray(tasks) ? tasks.filter((t) => Boolean(t && t.id)) : []),
    [tasks],
  );

  const [uncontrolledOpen, setUncontrolledOpen] = React.useState(defaultOpen);
  const isOpen = controlledOpen ?? uncontrolledOpen;
  const setOpen = (next: boolean) => {
    if (controlledOpen === undefined) setUncontrolledOpen(next);
    onOpenChange?.(next);
  };

  const rootRef = React.useRef<HTMLDivElement | null>(null);
  const triggerRef = React.useRef<HTMLButtonElement | null>(null);
  const panelRef = React.useRef<HTMLDivElement | null>(null);
  const panelId = React.useId();

  const runningCount = safeTasks.filter((t) => t.state === 'running').length;
  const needsYouCount = safeTasks.filter((t) => t.state === 'needs-you').length;
  const pausedCount = safeTasks.filter((t) => t.state === 'paused').length;

  React.useEffect(() => {
    if (!isOpen) return;
    const onPointerDown = (evt: PointerEvent) => {
      if (!rootRef.current?.contains(evt.target as Node)) setOpen(false);
    };
    const onKeyDown = (evt: KeyboardEvent) => {
      if (evt.key === 'Escape') {
        setOpen(false);
        triggerRef.current?.focus();
      }
    };
    document.addEventListener('pointerdown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('pointerdown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [isOpen]);

  const [shiftX, setShiftX] = React.useState(0);
  React.useLayoutEffect(() => {
    if (!isOpen) return;
    const adjust = () => {
      const panel = panelRef.current;
      const root = rootRef.current;
      if (!panel || !root) return;
      const r = root.getBoundingClientRect();
      const w = panel.offsetWidth;
      const left = align === 'start' ? r.left : r.right - w;
      const vw = document.documentElement.clientWidth;
      const dx = left < 16 ? 16 - left : left + w > vw - 16 ? Math.max(16 - left, vw - 16 - left - w) : 0;
      setShiftX(Math.round(dx));
    };
    adjust();
    window.addEventListener('resize', adjust);
    return () => window.removeEventListener('resize', adjust);
  }, [isOpen, align]);

  const ariaSummary =
    runningCount || needsYouCount
      ? [runningCount ? `${runningCount} ${txt.running}` : '', needsYouCount ? `${needsYouCount} ${txt.needsYou}` : '']
          .filter(Boolean)
          .join('，')
      : pausedCount
        ? `${pausedCount} ${txt.pausedCount}`
        : txt.idle;

  return (
    <div
      ref={rootRef}
      data-slot="running-now"
      className={cn('ui-rn', className)}
      data-open={isOpen ? '' : undefined}
      data-align={align}
      data-both={runningCount > 0 && needsYouCount > 0 ? '' : undefined}
    >
      <button
        ref={triggerRef}
        type="button"
        className="ui-rn__trigger"
        aria-haspopup="dialog"
        aria-expanded={isOpen}
        aria-controls={panelId}
        aria-label={`${txt.title}：${ariaSummary}`}
        onClick={() => setOpen(!isOpen)}
      >
        {runningCount || needsYouCount ? (
          <>
            {runningCount > 0 ? (
              <span className="ui-rn__part">
                <span className="ui-rn__ring" aria-hidden="true" />
                <SwapText className="ui-rn__n" value={String(runningCount)} />
                <span className="ui-rn__word">{txt.running}</span>
              </span>
            ) : null}
            {runningCount > 0 && needsYouCount > 0 ? (
              <span className="ui-rn__sep" aria-hidden="true">
                ·
              </span>
            ) : null}
            {needsYouCount > 0 ? (
              <span className="ui-rn__part">
                <span className="ui-rn__dot" aria-hidden="true" />
                <SwapText className="ui-rn__n" value={String(needsYouCount)} />
                <span className="ui-rn__word">{txt.needsYou}</span>
              </span>
            ) : null}
          </>
        ) : pausedCount > 0 ? (
          <span className="ui-rn__part">
            <span className="ui-rn__ring" data-idle="" aria-hidden="true" />
            <SwapText className="ui-rn__n" value={String(pausedCount)} />
            <span className="ui-rn__word">{txt.pausedCount}</span>
          </span>
        ) : (
          <span className="ui-rn__part">
            <span className="ui-rn__ring" data-idle="" aria-hidden="true" />
            <span className="ui-rn__word">{txt.idle}</span>
          </span>
        )}
        <ChevronDown />
      </button>

      <div
        ref={panelRef}
        id={panelId}
        className="ui-rn__panel"
        style={shiftX ? { translate: `${shiftX}px 0` } : undefined}
        role="dialog"
        aria-label={txt.title}
        tabIndex={-1}
        hidden={!isOpen}
      >
        <div className="ui-rn__head">
          <span className="ui-rn__label">{txt.title}</span>
          <span className="ui-rn__count">{safeTasks.length}</span>
        </div>

        <div className="ui-rn__body">
          {safeTasks.length > 0 ? (
            <ul className="ui-rn__list">
              {safeTasks.map((task) => {
                const ratio = progressRatio(task);
                const total = Math.max(1, safeNum(task.total));
                const done = task.state === 'done' ? total : Math.min(total, Math.max(0, safeNum(task.done)));
                const stepText =
                  task.state === 'done'
                    ? txt.done
                    : task.state === 'paused'
                      ? `${txt.paused} · ${task.step}`
                      : task.step;

                return (
                  <li key={task.id} className="ui-rn__row" data-state={task.state} data-id={task.id}>
                    <button
                      type="button"
                      className="ui-rn__main"
                      onClick={() => {
                        setOpen(false);
                        onOpen?.(task.id);
                      }}
                    >
                      <PieMark value={ratio} color={ringColor(task, ratio)} />
                      <span className="ui-rn__text">
                        <span className="ui-rn__title" dir="auto" title={task.title}>
                          {task.title}
                        </span>
                        <SwapText className="ui-rn__step" value={stepText} />
                      </span>
                      {task.state === 'needs-you' ? (
                        <span className="ui-rn__badge">{txt.needsYouBadge}</span>
                      ) : (
                        <span className="ui-rn__steps">
                          {done}/{total}
                        </span>
                      )}
                    </button>

                    <span className="ui-rn__act">
                      {task.state === 'needs-you' ? (
                        <button
                          type="button"
                          className="ui-rn__btn ui-rn__btn--text"
                          onClick={() => {
                            setOpen(false);
                            onOpen?.(task.id);
                          }}
                        >
                          {task.actionLabel || txt.open}
                        </button>
                      ) : task.state === 'running' && onPause ? (
                        <button
                          type="button"
                          className="ui-rn__btn"
                          title={txt.pause}
                          aria-label={`${txt.pause} ${task.title}`}
                          onClick={() => onPause(task.id)}
                        >
                          <PauseIcon />
                        </button>
                      ) : task.state === 'paused' && onResume ? (
                        <button
                          type="button"
                          className="ui-rn__btn"
                          title={txt.resume}
                          aria-label={`${txt.resume} ${task.title}`}
                          onClick={() => onResume(task.id)}
                        >
                          <PlayIcon />
                        </button>
                      ) : task.state === 'done' ? (
                        <span className="ui-rn__btn" aria-hidden="true">
                          <CheckIcon />
                        </span>
                      ) : (
                        <button
                          type="button"
                          className="ui-rn__btn ui-rn__btn--text"
                          onClick={() => {
                            setOpen(false);
                            onOpen?.(task.id);
                          }}
                        >
                          查看
                        </button>
                      )}
                    </span>
                  </li>
                );
              })}
            </ul>
          ) : (
            <p className="ui-rn__empty">{txt.empty}</p>
          )}
        </div>

        {onOpenAll ? (
          <div className="ui-rn__foot">
            <button
              type="button"
              className="ui-rn__all"
              onClick={() => {
                setOpen(false);
                onOpenAll();
              }}
            >
              <ListIcon />
              <span>{txt.openAll}</span>
              <ChevronRight />
            </button>
          </div>
        ) : null}
      </div>
    </div>
  );
}
