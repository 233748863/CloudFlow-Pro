import * as React from 'react';
import { cn } from '@/lib/utils';

/* 柔和缓动网格背景（源自 ui-vault affectui/grid-background，接入 @theme 变量与减少动效支持） */

export type GridDirection = 'up' | 'down' | 'left' | 'right' | 'diagonal';

export interface GridBackgroundProps {
  children?: React.ReactNode;
  size?: number;
  color?: string;
  speed?: number;
  direction?: GridDirection;
  reveal?: boolean;
  fade?: number;
  className?: string;
}

const OFFSETS: Record<GridDirection, [number, number]> = {
  up: [0, -1],
  down: [0, 1],
  left: [-1, 0],
  right: [1, 0],
  diagonal: [-1, 1],
};

export function GridBackground({
  children,
  size = 36,
  color,
  speed = 6,
  direction = 'diagonal',
  reveal = true,
  fade = 74,
  className,
}: GridBackgroundProps) {
  const ref = React.useRef<HTMLDivElement>(null);
  const [shown, setShown] = React.useState(!reveal);

  React.useEffect(() => {
    if (!reveal) {
      setShown(true);
      return;
    }
    const el = ref.current;
    if (
      !el ||
      typeof IntersectionObserver === 'undefined' ||
      window.matchMedia('(prefers-reduced-motion: reduce)').matches
    ) {
      setShown(true);
      return;
    }
    const io = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          setShown(true);
          io.disconnect();
        }
      },
      { threshold: 0.1 },
    );
    io.observe(el);
    return () => io.disconnect();
  }, [reveal]);

  const [dx, dy] = OFFSETS[direction] ?? OFFSETS.diagonal;
  const style = {
    '--cf-gb-size': `${size}px`,
    '--cf-gb-dx': `${dx * size}px`,
    '--cf-gb-dy': `${dy * size}px`,
    '--cf-gb-speed': `${Math.max(speed, 0)}s`,
    '--cf-gb-fade': `${fade}%`,
    ...(color ? { '--cf-gb-line': color } : {}),
  } as React.CSSProperties;

  return (
    <div
      ref={ref}
      data-slot="grid-background"
      className={cn('cf-gb', className)}
      style={style}
      data-reveal={reveal ? '' : undefined}
      data-shown={shown ? '' : undefined}
      data-static={speed > 0 ? undefined : ''}
    >
      <div className="cf-gb-grid" aria-hidden="true">
        <div className="cf-gb-reveal">
          <div className="cf-gb-lines" />
        </div>
      </div>
      <div className="cf-gb-content">{children}</div>
    </div>
  );
}

export default GridBackground;
