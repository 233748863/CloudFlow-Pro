import * as React from 'react';
import { cn } from '@/lib/utils';

/* 3D 微倾斜与指针光斑随动卡片（源自 ui-vault affectui/tilt-card，适配企业办公克制交互） */

export interface TiltCardProps extends React.HTMLAttributes<HTMLDivElement> {
  maxTilt?: number;
  glare?: boolean;
  scale?: number;
  perspective?: number;
  cardClassName?: string;
}

export function TiltCard({
  children,
  maxTilt = 5,
  glare = true,
  scale = 1.012,
  perspective = 900,
  className,
  cardClassName,
  style,
  ...rest
}: TiltCardProps) {
  const outerRef = React.useRef<HTMLDivElement>(null);
  const innerRef = React.useRef<HTMLDivElement>(null);
  const rafRef = React.useRef(0);
  const posRef = React.useRef<{ x: number; y: number } | null>(null);
  const reducedRef = React.useRef(false);

  React.useEffect(() => {
    if (typeof window === 'undefined') return;
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    const sync = () => {
      reducedRef.current = mq.matches;
    };
    sync();
    mq.addEventListener('change', sync);
    return () => {
      mq.removeEventListener('change', sync);
      window.cancelAnimationFrame(rafRef.current);
    };
  }, []);

  const paint = React.useCallback(() => {
    rafRef.current = 0;
    const outer = outerRef.current;
    const inner = innerRef.current;
    const pos = posRef.current;
    if (!outer || !inner || !pos) return;
    const rect = outer.getBoundingClientRect();
    if (rect.width <= 0 || rect.height <= 0) return;
    const px = Math.min(Math.max((pos.x - rect.left) / rect.width, 0), 1);
    const py = Math.min(Math.max((pos.y - rect.top) / rect.height, 0), 1);
    inner.style.setProperty('--rx', `${((0.5 - py) * 2 * maxTilt).toFixed(2)}deg`);
    inner.style.setProperty('--ry', `${((px - 0.5) * 2 * maxTilt).toFixed(2)}deg`);
    inner.style.setProperty('--gx', `${(px * 100).toFixed(1)}%`);
    inner.style.setProperty('--gy', `${(py * 100).toFixed(1)}%`);
  }, [maxTilt]);

  const handleMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.pointerType === 'touch') return;
    const inner = innerRef.current;
    if (inner && !inner.hasAttribute('data-active')) {
      inner.setAttribute('data-active', '');
    }
    if (!reducedRef.current) {
      posRef.current = { x: e.clientX, y: e.clientY };
      if (!rafRef.current) {
        rafRef.current = window.requestAnimationFrame(paint);
      }
    }
  };

  const handleLeave = () => {
    window.cancelAnimationFrame(rafRef.current);
    rafRef.current = 0;
    posRef.current = null;
    const inner = innerRef.current;
    if (inner) {
      inner.removeAttribute('data-active');
      inner.style.setProperty('--rx', '0deg');
      inner.style.setProperty('--ry', '0deg');
    }
  };

  return (
    <div
      ref={outerRef}
      data-slot="tilt-card"
      className={cn('cf-tc', className)}
      style={
        {
          '--cf-tc-perspective': `${perspective}px`,
          '--cf-tc-scale': scale,
          ...style,
        } as React.CSSProperties
      }
      onPointerMove={handleMove}
      onPointerLeave={handleLeave}
      onPointerCancel={handleLeave}
      {...rest}
    >
      <div ref={innerRef} className={cn('cf-tc-card', cardClassName)}>
        {children}
        {glare ? <span className="cf-tc-glare" aria-hidden="true" /> : null}
      </div>
    </div>
  );
}

export default TiltCard;
