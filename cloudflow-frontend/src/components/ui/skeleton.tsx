import * as React from 'react';
import { cn } from '@/lib/utils';

/* 1:1 移植 affectui Shimmer Loader：
 * - Skeleton：全视口同步柔光扫过（background-attachment: fixed），同屏骨架步调一致；
 * - ShimmerText：文字内部高光带滑过动效（适配「加载中 / 分析中 / 同步中」状态）。
 */

export interface SkeletonProps extends React.ComponentProps<'div'> {
  width?: number | string;
  height?: number | string;
  radius?: number | string;
  circle?: boolean;
}

export interface ShimmerTextProps {
  children: React.ReactNode;
  duration?: number;
  className?: string;
}

const toCssLength = (val: number | string | undefined): string | undefined =>
  typeof val === 'number' ? `${val}px` : val;

export function Skeleton({
  width,
  height,
  radius,
  circle,
  className,
  style,
  ...props
}: SkeletonProps) {
  const w = toCssLength(width);
  return (
    <div
      data-slot="skeleton"
      aria-hidden="true"
      className={cn('ui-shm', className)}
      style={{
        width: w,
        height: circle ? (w ?? toCssLength(height)) : toCssLength(height),
        borderRadius: circle ? '50%' : toCssLength(radius),
        ...style,
      }}
      {...props}
    />
  );
}

export function ShimmerText({ children, duration = 2, className }: ShimmerTextProps) {
  return (
    <span
      data-slot="shimmer-text"
      className={cn('ui-shm-text', className)}
      style={{ '--ui-shm-text-dur': `${duration}s` } as React.CSSProperties}
    >
      {children}
    </span>
  );
}
