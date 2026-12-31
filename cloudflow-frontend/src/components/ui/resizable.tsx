import * as React from 'react';
import { cn } from '@/lib/utils';

export interface ResizableSplitProps {
  left: React.ReactNode;
  center: React.ReactNode;
  right?: React.ReactNode;
  defaultLeftWidth?: number;
  minLeftWidth?: number;
  maxLeftWidth?: number;
  defaultRightWidth?: number;
  minRightWidth?: number;
  maxRightWidth?: number;
  className?: string;
  leftClassName?: string;
  centerClassName?: string;
  rightClassName?: string;
}

export function ResizableSplit({
  left,
  center,
  right,
  defaultLeftWidth = 256,
  minLeftWidth = 180,
  maxLeftWidth = 420,
  defaultRightWidth = 340,
  minRightWidth = 260,
  maxRightWidth = 520,
  className,
  leftClassName,
  centerClassName,
  rightClassName,
}: ResizableSplitProps) {
  const [leftWidth, setLeftWidth] = React.useState(defaultLeftWidth);
  const [rightWidth, setRightWidth] = React.useState(defaultRightWidth);
  const [dragging, setDragging] = React.useState<'left' | 'right' | null>(null);

  const startDrag = React.useCallback(
    (side: 'left' | 'right', e: React.PointerEvent<HTMLDivElement>) => {
      e.preventDefault();
      const startX = e.clientX;
      const initialWidth = side === 'left' ? leftWidth : rightWidth;
      setDragging(side);

      const onMove = (moveEvent: PointerEvent) => {
        const delta = moveEvent.clientX - startX;
        if (side === 'left') {
          setLeftWidth(Math.max(minLeftWidth, Math.min(maxLeftWidth, initialWidth + delta)));
        } else {
          setRightWidth(Math.max(minRightWidth, Math.min(maxRightWidth, initialWidth - delta)));
        }
      };

      const onUp = () => {
        setDragging(null);
        window.removeEventListener('pointermove', onMove);
        window.removeEventListener('pointerup', onUp);
      };

      window.addEventListener('pointermove', onMove);
      window.addEventListener('pointerup', onUp);
    },
    [leftWidth, maxLeftWidth, maxRightWidth, minLeftWidth, minRightWidth, rightWidth],
  );

  return (
    <div
      className={cn(
        'flex min-h-0 flex-1 overflow-hidden',
        dragging && 'select-none cursor-col-resize',
        className,
      )}
    >
      <div
        style={{ width: `${leftWidth}px` }}
        className={cn('flex h-full shrink-0 flex-col overflow-hidden bg-card', leftClassName)}
      >
        {left}
      </div>

      <div
        role="separator"
        aria-orientation="vertical"
        tabIndex={0}
        onPointerDown={(e) => startDrag('left', e)}
        onKeyDown={(e) => {
          if (e.key === 'ArrowLeft') setLeftWidth((w) => Math.max(minLeftWidth, w - 16));
          if (e.key === 'ArrowRight') setLeftWidth((w) => Math.min(maxLeftWidth, w + 16));
        }}
        className={cn(
          'group relative w-[5px] shrink-0 cursor-col-resize bg-border/60 transition-colors hover:bg-primary/40 focus:bg-primary/50 focus:outline-none',
          dragging === 'left' && 'bg-primary/60',
        )}
      >
        <div className="pointer-events-none absolute inset-y-1/2 left-1/2 h-8 w-[3px] -translate-x-1/2 -translate-y-1/2 rounded-full bg-muted-foreground/30 group-hover:bg-primary" />
      </div>

      <div className={cn('flex min-w-0 flex-1 flex-col overflow-hidden', centerClassName)}>
        {center}
      </div>

      {right ? (
        <>
          <div
            role="separator"
            aria-orientation="vertical"
            tabIndex={0}
            onPointerDown={(e) => startDrag('right', e)}
            onKeyDown={(e) => {
              if (e.key === 'ArrowLeft') setRightWidth((w) => Math.min(maxRightWidth, w + 16));
              if (e.key === 'ArrowRight') setRightWidth((w) => Math.max(minRightWidth, w - 16));
            }}
            className={cn(
              'group relative w-[5px] shrink-0 cursor-col-resize bg-border/60 transition-colors hover:bg-primary/40 focus:bg-primary/50 focus:outline-none',
              dragging === 'right' && 'bg-primary/60',
            )}
          >
            <div className="pointer-events-none absolute inset-y-1/2 left-1/2 h-8 w-[3px] -translate-x-1/2 -translate-y-1/2 rounded-full bg-muted-foreground/30 group-hover:bg-primary" />
          </div>

          <div
            style={{ width: `${rightWidth}px` }}
            className={cn('flex h-full shrink-0 flex-col overflow-hidden bg-card', rightClassName)}
          >
            {right}
          </div>
        </>
      ) : null}
    </div>
  );
}
