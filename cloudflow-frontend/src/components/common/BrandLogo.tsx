import * as React from 'react';
import { cn } from '@/lib/utils';

/* CloudFlow Pro 专属品牌视觉标识（几何云流折叠标）：
 * - tile：炭黑微渐变方砖 + 纯白双云弧 + 钴蓝流光通道（登录页、侧边栏、Favicon 与应用图标默认形态）
 * - glyph：无外框纯图形形态（适配 IntegrationBeam 炭黑中枢等已带深色容器的场景）
 * - light：浅底单色描边形态（适配打印或低饱和场景）
 */

export interface BrandMarkProps {
  size?: number;
  variant?: 'tile' | 'glyph' | 'light';
  className?: string;
}

export function BrandMark({
  size = 28,
  variant = 'tile',
  className,
}: BrandMarkProps) {
  const uid = React.useId().replace(/:/g, '');
  const bgId = `cf-bg-${uid}`;
  const rimId = `cf-rim-${uid}`;
  const glowId = `cf-glow-${uid}`;
  const silverId = `cf-silver-${uid}`;
  const flowId = `cf-flow-${uid}`;

  const isLight = variant === 'light';
  const showTile = variant === 'tile';

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      data-slot="brand-mark"
      className={cn('shrink-0 select-none', className)}
    >
      <defs>
        <linearGradient id={bgId} x1="10" y1="4" x2="54" y2="60" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#28282E" />
          <stop offset="100%" stopColor="#111114" />
        </linearGradient>
        <linearGradient id={rimId} x1="32" y1="2" x2="32" y2="62" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FFFFFF" stopOpacity="0.26" />
          <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0.04" />
        </linearGradient>
        <radialGradient id={glowId} cx="0" cy="0" r="1" gradientUnits="userSpaceOnUse" gradientTransform="translate(46 20) rotate(130) scale(28)">
          <stop offset="0%" stopColor="var(--aui-blue, #3B82F6)" stopOpacity="0.34" />
          <stop offset="100%" stopColor="var(--aui-blue, #3B82F6)" stopOpacity="0" />
        </radialGradient>
        <linearGradient id={silverId} x1="15" y1="44" x2="49" y2="38" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor={isLight ? '#171717' : '#D8D8E0'} />
          <stop offset="100%" stopColor={isLight ? '#404048' : '#FFFFFF'} />
        </linearGradient>
        <linearGradient id={flowId} x1="20" y1="37" x2="43" y2="30" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="var(--aui-blue, #2F6BFF)" />
          <stop offset="100%" stopColor="color-mix(in srgb, var(--aui-blue, #60A5FA) 58%, #FFFFFF)" />
        </linearGradient>
      </defs>

      {showTile ? (
        <>
          <rect x="2" y="2" width="60" height="60" rx="16" fill={`url(#${bgId})`} />
          <rect x="2" y="2" width="60" height="60" rx="16" fill={`url(#${glowId})`} />
          <rect
            x="2.75"
            y="2.75"
            width="58.5"
            height="58.5"
            rx="15.25"
            stroke={`url(#${rimId})`}
            strokeWidth="1.2"
          />
        </>
      ) : null}

      {/* 上层云冠主弧 */}
      <path
        d="M16 32.5C16 23.2 23.2 17 32.5 17C40.4 17 46.8 22.2 48.4 29.4"
        stroke={isLight ? '#171717' : '#FFFFFF'}
        strokeWidth="5.4"
        strokeLinecap="round"
        strokeLinejoin="round"
      />

      {/* 下层承托回流弧 */}
      <path
        d="M48.5 37.5C48.5 42.5 44.4 46 39 46H22.5C18.2 46 15.2 43.2 15.2 39.5"
        stroke={`url(#${silverId})`}
        strokeWidth="5.4"
        strokeLinecap="round"
        strokeLinejoin="round"
      />

      {/* 中央钴蓝流光通道 */}
      <path
        d="M21 36.8C27 36.8 29.5 30.8 36 30.8H41.2"
        stroke={`url(#${flowId})`}
        strokeWidth="5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="41.4" cy="30.8" r="1.7" fill="#E0F2FE" />
    </svg>
  );
}

export interface BrandWordmarkProps {
  size?: 'sm' | 'md' | 'lg';
  subtitle?: string;
  compact?: boolean;
  className?: string;
}

export function BrandWordmark({
  size = 'md',
  subtitle,
  compact = false,
  className,
}: BrandWordmarkProps) {
  const iconSize = size === 'sm' ? 22 : size === 'lg' ? 34 : 28;
  const titleCls =
    size === 'sm'
      ? 'text-[13px]'
      : size === 'lg'
        ? 'text-[15.5px]'
        : 'text-[14px]';

  return (
    <div data-slot="brand-wordmark" className={cn('inline-flex min-w-0 items-center gap-2.5', className)}>
      <BrandMark size={iconSize} variant="tile" />
      {!compact ? (
        <div className="min-w-0">
          <div className={cn('flex items-center gap-1.5 font-semibold leading-tight tracking-[-0.02em] text-foreground', titleCls)}>
            <span className="truncate">CloudFlow</span>
            <span className="inline-flex h-[17px] items-center rounded-[5px] bg-[#171717] px-1.5 text-[10px] font-semibold tracking-[0.02em] text-white dark:bg-[#F4F4F5] dark:text-[#121214]">
              Pro
            </span>
          </div>
          {subtitle ? (
            <div className="mt-0.5 truncate text-[11px] leading-tight text-muted-foreground">
              {subtitle}
            </div>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}
