import * as React from 'react';
import { cn } from '@/lib/utils';

/* 视口同步扫光骨架与文字流光（源自 ui-vault affectui/shimmer-loader） */

export interface ShimmerTextProps {
  children: React.ReactNode;
  duration?: number;
  className?: string;
}

export function ShimmerText({ children, duration = 2.4, className }: ShimmerTextProps) {
  return (
    <span
      data-slot="shimmer-text"
      className={cn('cf-shm-text', className)}
      style={{ '--cf-shm-text-dur': `${duration}s` } as React.CSSProperties}
    >
      {children}
    </span>
  );
}

export interface ShimmerBlockProps {
  width?: number | string;
  height?: number | string;
  radius?: number | string;
  circle?: boolean;
  className?: string;
  style?: React.CSSProperties;
}

const toLen = (v?: number | string) => (typeof v === 'number' ? `${v}px` : v);

export function ShimmerBlock({
  width,
  height,
  radius,
  circle,
  className,
  style,
}: ShimmerBlockProps) {
  const w = toLen(width);
  return (
    <span
      data-slot="shimmer-block"
      aria-hidden="true"
      className={cn('cf-shm-block', className)}
      style={{
        width: w,
        height: circle ? (w ?? toLen(height)) : toLen(height),
        borderRadius: circle ? '50%' : toLen(radius),
        ...style,
      }}
    />
  );
}
