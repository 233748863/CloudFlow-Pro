import * as React from 'react';
import { cn } from '@/lib/utils';

export type CrewNodeStatus = 'active' | 'idle' | 'paused' | 'waiting' | 'done' | 'failed';

export type CrewSteerAction =
  | 'pause'
  | 'resume'
  | 'stop'
  | 'retry'
  | 'message'
  | 'approve'
  | 'decline'
  | 'inspect';

export interface CrewNodeTool {
  name: string;
  logo: React.ReactNode;
}

export interface CrewNode {
  id: string;
  name: string;
  subtitle?: string;
  status: CrewNodeStatus;
  activity?: string;
  /** 0..1 进度/负载比例 */
  progress?: number;
  /** 可选进度项标题（默认「完成度」） */
  progressTitle?: string;
  /** 可选分母或自定义展示文本 */
  progressLabel?: string;
  task?: string;
  modelLogo?: React.ReactNode;
  logo?: React.ReactNode;
  started?: number;
  ended?: number;
  metricLabel?: string;
  metricValue?: string;
  tools?: CrewNodeTool[];
  last?: { from: string; text: string };
  /** 节点详情面板右侧主操作文案（用于 inspect 等） */
  inspectLabel?: string;
  /** 自定义节点弹窗操作按钮组（覆盖默认状态按钮） */
  customActions?: Array<{ action: CrewSteerAction; label: string; primary?: boolean }>;
  /** 自定义输入类按钮文案（默认「批注」） */
  messageLabel?: string;
  /** 自定义输入类文本框占位符 */
  messagePlaceholder?: string;
  /** 是否隐藏默认输入类按钮 */
  hideMessageAction?: boolean;
  children?: CrewNode[];
  /** 供调用方透传业务载荷 */
  payload?: unknown;
}

export interface CrewHandoff {
  id: string;
  from: string;
  to: string;
  label?: string;
}

export interface CrewProjectOption {
  id: string;
  name: string;
  working?: number;
  needsYou?: number;
}

export interface AgentCrewProps {
  root: CrewNode;
  handoffs?: CrewHandoff[];
  title?: string;
  unitLabel?: string;
  projects?: CrewProjectOption[];
  project?: string;
  onProjectChange?: (id: string) => void;
  onSteer?: (node: CrewNode, action: CrewSteerAction, message?: string) => void;
  onSelect?: (node: CrewNode) => void;
  /** 为活跃连线自动周期发射业务流光脉冲，默认开启 */
  autoPulse?: boolean;
  autoPulseMs?: number;
  className?: string;
}

const STATUS_LABELS: Record<CrewNodeStatus, string> = {
  active: '运行中',
  idle: '空闲',
  paused: '已暂停',
  waiting: '待处理',
  done: '已完成',
  failed: '异常',
};

const STEER_ANNOUNCEMENT: Record<CrewSteerAction, string> = {
  pause: '已暂停',
  resume: '已恢复',
  stop: '已终止',
  retry: '已重试',
  message: '已发送指令至',
  approve: '已同意',
  decline: '已驳回',
  inspect: '已打开详情',
};

const PIXEL_DELAYS = [0, 120, 240, 120, 240, 360, 240, 360, 480];

const BRANCH_PALETTE = [
  'rgba(166, 81, 240, 0.85)',
  'rgba(20, 179, 240, 0.85)',
  'rgba(95, 200, 138, 0.9)',
  'rgba(238, 62, 158, 0.8)',
  'rgba(94, 106, 210, 0.85)',
  'rgba(20, 160, 150, 0.85)',
];

const HOP_BASE_MS = 520;
const BEAM_LENGTH = 44;
const BEAM_LAYERS = 8;
const FLOOR_DURATION = 950;

function isResting(status: CrewNodeStatus): boolean {
  return status === 'idle' || status === 'done' || status === 'paused';
}

function flattenNodes(node: CrewNode): CrewNode[] {
  return [node, ...(node.children ?? []).flatMap(flattenNodes)];
}

function maxDepth(node: CrewNode): number {
  const children = node.children ?? [];
  if (!children.length) return 0;
  return Math.max(...children.map((c) => maxDepth(c) + 1));
}

function clampPercent(val?: number): number {
  return Math.round(Math.min(1, Math.max(0, Number.isFinite(val) ? Number(val) : 0)) * 100);
}

function prefersReducedMotion(): boolean {
  return typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

function pixelPattern(id: string): number[] {
  let seed = 0;
  for (const ch of id) seed = (seed * 31 + ch.charCodeAt(0)) >>> 0;
  for (let i = 0; i < 64; i++) {
    const bits = (seed >> (i % 26)) & 63;
    const grid = [0, 1, 2].flatMap((row) => {
      const side = (bits >> (row * 2)) & 1;
      const mid = (bits >> (row * 2 + 1)) & 1;
      return [side, mid, side];
    });
    if (grid.filter(Boolean).length >= 5) return grid;
    seed = (seed * 1103515245 + 12345) >>> 0;
  }
  return [1, 0, 1, 0, 1, 0, 1, 0, 1];
}

function formatDuration(ms: number): string {
  const sec = Math.max(0, Math.round(ms / 1000));
  if (sec < 60) return `${sec}秒`;
  const min = Math.floor(sec / 60);
  if (min < 60) return `${min}分${String(sec % 60).padStart(2, '0')}秒`;
  const hr = Math.floor(min / 60);
  return hr < 24 ? `${hr}时${String(min % 60).padStart(2, '0')}分` : `${Math.floor(hr / 24)}天${hr % 24}时`;
}

function StatusGlyph({ status }: { status: CrewNodeStatus }) {
  if (status === 'active') {
    return (
      <svg className="ui-acr__spin" width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <circle cx="12" cy="12" r="8.5" stroke="currentColor" strokeOpacity="0.25" strokeWidth="2.5" />
        <path d="M12 3.5A8.5 8.5 0 0 1 20.5 12" stroke="currentColor" strokeLinecap="round" strokeWidth="2.5" />
      </svg>
    );
  }
  if (status === 'done') {
    return (
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M5 14L8.5 17.5L19 6.5" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="2.4" />
      </svg>
    );
  }
  if (status === 'failed') {
    return (
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path
          d="M13.9248 21H10.0752C5.44476 21 3.12955 21 2.27636 19.4939C1.42317 17.9879 2.60736 15.9914 4.97574 11.9985L6.90057 8.75333C9.17559 4.91778 10.3131 3 12 3C13.6869 3 14.8244 4.91777 17.0994 8.75332L19.0243 11.9985C21.3926 15.9914 22.5768 17.9879 21.7236 19.4939C20.8704 21 18.5552 21 13.9248 21Z"
          stroke="currentColor"
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeWidth="2"
        />
        <path d="M12 9V13" stroke="currentColor" strokeLinecap="round" strokeWidth="2.2" />
        <path d="M12 16.8V17" stroke="currentColor" strokeLinecap="round" strokeWidth="2.6" />
      </svg>
    );
  }
  if (status === 'paused') {
    return (
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M9 6.5V17.5M15 6.5V17.5" stroke="currentColor" strokeLinecap="round" strokeWidth="2.6" />
      </svg>
    );
  }
  if (status === 'waiting') {
    return (
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path
          d="M22 12C22 17.5228 17.5228 22 12 22C6.47715 22 2 17.5228 2 12C2 6.47715 6.47715 2 12 2C17.5228 2 22 6.47715 22 12Z"
          stroke="currentColor"
          strokeWidth="2"
        />
        <path d="M12 7.5V12L14.5 14.5" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" />
      </svg>
    );
  }
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="12" cy="12" r="3.5" fill="currentColor" />
    </svg>
  );
}

function HandoffArrowGlyph() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M5 5V10.5C5 12.433 6.567 14 8.5 14H19M19 14L15 10M19 14L15 18" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
    </svg>
  );
}

function FolderGlyph() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M2.5 7.5C2.5 6.12 3.62 5 5 5H8.9C9.5 5 10.07 5.27 10.45 5.74L11.6 7.2C11.98 7.67 12.55 7.94 13.15 7.94H19C20.38 7.94 21.5 9.06 21.5 10.44V16.5C21.5 17.88 20.38 19 19 19H5C3.62 19 2.5 17.88 2.5 16.5V7.5Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function ChevronGlyph() {
  return (
    <svg className="ui-acr__chev" width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M18 9C18 9 13.58 15 12 15C10.42 15 6 9 6 9" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
    </svg>
  );
}

function CheckGlyph() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M5 14L8.5 17.5L19 6.5" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="2.2" />
    </svg>
  );
}

interface HopPath {
  d?: string;
  back: boolean;
  color?: string;
}

function HandoffLight({
  hops,
  onArrive,
  onDone,
}: {
  hops: HopPath[];
  onArrive: () => void;
  onDone: () => void;
}) {
  const pathRefs = React.useRef<(SVGPathElement | null)[][]>([]);
  const doneRef = React.useRef(onDone);
  doneRef.current = onDone;
  const arriveRef = React.useRef(onArrive);
  arriveRef.current = onArrive;

  React.useEffect(() => {
    let offsetMs = 0;
    const animations: Animation[] = [];

    hops.forEach((hop, hopIdx) => {
      const segs = (pathRefs.current[hopIdx] ?? []).filter(Boolean) as SVGPathElement[];
      if (!segs.length || typeof segs[0].animate !== 'function') return;
      const totalLen = segs[0].getTotalLength();
      const dur = Math.max(380, Math.min(HOP_BASE_MS * 1.4, (totalLen / 160) * HOP_BASE_MS));

      segs.forEach((el, layerIdx) => {
        const dashLen = (BEAM_LENGTH * (BEAM_LAYERS - layerIdx)) / BEAM_LAYERS;
        el.style.strokeDasharray = `${dashLen} ${totalLen + 88}`;
        const toOffset = (pos: number) => -(pos - dashLen / 2);
        const endPos = totalLen + BEAM_LENGTH / 2;
        animations.push(
          el.animate(
            [
              { strokeDashoffset: toOffset(hop.back ? endPos : -22), opacity: 1 },
              { strokeDashoffset: toOffset(hop.back ? -22 : endPos), opacity: 1 },
            ],
            {
              duration: dur,
              delay: offsetMs,
              easing: 'cubic-bezier(0.45, 0, 0.3, 1)',
              fill: 'both',
            },
          ),
        );
      });
      offsetMs += dur - 80;
    });

    const lastAnim = animations[animations.length - 1];
    if (!lastAnim) {
      arriveRef.current();
      doneRef.current();
      return;
    }

    const arriveTimer = window.setTimeout(() => arriveRef.current(), Math.max(0, offsetMs + 80 - 120));
    lastAnim.onfinish = () => doneRef.current();

    return () => {
      window.clearTimeout(arriveTimer);
      animations.forEach((a) => a.cancel());
    };
  }, []);

  return (
    <g className="ui-acr__light">
      {hops.map((hop, hopIdx) =>
        hop.d
          ? Array.from({ length: BEAM_LAYERS }, (_, layerIdx) => (
              <path
                key={`${hopIdx}-${layerIdx}`}
                ref={(el) => {
                  (pathRefs.current[hopIdx] ??= [])[layerIdx] = el;
                }}
                d={hop.d}
                style={{ '--ui-acr-lc': hop.color } as React.CSSProperties}
              />
            ))
          : null,
      )}
    </g>
  );
}

const WAVE_OUTER = {
  k: 1,
  v1: [926.8, 565.8],
  c: [302.1, 297.3],
  l: [291.3, 291.3],
  bottom: 1222.8,
  r: [3155.8, 361.3],
  v4: [2493.8, 565.8],
  v3: [2189.3, 565.8],
  m2: [1898.8, 428.8],
  m1: [1510.8, 428.8],
  v2: [1230.8, 565.8],
};

const WAVE_INNER = {
  k: 0.8427,
  v1: [781.039, 476.815],
  c: [254.588, 250.543],
  l: [245.486, 245.486],
  bottom: 1030.49,
  r: [2659.48, 304.477],
  v4: [2101.59, 476.815],
  v3: [1844.98, 476.815],
  m2: [1600.17, 361.361],
  m1: [1273.19, 361.361],
  v2: [1037.23, 476.815],
};

function buildWavePath(cfg: typeof WAVE_OUTER, phase: number): string {
  const amp = {
    l: 110 * Math.sin(phase),
    m: -110 * Math.sin(phase + 0.5),
    r: 110 * Math.sin(phase + 1),
    vL: 80 * Math.sin(phase + Math.PI / 2 + 0.25),
    vR: 80 * Math.sin(phase - Math.PI / 2 + 0.75),
  };
  const y = (pt: number[], delta: number) => (pt[1] + delta * cfg.k).toFixed(1);
  return `M${cfg.v1[0]} ${y(cfg.v1, amp.vL)}C${cfg.v1[0]} ${y(cfg.v1, amp.vL)} ${cfg.c[0]} ${y(cfg.c, amp.l)} ${cfg.l[0]} ${y(cfg.l, amp.l)}V${cfg.bottom}H${cfg.r[0]}V${y(cfg.r, amp.r)}L${cfg.v4[0]} ${y(cfg.v4, amp.vR)}H${cfg.v3[0]}V${y(cfg.v3, amp.vR)}L${cfg.m2[0]} ${y(cfg.m2, amp.m)}H${cfg.m1[0]}V${y(cfg.m1, amp.m)}L${cfg.v2[0]} ${y(cfg.v2, amp.vL)}H${cfg.v1[0]}V${y(cfg.v1, amp.vL)}Z`;
}

let floorUid = 0;

function GradientFloorGlow({ side }: { side: 'top' | 'left' | 'bottom' }) {
  const gradId = React.useRef(`ui-acr-gf-${++floorUid}`).current;
  const colorPathRef = React.useRef<SVGPathElement | null>(null);
  const lightPathRef = React.useRef<SVGPathElement | null>(null);

  React.useEffect(() => {
    let raf = 0;
    const t0 = performance.now();
    const tick = (now: number) => {
      const phase = ((now - t0) / 1100) * Math.PI * 2;
      colorPathRef.current?.setAttribute('d', buildWavePath(WAVE_OUTER, phase));
      lightPathRef.current?.setAttribute('d', buildWavePath(WAVE_INNER, phase));
      if (now - t0 < FLOOR_DURATION) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, []);

  return (
    <span className="ui-acr__got" data-side={side} aria-hidden="true">
      <span className="ui-acr__floor">
        <span className="ui-acr__floor-turn">
          <span className="ui-acr__floor-rise">
            <span className="ui-acr__gf ui-acr__gf--color">
              <span className="ui-acr__gf-bleed">
                <svg viewBox="0 0 3447.1 1514.1" preserveAspectRatio="none">
                  <defs>
                    <linearGradient id={`${gradId}-fill`} x1="1723.8" y1="423.3" x2="1723.8" y2="894.3" gradientUnits="userSpaceOnUse">
                      <stop style={{ stopColor: 'var(--ui-acr-floor-1)' }} />
                      <stop offset="0.302885" style={{ stopColor: 'var(--ui-acr-floor-2)' }} />
                      <stop offset="0.673077" style={{ stopColor: 'var(--ui-acr-floor-3)' }} />
                    </linearGradient>
                  </defs>
                  <path ref={colorPathRef} d={buildWavePath(WAVE_OUTER, 0)} fill={`url(#${gradId}-fill)`} />
                </svg>
              </span>
            </span>
            <span className="ui-acr__gf ui-acr__gf--light">
              <span className="ui-acr__gf-bleed">
                <svg viewBox="0 0 2904.96 1275.97" preserveAspectRatio="none">
                  <path ref={lightPathRef} d={buildWavePath(WAVE_INNER, 0)} fill="#fff" fillOpacity="0.8" />
                </svg>
              </span>
            </span>
          </span>
        </span>
      </span>
    </span>
  );
}

interface NodeDetailPopoverProps {
  node: CrewNode;
  color?: string;
  at: { x: number; y: number; w: number; up: boolean } | null;
  onClose: () => void;
  onSteer?: (action: CrewSteerAction, message?: string) => void;
}

const NodeDetailPopover = React.forwardRef<HTMLDivElement, NodeDetailPopoverProps>(
  ({ node, color, at, onClose, onSteer }, ref) => {
    const [composing, setComposing] = React.useState(false);
    const [note, setNote] = React.useState('');
    const inputRef = React.useRef<HTMLInputElement | null>(null);

    React.useEffect(() => {
      if (composing) inputRef.current?.focus();
    }, [composing]);

    const actions: Array<{ action: CrewSteerAction; label: string; primary?: boolean }> =
      node.customActions ??
      (node.status === 'waiting'
        ? [
            { action: 'decline', label: '驳回' },
            { action: 'approve', label: '同意', primary: true },
          ]
        : node.status === 'active'
          ? [
              { action: 'inspect', label: node.inspectLabel || '查看详情', primary: true },
              { action: 'pause', label: '暂停' },
            ]
          : node.status === 'paused'
            ? [
                { action: 'stop', label: '终止' },
                { action: 'resume', label: '恢复', primary: true },
              ]
            : node.status === 'failed'
              ? [{ action: 'retry', label: '重试处理', primary: true }]
              : [{ action: 'inspect', label: node.inspectLabel || '打开页面', primary: true }]);

    const liveElapsed = node.started !== undefined && node.ended === undefined && !isResting(node.status);
    const [now, setNow] = React.useState(() => Date.now());
    React.useEffect(() => {
      if (!liveElapsed) return;
      const timer = window.setInterval(() => setNow(Date.now()), 1000);
      return () => window.clearInterval(timer);
    }, [liveElapsed]);

    const durationText =
      node.started === undefined ? undefined : formatDuration((node.ended ?? (liveElapsed ? now : node.started)) - node.started);

    return (
      <div
        ref={ref}
        className="ui-acr__panel"
        popover="manual"
        role="dialog"
        aria-label={`${node.name} 详情`}
        data-up={at?.up ? '' : undefined}
        style={
          {
            left: at?.x ?? 0,
            top: at?.y ?? 0,
            width: at ? Math.max(304, at.w) : undefined,
            visibility: at ? undefined : 'hidden',
            '--ui-acr-c': color,
          } as React.CSSProperties
        }
        onKeyDown={(e) => {
          if (e.key === 'Escape') {
            e.stopPropagation();
            onClose();
          }
        }}
      >
        <div className="ui-acr__panel-head">
          <span className="ui-acr__panel-name" dir="auto">
            {node.name}
          </span>
          <button type="button" className="ui-acr__panel-close" aria-label="关闭" onClick={onClose}>
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M18 6L6 18M6 6L18 18" stroke="currentColor" strokeLinecap="round" strokeWidth="2" />
            </svg>
          </button>
        </div>

        {node.task ? (
          <p className="ui-acr__panel-task" dir="auto" title={node.task}>
            {node.task}
          </p>
        ) : null}

        {node.subtitle ? (
          <div className="ui-acr__panel-tools">
            <span className="ui-acr__chip" title={node.subtitle}>
              {node.modelLogo ? (
                <span className="ui-acr__chip-logo" aria-hidden="true">
                  {node.modelLogo}
                </span>
              ) : null}
              <span dir="auto">{node.subtitle}</span>
            </span>
          </div>
        ) : null}

        {durationText || node.metricValue !== undefined || node.progress !== undefined ? (
          <dl className="ui-acr__usage">
            {durationText ? (
              <div>
                <dt>{liveElapsed ? '持续时长' : '耗时'}</dt>
                <dd>{durationText}</dd>
              </div>
            ) : null}
            {node.metricValue !== undefined ? (
              <div>
                <dt>{node.metricLabel || '核心指标'}</dt>
                <dd>{node.metricValue}</dd>
              </div>
            ) : null}
            {node.progress !== undefined ? (
              <div>
                <dt>{node.progressTitle || '完成度'}</dt>
                <dd>{node.progressLabel || `${clampPercent(node.progress)}%`}</dd>
              </div>
            ) : null}
          </dl>
        ) : null}

        {node.tools && node.tools.length > 0 ? (
          <div className="ui-acr__panel-tools">
            {node.tools.map((tool) => (
              <span className="ui-acr__chip" key={tool.name}>
                <span className="ui-acr__chip-logo" aria-hidden="true">
                  {tool.logo}
                </span>
                <span dir="auto">{tool.name}</span>
              </span>
            ))}
          </div>
        ) : null}

        {node.last ? (
          <p className="ui-acr__panel-last" dir="auto">
            <HandoffArrowGlyph />
            <span>
              <b>{node.last.from}</b> {node.last.text}
            </span>
          </p>
        ) : null}

        {onSteer ? (
          composing ? (
            <form
              className="ui-acr__say"
              onSubmit={(e) => {
                e.preventDefault();
                if (!note.trim()) return;
                onSteer('message', note.trim());
                setNote('');
                setComposing(false);
              }}
            >
              <input
                ref={inputRef}
                className="ui-acr__say-input"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder={node.messagePlaceholder || `向「${node.name}」发送批注或催办…`}
                aria-label={`${node.messageLabel || '批注'} ${node.name}`}
                onKeyDown={(e) => {
                  if (e.key === 'Escape') {
                    e.stopPropagation();
                    setComposing(false);
                  }
                }}
              />
              <button type="submit" className="ui-acr__btn" data-primary="" data-icon="" aria-label="发送" disabled={!note.trim()}>
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                  <path d="M12 19V5M12 5L6 11M12 5L18 11" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="2.2" />
                </svg>
              </button>
            </form>
          ) : (
            <div className="ui-acr__acts">
              {!node.hideMessageAction ? (
                <button type="button" className="ui-acr__btn" onClick={() => setComposing(true)}>
                  {node.messageLabel || '批注'}
                </button>
              ) : null}
              {actions.map((act) => (
                <button
                  key={act.action}
                  type="button"
                  className="ui-acr__btn"
                  data-primary={act.primary ? '' : undefined}
                  onClick={() => onSteer(act.action)}
                >
                  {act.label}
                </button>
              ))}
            </div>
          )
        ) : null}
      </div>
    );
  },
);
NodeDetailPopover.displayName = 'NodeDetailPopover';

function ProjectSwitcher({
  projects,
  value,
  onChange,
}: {
  projects: CrewProjectOption[];
  value: string;
  onChange: (id: string) => void;
}) {
  const [open, setOpen] = React.useState(false);
  const [highlight, setHighlight] = React.useState(0);
  const btnRef = React.useRef<HTMLButtonElement | null>(null);
  const menuRef = React.useRef<HTMLDivElement | null>(null);
  const listId = React.useId();
  const current = projects.find((p) => p.id === value) ?? projects[0];

  React.useEffect(() => {
    if (!open) return;
    setHighlight(Math.max(0, projects.findIndex((p) => p.id === current.id)));
    menuRef.current?.focus();
    const onPointerDown = (evt: PointerEvent) => {
      const target = evt.target as Node;
      if (!menuRef.current?.contains(target) && !btnRef.current?.contains(target)) {
        setOpen(false);
      }
    };
    document.addEventListener('pointerdown', onPointerDown);
    return () => document.removeEventListener('pointerdown', onPointerDown);
  }, [open, projects, current.id]);

  const pick = (item: CrewProjectOption) => {
    setOpen(false);
    btnRef.current?.focus();
    if (item.id !== value) onChange(item.id);
  };

  return (
    <div className="ui-acr__proj">
      <button
        ref={btnRef}
        type="button"
        className="ui-acr__proj-btn"
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
            e.preventDefault();
            setOpen(true);
          }
        }}
      >
        <FolderGlyph />
        <span className="ui-acr__proj-name" dir="auto">
          {current.name}
        </span>
        <ChevronGlyph />
      </button>

      {open ? (
        <div
          ref={menuRef}
          className="ui-acr__proj-menu"
          role="listbox"
          tabIndex={-1}
          aria-label="切换视角"
          aria-activedescendant={`${listId}-${highlight}`}
          onKeyDown={(e) => {
            const len = projects.length;
            if (e.key === 'ArrowDown') setHighlight((v) => (v + 1) % len);
            else if (e.key === 'ArrowUp') setHighlight((v) => (v - 1 + len) % len);
            else if (e.key === 'Home') setHighlight(0);
            else if (e.key === 'End') setHighlight(len - 1);
            else if (e.key === 'Enter' || e.key === ' ') pick(projects[highlight]);
            else if (e.key === 'Escape') {
              setOpen(false);
              btnRef.current?.focus();
            } else if (e.key === 'Tab') {
              setOpen(false);
            } else return;
            if (e.key !== 'Tab') e.preventDefault();
          }}
        >
          {projects.map((item, idx) => (
            <div
              key={item.id}
              id={`${listId}-${idx}`}
              role="option"
              aria-selected={item.id === current.id}
              className="ui-acr__proj-item"
              data-hi={idx === highlight ? '' : undefined}
              onPointerMove={() => setHighlight(idx)}
              onClick={() => pick(item)}
            >
              <FolderGlyph />
              <span className="ui-acr__proj-label" dir="auto" title={item.name}>
                {item.name}
              </span>
              {item.needsYou ? (
                <span className="ui-acr__proj-meta" data-wait="">
                  {item.needsYou} 项待办
                </span>
              ) : item.working ? (
                <span className="ui-acr__proj-meta">{item.working} 运行中</span>
              ) : null}
              <span className="ui-acr__proj-check">{item.id === current.id ? <CheckGlyph /> : null}</span>
            </div>
          ))}
        </div>
      ) : null}
    </div>
  );
}

interface LinkGeometry {
  id: string;
  d: string;
  dot: [number, number];
  rest: boolean;
  color?: string;
}

interface ActiveLightRun {
  key: string;
  hops: Array<{ id: string; back: boolean }>;
  to: string;
}

export function AgentCrew({
  root,
  handoffs = [],
  title = '实时协同拓扑',
  unitLabel = '节点',
  projects,
  project,
  onProjectChange,
  onSteer,
  onSelect,
  autoPulse = true,
  autoPulseMs = 2600,
  className,
}: AgentCrewProps) {
  const treeRef = React.useRef<HTMLDivElement | null>(null);
  const allNodes = React.useMemo(() => flattenNodes(root), [root]);

  const colorMap = React.useMemo(() => {
    const map = new Map<string, string>([[root.id, 'var(--ui-acr-blue)']]);
    (root.children ?? []).forEach((child, idx) => {
      const col = BRANCH_PALETTE[idx % BRANCH_PALETTE.length];
      flattenNodes(child).forEach((n) => map.set(n.id, col));
    });
    return map;
  }, [root]);

  const parentMap = React.useMemo(() => {
    const map = new Map<string, string>();
    allNodes.forEach((n) => (n.children ?? []).forEach((c) => map.set(c.id, n.id)));
    return map;
  }, [allNodes]);

  const [sizeInfo, setSizeInfo] = React.useState<{ w: number; card: number; indent: number } | null>(null);
  const topChildren = root.children ?? [];
  const isWide =
    !sizeInfo ||
    sizeInfo.w >=
      topChildren.reduce((acc, child) => acc + sizeInfo.card + sizeInfo.indent * Math.max(1, maxDepth(child)), 0) +
        Math.max(0, topChildren.length - 1) * 8;

  const nodeElsRef = React.useRef<Map<string, HTMLDivElement>>(new Map());
  const [links, setLinks] = React.useState<LinkGeometry[]>([]);
  const [svgSize, setSvgSize] = React.useState({ w: 0, h: 0 });
  const prevSigRef = React.useRef('');

  const measureLinks = () => {
    const treeEl = treeRef.current;
    if (!treeEl) return;
    const baseRect = treeEl.getBoundingClientRect();
    const scale = treeEl.offsetWidth ? baseRect.width / treeEl.offsetWidth : 1;
    const relRect = (el: HTMLElement) => {
      const r = el.getBoundingClientRect();
      return {
        x: (r.left - baseRect.left) / scale,
        y: (r.top - baseRect.top) / scale,
        w: r.width / scale,
        h: r.height / scale,
      };
    };

    const nextLinks: LinkGeometry[] = [];
    const levelEl = treeEl.querySelector(':scope > .ui-acr__level') as HTMLElement | null;
    const levelTop = levelEl ? relRect(levelEl).y : null;

    const walk = (node: CrewNode, depth: number) => {
      const fromEl = nodeElsRef.current.get(node.id);
      for (const child of node.children ?? []) {
        const toEl = nodeElsRef.current.get(child.id);
        if (fromEl && toEl) {
          const fromBox = relRect(fromEl);
          const toBox = relRect(toEl);
          const edgeId = `${node.id}>${child.id}`;
          const rest = isResting(child.status);

          if (isWide && depth === 0) {
            const x1 = fromBox.x + fromBox.w / 2;
            const y1 = fromBox.y + fromBox.h;
            const x2 = toBox.x + toBox.w / 2;
            const y2 = toBox.y;
            const midY = Math.round(y1 + ((levelTop ?? y2) - y1) / 2);
            const dx = x2 - x1;
            const dir = Math.sign(dx);
            const r2 = Math.max(0, Math.min(8, Math.abs(dx) / 2, (y2 - midY) / 2));
            const r1 = Math.max(0, Math.min(8, Math.abs(dx) / 2 - r2, (midY - y1) / 2));
            const d =
              Math.abs(dx) < 12
                ? `M${x1} ${y1}V${y2}`
                : `M${x1} ${y1}V${midY - r1}Q${x1} ${midY} ${x1 + dir * r1} ${midY}H${x2 - dir * r2}Q${x2} ${midY} ${x2} ${midY + r2}V${y2}`;
            nextLinks.push({ id: edgeId, d, dot: [x1, y1], rest, color: colorMap.get(node.id) });
          } else {
            const x1 = fromBox.x + 17;
            const y1 = fromBox.y + fromBox.h;
            const x2 = toBox.x;
            const y2 = toBox.y + 25;
            const r = Math.max(0, Math.min(8, (x2 - x1) / 2, (y2 - y1) / 2));
            const d =
              x2 - x1 < 2 ? `M${x1} ${y1}V${toBox.y}` : `M${x1} ${y1}V${y2 - r}Q${x1} ${y2} ${x1 + r} ${y2}H${x2}`;
            nextLinks.push({ id: edgeId, d, dot: [x1, y1], rest, color: colorMap.get(node.id) });
          }
        }
        walk(child, depth + 1);
      }
    };
    walk(root, 0);

    const rects = [...nodeElsRef.current.values()].map(relRect);
    const width = Math.ceil(Math.max(treeEl.clientWidth, ...rects.map((r) => r.x + r.w), 0));
    const height = Math.ceil(Math.max(treeEl.clientHeight, ...rects.map((r) => r.y + r.h), 0));
    const sig = JSON.stringify([nextLinks, width, height]);
    if (sig !== prevSigRef.current) {
      prevSigRef.current = sig;
      setLinks(nextLinks);
      setSvgSize({ w: width, h: height });
    }
  };

  const measureRef = React.useRef(measureLinks);
  measureRef.current = measureLinks;

  React.useLayoutEffect(() => {
    measureRef.current();
  });

  React.useLayoutEffect(() => {
    const el = treeRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => {
      const style = getComputedStyle(el);
      setSizeInfo({
        w: el.offsetWidth,
        card: parseFloat(style.getPropertyValue('--ui-acr-card-w')) || 222,
        indent: parseFloat(style.getPropertyValue('--ui-acr-indent')) || 24,
      });
      measureRef.current();
    });
    ro.observe(el);
    document.fonts?.ready.then(() => measureRef.current());
    return () => ro.disconnect();
  }, []);

  // Handoff animations (explicit props + gentle automatic business pulse along real active edges)
  const [pulseHandoffs, setPulseHandoffs] = React.useState<CrewHandoff[]>([]);
  const pulseCounterRef = React.useRef(0);

  React.useEffect(() => {
    if (!autoPulse || prefersReducedMotion()) return;
    const candidateEdges: Array<{ from: string; to: string }> = [];
    for (const n of allNodes) {
      for (const c of n.children ?? []) {
        if (c.status === 'active' || c.status === 'waiting' || n.status === 'active') {
          candidateEdges.push({ from: n.id, to: c.id });
        }
      }
    }
    if (!candidateEdges.length) {
      for (const c of root.children ?? []) {
        candidateEdges.push({ from: root.id, to: c.id });
      }
    }
    if (!candidateEdges.length) return;

    const fireOnce = () => {
      const idx = pulseCounterRef.current++;
      const edge = candidateEdges[idx % candidateEdges.length];
      setPulseHandoffs((prev) => [...prev.slice(-6), { id: `auto-${project ?? 'root'}-${idx}`, from: edge.from, to: edge.to }]);
    };

    const initialTimer = window.setTimeout(fireOnce, 900);
    const interval = window.setInterval(fireOnce, autoPulseMs);
    return () => {
      window.clearTimeout(initialTimer);
      window.clearInterval(interval);
    };
  }, [autoPulse, autoPulseMs, allNodes, root, project]);

  const combinedHandoffs = React.useMemo(() => [...handoffs, ...pulseHandoffs], [handoffs, pulseHandoffs]);

  const seenHandoffsRef = React.useRef<Set<string> | null>(null);
  const lastProjectRef = React.useRef(project);
  const [activeLights, setActiveLights] = React.useState<ActiveLightRun[]>([]);
  const [arrivals, setArrivals] = React.useState<Record<string, { n: number; side: 'top' | 'left' | 'bottom' }>>({});
  const [liveMessage, setLiveMessage] = React.useState('');

  React.useEffect(() => {
    if (!seenHandoffsRef.current || lastProjectRef.current !== project) {
      lastProjectRef.current = project;
      seenHandoffsRef.current = new Set(handoffs.map((h) => h.id));
      setActiveLights([]);
      setArrivals({});
      return;
    }

    const fresh = combinedHandoffs.filter((h) => !seenHandoffsRef.current!.has(h.id));
    if (!fresh.length) return;
    fresh.forEach((h) => seenHandoffsRef.current!.add(h.id));

    const pathToRoot = (id: string) => {
      const chain = [id];
      for (let cur = parentMap.get(id); cur; cur = parentMap.get(cur)) chain.push(cur);
      return chain;
    };

    const findName = (id: string) => allNodes.find((n) => n.id === id)?.name;
    const runs: ActiveLightRun[] = [];
    for (const h of fresh) {
      if (!findName(h.from) || !findName(h.to)) continue;
      const fromChain = pathToRoot(h.from);
      const toChain = pathToRoot(h.to);
      const lca = fromChain.find((id) => toChain.includes(id)) ?? root.id;
      const hops: Array<{ id: string; back: boolean }> = [];
      for (let i = 0; fromChain[i] !== lca; i++) {
        hops.push({ id: `${fromChain[i + 1]}>${fromChain[i]}`, back: true });
      }
      const down = toChain.slice(0, toChain.indexOf(lca)).reverse();
      let cur = lca;
      for (const next of down) {
        hops.push({ id: `${cur}>${next}`, back: false });
        cur = next;
      }
      if (hops.length) runs.push({ key: h.id, hops, to: h.to });
    }

    const latest = fresh[fresh.length - 1];
    if (latest && latest.label) {
      setLiveMessage(`${findName(latest.from) ?? ''} 流转至 ${findName(latest.to) ?? ''}：${latest.label}`);
    }

    if (prefersReducedMotion()) {
      setArrivals((prev) => ({
        ...prev,
        ...Object.fromEntries(runs.map((r) => [r.to, { n: (prev[r.to]?.n ?? 0) + 1, side: 'bottom' as const }])),
      }));
    } else if (runs.length) {
      setActiveLights((prev) => [...prev, ...runs]);
    }
  }, [combinedHandoffs, handoffs, project, parentMap, allNodes, root.id]);

  const arrivalSide = (run: ActiveLightRun): 'top' | 'left' | 'bottom' => {
    const last = run.hops[run.hops.length - 1];
    if (!last || last.back) return 'bottom';
    const [fromId] = last.id.split('>');
    return isWide && fromId === root.id ? 'top' : 'left';
  };

  const handleArrive = (run: ActiveLightRun) => {
    setArrivals((prev) => ({
      ...prev,
      [run.to]: { n: (prev[run.to]?.n ?? 0) + 1, side: arrivalSide(run) },
    }));
  };

  const handleLightDone = (run: ActiveLightRun) => {
    setActiveLights((prev) => prev.filter((item) => item.key !== run.key));
  };

  // Detail popover state
  const [openId, setOpenId] = React.useState<string | null>(null);
  const openNode = openId ? allNodes.find((n) => n.id === openId) : undefined;
  const popoverRef = React.useRef<HTMLDivElement | null>(null);
  const [popPos, setPopPos] = React.useState<{ x: number; y: number; w: number; up: boolean } | null>(null);

  const toggleNode = (node: CrewNode) => {
    onSelect?.(node);
    setOpenId((prev) => (prev === node.id ? null : node.id));
  };

  const closePopover = () => {
    const id = openId;
    setOpenId(null);
    if (id) nodeElsRef.current.get(id)?.focus();
  };

  const positionPopover = () => {
    const anchor = openId ? nodeElsRef.current.get(openId) : undefined;
    const pop = popoverRef.current;
    if (!anchor || !pop) return;
    try {
      if (!pop.matches(':popover-open')) pop.showPopover?.();
    } catch {
      // Fallback for environments without native popover
    }
    const r = anchor.getBoundingClientRect();
    const popH = pop.offsetHeight || 220;
    const crewBox = treeRef.current?.closest('.ui-acr')?.getBoundingClientRect();
    const bottomBound = Math.min(window.innerHeight - 12, crewBox ? crewBox.bottom : Infinity);
    const topBound = Math.max(12, crewBox ? crewBox.top : -Infinity);
    const fitsBelow = r.bottom + 6 + popH <= bottomBound;
    const fitsAbove = r.top - 6 - popH >= topBound;
    const up = !fitsBelow && (fitsAbove || r.bottom + 6 + popH > window.innerHeight - 12);
    const nextW = Math.min(Math.max(304, Math.round(r.width)), Math.max(240, window.innerWidth - 24));
    const maxLeft = Math.max(12, window.innerWidth - nextW - 12);
    const nextPos = {
      x: Math.min(maxLeft, Math.max(12, Math.round(r.left))),
      y: Math.round(up ? r.top - 6 - popH : r.bottom + 6),
      w: nextW,
      up,
    };
    setPopPos((prev) =>
      prev && prev.x === nextPos.x && prev.y === nextPos.y && prev.w === nextPos.w && prev.up === nextPos.up
        ? prev
        : nextPos,
    );
  };

  React.useEffect(() => {
    setOpenId(null);
  }, [project]);

  const posRef = React.useRef(positionPopover);
  posRef.current = positionPopover;

  React.useLayoutEffect(() => {
    posRef.current();
  });

  React.useEffect(() => {
    if (!openId) {
      setPopPos(null);
      return;
    }
    const update = () => posRef.current();
    const onPointerDown = (evt: PointerEvent) => {
      const target = evt.target as Node;
      if (!popoverRef.current?.contains(target) && !nodeElsRef.current.get(openId)?.contains(target)) {
        setOpenId(null);
      }
    };
    window.addEventListener('scroll', update, true);
    window.addEventListener('resize', update);
    document.addEventListener('pointerdown', onPointerDown);
    return () => {
      window.removeEventListener('scroll', update, true);
      window.removeEventListener('resize', update);
      document.removeEventListener('pointerdown', onPointerDown);
    };
  }, [openId]);

  const [focusedId, setFocusedId] = React.useState(root.id);
  const rovingId = allNodes.some((n) => n.id === focusedId) ? focusedId : root.id;

  const handleNodeKeyDown = (evt: React.KeyboardEvent, node: CrewNode) => {
    if (evt.target !== evt.currentTarget) return;
    const idx = allNodes.findIndex((n) => n.id === node.id);
    const focusAt = (targetIdx: number) => {
      const hit = allNodes[(targetIdx + allNodes.length) % allNodes.length];
      setFocusedId(hit.id);
      nodeElsRef.current.get(hit.id)?.focus();
    };
    if (evt.key === 'ArrowRight' || evt.key === 'ArrowDown') focusAt(idx + 1);
    else if (evt.key === 'ArrowLeft' || evt.key === 'ArrowUp') focusAt(idx - 1);
    else if (evt.key === 'Home') focusAt(0);
    else if (evt.key === 'End') focusAt(allNodes.length - 1);
    else if (evt.key === 'Enter' || evt.key === ' ') toggleNode(node);
    else if (evt.key === 'Escape' && openId) closePopover();
    else return;
    evt.preventDefault();
  };

  const renderNodeCard = (node: CrewNode, depth: number) => {
    const pct = clampPercent(node.progress);
    const tone = pct >= 95 ? 'red' : pct >= 80 ? 'orange' : undefined;
    const compact = depth >= 2;
    const arrival = arrivals[node.id];

    return (
      <div
        className="ui-acr__node"
        data-status={node.status}
        data-rest={isResting(node.status) ? '' : undefined}
        data-small={compact ? '' : undefined}
        data-open={openId === node.id ? '' : undefined}
        aria-expanded={openId === node.id}
        aria-haspopup="dialog"
        style={{ '--ui-acr-c': colorMap.get(node.id) } as React.CSSProperties}
        ref={(el) => {
          if (el) nodeElsRef.current.set(node.id, el);
          else nodeElsRef.current.delete(node.id);
        }}
        tabIndex={node.id === rovingId ? 0 : -1}
        aria-label={`${node.name}：${STATUS_LABELS[node.status]}${node.activity ? `，${node.activity}` : ''}`}
        onFocus={(e) => {
          if (e.target === e.currentTarget) setFocusedId(node.id);
        }}
        onKeyDown={(e) => handleNodeKeyDown(e, node)}
        onClick={() => toggleNode(node)}
      >
        <div className="ui-acr__card">
          {arrival ? <GradientFloorGlow key={arrival.n} side={arrival.side} /> : null}

          <div className="ui-acr__top">
            <span className="ui-acr__avatar" aria-hidden="true">
              {node.logo ?? (
                <span className="ui-acr__mark" data-busy={node.status === 'active' ? '' : undefined}>
                  {pixelPattern(node.id).map((on, i) => (
                    <i key={i} data-on={on ? '' : undefined} style={{ animationDelay: `${PIXEL_DELAYS[i]}ms` }} />
                  ))}
                </span>
              )}
            </span>

            <span className="ui-acr__who">
              <span className="ui-acr__name" dir="auto" title={node.name}>
                {node.name}
              </span>
              {node.subtitle && !compact ? (
                <span className="ui-acr__model" title={node.subtitle}>
                  {node.subtitle}
                </span>
              ) : null}
            </span>

            <span
              className="ui-acr__status"
              data-status={node.status}
              data-icon={compact ? '' : undefined}
              title={compact ? STATUS_LABELS[node.status] : undefined}
            >
              <StatusGlyph status={node.status} />
              {!compact ? STATUS_LABELS[node.status] : null}
            </span>
          </div>

          <p className="ui-acr__act" dir="auto" data-live={node.status === 'active' ? '' : undefined} title={node.activity}>
            {node.activity ?? '\u00A0'}
          </p>

          {node.progress !== undefined ? (
            <div className="ui-acr__ctx" data-tone={tone}>
              <span className="ui-acr__meter" aria-hidden="true">
                <i style={{ width: `${pct}%` }} />
              </span>
              <span className="ui-acr__num">{node.progressLabel || `${pct}%`}</span>
            </div>
          ) : null}
        </div>

        {!compact && (node.tools?.length || node.last) ? (
          <div className="ui-acr__foot">
            {node.tools && node.tools.length > 0 ? (
              <span className="ui-acr__tools" aria-hidden="true">
                {(node.tools.length > 4 ? node.tools.slice(0, 3) : node.tools).map((tool, i) => (
                  <span className="ui-acr__tool" key={i} title={tool.name}>
                    {tool.logo}
                  </span>
                ))}
                {node.tools.length > 4 ? (
                  <span className="ui-acr__tool ui-acr__tool--more">+{node.tools.length - 3}</span>
                ) : null}
              </span>
            ) : null}
            {node.last ? (
              <span className="ui-acr__last" dir="auto" title={`${node.last.from}：${node.last.text}`}>
                <HandoffArrowGlyph />
                <b>{node.last.from}</b>
                <span>{node.last.text}</span>
              </span>
            ) : null}
          </div>
        ) : null}
      </div>
    );
  };

  const renderBranch = (node: CrewNode, depth: number) => (
    <div
      key={node.id}
      className="ui-acr__hang"
      role="treeitem"
      aria-label={node.name}
      style={depth === 1 ? ({ '--ui-acr-col': Math.max(1, maxDepth(node)) } as React.CSSProperties) : undefined}
    >
      {renderNodeCard(node, depth)}
      {node.children && node.children.length > 0 ? (
        <div className="ui-acr__below" role="group">
          {node.children.map((child) => renderBranch(child, depth + 1))}
        </div>
      ) : null}
    </div>
  );

  const activeCount = allNodes.filter((n) => n.status === 'active').length;
  const waitingCount = allNodes.filter((n) => n.status === 'waiting').length;

  const anchorDots = React.useMemo(() => {
    const map = new Map<string, { at: [number, number]; rest: boolean; color?: string }>();
    for (const link of links) {
      const k = link.dot.join(',');
      const prev = map.get(k);
      map.set(k, {
        at: link.dot,
        rest: prev ? prev.rest && link.rest : link.rest,
        color: link.color,
      });
    }
    return [...map.values()];
  }, [links]);

  const linkMap = React.useMemo(() => new Map(links.map((l) => [l.id, l])), [links]);

  return (
    <section
      data-slot="agent-crew"
      className={cn('ui-acr', className)}
      data-wide={isWide ? '' : undefined}
      aria-label={title}
    >
      <header className="ui-acr__bar">
        {projects && projects.length > 0 ? (
          <ProjectSwitcher
            projects={projects}
            value={project ?? projects[0].id}
            onChange={(id) => onProjectChange?.(id)}
          />
        ) : (
          <span className="ui-acr__title" dir="auto" title={title}>
            {title}
          </span>
        )}
        <span className="ui-acr__sum">
          {activeCount > 0 ? <span className="ui-acr__sum-run">{activeCount} 运行中</span> : null}
          {waitingCount > 0 ? <span className="ui-acr__sum-wait">{waitingCount} 待处理</span> : null}
          <span>
            共 {allNodes.length} 个{unitLabel}
          </span>
        </span>
      </header>

      <div ref={treeRef} className="ui-acr__tree" role="tree" aria-label={title}>
        <svg className="ui-acr__links" width={svgSize.w} height={svgSize.h} aria-hidden="true">
          {links.map((link) => (
            <path
              key={`${project ?? ''}:${link.id}`}
              d={link.d}
              pathLength={1}
              className="ui-acr__link"
              data-rest={link.rest ? '' : undefined}
              style={{ '--ui-acr-lc': link.color } as React.CSSProperties}
            />
          ))}
          {activeLights.map((run) => (
            <HandoffLight
              key={run.key}
              hops={run.hops.map((h) => ({
                d: linkMap.get(h.id)?.d,
                back: h.back,
                color: linkMap.get(h.id)?.color,
              }))}
              onArrive={() => handleArrive(run)}
              onDone={() => handleLightDone(run)}
            />
          ))}
        </svg>

        <svg className="ui-acr__links ui-acr__dots" width={svgSize.w} height={svgSize.h} aria-hidden="true">
          {anchorDots.map((dot) => (
            <circle
              key={dot.at.join(',')}
              cx={dot.at[0]}
              cy={dot.at[1]}
              r="3"
              className="ui-acr__dot"
              data-rest={dot.rest ? '' : undefined}
              style={{ '--ui-acr-lc': dot.color } as React.CSSProperties}
            />
          ))}
        </svg>

        <div key={`root-${project ?? ''}`} className="ui-acr__root" role="treeitem" aria-label={root.name}>
          {renderNodeCard(root, 0)}
        </div>

        {topChildren.length > 0 ? (
          <div key={`level-${project ?? ''}`} className="ui-acr__level" role="group">
            {topChildren.map((child) => renderBranch(child, 1))}
          </div>
        ) : null}

        {openNode ? (
          <NodeDetailPopover
            key={openNode.id}
            ref={popoverRef}
            node={openNode}
            color={colorMap.get(openNode.id)}
            at={popPos}
            onClose={closePopover}
            onSteer={
              onSteer
                ? (act, msg) => {
                    onSteer(openNode, act, msg);
                    setLiveMessage(`${STEER_ANNOUNCEMENT[act]} ${openNode.name}${msg ? `：${msg}` : ''}`);
                    if (act !== 'message') setOpenId(null);
                  }
                : undefined
            }
          />
        ) : null}
      </div>

      <div className="ui-acr__sr" aria-live="polite">
        {liveMessage}
      </div>
    </section>
  );
}
