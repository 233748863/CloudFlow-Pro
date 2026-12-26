import * as React from 'react';
import {
  IconAlertTriangle,
  IconCheck,
  IconChevronDown,
  IconClock,
  IconLoader2,
  IconSparkles,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { NumberTicker } from '@/components/ui/number-ticker';
import { Button } from '@/components/ui/button';

/* 1:1 移植 affectui Mission Control 三区指挥中心：
 * 顶：统一筛选器 + 近期动态曲线摘要（Recap Curve）；
 * 中：业务流光协同拓扑主舞台（融合 AgentCrew）；
 * 右：待我处理可折叠收件箱，点击平滑展开并就地批复/处置。
 */

export type MissionFilter = 'all' | 'running' | 'waiting' | 'failed';

export interface MissionRecapPoint {
  label: string;
  value: number;
  detail?: string;
  tone?: 'normal' | 'waiting' | 'failed';
}

export interface MissionInboxItem {
  id: string;
  title: string;
  subtitle: string;
  status: 'running' | 'waiting' | 'failed' | 'done';
  meta?: string;
  steps?: Array<{ text: string; time?: string }>;
  primaryLabel?: string;
  secondaryLabel?: string;
  payload?: unknown;
}

export interface MissionControlProps {
  title?: string;
  subtitle?: string;
  filter: MissionFilter;
  onFilterChange: (next: MissionFilter) => void;
  counts: {
    all: number;
    running: number;
    waiting: number;
    failed: number;
  };
  recapWindowLabel?: string;
  recapSummary: {
    done: number;
    waiting: number;
    failed: number;
  };
  recapPoints: MissionRecapPoint[];
  inboxTitle?: string;
  inboxItems: MissionInboxItem[];
  busyId?: string | null;
  onPrimaryAction?: (item: MissionInboxItem) => void;
  onSecondaryAction?: (item: MissionInboxItem) => void;
  onOpenAllInbox?: () => void;
  className?: string;
  children: React.ReactNode;
}

const FILTER_OPTIONS: Array<{ id: MissionFilter; label: string }> = [
  { id: 'all', label: '全部态势' },
  { id: 'running', label: '运行中' },
  { id: 'waiting', label: '待我处理' },
  { id: 'failed', label: '异常预警' },
];

function StatusDot({ status }: { status: MissionInboxItem['status'] }) {
  if (status === 'running') {
    return <IconLoader2 className="size-3.5 shrink-0 animate-spin text-[var(--aui-blue)]" stroke={2} />;
  }
  if (status === 'waiting') {
    return <IconClock className="size-3.5 shrink-0 text-[var(--aui-warning)]" stroke={2} />;
  }
  if (status === 'failed') {
    return <IconAlertTriangle className="size-3.5 shrink-0 text-[var(--aui-danger)]" stroke={2} />;
  }
  return <IconCheck className="size-3.5 shrink-0 text-[var(--aui-success)]" stroke={2} />;
}

export function MissionControl({
  title = '企业协同指挥中心',
  subtitle = '近期动态、流光拓扑与待办决策一屏联动',
  filter,
  onFilterChange,
  counts,
  recapWindowLabel = '近 14 日动态曲线',
  recapSummary,
  recapPoints,
  inboxTitle = '待我处理',
  inboxItems,
  busyId,
  onPrimaryAction,
  onSecondaryAction,
  onOpenAllInbox,
  className,
  children,
}: MissionControlProps) {
  const [openId, setOpenId] = React.useState<string | null>(null);
  const [hoverIdx, setHoverIdx] = React.useState<number | null>(null);
  const gradId = React.useId().replace(/:/g, '');

  const visibleInbox = React.useMemo(() => {
    if (filter === 'all') return inboxItems;
    if (filter === 'waiting') return inboxItems.filter((i) => i.status === 'waiting');
    if (filter === 'failed') return inboxItems.filter((i) => i.status === 'failed');
    return inboxItems.filter((i) => i.status === 'running' || i.status === 'done');
  }, [inboxItems, filter]);

  // 计算顶部动态曲线 SVG 坐标
  const curve = React.useMemo(() => {
    const pts = recapPoints.length >= 2
      ? recapPoints
      : [
          { label: '昨日', value: 0 },
          { label: '今日', value: Math.max(1, recapSummary.done + recapSummary.waiting) },
        ];
    const width = 560;
    const height = 56;
    const padX = 10;
    const padY = 8;
    const maxVal = Math.max(1, ...pts.map((p) => p.value));
    const coords = pts.map((p, idx) => {
      const x = padX + (idx / Math.max(1, pts.length - 1)) * (width - padX * 2);
      const y = height - padY - (p.value / maxVal) * (height - padY * 2);
      return { ...p, x, y, idx };
    });
    const lineD = coords.reduce((acc, pt, idx) => {
      if (idx === 0) return `M${pt.x.toFixed(1)},${pt.y.toFixed(1)}`;
      const prev = coords[idx - 1];
      const cx = ((prev.x + pt.x) / 2).toFixed(1);
      return `${acc} C${cx},${prev.y.toFixed(1)} ${cx},${pt.y.toFixed(1)} ${pt.x.toFixed(1)},${pt.y.toFixed(1)}`;
    }, '');
    const areaD = `${lineD} L${coords[coords.length - 1].x.toFixed(1)},${height} L${coords[0].x.toFixed(1)},${height} Z`;
    return { width, height, coords, lineD, areaD };
  }, [recapPoints, recapSummary.done, recapSummary.waiting]);

  const activePoint = hoverIdx !== null ? curve.coords[hoverIdx] : curve.coords[curve.coords.length - 1];

  return (
    <section
      data-slot="mission-control"
      aria-label={title}
      className={cn('ui-mc', className)}
    >
      {/* 顶栏：标题 + 全局统一筛选器 */}
      <div className="ui-mc__bar">
        <div className="ui-mc__heading">
          <IconSparkles className="size-4 shrink-0 text-[var(--aui-ink)]" stroke={1.8} />
          <h2 className="ui-mc__title">{title}</h2>
          <span className="ui-mc__sub hidden sm:inline">{subtitle}</span>
        </div>

        <div className="ui-mc__filters" role="radiogroup" aria-label="业务态势筛选">
          {FILTER_OPTIONS.map((opt) => {
            const active = filter === opt.id;
            const num = counts[opt.id];
            return (
              <button
                key={opt.id}
                type="button"
                role="radio"
                aria-checked={active}
                className="ui-mc__filter"
                onClick={() => onFilterChange(opt.id)}
              >
                <span>{opt.label}</span>
                <span className="ui-mc__fcount">{num}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* 顶部动态曲线摘要带（Recap Strip） */}
      <div className="ui-mc__recap" aria-label="近期动态摘要">
        <div className="space-y-1.5">
          <div className="flex items-center justify-between gap-2 text-[11.5px] text-[var(--aui-muted)]">
            <span>{recapWindowLabel}</span>
            {activePoint ? (
              <span className="font-medium text-[var(--aui-ink)] tabular-nums">
                {activePoint.label} · {activePoint.value} 项
              </span>
            ) : null}
          </div>
          <div className="flex flex-wrap items-center gap-3 text-[12.5px]">
            <span className="inline-flex items-center gap-1.5 text-[var(--aui-ink)]">
              <span className="size-1.5 rounded-full bg-[var(--aui-success)]" />
              <span className="text-[var(--aui-muted)]">推进</span>
              <strong className="font-semibold tabular-nums">
                <NumberTicker value={recapSummary.done} />
              </strong>
            </span>
            <span className="inline-flex items-center gap-1.5 text-[var(--aui-ink)]">
              <span className="size-1.5 rounded-full bg-[var(--aui-warning)]" />
              <span className="text-[var(--aui-muted)]">待批</span>
              <strong className="font-semibold tabular-nums">
                <NumberTicker value={recapSummary.waiting} />
              </strong>
            </span>
            <span className="inline-flex items-center gap-1.5 text-[var(--aui-ink)]">
              <span className="size-1.5 rounded-full bg-[var(--aui-danger)]" />
              <span className="text-[var(--aui-muted)]">预警</span>
              <strong className="font-semibold tabular-nums">
                <NumberTicker value={recapSummary.failed} />
              </strong>
            </span>
          </div>
        </div>

        <div className="relative min-w-0">
          <svg
            viewBox={`0 0 ${curve.width} ${curve.height}`}
            className="h-[56px] w-full overflow-visible"
            onMouseLeave={() => setHoverIdx(null)}
          >
            <defs>
              <linearGradient id={`mc-grad-${gradId}`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="var(--aui-blue)" stopOpacity="0.22" />
                <stop offset="100%" stopColor="var(--aui-blue)" stopOpacity="0" />
              </linearGradient>
            </defs>
            <path d={curve.areaD} fill={`url(#mc-grad-${gradId})`} />
            <path
              d={curve.lineD}
              fill="none"
              stroke="var(--aui-blue)"
              strokeWidth="1.75"
              strokeLinecap="round"
            />
            {curve.coords.map((pt) => {
              const isHover = hoverIdx === pt.idx;
              const dotColor =
                pt.tone === 'failed'
                  ? 'var(--aui-danger)'
                  : pt.tone === 'waiting'
                    ? 'var(--aui-warning)'
                    : 'var(--aui-blue)';
              return (
                <g
                  key={pt.idx}
                  onMouseEnter={() => setHoverIdx(pt.idx)}
                  className="cursor-pointer"
                >
                  <circle cx={pt.x} cy={pt.y} r="10" fill="transparent" />
                  <circle
                    cx={pt.x}
                    cy={pt.y}
                    r={isHover || pt.tone === 'failed' || pt.tone === 'waiting' ? 3.5 : 2}
                    fill={isHover ? dotColor : 'var(--aui-surface)'}
                    stroke={dotColor}
                    strokeWidth="1.75"
                  />
                </g>
              );
            })}
          </svg>
        </div>
      </div>

      {/* 主体双栏：左/中流光拓扑舞台 + 右侧待我处理可折叠收件箱 */}
      <div className="ui-mc__body">
        <div className="ui-mc__stage">{children}</div>

        <aside className="ui-mc__inbox" aria-label={inboxTitle}>
          <div className="flex items-center justify-between gap-2 px-1 pb-1">
            <div className="flex items-center gap-2">
              <span className="text-[13px] font-semibold text-[var(--aui-ink)]">{inboxTitle}</span>
              <span className="inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-[var(--aui-subtle)] px-1.5 text-[11px] font-medium text-[var(--aui-ink)] tabular-nums">
                {visibleInbox.length}
              </span>
            </div>
            {onOpenAllInbox ? (
              <button
                type="button"
                onClick={onOpenAllInbox}
                className="cursor-pointer rounded-[6px] px-2 py-0.5 text-[12px] font-medium text-[var(--aui-muted)] transition-colors hover:bg-[var(--aui-subtle)] hover:text-[var(--aui-ink)]"
              >
                查看全部
              </button>
            ) : null}
          </div>

          {visibleInbox.length === 0 ? (
            <div className="flex flex-col items-center justify-center gap-1 rounded-[12px] border border-dashed border-[var(--aui-border-strong)] px-4 py-8 text-center">
              <IconCheck className="size-4 text-[var(--aui-success)]" stroke={2} />
              <div className="text-[12.5px] font-medium text-[var(--aui-ink)]">当前筛选下已全部清空</div>
              <div className="text-[11.5px] text-[var(--aui-muted)]">其余业务链路仍在实时运行</div>
            </div>
          ) : (
            <div className="space-y-1.5">
              {visibleInbox.slice(0, 6).map((item) => {
                const isOpen = openId === item.id;
                const isBusy = busyId === item.id;
                return (
                  <div key={item.id} className="ui-mc__icard" data-open={isOpen ? 'true' : undefined}>
                    <button
                      type="button"
                      aria-expanded={isOpen}
                      onClick={() => setOpenId(isOpen ? null : item.id)}
                      className="flex w-full cursor-pointer items-start justify-between gap-2.5 px-3 py-2.5 text-left"
                    >
                      <div className="flex min-w-0 flex-1 items-start gap-2">
                        <span className="mt-0.5">
                          <StatusDot status={item.status} />
                        </span>
                        <div className="min-w-0 flex-1">
                          <div className="truncate text-[13px] font-medium text-[var(--aui-ink)]">
                            {item.title}
                          </div>
                          <div className="mt-0.5 truncate text-[11.5px] text-[var(--aui-muted)]">
                            {item.subtitle}
                          </div>
                        </div>
                      </div>
                      <div className="flex shrink-0 items-center gap-1.5">
                        {item.meta ? (
                          <span className="text-[11px] text-[var(--aui-muted)] tabular-nums">
                            {item.meta}
                          </span>
                        ) : null}
                        <IconChevronDown
                          className={cn(
                            'size-3.5 text-[var(--aui-muted)] transition-transform duration-200',
                            isOpen && 'rotate-180',
                          )}
                          stroke={1.8}
                        />
                      </div>
                    </button>

                    <div className="ui-mc__fold" data-open={isOpen ? 'true' : undefined}>
                      <div className="ui-mc__fold-in">
                        <div className="mx-3 border-t border-[var(--aui-border)] py-2.5">
                          {item.steps && item.steps.length > 0 ? (
                            <ul className="mb-2.5 space-y-1.5 pl-3 text-[12px] text-[var(--aui-muted)]">
                              {item.steps.map((st, idx) => (
                                <li key={idx} className="flex items-center justify-between gap-2">
                                  <span className="truncate">• {st.text}</span>
                                  {st.time ? (
                                    <span className="shrink-0 text-[11px] tabular-nums">{st.time}</span>
                                  ) : null}
                                </li>
                              ))}
                            </ul>
                          ) : null}
                          <div className="flex items-center justify-end gap-1.5">
                            {item.secondaryLabel && onSecondaryAction ? (
                              <Button
                                type="button"
                                size="xs"
                                variant="outline"
                                disabled={isBusy}
                                onClick={() => onSecondaryAction(item)}
                              >
                                {item.secondaryLabel}
                              </Button>
                            ) : null}
                            {item.primaryLabel && onPrimaryAction ? (
                              <Button
                                type="button"
                                size="xs"
                                disabled={isBusy}
                                onClick={() => onPrimaryAction(item)}
                              >
                                {isBusy ? '处理中…' : item.primaryLabel}
                              </Button>
                            ) : null}
                          </div>
                        </div>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </aside>
      </div>
    </section>
  );
}
