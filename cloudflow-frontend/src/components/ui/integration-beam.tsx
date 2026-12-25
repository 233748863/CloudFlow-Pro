import * as React from 'react';
import { cn } from '@/lib/utils';

export interface BeamTool {
  name: string;
  subtitle?: string;
  logo: React.ReactNode;
}

export interface BeamCenter {
  name: string;
  logo?: React.ReactNode;
}

export interface IntegrationBeamProps {
  left: BeamTool[];
  right: BeamTool[];
  center?: BeamCenter;
  className?: string;
  label?: string;
}

const TRAVEL = 1500;
const STAGGER = 280;
const REST = 1500;
const MORPH = 460;
const FLASH = 1400;
const EASE = 'cubic-bezier(0.22, 1, 0.36, 1)';

const easeOut = (t: number) => 1 - (1 - t) ** 5;
const easeInOut = (t: number) => -(Math.cos(Math.PI * t) - 1) / 2;

interface Point {
  x: number;
  y: number;
}
type Curve = number[];

function ProductMark() {
  const petal = 'M24 24C17.6 19.6 16.4 9.4 24 3.5C31.6 9.4 30.4 19.6 24 24Z';
  return (
    <svg viewBox="0 0 48 48" aria-hidden="true">
      <g opacity="0.36">
        {[45, 135, 225, 315].map((r) => (
          <path key={r} d={petal} transform={`rotate(${r} 24 24)`} />
        ))}
      </g>
      {[0, 90, 180, 270].map((r) => (
        <path key={r} d={petal} transform={`rotate(${r} 24 24)`} />
      ))}
    </svg>
  );
}

export function IntegrationBeam({
  left,
  right,
  center = { name: 'CloudFlow Pro' },
  className,
  label,
}: IntegrationBeamProps) {
  const uid = 'ui-ib' + React.useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const tools = React.useMemo(() => [...left, ...right], [left, right]);
  const n = tools.length;
  const nLeft = left.length;

  const [off, setOff] = React.useState<ReadonlySet<number>>(() => new Set());
  const [focus, setFocus] = React.useState<number | null>(null);
  const [flash, setFlash] = React.useState<number | null>(null);
  const [syncing, setSyncing] = React.useState(false);
  const [announce, setAnnounce] = React.useState('');

  const rootRef = React.useRef<HTMLDivElement>(null);
  const sceneRef = React.useRef<HTMLDivElement>(null);
  const svgRef = React.useRef<SVGSVGElement>(null);
  const centerRef = React.useRef<HTMLDivElement>(null);
  const centerRingRef = React.useRef<HTMLSpanElement>(null);
  const chipRef = React.useRef<HTMLSpanElement>(null);
  const chipInnerRef = React.useRef<HTMLSpanElement>(null);
  const toolRefs = React.useRef<(HTMLButtonElement | null)[]>([]);
  const ringRefs = React.useRef<(HTMLSpanElement | null)[]>([]);
  const lineRefs = React.useRef<(SVGPathElement | null)[]>([]);
  const pulseRefs = React.useRef<(SVGGElement | null)[]>([]);
  const gradRefs = React.useRef<(SVGLinearGradientElement | null)[]>([]);
  const flashTimer = React.useRef(0);
  const offRef = React.useRef(off);
  offRef.current = off;

  const connected = n - off.size;
  const status = connected === 0 ? '全部已暂停' : syncing ? '实时流转同步中…' : `${connected} 大业务域在线`;

  React.useLayoutEffect(() => {
    const root = rootRef.current;
    const scene = sceneRef.current;
    const svg = svgRef.current;
    const hub = centerRef.current;
    if (!root || !scene || !svg || !hub) return;
    const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    let shown: Curve[] = [];
    let from: Curve[] = [];
    let to: Curve[] = [];
    let morphStart = 0;
    let lastPos: Point[] | null = null;
    let lastStack: boolean | null = null;
    const lengths: number[] = [];

    const centerOf = (el: HTMLElement): Point => ({
      x: el.offsetLeft + el.offsetWidth / 2,
      y: el.offsetTop + el.offsetHeight / 2,
    });

    const curve = (a: Point, b: Point, stack: boolean): Curve => {
      if (stack) {
        const my = (a.y + b.y) / 2;
        return [a.x, a.y, a.x, my, b.x, my, b.x, b.y];
      }
      const mx = (a.x + b.x) / 2;
      return [a.x, a.y, mx, a.y, mx, b.y, b.x, b.y];
    };

    const draw = (curves: Curve[]) => {
      shown = curves;
      curves.forEach((c, i) => {
        const d = `M${c[0]} ${c[1]}C${c[2]} ${c[3]} ${c[4]} ${c[5]} ${c[6]} ${c[7]}`;
        const line = lineRefs.current[i];
        if (!line) return;
        line.setAttribute('d', d);
        pulseRefs.current[i]?.querySelectorAll('path').forEach((p) => p.setAttribute('d', d));
        lengths[i] = line.getTotalLength();
      });
    };

    const pulseStart: (number | null)[] = Array(n).fill(null);
    let queue: { beam: number; at: number }[] = [];
    let nextCycle = 0;
    let syncFrom = 0;
    let syncTo = 0;
    let wasSyncing = false;
    let visible = false;
    let raf = 0;

    const hide = (i: number) => {
      pulseStart[i] = null;
      const g = pulseRefs.current[i];
      if (g) g.style.opacity = '0';
    };

    const ring = (el: HTMLElement | null | undefined) =>
      el?.animate(
        [
          { opacity: 0, transform: 'scale(0.96)' },
          { opacity: 1, transform: 'scale(1)', offset: 0.3 },
          { opacity: 0, transform: 'scale(1.14)' },
        ],
        { duration: 760, easing: 'ease-out' },
      );

    const planCycle = (now: number) => {
      const ins = Array.from({ length: nLeft }, (_, i) => i).filter((i) => !offRef.current.has(i));
      const outs = Array.from({ length: n - nLeft }, (_, i) => nLeft + i).filter((i) => !offRef.current.has(i));
      if (!ins.length && !outs.length) {
        nextCycle = now + REST;
        return;
      }
      const t0 = now;
      const tOut = ins.length ? t0 + TRAVEL : t0;
      queue = [
        ...ins.map((beam, k) => ({ beam, at: t0 + k * STAGGER })),
        ...outs.map((beam, k) => ({ beam, at: tOut + k * STAGGER })),
      ];
      const end = Math.max(...queue.map((q) => q.at)) + TRAVEL;
      syncFrom = ins.length ? tOut : t0;
      syncTo = end;
      nextCycle = end + REST;
    };

    const paint = (i: number, t: number) => {
      const line = lineRefs.current[i];
      const g = pulseRefs.current[i];
      const grad = gradRefs.current[i];
      if (!line || !g || !grad) return;
      const L = lengths[i] || 0;
      const seg = Math.min(84, L * 0.42);
      const head = easeInOut(t) * (L + seg);
      g.querySelectorAll('path').forEach((p) => {
        p.style.strokeDasharray = `${seg} ${L + seg}`;
        p.style.strokeDashoffset = `${seg - head}`;
      });
      const a = line.getPointAtLength(Math.max(0, Math.min(L, head - seg)));
      const b = line.getPointAtLength(Math.max(0, Math.min(L, head)));
      grad.setAttribute('x1', `${a.x}`);
      grad.setAttribute('y1', `${a.y}`);
      grad.setAttribute('x2', `${b.x + (b.x === a.x && b.y === a.y ? 0.01 : 0)}`);
      grad.setAttribute('y2', `${b.y}`);
      g.style.opacity = '1';
    };

    const frame = (now: number) => {
      raf = 0;
      if (morphStart) {
        const t = Math.min(1, (now - morphStart) / MORPH);
        const e = easeOut(t);
        draw(to.map((c, i) => c.map((v, k) => (from[i]?.[k] ?? v) + (v - (from[i]?.[k] ?? v)) * e)));
        if (t >= 1) morphStart = 0;
      }
      if (visible && !reduce) {
        if (now >= nextCycle) planCycle(now);
        queue = queue.filter((q) => {
          if (q.at > now) return true;
          if (!offRef.current.has(q.beam) && pulseStart[q.beam] === null) pulseStart[q.beam] = q.at;
          return false;
        });
        for (let i = 0; i < n; i++) {
          const start = pulseStart[i];
          if (start === null) continue;
          if (offRef.current.has(i)) {
            hide(i);
            continue;
          }
          const t = (now - start) / TRAVEL;
          if (t >= 1) {
            hide(i);
            ring(i < nLeft ? centerRingRef.current : ringRefs.current[i]);
            continue;
          }
          paint(i, t);
        }
        const isSyncing = now >= syncFrom && now < syncTo;
        if (isSyncing !== wasSyncing) {
          wasSyncing = isSyncing;
          setSyncing(isSyncing);
        }
      }
      if (morphStart || (visible && !reduce)) raf = requestAnimationFrame(frame);
    };

    const kick = () => {
      if (!raf) raf = requestAnimationFrame(frame);
    };

    const measure = () => {
      svg.setAttribute('viewBox', `0 0 ${root.clientWidth} ${root.clientHeight}`);
      const stack = getComputedStyle(scene).getPropertyValue('--ui-ib-stack').trim() === '1';
      const els = [...toolRefs.current.slice(0, n), hub];
      if (els.some((el) => !el)) return;
      const pos = els.map((el) => centerOf(el!));
      const c = pos[n];
      const target = pos.slice(0, n).map((p, i) => (i < nLeft ? curve(p, c, stack) : curve(c, p, stack)));

      if (lastPos && lastStack !== null && stack !== lastStack && !reduce) {
        els.forEach((el, i) => {
          const dx = lastPos![i].x - pos[i].x;
          const dy = lastPos![i].y - pos[i].y;
          if (dx || dy) {
            el!.animate([{ transform: `translate(${dx}px, ${dy}px)` }, { transform: 'none' }], {
              duration: MORPH,
              easing: EASE,
            });
          }
        });
        from = shown.length === n ? shown : target;
        to = target;
        morphStart = performance.now();
        kick();
      } else if (morphStart) {
        to = target;
      } else {
        draw(target);
      }
      lastPos = pos;
      lastStack = stack;
    };

    measure();
    const ro = new ResizeObserver(measure);
    ro.observe(root);

    const io =
      typeof IntersectionObserver === 'undefined'
        ? null
        : new IntersectionObserver(([e]) => {
            visible = e.isIntersecting;
            if (visible) {
              nextCycle = performance.now() + 350;
              kick();
            } else {
              queue = [];
              for (let i = 0; i < n; i++) hide(i);
              syncTo = 0;
              if (wasSyncing) setSyncing((wasSyncing = false));
            }
          });
    io?.observe(root);
    if (!io) {
      visible = true;
      nextCycle = performance.now() + 350;
      kick();
    }

    return () => {
      ro.disconnect();
      io?.disconnect();
      cancelAnimationFrame(raf);
    };
  }, [n, nLeft]);

  React.useLayoutEffect(() => {
    const chip = chipRef.current;
    const inner = chipInnerRef.current;
    if (chip && inner) chip.style.width = `${inner.offsetWidth}px`;
  }, [status]);

  React.useEffect(() => () => window.clearTimeout(flashTimer.current), []);

  const toggle = (i: number) => {
    const pausing = !off.has(i);
    const next = new Set(off);
    if (pausing) next.add(i);
    else next.delete(i);
    setOff(next);
    setAnnounce(`${tools[i].name}${pausing ? '已暂停' : '已恢复连接'}`);
    setFlash(i);
    window.clearTimeout(flashTimer.current);
    flashTimer.current = window.setTimeout(() => setFlash(null), FLASH);
  };

  const renderTile = (t: BeamTool, i: number) => (
    <button
      key={i}
      ref={(el) => {
        toolRefs.current[i] = el;
      }}
      type="button"
      className="ui-ib__tool"
      aria-pressed={!off.has(i)}
      aria-label={`${t.name}，${off.has(i) ? '已暂停' : '已连接'}`}
      data-off={off.has(i) || undefined}
      data-tip={focus === i || flash === i || undefined}
      onClick={() => toggle(i)}
      onPointerEnter={(e) => {
        if (e.pointerType === 'mouse') setFocus(i);
      }}
      onPointerLeave={() => setFocus(null)}
      onFocus={(e) => {
        if (e.currentTarget.matches(':focus-visible')) setFocus(i);
      }}
      onBlur={() => setFocus(null)}
    >
      <span
        className="ui-ib__ring"
        ref={(el) => {
          ringRefs.current[i] = el;
        }}
      />
      <span className="ui-ib__logo" aria-hidden="true">
        {t.logo}
      </span>
      <span className="ui-ib__tip" aria-hidden="true">
        {t.name}
        {t.subtitle && !off.has(i) ? <span className="ui-ib__tip-state"> · {t.subtitle}</span> : null}
        {off.has(i) ? <span className="ui-ib__tip-state"> · 已暂停</span> : null}
      </span>
    </button>
  );

  return (
    <div
      ref={rootRef}
      data-slot="integration-beam"
      className={cn('ui-ib', className)}
      role="group"
      aria-label={label ?? `${center.name} 协同连接 ${tools.map((t) => t.name).join('、')}`}
      data-focus={focus !== null || undefined}
    >
      <svg ref={svgRef} className="ui-ib__beams" aria-hidden="true">
        <defs>
          <filter id={`${uid}-blur`} filterUnits="userSpaceOnUse" x="-100" y="-100" width="10000" height="10000">
            <feGaussianBlur stdDeviation="3" />
          </filter>
          {tools.map((_, i) => (
            <linearGradient
              key={i}
              id={`${uid}-g${i}`}
              gradientUnits="userSpaceOnUse"
              ref={(el) => {
                gradRefs.current[i] = el;
              }}
            >
              <stop offset="0" className="ui-ib__stop-tail" />
              <stop offset="0.6" className="ui-ib__stop-mid" />
              <stop offset="1" className="ui-ib__stop-head" />
            </linearGradient>
          ))}
        </defs>
        {tools.map((_, i) => (
          <path
            key={i}
            className="ui-ib__line"
            data-off={off.has(i) || undefined}
            data-focus={focus === i || undefined}
            ref={(el) => {
              lineRefs.current[i] = el;
            }}
          />
        ))}
        {tools.map((_, i) => (
          <g
            key={i}
            className="ui-ib__pulse"
            data-focus={focus === i || undefined}
            ref={(el) => {
              pulseRefs.current[i] = el;
            }}
          >
            <path className="ui-ib__glow" stroke={`url(#${uid}-g${i})`} filter={`url(#${uid}-blur)`} />
            <path className="ui-ib__core" stroke={`url(#${uid}-g${i})`} />
          </g>
        ))}
      </svg>

      <div ref={sceneRef} className="ui-ib__scene">
        <div className="ui-ib__group ui-ib__group--in">{left.map((t, i) => renderTile(t, i))}</div>

        <div ref={centerRef} className="ui-ib__center" data-syncing={(syncing && connected > 0) || undefined}>
          <span className="ui-ib__ring ui-ib__ring--center" ref={centerRingRef} />
          <span className="ui-ib__mark" aria-hidden="true">
            {center.logo ?? <ProductMark />}
          </span>
          <span ref={chipRef} className="ui-ib__chip">
            <span ref={chipInnerRef} className="ui-ib__chip-inner">
              <span className="ui-ib__dot" data-idle={connected === 0 || undefined} />
              <span className="ui-ib__status" key={status}>
                {status}
              </span>
            </span>
          </span>
        </div>

        <div className="ui-ib__group ui-ib__group--out">{right.map((t, i) => renderTile(t, nLeft + i))}</div>
      </div>

      <span className="ui-ib__sr" aria-live="polite">
        {announce}
      </span>
    </div>
  );
}
