import * as React from 'react';
import { cn } from '@/lib/utils';

/*
 * 源自 ui-vault affectui/frost-cloud：
 * 带弹簧物理的磨砂云朵互动微吉祥物——自动呼吸浮动、自然眨眼、随鼠标转动视线，点击弹跳眨眼。
 * 适配 CloudFlow Pro 品牌视觉，严格尊重 prefers-reduced-motion 并仅在视口可见时运行动画循环。
 */

export interface FrostCloudProps {
  /** 是否显示天空渐变背景；false 则仅保留通透云朵本体 */
  background?: boolean;
  /** 配色主题：品牌蓝或暖橙 */
  color?: 'blue' | 'orange';
  /** 是否开启视线跟随鼠标 */
  followPointer?: boolean;
  className?: string;
  label?: string;
}

const PUFFS = [
  { cx: 115, cy: 93, r: 43 },
  { cx: 163, cy: 111, r: 39 },
  { cx: 156, cy: 155, r: 31 },
  { cx: 107, cy: 155, r: 35 },
  { cx: 72, cy: 126, r: 34 },
];
const CORE = { x: 80, y: 100, width: 80, height: 65 };
const EYES = { y: 106, w: 18, h: 31, left: 96.5, right: 127.5 };
const CX = 120;
const CY = 120;
const BOTTOM = 180;

const GLANCES = [
  { x: 0, y: 0 },
  { x: -1, y: 0.05 },
  { x: 1, y: -0.05 },
  { x: 0, y: 0 },
  { x: 0.65, y: -0.55 },
  { x: -0.7, y: 0.35 },
];

const about = (x: number, y: number, transform: string) =>
  `translate(${x} ${y}) ${transform} translate(${-x} ${-y})`;

function CloudStop({ offset, color, opacity }: { offset: number; color: string; opacity?: number }) {
  return <stop offset={offset} style={{ stopColor: `var(--cf-fc-${color})`, stopOpacity: opacity }} />;
}

export function FrostCloud({
  background = true,
  color = 'blue',
  followPointer = true,
  className,
  label = 'CloudFlow 灵动云朵图标',
}: FrostCloudProps) {
  const uid = React.useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const id = (name: string) => `cffc${uid}-${name}`;

  const rootRef = React.useRef<HTMLDivElement>(null);
  const floatRef = React.useRef<SVGGElement>(null);
  const turnRef = React.useRef<SVGGElement>(null);
  const eyesRef = React.useRef<SVGGElement>(null);
  const leftEyeRef = React.useRef<SVGGElement>(null);
  const rightEyeRef = React.useRef<SVGGElement>(null);
  const shineRef = React.useRef<SVGEllipseElement>(null);
  const shadowRef = React.useRef<SVGEllipseElement>(null);

  React.useEffect(() => {
    const el = rootRef.current;
    if (!el) return;
    const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const look = { x: 0, y: 0, vx: 0, vy: 0 };
    const target = { x: 0, y: 0 };
    const squish = { p: 0, v: 0 };
    let pointer = false;
    let nextGlance = 1.2;
    let nextBlink = 1.8;
    let blinkAt = -1;
    let blinkTwice = false;
    let winkAt = -1;
    let frame = 0;
    let last = 0;
    let time = 0;

    const blinkScale = (since: number, length = 0.16) =>
      since < 0 || since > length ? 1 : 1 - 0.9 * Math.sin((since / length) * Math.PI);

    const draw = () => {
      const floatY = still ? 0 : Math.sin(time * 1.1) * 5;
      const breathe = still ? 0 : Math.sin(time * 1.1 + Math.PI / 2) * 0.014;
      const sy = 1 + breathe - squish.p * 0.12;
      const sx = 1 - breathe + squish.p * 0.1;
      floatRef.current?.setAttribute(
        'transform',
        `translate(0 ${floatY.toFixed(2)}) ${about(CX, BOTTOM, `scale(${sx.toFixed(4)} ${sy.toFixed(4)})`)}`,
      );
      turnRef.current?.setAttribute(
        'transform',
        `translate(${(look.x * 4).toFixed(2)} ${(look.y * 2).toFixed(2)}) ${about(
          CX,
          CY,
          `rotate(${(look.x * 2.5).toFixed(2)}) scale(${(1 - Math.abs(look.x) * 0.025).toFixed(4)} 1)`,
        )}`,
      );
      eyesRef.current?.setAttribute(
        'transform',
        `translate(${(look.x * 12).toFixed(2)} ${(look.y * 7).toFixed(2)})`,
      );
      shineRef.current?.setAttribute(
        'transform',
        `translate(${(-look.x * 7).toFixed(2)} ${(-look.y * 3).toFixed(2)})`,
      );
      const both =
        blinkAt < 0
          ? 1
          : Math.min(blinkScale(time - blinkAt), blinkTwice ? blinkScale(time - blinkAt - 0.26) : 1);
      const wink = blinkScale(time - winkAt, 0.34);
      const eyeY = EYES.y + EYES.h / 2;
      leftEyeRef.current?.setAttribute(
        'transform',
        about(EYES.left + EYES.w / 2, eyeY, `scale(1 ${both.toFixed(3)})`),
      );
      rightEyeRef.current?.setAttribute(
        'transform',
        about(EYES.right + EYES.w / 2, eyeY, `scale(1 ${Math.min(both, wink).toFixed(3)})`),
      );
      const lift = (floatY + 5) / 10;
      shadowRef.current?.setAttribute(
        'transform',
        about(CX, 210, `scale(${(1 - lift * 0.12).toFixed(3)} 1)`),
      );
      shadowRef.current?.setAttribute('opacity', (0.34 - lift * 0.1).toFixed(3));
    };

    const tick = (now: number) => {
      const dt = Math.min(0.05, (now - (last || now)) / 1000);
      last = now;
      time += dt;

      if (!pointer && time > nextGlance) {
        const g = GLANCES[Math.floor(Math.random() * GLANCES.length)];
        target.x = g.x;
        target.y = g.y;
        nextGlance = time + 1.4 + Math.random() * 2.2;
      }
      if (time > nextBlink) {
        blinkAt = time;
        blinkTwice = Math.random() < 0.25;
        nextBlink = time + 2.4 + Math.random() * 3;
      }

      look.vx += ((target.x - look.x) * 70 - look.vx * 13) * dt;
      look.vy += ((target.y - look.y) * 70 - look.vy * 13) * dt;
      look.x += look.vx * dt;
      look.y += look.vy * dt;
      squish.v += (-squish.p * 220 - squish.v * 9) * dt;
      squish.p += squish.v * dt;

      draw();
      frame = requestAnimationFrame(tick);
    };

    const start = () => {
      if (frame || still) return;
      last = 0;
      frame = requestAnimationFrame(tick);
    };
    const stop = () => {
      cancelAnimationFrame(frame);
      frame = 0;
    };

    const io =
      typeof IntersectionObserver !== 'undefined'
        ? new IntersectionObserver(([entry]) => (entry?.isIntersecting ? start() : stop()))
        : null;
    if (io) io.observe(el);
    else start();

    const onWindowMove = (e: PointerEvent) => {
      if (!followPointer) return;
      const r = el.getBoundingClientRect();
      const cx = r.left + r.width / 2;
      const cy = r.top + r.height / 2;
      const dx = (e.clientX - cx) / Math.max(140, r.width * 2.4);
      const dy = (e.clientY - cy) / Math.max(140, r.height * 2.4);
      const dist = Math.hypot(dx, dy);
      if (dist < 2.2) {
        pointer = true;
        target.x = Math.max(-1, Math.min(1, dx));
        target.y = Math.max(-1, Math.min(1, dy));
      } else if (pointer) {
        pointer = false;
        target.x = 0;
        target.y = 0;
        nextGlance = time + 1.2;
      }
    };

    const onDown = () => {
      squish.p = 0.9;
      squish.v = 0;
      winkAt = time + 0.1;
      if (still) {
        start();
        window.setTimeout(stop, 900);
      }
    };

    window.addEventListener('pointermove', onWindowMove, { passive: true });
    el.addEventListener('pointerdown', onDown);
    draw();

    return () => {
      stop();
      io?.disconnect();
      window.removeEventListener('pointermove', onWindowMove);
      el.removeEventListener('pointerdown', onDown);
    };
  }, [followPointer]);

  const puffs = PUFFS.map((p, i) => <circle key={i} {...p} />);
  const renderEye = (x: number, ref: React.RefObject<SVGGElement | null>, side: string) => {
    const pill = { x, y: EYES.y, width: EYES.w, height: EYES.h, rx: EYES.w / 2 };
    return (
      <g ref={ref}>
        <rect
          {...pill}
          x={x - 1.5}
          y={EYES.y - 1}
          width={EYES.w + 3}
          height={EYES.h + 3}
          rx={EYES.w / 2 + 1.5}
          className="cf-fc__eye-drop"
          filter={`url(#${id('edge')})`}
        />
        <rect {...pill} fill={`url(#${id('hole')})`} />
        <clipPath id={id(`clip-${side}`)}>
          <rect {...pill} />
        </clipPath>
        <rect
          {...pill}
          y={EYES.y + 2.5}
          className="cf-fc__eye-shade"
          fill="none"
          strokeWidth="5"
          filter={`url(#${id('edge')})`}
          clipPath={`url(#${id(`clip-${side}`)})`}
        />
      </g>
    );
  };

  return (
    <div
      ref={rootRef}
      data-slot="frost-cloud"
      data-bg={background || undefined}
      data-color={color}
      role="img"
      aria-label={label}
      className={cn('cf-fc', className)}
    >
      <svg viewBox="0 0 240 240" aria-hidden="true">
        <defs>
          <filter id={id('goo')} x="0" y="0" width="240" height="240" filterUnits="userSpaceOnUse">
            <feGaussianBlur stdDeviation="3.5" />
            <feColorMatrix values="1 0 0 0 0  0 1 0 0 0  0 0 1 0 0  0 0 0 28 -12" />
          </filter>
          <filter id={id('soft')} x="0" y="0" width="240" height="240" filterUnits="userSpaceOnUse">
            <feGaussianBlur stdDeviation="12" />
          </filter>
          <filter id={id('halo')} x="0" y="0" width="240" height="240" filterUnits="userSpaceOnUse">
            <feGaussianBlur stdDeviation="9" />
          </filter>
          <filter id={id('edge')} x="0" y="0" width="240" height="240" filterUnits="userSpaceOnUse">
            <feGaussianBlur stdDeviation="1.6" />
          </filter>
          <filter id={id('shade')} x="0" y="0" width="240" height="240" filterUnits="userSpaceOnUse">
            <feGaussianBlur stdDeviation="5" />
          </filter>
          <g id={id('shape')} filter={`url(#${id('goo')})`}>
            {puffs}
            <rect {...CORE} />
          </g>
          <mask id={id('mask')} maskUnits="userSpaceOnUse" x="0" y="0" width="240" height="240">
            <use href={`#${id('shape')}`} fill="#fff" />
          </mask>
          <linearGradient id={id('frost')} x1="0" y1="50" x2="0" y2="192" gradientUnits="userSpaceOnUse">
            <CloudStop offset={0} color="white" />
            <CloudStop offset={1} color="frost" opacity={0.97} />
          </linearGradient>
          <linearGradient id={id('hole')} x1="0" y1="0" x2="0" y2="1">
            <CloudStop offset={0} color="hole-1" />
            <CloudStop offset={1} color="hole-2" />
          </linearGradient>
        </defs>

        <ellipse ref={shadowRef} className="cf-fc__shadow" cx={CX} cy="210" rx="54" ry="7" filter={`url(#${id('shade')})`} />

        <g ref={floatRef}>
          <g ref={turnRef}>
            <use href={`#${id('shape')}`} className="cf-fc__halo" filter={`url(#${id('halo')})`} />
            <use href={`#${id('shape')}`} className="cf-fc__edge" filter={`url(#${id('edge')})`} />
            <g mask={`url(#${id('mask')})`}>
              <rect width="240" height="240" fill={`url(#${id('frost')})`} />
              <g
                filter={`url(#${id('soft')})`}
                className="cf-fc__tint"
                transform={`translate(-6 18) ${about(CX, CY, 'scale(0.84 0.78)')}`}
              >
                {puffs}
                <rect {...CORE} />
              </g>
              <ellipse
                ref={shineRef}
                cx="108"
                cy="78"
                rx="34"
                ry="14"
                fill="#fff"
                opacity="0.78"
                filter={`url(#${id('shade')})`}
              />
            </g>
            <g ref={eyesRef}>
              {renderEye(EYES.left, leftEyeRef, 'l')}
              {renderEye(EYES.right, rightEyeRef, 'r')}
            </g>
          </g>
        </g>
      </svg>
    </div>
  );
}
