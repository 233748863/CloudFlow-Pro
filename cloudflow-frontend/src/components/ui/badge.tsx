import * as React from 'react';
import { cn } from '@/lib/utils';

/* 1:1 源自 ui-vault affectui/badge.tsx：柔和纯色柔胶囊（无刺眼描边） + 呼吸光环 live 点 */

export type BadgeTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger' | 'purple';

export type BadgeProps = React.ComponentPropsWithRef<'span'> & {
  tone?: BadgeTone;
  size?: 'sm' | 'md';
  dot?: boolean;
  live?: boolean;
  icon?: React.ReactNode;
  count?: number;
  max?: number;
};

const toneStyles: Record<BadgeTone, string> = {
  neutral: 'bg-[#F0F0F0] text-[#616161] dark:bg-[#26262A] dark:text-[#A1A1A6]',
  info: 'bg-[var(--aui-info-soft)] text-[var(--aui-info)]',
  success: 'bg-[#E6F6ED] text-[#1E8A4F] dark:bg-[#123020] dark:text-[#5FC88A]',
  warning: 'bg-[#FFF1E0] text-[#B25E00] dark:bg-[#3A2610] dark:text-[#FFB35C]',
  danger: 'bg-[#FDECEA] text-[#C4320A] dark:bg-[#3B1C14] dark:text-[#FF8A7A]',
  purple: 'bg-[#F4EBFD] text-[#8A35D6] dark:bg-[#2A1C3D] dark:text-[#C9A2F5]',
};

const dotToneStyles: Record<BadgeTone, string> = {
  neutral: 'bg-[#A3A3A3] dark:bg-[#6B6B72]',
  info: 'bg-[var(--aui-info)]',
  success: 'bg-[#1E8A4F] dark:bg-[#5FC88A]',
  warning: 'bg-[#B25E00] dark:bg-[#FFB35C]',
  danger: 'bg-[#C4320A] dark:bg-[#FF8A7A]',
  purple: 'bg-[#8A35D6] dark:bg-[#C9A2F5]',
};

const formatCount = (count: number, max: number) => {
  const n = Math.max(0, Math.floor(count));
  const top = Math.max(0, Math.floor(Number.isFinite(max) ? max : 99));
  return n > top ? `${top}+` : String(n);
};

export function Badge({
  tone = 'neutral',
  size = 'sm',
  dot,
  live,
  icon,
  count,
  max = 99,
  className,
  children,
  ...rest
}: BadgeProps) {
  const isCount = typeof count === 'number' && Number.isFinite(count);
  const showDot = !isCount && (live || dot);

  if (!isCount && !showDot && !icon && (children == null || children === false || children === '')) {
    return null;
  }

  return (
    <span
      data-slot="badge"
      data-tone={tone}
      className={cn(
        'inline-flex shrink-0 items-center gap-1 rounded-full font-medium whitespace-nowrap tabular-nums select-none',
        isCount
          ? 'h-[19px] min-w-[19px] justify-center px-1.5 text-[11px]'
          : size === 'md'
            ? 'h-[22px] px-2.5 text-[12px]'
            : 'h-[20px] px-2 text-[11px]',
        toneStyles[tone],
        className,
      )}
      {...rest}
    >
      {showDot ? (
        <span
          aria-hidden="true"
          className={cn(
            'size-1.5 shrink-0 rounded-full',
            dotToneStyles[tone],
            live && 'animate-pulse',
          )}
        />
      ) : null}
      {!isCount && !showDot && icon ? (
        <span className="inline-flex size-3 shrink-0 items-center justify-center" aria-hidden="true">
          {icon}
        </span>
      ) : null}
      {isCount ? (
        formatCount(count, max)
      ) : (
        <span className="inline-flex items-center gap-1">{children}</span>
      )}
    </span>
  );
}
