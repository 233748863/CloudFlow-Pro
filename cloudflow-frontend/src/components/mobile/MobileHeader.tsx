import * as React from 'react';
import { IconArrowLeft, IconMenu2, IconSearch } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

export interface MobileHeaderProps {
  title: string;
  subtitle?: string;
  showBack?: boolean;
  onBack?: () => void;
  onOpenMenu?: () => void;
  onOpenSearch?: () => void;
  rightSlot?: React.ReactNode;
  className?: string;
}

export function MobileHeader({
  title,
  subtitle,
  showBack = false,
  onBack,
  onOpenMenu,
  onOpenSearch,
  rightSlot,
  className,
}: MobileHeaderProps) {
  return (
    <header
      data-slot="mobile-header"
      className={cn(
        'sticky top-0 z-30 flex min-h-12 shrink-0 items-center justify-between gap-2 border-b border-border bg-card/95 px-2.5 backdrop-blur-md pt-[env(safe-area-inset-top)]',
        className,
      )}
    >
      <div className="flex min-w-0 flex-1 items-center gap-1.5">
        {showBack && onBack ? (
          <button
            type="button"
            onClick={onBack}
            aria-label="返回上一页"
            className="inline-flex size-11 shrink-0 cursor-pointer items-center justify-center rounded-[10px] text-foreground transition-colors hover:bg-muted active:scale-[0.97]"
          >
            <IconArrowLeft className="size-5" stroke={1.85} />
          </button>
        ) : onOpenMenu ? (
          <button
            type="button"
            onClick={onOpenMenu}
            aria-label="打开导航菜单"
            className="inline-flex size-11 shrink-0 cursor-pointer items-center justify-center rounded-[10px] text-foreground transition-colors hover:bg-muted active:scale-[0.97]"
          >
            <IconMenu2 className="size-5" stroke={1.85} />
          </button>
        ) : null}

        <div className="min-w-0 flex-1">
          <h1 className="truncate text-[15px] font-semibold tracking-tight text-foreground">
            {title}
          </h1>
          {subtitle ? (
            <p className="truncate text-[11px] text-muted-foreground">{subtitle}</p>
          ) : null}
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-1">
        {onOpenSearch ? (
          <button
            type="button"
            onClick={onOpenSearch}
            aria-label="搜索菜单与单据"
            className="inline-flex size-11 cursor-pointer items-center justify-center rounded-[10px] text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
          >
            <IconSearch className="size-5" stroke={1.75} />
          </button>
        ) : null}
        {rightSlot}
      </div>
    </header>
  );
}
