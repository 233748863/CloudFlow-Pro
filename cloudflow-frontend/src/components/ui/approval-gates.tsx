import * as React from 'react';
import { cn } from '@/lib/utils';

export type ApprovalGateKind = 'tool' | 'file' | 'agent' | 'message';
export type ApprovalGateDecision = 'approved' | 'edited' | 'rejected';
export type ApprovalGateStatus = 'open' | ApprovalGateDecision;

export interface ApprovalGateItem {
  id: string;
  agent: string;
  avatar?: React.ReactNode;
  kind: ApprovalGateKind;
  action: string;
  reason: string;
  input?: string;
  context?: string[];
  files?: string[];
  holds?: string[];
  status: ApprovalGateStatus;
  note?: string;
  at?: string;
  payload?: unknown;
}

export interface ApprovalGatesProps {
  gates: ApprovalGateItem[];
  task?: string;
  live?: boolean;
  title?: string;
  busyId?: string | null;
  onDecide?: (id: string, decision: ApprovalGateDecision, comment?: string) => void;
  onOpenDetail?: (item: ApprovalGateItem) => void;
  className?: string;
}

const KIND_LABELS: Record<ApprovalGateKind, string> = {
  tool: '业务单据',
  file: '合同/表单',
  agent: '流程流转',
  message: '协同申请',
};

const SECTION_LABELS: Record<ApprovalGateKind, string> = {
  tool: '审批摘要',
  file: '核心内容',
  agent: '节点信息',
  message: '申请说明',
};

const DECISION_LABELS: Record<ApprovalGateDecision, string> = {
  approved: '已同意',
  edited: '附意见同意',
  rejected: '已驳回',
};

const LEAVE_MS = 360;

function prefersReducedMotion(): boolean {
  return typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

function initialsOf(name: string): string {
  const clean = name.trim();
  if (!clean) return '审';
  return Array.from(clean).slice(0, 2).join('');
}

function StackMarkIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
      <rect x="3.4" y="1.6" width="9.2" height="3" rx="1.2" fill="currentColor" opacity="0.3" />
      <rect x="2.2" y="3.6" width="11.6" height="3.4" rx="1.3" fill="currentColor" opacity="0.55" />
      <rect x="1" y="6.2" width="14" height="8.2" rx="2" fill="currentColor" />
    </svg>
  );
}

function LockIcon() {
  return (
    <svg width="11" height="11" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4.27 18.84C4.49 20.52 5.88 21.82 7.56 21.9C8.98 21.97 10.42 22 12 22C13.58 22 15.02 21.97 16.44 21.9C18.12 21.82 19.51 20.52 19.73 18.84C19.88 17.75 20 16.64 20 15.5C20 14.36 19.88 13.25 19.73 12.16C19.51 10.49 18.12 9.18 16.44 9.1C15.02 9.03 13.58 9 12 9C10.42 9 8.98 9.03 7.56 9.1C5.88 9.18 4.49 10.49 4.27 12.16C4.12 13.25 4 14.36 4 15.5C4 16.64 4.12 17.75 4.27 18.84Z"
        stroke="currentColor"
        strokeWidth="2"
      />
      <path d="M7.5 9V6.5C7.5 4.01 9.51 2 12 2C14.49 2 16.5 4.01 16.5 6.5V9" stroke="currentColor" strokeLinecap="round" strokeWidth="2" />
    </svg>
  );
}

function CheckIcon() {
  return (
    <svg width="10" height="10" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M5 14.5C5 14.5 6.5 14.5 8.5 18C8.5 18 14.06 8.83 19 7" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="3" />
    </svg>
  );
}

function CrossIcon() {
  return (
    <svg width="10" height="10" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M18 6L6 18M6 6L18 18" stroke="currentColor" strokeLinecap="round" strokeWidth="3" />
    </svg>
  );
}

function ChevronIcon({ dir = 'down' }: { dir?: 'down' | 'left' | 'right' }) {
  return (
    <svg
      width="12"
      height="12"
      viewBox="0 0 24 24"
      fill="none"
      aria-hidden="true"
      style={dir === 'down' ? undefined : { transform: `rotate(${dir === 'left' ? 90 : -90}deg)` }}
    >
      <path d="M18 9C18 9 13.58 15 12 15C10.42 15 6 9 6 9" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
    </svg>
  );
}

function EditIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M14.07 3.89C14.82 3.08 15.19 2.67 15.59 2.44C16.54 1.87 17.72 1.85 18.69 2.39C19.09 2.62 19.48 3.01 20.25 3.79C21.01 4.58 21.4 4.97 21.62 5.38C22.14 6.37 22.13 7.57 21.57 8.55C21.34 8.96 20.94 9.34 20.15 10.1L10.75 19.15C9.25 20.6 8.5 21.32 7.57 21.68C6.63 22.05 5.6 22.02 3.55 21.97L3.27 21.96C2.64 21.94 2.33 21.94 2.14 21.73C1.96 21.52 1.99 21.2 2.04 20.57L2.06 20.22C2.2 18.42 2.27 17.53 2.62 16.72C2.97 15.91 3.58 15.26 4.79 13.94L14.07 3.89Z"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinejoin="round"
      />
      <path d="M13 4L20 11" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" />
    </svg>
  );
}

export function ApprovalGates({
  gates,
  task,
  live = true,
  title = '审批门禁叠卡',
  busyId,
  onDecide,
  onOpenDetail,
  className,
}: ApprovalGatesProps) {
  const [localDecisions, setLocalDecisions] = React.useState<
    Record<string, { status: ApprovalGateDecision; note?: string; order: number }>
  >({});

  const merged = React.useMemo(
    () =>
      gates.map((g) => {
        const hit = localDecisions[g.id];
        return hit && g.status === 'open'
          ? { ...g, status: hit.status, note: hit.note ?? g.note, at: '刚刚' }
          : g;
      }),
    [gates, localDecisions],
  );

  const openList = React.useMemo(() => merged.filter((g) => g.status === 'open'), [merged]);
  const decidedList = React.useMemo(
    () =>
      merged
        .filter((g) => g.status !== 'open')
        .map((g, idx) => ({ g, rank: localDecisions[g.id] ? 10000 + localDecisions[g.id].order : idx }))
        .sort((a, b) => b.rank - a.rank)
        .map((x) => x.g),
    [merged, localDecisions],
  );

  const [selectedId, setSelectedId] = React.useState<string | null>(null);
  const current = openList.find((g) => g.id === selectedId) ?? openList[0];
  const currentIdx = current ? openList.indexOf(current) : -1;
  const ordered = current ? [...openList.slice(currentIdx), ...openList.slice(0, currentIdx)] : [];

  const [editing, setEditing] = React.useState(false);
  const [comment, setComment] = React.useState('');
  const [expandedContext, setExpandedContext] = React.useState(false);
  const [openHistoryId, setOpenHistoryId] = React.useState<string | null>(null);
  const [liveStatus, setLiveStatus] = React.useState('');

  const frontRef = React.useRef<HTMLElement | null>(null);
  const stackRef = React.useRef<HTMLDivElement | null>(null);
  const prevFrontIdRef = React.useRef(current?.id);
  if (prevFrontIdRef.current !== current?.id) {
    prevFrontIdRef.current = current?.id;
    if (editing) setEditing(false);
    if (expandedContext) setExpandedContext(false);
  }

  const [leaving, setLeaving] = React.useState<{ gate: ApprovalGateItem; decision: ApprovalGateDecision } | null>(null);
  React.useEffect(() => {
    if (!leaving) return;
    const t = window.setTimeout(() => setLeaving(null), prefersReducedMotion() ? 0 : LEAVE_MS);
    return () => window.clearTimeout(t);
  }, [leaving]);

  const [frontH, setFrontH] = React.useState(0);
  React.useLayoutEffect(() => {
    const el = frontRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setFrontH(el.offsetHeight));
    ro.observe(el);
    setFrontH(el.offsetHeight);
    return () => ro.disconnect();
  }, [current?.id]);

  const [floorH, setFloorH] = React.useState(0);
  React.useLayoutEffect(() => {
    const el = frontRef.current;
    if (el) setFloorH((prev) => Math.max(prev, el.offsetHeight));
  }, [current?.id]);

  const decide = (item: ApprovalGateItem, decision: ApprovalGateDecision, note?: string) => {
    setLocalDecisions((prev) => ({
      ...prev,
      [item.id]: {
        status: decision,
        note: note?.trim() ? `意见：${note.trim()}` : undefined,
        order: Object.keys(prev).length,
      },
    }));
    setLeaving({ gate: item, decision });
    setEditing(false);
    setComment('');
    setSelectedId(null);
    onDecide?.(item.id, decision, note?.trim() || undefined);
    const left = Math.max(0, openList.length - 1);
    setLiveStatus(`${DECISION_LABELS[decision]}：${item.action}，剩余 ${left} 项待审批`);
  };

  const stepCard = (delta: number) => {
    if (openList.length < 2) return;
    const next = openList[(currentIdx + delta + openList.length) % openList.length];
    setSelectedId(next.id);
  };

  const rejectedItem = decidedList.find((g) => g.status === 'rejected');
  const overallState: 'stopped' | 'waiting' | 'running' | 'done' = openList.length
    ? 'waiting'
    : rejectedItem
      ? 'stopped'
      : live
        ? 'running'
        : 'done';

  const stateBadgeText: Record<typeof overallState, string> = {
    stopped: '含驳回记录',
    waiting: '等待审批',
    running: '队列清空',
    done: '全部办结',
  };

  const summaryLine = openList.length
    ? `当前有 ${openList.length} 项待办审批等待决策`
    : decidedList.length
      ? `本批次已处理 ${decidedList.length} 项审批`
      : '当前暂无待您审批的流程任务';

  const isBusy = Boolean(current && busyId === current.id);

  return (
    <div data-slot="approval-gates" className={cn('ui-gate', className)} data-state={overallState}>
      <div className="ui-gate__summary">
        <header className="ui-gate__bar">
          <span className="ui-gate__mark">
            <StackMarkIcon />
          </span>
          <span className="ui-gate__title">{title}</span>
          {task ? (
            <span className="ui-gate__task" dir="auto" title={task}>
              {task}
            </span>
          ) : null}
          <span className="ui-gate__pill" data-state={overallState}>
            {overallState === 'waiting' || overallState === 'running' ? (
              <span className="ui-gate__pulse" aria-hidden="true" />
            ) : null}
            {stateBadgeText[overallState]}
          </span>
        </header>

        <dl className="ui-gate__stats">
          <div className="ui-gate__stat">
            <dt>待我审批</dt>
            <dd>{openList.length}</dd>
          </div>
          <div className="ui-gate__stat">
            <dt>已处理</dt>
            <dd>
              {decidedList.length}/{merged.length}
            </dd>
          </div>
          <div className="ui-gate__stat" data-wide="">
            <dt>队列状态</dt>
            <dd>
              <span className="ui-gate__run" dir="auto" title={summaryLine}>
                {summaryLine}
              </span>
            </dd>
          </div>
        </dl>
      </div>

      <div className="ui-gate__body">
        <div
          ref={stackRef}
          className="ui-gate__stack"
          tabIndex={-1}
          role="group"
          aria-label={`待审批叠卡，共 ${openList.length} 项`}
          data-count={Math.min(ordered.length, 3)}
          style={
            {
              '--ui-gate-front-h': `${frontH}px`,
              '--ui-gate-floor': `${floorH}px`,
            } as React.CSSProperties
          }
          onKeyDown={(e) => {
            if ((e.target as HTMLElement).closest('textarea')) return;
            if (e.key === 'ArrowRight') {
              e.preventDefault();
              stepCard(1);
            } else if (e.key === 'ArrowLeft') {
              e.preventDefault();
              stepCard(-1);
            }
          }}
        >
          <div className="ui-gate__pile">
            {ordered.slice(1, 3).map((bg, idx) => (
              <button
                key={bg.id}
                type="button"
                className="ui-gate__back"
                style={{ '--ui-gate-k': idx + 1 } as React.CSSProperties}
                tabIndex={-1}
                aria-hidden="true"
                onClick={() => setSelectedId(bg.id)}
              >
                <span className="ui-gate__back-text">{bg.action}</span>
              </button>
            ))}

            {leaving ? (
              <div
                key={`${leaving.gate.id}~out`}
                className="ui-gate__card ui-gate__card--leaving"
                data-decision={leaving.decision}
                aria-hidden="true"
              >
                <div className="ui-gate__card-top">
                  <span className="ui-gate__avatar">{leaving.gate.avatar ?? initialsOf(leaving.gate.agent)}</span>
                  <span className="ui-gate__card-who">{leaving.gate.agent}</span>
                  <span className="ui-gate__badge" data-status={leaving.decision}>
                    {DECISION_LABELS[leaving.decision]}
                  </span>
                </div>
                <div className="ui-gate__card-body">
                  <p className="ui-gate__card-action">{leaving.gate.action}</p>
                </div>
              </div>
            ) : null}

            {current ? (
              <section key={current.id} ref={frontRef} className="ui-gate__card" aria-label={`${current.action} 等待审批`}>
                <div className="ui-gate__card-top">
                  <span className="ui-gate__avatar" data-logo={current.avatar ? '' : undefined}>
                    {current.avatar ?? initialsOf(current.agent)}
                  </span>
                  <span className="ui-gate__card-who" dir="auto">
                    <span className="ui-gate__card-agent">{current.agent}</span> · {KIND_LABELS[current.kind]}
                    {current.at ? ` · ${current.at}` : ''}
                  </span>
                  <span className="ui-gate__badge" data-status="open">
                    <LockIcon />
                    待审批
                  </span>
                </div>

                <div className="ui-gate__card-body">
                  <h3 className="ui-gate__card-action" dir="auto">
                    {current.action}
                  </h3>
                  <p className="ui-gate__card-why" dir="auto">
                    {current.reason}
                  </p>

                  {current.input || editing ? (
                    <div className="ui-gate__section">
                      <span className="ui-gate__label">{editing ? '填写审批意见' : SECTION_LABELS[current.kind]}</span>
                      {editing ? (
                        <textarea
                          className="ui-gate__edit"
                          value={comment}
                          rows={3}
                          placeholder="请输入审批意见或整改说明（Ctrl+Enter 快捷提交）…"
                          aria-label="审批意见"
                          onChange={(e) => setComment(e.target.value)}
                          onKeyDown={(e) => {
                            if (e.key === 'Escape') {
                              e.stopPropagation();
                              setEditing(false);
                            } else if (e.key === 'Enter' && (e.metaKey || e.ctrlKey) && comment.trim()) {
                              e.preventDefault();
                              decide(current, 'edited', comment);
                            }
                          }}
                          autoFocus
                        />
                      ) : current.input ? (
                        <pre className="ui-gate__data" data-full={expandedContext ? '' : undefined} dir="auto" tabIndex={0}>
                          {current.input}
                        </pre>
                      ) : null}
                    </div>
                  ) : null}

                  {current.context?.length || current.files?.length ? (
                    <div className="ui-gate__extra">
                      <button
                        type="button"
                        className="ui-gate__more"
                        aria-expanded={expandedContext}
                        onClick={() => setExpandedContext((v) => !v)}
                      >
                        {expandedContext ? '收起流转轨迹' : '查看上下文与前置步骤'}
                        <span className="ui-gate__more-chev" data-open={expandedContext ? '' : undefined}>
                          <ChevronIcon />
                        </span>
                      </button>
                      <div className="ui-gate__fold" data-open={expandedContext ? '' : undefined}>
                        <div className="ui-gate__fold-in">
                          {current.context && current.context.length > 0 ? (
                            <div className="ui-gate__section">
                              <span className="ui-gate__label">流转前置信息</span>
                              <ol className="ui-gate__context" tabIndex={0}>
                                {current.context.map((line, idx) => (
                                  <li key={idx} dir="auto">
                                    {line}
                                  </li>
                                ))}
                              </ol>
                            </div>
                          ) : null}
                          {current.files && current.files.length > 0 ? (
                            <div className="ui-gate__section">
                              <span className="ui-gate__label">关联单据 / 字段</span>
                              <ul className="ui-gate__files">
                                {current.files.map((f) => (
                                  <li key={f} dir="auto" title={f}>
                                    {f}
                                  </li>
                                ))}
                              </ul>
                            </div>
                          ) : null}
                        </div>
                      </div>
                    </div>
                  ) : null}
                </div>

                <div className="ui-gate__actions">
                  {editing ? (
                    <>
                      <button type="button" className="ui-gate__btn" data-quiet="" onClick={() => setEditing(false)}>
                        取消
                      </button>
                      <span className="ui-gate__spacer" />
                      <button
                        type="button"
                        className="ui-gate__btn"
                        disabled={isBusy || !comment.trim()}
                        onClick={() => decide(current, 'rejected', comment)}
                      >
                        附意见驳回
                      </button>
                      <button
                        type="button"
                        className="ui-gate__btn"
                        data-primary=""
                        disabled={isBusy || !comment.trim()}
                        onClick={() => decide(current, 'edited', comment)}
                      >
                        附意见同意
                      </button>
                    </>
                  ) : (
                    <>
                      <button
                        type="button"
                        className="ui-gate__btn"
                        data-quiet=""
                        data-edit=""
                        disabled={isBusy}
                        onClick={() => {
                          setComment('');
                          setEditing(true);
                        }}
                      >
                        <EditIcon />
                        填写意见
                      </button>
                      {onOpenDetail ? (
                        <button type="button" className="ui-gate__btn" data-quiet="" onClick={() => onOpenDetail(current)}>
                          单据详情
                        </button>
                      ) : null}
                      <span className="ui-gate__spacer" />
                      <button
                        type="button"
                        className="ui-gate__btn"
                        disabled={isBusy}
                        onClick={() => decide(current, 'rejected')}
                      >
                        驳回
                      </button>
                      <button
                        type="button"
                        className="ui-gate__btn"
                        data-primary=""
                        data-approve=""
                        disabled={isBusy}
                        onClick={() => decide(current, 'approved')}
                      >
                        {isBusy ? '处理中…' : '同意'}
                      </button>
                    </>
                  )}
                </div>
              </section>
            ) : (
              <div key="empty" className="ui-gate__card ui-gate__card--empty">
                <span className="ui-gate__empty-mark" data-state={overallState} aria-hidden="true">
                  {overallState === 'stopped' ? <CrossIcon /> : <CheckIcon />}
                </span>
                <p className="ui-gate__empty-title">当前没有待您审批的事项</p>
                <p className="ui-gate__empty-sub">新的流程审批到达时将自动浮升至叠卡顶部</p>
              </div>
            )}
          </div>
        </div>

        <div className="ui-gate__after">
          <div className="ui-gate__pager" data-off={openList.length > 1 ? undefined : ''}>
            <button type="button" className="ui-gate__page" aria-label="上一张审批单" onClick={() => stepCard(-1)}>
              <ChevronIcon dir="left" />
            </button>
            <span className="ui-gate__page-n" aria-hidden="true">
              {openList.length ? `${currentIdx + 1} / ${openList.length}` : '0 / 0'}
            </span>
            <button type="button" className="ui-gate__page" aria-label="下一张审批单" onClick={() => stepCard(1)}>
              <ChevronIcon dir="right" />
            </button>
          </div>
          {current?.holds && current.holds.length > 0 ? (
            <p className="ui-gate__holds" title={current.holds.join('、')}>
              <LockIcon />
              <span>
                等待放行后续步骤：<span className="ui-gate__held">{current.holds.join('、')}</span>
              </span>
            </p>
          ) : null}
        </div>

        {decidedList.length > 0 ? (
          <div className="ui-gate__done">
            <span className="ui-gate__label">已处理记录</span>
            <ol className="ui-gate__rows">
              {decidedList.map((row) => {
                const isOpen = openHistoryId === row.id;
                return (
                  <li
                    key={row.id}
                    className="ui-gate__row"
                    data-status={row.status}
                    data-fresh={localDecisions[row.id] ? '' : undefined}
                    data-open={isOpen ? '' : undefined}
                  >
                    <button
                      type="button"
                      className="ui-gate__row-head"
                      aria-expanded={isOpen}
                      onClick={() => setOpenHistoryId(isOpen ? null : row.id)}
                    >
                      <span className="ui-gate__row-mark" data-status={row.status} aria-hidden="true">
                        {row.status === 'rejected' ? <CrossIcon /> : <CheckIcon />}
                      </span>
                      <span className="ui-gate__row-action" dir="auto" title={row.action}>
                        {row.action}
                      </span>
                      <span className="ui-gate__row-who" dir="auto">
                        {row.agent}
                      </span>
                      <span className="ui-gate__row-outcome" data-status={row.status}>
                        {row.status === 'rejected' ? (
                          <span className="ui-gate__row-tag">已驳回</span>
                        ) : (
                          DECISION_LABELS[row.status as ApprovalGateDecision]
                        )}
                        {row.at ? <span className="ui-gate__row-at"> · {row.at}</span> : null}
                      </span>
                      <span className="ui-gate__row-chev" data-open={isOpen ? '' : undefined}>
                        <ChevronIcon />
                      </span>
                    </button>
                    <div className="ui-gate__fold" data-open={isOpen ? '' : undefined}>
                      <div className="ui-gate__fold-in ui-gate__row-body">
                        <p className="ui-gate__card-why" dir="auto">
                          {row.reason}
                        </p>
                        {row.note ? (
                          <p className="ui-gate__note" data-status={row.status} dir="auto">
                            {row.note}
                          </p>
                        ) : null}
                      </div>
                    </div>
                  </li>
                );
              })}
            </ol>
          </div>
        ) : null}
      </div>

      <span className="ui-gate__sr" role="status" aria-live="polite">
        {liveStatus}
      </span>
    </div>
  );
}
