import * as React from 'react';
import { cn } from '@/lib/utils';

export type SwimlaneKind = 'person' | 'agent' | 'tool';
export type SwimlaneTaskKind = 'start' | 'task' | 'gate' | 'end';
export type SwimlaneTaskStatus = 'queued' | 'active' | 'waiting' | 'done' | 'failed' | 'skipped';

export interface SwimlaneLane {
  id: string;
  name: string;
  role?: string;
  kind?: SwimlaneKind;
  color?: string;
  logo?: React.ReactNode;
}

export interface SwimlaneTask {
  id: string;
  lane: string;
  title: string;
  kind?: SwimlaneTaskKind;
  status?: SwimlaneTaskStatus;
  after?: string[];
  detail?: string;
  duration?: string;
  payload?: unknown;
}

export interface HandoffSwimlanesProps {
  lanes: SwimlaneLane[];
  tasks: SwimlaneTask[];
  title?: string;
  onSelect?: (task: SwimlaneTask | null) => void;
  onApprove?: (task: SwimlaneTask) => void;
  onReject?: (task: SwimlaneTask) => void;
  laneHeight?: number;
  fitHeight?: number;
  className?: string;
}

const PIXEL_DELAYS = [0, 120, 240, 120, 240, 360, 240, 360, 480];

const LANE_PALETTE = [
  'rgba(166, 81, 240, 0.85)',
  'rgba(20, 179, 240, 0.85)',
  'rgba(95, 200, 138, 0.9)',
  'rgba(238, 62, 158, 0.8)',
  'rgba(94, 106, 210, 0.85)',
  'rgba(20, 160, 150, 0.85)',
];

const STATUS_LABELS: Record<SwimlaneTaskStatus, string> = {
  queued: '待执行',
  active: '处理中',
  waiting: '待审批',
  done: '已完成',
  failed: '已驳回',
  skipped: '已跳过',
};

const KIND_LABELS: Record<SwimlaneKind, string> = {
  person: '审批人',
  agent: '业务节点',
  tool: '系统服务',
};

const DEFAULT_LANE_H = 62;
const TASK_W = 112;
const TASK_COL_W = 144;
const GATE_COL_W = 70;
const START_COL_W = 32;
const END_COL_W = 64;
const GATE_W = 26;
const EVENT_W = 18;
const BEAM_LEN = 56;
const BEAM_LAYERS = 8;

function pixelPattern(id: string): number[] {
  let seed = 0;
  for (const ch of id) seed = (seed * 31 + ch.charCodeAt(0)) >>> 0;
  for (let i = 0; i < 64; i++) {
    const bits = (seed >> (i % 26)) & 63;
    const grid = [0, 1, 2].flatMap((r) => {
      const s = (bits >> (r * 2)) & 1;
      return [s, (bits >> (r * 2 + 1)) & 1, s];
    });
    if (grid.filter(Boolean).length >= 5) return grid;
    seed = (seed * 1103515245 + 12345) >>> 0;
  }
  return [1, 0, 1, 0, 1, 0, 1, 0, 1];
}

function LaneMark({ lane, busy, color }: { lane: SwimlaneLane; busy?: boolean; color?: string }) {
  if (lane.logo) {
    return <span className="ui-hs__logo">{lane.logo}</span>;
  }
  const bits = lane.kind === 'person' ? Array(9).fill(1) : pixelPattern(lane.id);
  return (
    <span
      className="ui-hs__mark"
      data-busy={busy && lane.kind !== 'person' ? '' : undefined}
      style={{ '--ui-hs-c': color } as React.CSSProperties}
      aria-hidden="true"
    >
      {bits.map((on, i) => (
        <i key={i} data-on={on ? '' : undefined} style={{ animationDelay: `${PIXEL_DELAYS[i]}ms` }} />
      ))}
    </span>
  );
}

function TaskStatusGlyph({ status }: { status: SwimlaneTaskStatus }) {
  if (status === 'done') {
    return (
      <svg className="ui-hs__glyph" width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M5 12.5 9.5 17 19 7" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    );
  }
  if (status === 'failed') {
    return (
      <svg className="ui-hs__glyph" width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M17 7 7 17M7 7l10 10" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" />
      </svg>
    );
  }
  if (status === 'waiting') {
    return (
      <svg className="ui-hs__glyph" width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <circle cx="12" cy="12" r="8.5" stroke="currentColor" strokeWidth="2" />
        <path d="M12 7.5V12l3 2" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    );
  }
  if (status === 'skipped') {
    return (
      <svg className="ui-hs__glyph" width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M6 12h12" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" />
      </svg>
    );
  }
  return null;
}

function CloseGlyph() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M18 6 6 18M6 6l12 12" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
    </svg>
  );
}

function ArrowGlyph() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M5 12h14m-5-5 5 5-5 5" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

function SwimlaneLight({ d, delay }: { d: string; delay: number }) {
  const pathRefs = React.useRef<(SVGPathElement | null)[]>([]);

  React.useLayoutEffect(() => {
    const segs = pathRefs.current.filter(Boolean) as SVGPathElement[];
    if (
      !segs.length ||
      typeof segs[0].animate !== 'function' ||
      window.matchMedia('(prefers-reduced-motion: reduce)').matches
    ) {
      return;
    }
    const len = segs[0].getTotalLength();
    const dur = Math.max(700, Math.min(1600, len * 6));
    const anims = segs.map((el, i) => {
      const dash = (BEAM_LEN * (i + 1)) / BEAM_LAYERS;
      el.style.strokeDasharray = `${dash} ${len + 112}`;
      return el.animate([{ strokeDashoffset: dash }, { strokeDashoffset: -(len + BEAM_LEN) + dash }], {
        duration: dur,
        delay,
        endDelay: 700,
        iterations: Infinity,
        easing: 'cubic-bezier(0.45, 0, 0.3, 1)',
        fill: 'both',
      });
    });
    return () => anims.forEach((a) => a.cancel());
  }, [d, delay]);

  return (
    <g className="ui-hs__light">
      {Array.from({ length: BEAM_LAYERS }, (_, i) => (
        <path
          key={i}
          ref={(el) => {
            pathRefs.current[i] = el;
          }}
          d={d}
        />
      ))}
    </g>
  );
}

function SwimlanePopover({
  anchor,
  bounds,
  clip,
  label,
  focusIn,
  onClose,
  children,
}: {
  anchor: HTMLElement;
  bounds: React.RefObject<HTMLElement | null>;
  clip: React.RefObject<HTMLElement | null>;
  label: string;
  focusIn?: boolean;
  onClose: (restoreFocus?: boolean) => void;
  children: React.ReactNode;
}) {
  const popRef = React.useRef<HTMLDivElement | null>(null);

  React.useEffect(() => {
    if (!focusIn) return;
    const btn = (popRef.current?.querySelector('.ui-hs__btn--primary') ??
      popRef.current?.querySelector('.ui-hs__btn')) as HTMLElement | null;
    btn?.focus();
  }, [focusIn]);

  React.useLayoutEffect(() => {
    const el = popRef.current;
    if (!el) return;
    try {
      el.showPopover?.();
    } catch {
      // Fallback
    }
    const place = () => {
      const r = anchor.getBoundingClientRect();
      const clipRect = clip.current?.getBoundingClientRect();
      if (clipRect && (r.right < clipRect.left + 8 || r.left > clipRect.right - 8)) {
        onClose();
        return;
      }
      const boundRect = (bounds.current ?? document.body).getBoundingClientRect();
      const w = el.offsetWidth;
      const h = el.offsetHeight;
      const minX = Math.max(8, boundRect.left);
      const maxX = Math.min(window.innerWidth - 8, boundRect.right);
      const left = Math.min(Math.max(r.left + r.width / 2 - w / 2, minX), Math.max(minX, maxX - w));
      let top = r.bottom + 8;
      let side: 'below' | 'above' = 'below';
      if (top + h > window.innerHeight - 8 && r.top - 8 - h > 8) {
        top = r.top - 8 - h;
        side = 'above';
      }
      el.style.left = `${Math.round(left)}px`;
      el.style.top = `${Math.round(top)}px`;
      el.dataset.side = side;
    };
    place();
    const ro = new ResizeObserver(place);
    ro.observe(el);
    window.addEventListener('scroll', place, true);
    window.addEventListener('resize', place);
    return () => {
      ro.disconnect();
      window.removeEventListener('scroll', place, true);
      window.removeEventListener('resize', place);
      try {
        el.hidePopover?.();
      } catch {
        // Ignore
      }
    };
  }, [anchor, bounds, clip, onClose]);

  React.useEffect(() => {
    const onPointerDown = (evt: PointerEvent) => {
      const target = evt.target as HTMLElement;
      if (
        popRef.current?.contains(target) ||
        anchor.contains(target) ||
        target.closest?.('.ui-hs__node, .ui-hs__lane-btn')
      ) {
        return;
      }
      onClose();
    };
    const onKeyDown = (evt: KeyboardEvent) => {
      if (evt.key === 'Escape') onClose(true);
    };
    document.addEventListener('pointerdown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('pointerdown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [anchor, onClose]);

  return (
    <div
      ref={popRef}
      popover="manual"
      role="dialog"
      aria-label={label}
      className="ui-hs__card"
      onKeyDown={(e) => {
        if (e.key === 'Escape') {
          e.stopPropagation();
          onClose(true);
        }
      }}
    >
      {children}
    </div>
  );
}

interface PlacedNode {
  t: SwimlaneTask;
  status: SwimlaneTaskStatus;
  kind: SwimlaneTaskKind;
  col: number;
  lane: number;
  x: number;
  y: number;
  w: number;
}

interface PlacedEdge {
  from: PlacedNode;
  to: PlacedNode;
  d: string;
  head: string;
  state: 'live' | 'done' | 'next';
}

export function HandoffSwimlanes({
  lanes,
  tasks,
  title = '审批流转泳道',
  onSelect,
  onApprove,
  onReject,
  laneHeight,
  fitHeight,
  className,
}: HandoffSwimlanesProps) {
  const rowH = Math.max(48, laneHeight ?? DEFAULT_LANE_H);
  const rootRef = React.useRef<HTMLElement | null>(null);
  const scrollRef = React.useRef<HTMLDivElement | null>(null);
  const [viewportW, setViewportW] = React.useState(0);

  React.useLayoutEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setViewportW(el.clientWidth));
    ro.observe(el);
    setViewportW(el.clientWidth);
    return () => ro.disconnect();
  }, []);

  const isNarrow = viewportW > 0 && viewportW < 520;
  const labelW = isNarrow ? 44 : 124;

  const laneColors = React.useMemo(() => {
    let agentIdx = 0;
    return new Map(
      lanes.map((lane) => {
        const kind = lane.kind ?? 'agent';
        const col =
          lane.color ??
          (kind === 'person'
            ? 'var(--ui-hs-person)'
            : kind === 'tool'
              ? 'var(--ui-hs-tool)'
              : agentIdx++ === 0
                ? 'var(--ui-hs-blue)'
                : LANE_PALETTE[(agentIdx - 2) % LANE_PALETTE.length]);
        return [lane.id, col];
      }),
    );
  }, [lanes]);

  const layout = React.useMemo(() => {
    const laneIdxMap = new Map(lanes.map((l, idx) => [l.id, idx]));
    const valid = tasks.filter(
      (item, idx, arr) => laneIdxMap.has(item.lane) && arr.findIndex((x) => x.id === item.id) === idx,
    );
    const idSet = new Set(valid.map((x) => x.id));
    const deps = new Map(
      valid.map((item, idx) => [
        item.id,
        (item.after ?? (idx > 0 ? [valid[idx - 1].id] : [])).filter((id) => idSet.has(id) && id !== item.id),
      ]),
    );

    const colMap = new Map<string, number>();
    const visiting = new Set<string>();
    const resolveCol = (id: string): number => {
      if (colMap.has(id)) return colMap.get(id)!;
      if (visiting.has(id)) return 0;
      visiting.add(id);
      const parents = deps.get(id) ?? [];
      const col = Math.max(-1, ...parents.map(resolveCol)) + 1;
      colMap.set(id, col);
      return col;
    };
    valid.forEach((x) => resolveCol(x.id));

    const colCount = valid.length ? Math.max(...colMap.values()) + 1 : 0;
    const colWidths = Array.from({ length: colCount }, (_, c) =>
      Math.max(
        START_COL_W,
        ...valid
          .filter((x) => colMap.get(x.id) === c)
          .map((x) =>
            x.kind === 'gate'
              ? GATE_COL_W
              : x.kind === 'start'
                ? START_COL_W
                : x.kind === 'end'
                  ? END_COL_W
                  : TASK_COL_W,
          ),
      ),
    );

    const rawW = labelW + 8 + colWidths.reduce((a, b) => a + b, 0) + 4;
    const availW = viewportW - 36;
    const extraPerCol = colCount && availW - 2 > rawW ? Math.min(availW - 2 - rawW, colCount * 72) / colCount : 0;
    colWidths.forEach((_, idx) => {
      colWidths[idx] += extraPerCol;
    });

    const wideCols = colWidths.filter((w) => w >= TASK_COL_W).length;
    const shrink = viewportW && availW < rawW && wideCols ? Math.min(12, (rawW - availW + 2) / wideCols) : 0;
    colWidths.forEach((w, idx) => {
      if (w >= TASK_COL_W) colWidths[idx] = w - shrink;
    });

    const boxW = TASK_W - shrink * 0.75;
    const colLeft = colWidths.map((_, idx) => labelW + 8 + colWidths.slice(0, idx).reduce((a, b) => a + b, 0));

    const nodes = new Map<string, PlacedNode>(
      valid.map((item) => {
        const col = colMap.get(item.id) ?? 0;
        const kind = item.kind ?? 'task';
        const w = kind === 'task' ? boxW : kind === 'gate' ? GATE_W : EVENT_W;
        const lane = laneIdxMap.get(item.lane) ?? 0;
        const x =
          kind === 'start'
            ? colLeft[col]
            : kind === 'end'
              ? colLeft[col] + colWidths[col] - w - 2
              : colLeft[col] + (colWidths[col] - w) / 2;
        return [
          item.id,
          {
            t: item,
            status: item.status ?? (kind === 'start' ? 'done' : 'queued'),
            kind,
            col,
            lane,
            x,
            y: lane * rowH + rowH / 2,
            w,
          },
        ];
      }),
    );

    const edges: PlacedEdge[] = [];
    valid.forEach((item) => {
      const to = nodes.get(item.id);
      if (!to) return;
      (deps.get(item.id) ?? []).forEach((depId) => {
        const from = nodes.get(depId);
        if (!from || from.col >= to.col) return;
        const x1 = from.x + from.w;
        const x2 = to.x - 1;
        const y1 = from.y;
        const y2 = to.y;
        let d: string;
        if (Math.abs(y1 - y2) < 1) {
          d = `M${x1} ${y1}H${x2 - 6}`;
        } else {
          const dir = y2 > y1 ? 1 : -1;
          const span = Math.min(x2 - x1, Math.max(28, (x2 - x1) / (to.col - from.col)));
          const bendX = Math.max(x1 + 5, x2 - Math.max(24, span / 2));
          d = `M${x1} ${y1}H${bendX - 4}Q${bendX} ${y1} ${bendX} ${y1 + dir * 4}V${y2 - dir * 4}Q${bendX} ${y2} ${bendX + 4} ${y2}H${x2 - 6}`;
        }
        const head = `M${x2 - 7} ${y2 - 4}L${x2} ${y2}L${x2 - 7} ${y2 + 4}Z`;
        const fromDone = from.status === 'done' || from.status === 'skipped';
        const state: 'live' | 'done' | 'next' =
          fromDone && (to.status === 'active' || to.status === 'waiting')
            ? 'live'
            : fromDone && to.status !== 'queued'
              ? 'done'
              : 'next';
        edges.push({ from, to, d, head, state });
      });
    });

    const totalW = colCount
      ? (colLeft[colCount - 1] ?? labelW) + (colWidths[colCount - 1] ?? 0) + 4
      : Math.max(labelW + 160, availW);
    const order = [...nodes.values()].sort((a, b) => a.col - b.col || a.lane - b.lane);
    const fitW = viewportW && totalW > availW ? Math.max(0.25, availW / totalW) : 1;
    const fitH = fitHeight && lanes.length ? Math.min(1, fitHeight / (lanes.length * rowH)) : 0;
    const fit = Math.max(fitW, fitH);

    return {
      nodes,
      edges,
      order,
      width: totalW,
      height: lanes.length * rowH,
      boxW,
      fit,
      pan: fit > fitW + 0.001,
    };
  }, [lanes, tasks, labelW, viewportW, rowH, fitHeight]);

  const [selected, setSelected] = React.useState<{
    kind: 'task' | 'lane';
    id: string;
    el: HTMLElement;
    kb?: boolean;
  } | null>(null);

  const closeSelected = React.useCallback(
    (restoreFocus?: boolean) => {
      setSelected((prev) => {
        if (restoreFocus && prev) requestAnimationFrame(() => prev.el.focus());
        if (prev?.kind === 'task') onSelect?.(null);
        return null;
      });
    },
    [onSelect],
  );

  const workNodes = [...layout.nodes.values()].filter((n) => n.kind === 'task' || n.kind === 'gate');
  const progressedFrom = new Set(layout.edges.filter((e) => e.to.status !== 'queued').map((e) => e.from.t.id));
  const doneCount = workNodes.filter(
    (n) => n.status === 'done' || n.status === 'skipped' || (n.status === 'failed' && progressedFrom.has(n.t.id)),
  ).length;

  const overallState: SwimlaneTaskStatus = workNodes.some((n) => n.status === 'failed' && !progressedFrom.has(n.t.id))
    ? 'failed'
    : workNodes.some((n) => n.status === 'waiting')
      ? 'waiting'
      : workNodes.some((n) => n.status === 'active')
        ? 'active'
        : workNodes.length && doneCount === workNodes.length
          ? 'done'
          : 'queued';

  const overallText: Record<SwimlaneTaskStatus, string> = {
    failed: '含驳回',
    waiting: '等待审批',
    active: '流转中',
    done: '已完结',
    queued: '待发起',
    skipped: '已跳过',
  };

  const activeLaneIds = new Set(workNodes.filter((n) => n.status === 'active').map((n) => n.t.lane));
  const selectedNode = selected?.kind === 'task' ? layout.nodes.get(selected.id) : undefined;
  const selectedLane = selected?.kind === 'lane' ? lanes.find((l) => l.id === selected.id) : undefined;

  return (
    <section ref={rootRef} data-slot="handoff-swimlanes" className={cn('ui-hs', className)} aria-label={title}>
      <div className="ui-hs__head">
        <b className="ui-hs__title" dir="auto">
          {title}
        </b>
        {workNodes.length > 0 ? (
          <span className="ui-hs__sum">
            <span className="ui-hs__count">
              {doneCount} / {workNodes.length} 节点
            </span>
            <span className="ui-hs__state" data-state={overallState} role="status">
              {overallState === 'active' ? <span className="ui-hs__pulse" aria-hidden="true" /> : null}
              {overallText[overallState]}
            </span>
          </span>
        ) : null}
      </div>

      <div ref={scrollRef} className="ui-hs__scroll" data-narrow={isNarrow ? '' : undefined} data-pan={layout.pan ? '' : undefined}>
        {lanes.length > 0 ? (
          <div
            className="ui-hs__canvas"
            style={
              {
                width: layout.width,
                height: layout.height,
                zoom: layout.fit < 1 ? layout.fit : undefined,
                '--ui-hs-label': `${labelW}px`,
              } as React.CSSProperties
            }
          >
            {lanes.map((lane) => {
              const color = laneColors.get(lane.id);
              const laneTasks = workNodes.filter((n) => n.t.lane === lane.id);
              return (
                <div key={lane.id} className="ui-hs__lane" style={{ height: rowH }}>
                  <button
                    type="button"
                    className="ui-hs__lane-btn"
                    aria-label={`${lane.name}${lane.role ? `，${lane.role}` : ''}，共 ${laneTasks.length} 个节点`}
                    aria-expanded={selected?.kind === 'lane' && selected.id === lane.id}
                    onClick={(e) => {
                      const el = e.currentTarget;
                      setSelected((prev) =>
                        prev?.kind === 'lane' && prev.id === lane.id ? null : { kind: 'lane', id: lane.id, el },
                      );
                    }}
                  >
                    <LaneMark lane={lane} busy={activeLaneIds.has(lane.id)} color={color} />
                    {!isNarrow ? (
                      <span className="ui-hs__lane-text">
                        <span className="ui-hs__lane-name" dir="auto">
                          {lane.name}
                        </span>
                        {lane.role ? (
                          <span className="ui-hs__lane-role" dir="auto">
                            {lane.role}
                          </span>
                        ) : null}
                      </span>
                    ) : null}
                  </button>
                </div>
              );
            })}

            {layout.nodes.size === 0 ? (
              <p className="ui-hs__empty ui-hs__empty--over">当前暂无泳道流转任务</p>
            ) : null}

            <svg className="ui-hs__edges" width={layout.width} height={layout.height} viewBox={`0 0 ${layout.width} ${layout.height}`} aria-hidden="true">
              {layout.edges.map((edge, idx) => (
                <g
                  key={`${edge.from.t.id}-${edge.to.t.id}`}
                  className="ui-hs__edge"
                  data-state={edge.state}
                  style={
                    {
                      '--ui-hs-c': edge.to.status === 'waiting' ? 'var(--ui-hs-warn)' : laneColors.get(edge.to.t.lane),
                      '--ui-hs-i': edge.from.col,
                    } as React.CSSProperties
                  }
                >
                  <path d={edge.d} pathLength={1} />
                  {edge.state === 'live' ? <SwimlaneLight d={edge.d} delay={(idx % 3) * 300} /> : null}
                </g>
              ))}
              {layout.edges.map((edge) => (
                <g
                  key={`h-${edge.from.t.id}-${edge.to.t.id}`}
                  className="ui-hs__edge ui-hs__edge--head"
                  data-state={edge.state}
                  style={
                    {
                      '--ui-hs-c': edge.to.status === 'waiting' ? 'var(--ui-hs-warn)' : laneColors.get(edge.to.t.lane),
                      '--ui-hs-i': edge.from.col,
                    } as React.CSSProperties
                  }
                >
                  <path className="ui-hs__knock" d={edge.head} />
                  <path className="ui-hs__head" d={edge.head} />
                </g>
              ))}
            </svg>

            <svg className="ui-hs__edges ui-hs__dots" width={layout.width} height={layout.height} viewBox={`0 0 ${layout.width} ${layout.height}`} aria-hidden="true">
              {[...new Map(layout.edges.filter((e) => e.from.kind !== 'start' && e.from.kind !== 'gate').map((e) => [e.from.t.id, e])).values()].map(
                (edge) => {
                  const liveEdge = layout.edges.find((e) => e.from === edge.from && e.state === 'live');
                  return (
                    <circle
                      key={edge.from.t.id}
                      className="ui-hs__dot"
                      cx={edge.from.x + edge.from.w}
                      cy={edge.from.y}
                      r={3.25}
                      data-state={
                        liveEdge
                          ? 'live'
                          : edge.from.status === 'done' || edge.from.status === 'skipped'
                            ? 'done'
                            : 'next'
                      }
                      style={
                        {
                          '--ui-hs-i': edge.from.col,
                          '--ui-hs-c': liveEdge
                            ? liveEdge.to.status === 'waiting'
                              ? 'var(--ui-hs-warn)'
                              : laneColors.get(liveEdge.to.t.lane)
                            : undefined,
                        } as React.CSSProperties
                      }
                    />
                  );
                },
              )}
            </svg>

            {layout.order.map((node) => {
              const lane = lanes[node.lane];
              const color = laneColors.get(lane.id);
              const isOpen = selected?.kind === 'task' && selected.id === node.t.id;
              return (
                <button
                  key={node.t.id}
                  type="button"
                  className="ui-hs__node"
                  data-kind={node.kind}
                  data-status={node.status}
                  data-open={isOpen ? '' : undefined}
                  style={
                    {
                      left: node.x,
                      top: node.y,
                      width: node.kind === 'task' ? layout.boxW : undefined,
                      '--ui-hs-c': color,
                      '--ui-hs-i': node.col,
                    } as React.CSSProperties
                  }
                  aria-expanded={isOpen}
                  aria-label={`${node.t.title}，${lane.name}，${STATUS_LABELS[node.status]}`}
                  onClick={(e) => {
                    const el = e.currentTarget;
                    const next = isOpen ? null : { kind: 'task' as const, id: node.t.id, el, kb: e.detail === 0 };
                    setSelected(next);
                    onSelect?.(next ? node.t : null);
                  }}
                >
                  {node.kind === 'task' ? (
                    <span className="ui-hs__box-text" dir="auto">
                      {node.status === 'active' ? (
                        <LaneMark lane={lane} busy color={color} />
                      ) : (
                        <TaskStatusGlyph status={node.status} />
                      )}
                      {node.t.title}
                    </span>
                  ) : node.kind === 'gate' ? (
                    <>
                      <span className="ui-hs__diamond">
                        <TaskStatusGlyph status={node.status} />
                      </span>
                      <span className="ui-hs__gate-text" dir="auto">
                        {node.t.title}
                      </span>
                    </>
                  ) : (
                    <span className="ui-hs__event" />
                  )}
                </button>
              );
            })}
          </div>
        ) : (
          <p className="ui-hs__empty">暂无泳道数据</p>
        )}
      </div>

      {selectedNode && selected ? (
        <SwimlanePopover
          anchor={selected.el}
          bounds={rootRef}
          clip={scrollRef}
          label={selectedNode.t.title}
          focusIn={selected.kb}
          onClose={closeSelected}
        >
          {(() => {
            const lane = lanes[selectedNode.lane];
            const color = laneColors.get(lane.id);
            const fromNodes = layout.edges.filter((e) => e.to === selectedNode).map((e) => e.from);
            const toNodes = layout.edges.filter((e) => e.from === selectedNode).map((e) => e.to);
            const renderPeople = (list: PlacedNode[]) =>
              [...new Set(list.map((x) => x.t.lane))].map((lid) => {
                const hit = lanes.find((l) => l.id === lid)!;
                return (
                  <span key={lid} className="ui-hs__card-who">
                    <LaneMark lane={hit} color={laneColors.get(lid)} />
                    <span dir="auto">{hit.name}</span>
                  </span>
                );
              });
            const kindText =
              selectedNode.kind === 'gate'
                ? '审批关口'
                : selectedNode.kind === 'start'
                  ? '发起'
                  : selectedNode.kind === 'end'
                    ? '办结'
                    : '处理节点';
            const canDecide = selectedNode.kind === 'gate' && selectedNode.status === 'waiting';

            return (
              <>
                <div className="ui-hs__card-top">
                  <span className="ui-hs__chip">{kindText}</span>
                  {selectedNode.kind === 'task' || selectedNode.kind === 'gate' ? (
                    <span className="ui-hs__chip" data-status={selectedNode.status}>
                      {STATUS_LABELS[selectedNode.status]}
                    </span>
                  ) : null}
                  {selectedNode.t.duration ? <span className="ui-hs__card-time">{selectedNode.t.duration}</span> : null}
                  <button type="button" className="ui-hs__card-close" aria-label="关闭" onClick={() => closeSelected(true)}>
                    <CloseGlyph />
                  </button>
                </div>
                <p className="ui-hs__card-title" dir="auto">
                  {selectedNode.t.title}
                </p>
                <p className="ui-hs__card-row">
                  <span className="ui-hs__card-who">
                    <LaneMark lane={lane} busy={selectedNode.status === 'active'} color={color} />
                    <span dir="auto">{lane.name}</span>
                  </span>
                  {lane.role ? <span className="ui-hs__card-muted">{lane.role}</span> : null}
                </p>
                {selectedNode.t.detail ? (
                  <p className="ui-hs__card-text" dir="auto">
                    {selectedNode.t.detail}
                  </p>
                ) : null}
                {fromNodes.length || toNodes.length ? (
                  <dl className="ui-hs__card-flow">
                    {fromNodes.length ? (
                      <div>
                        <dt>来自</dt>
                        <dd>{renderPeople(fromNodes)}</dd>
                      </div>
                    ) : null}
                    {toNodes.length ? (
                      <div>
                        <dt>
                          流向 <ArrowGlyph />
                        </dt>
                        <dd>{renderPeople(toNodes)}</dd>
                      </div>
                    ) : null}
                  </dl>
                ) : null}
                {canDecide && (onApprove || onReject) ? (
                  <div className="ui-hs__card-actions">
                    {onReject ? (
                      <button
                        type="button"
                        className="ui-hs__btn"
                        onClick={() => {
                          onReject(selectedNode.t);
                          closeSelected(true);
                        }}
                      >
                        驳回
                      </button>
                    ) : null}
                    {onApprove ? (
                      <button
                        type="button"
                        className="ui-hs__btn ui-hs__btn--primary"
                        onClick={() => {
                          onApprove(selectedNode.t);
                          closeSelected(true);
                        }}
                      >
                        同意放行
                      </button>
                    ) : null}
                  </div>
                ) : null}
              </>
            );
          })()}
        </SwimlanePopover>
      ) : null}

      {selectedLane && selected ? (
        <SwimlanePopover anchor={selected.el} bounds={rootRef} clip={scrollRef} label={selectedLane.name} onClose={closeSelected}>
          {(() => {
            const laneTasks = workNodes.filter((n) => n.t.lane === selectedLane.id);
            const inbound = layout.edges.filter((e) => e.to.t.lane === selectedLane.id && e.from.t.lane !== selectedLane.id).length;
            const outbound = layout.edges.filter((e) => e.from.t.lane === selectedLane.id && e.to.t.lane !== selectedLane.id).length;
            const kind = selectedLane.kind ?? 'agent';
            return (
              <>
                <div className="ui-hs__card-top">
                  <span className="ui-hs__card-name">{selectedLane.name}</span>
                  <span className="ui-hs__chip">{KIND_LABELS[kind]}</span>
                  <button type="button" className="ui-hs__card-close" aria-label="关闭" onClick={() => closeSelected(true)}>
                    <CloseGlyph />
                  </button>
                </div>
                {selectedLane.role ? <p className="ui-hs__card-text">{selectedLane.role}</p> : null}
                <dl className="ui-hs__card-stats">
                  <div>
                    <dt>负责节点</dt>
                    <dd>{laneTasks.length} 个</dd>
                  </div>
                  <div>
                    <dt>交接流入 / 流出</dt>
                    <dd>
                      {inbound} / {outbound}
                    </dd>
                  </div>
                </dl>
              </>
            );
          })()}
        </SwimlanePopover>
      ) : null}
    </section>
  );
}
