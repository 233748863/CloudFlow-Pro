import * as React from 'react';
import { cn } from '@/lib/utils';

/* 1:1 对齐 affectui 极简纯净页头：纯白底面 + 炭黑标题 + 极细 1px 灰线，彻底去除多余彩色光晕与装饰噪点 */

export type PageHeaderDomain = 'workplace' | 'workflow' | 'crm' | 'oa' | 'hr' | 'system';

export interface PageHeaderProps {
  title: React.ReactNode;
  subtitle?: React.ReactNode;
  badge?: React.ReactNode;
  extraLeft?: React.ReactNode;
  actions?: React.ReactNode;
  filterBar?: React.ReactNode;
  domain?: PageHeaderDomain;
  className?: string;
}

export function PageHeader({
  title,
  subtitle,
  badge,
  extraLeft,
  actions,
  filterBar,
  className,
}: PageHeaderProps) {
  return (
    <div
      data-slot="page-header"
      className={cn('cf-ph-surface shrink-0 border-b border-border', className)}
    >
      <div className="flex min-h-[52px] flex-wrap items-center justify-between gap-2.5 px-3.5 py-2.5 sm:gap-3 sm:px-5">
        <div className="flex min-w-0 flex-wrap items-center gap-3">
          <div className="min-w-0">
            <div className="flex min-w-0 flex-wrap items-center gap-2.5">
              <h1 className="truncate text-[17px] font-semibold tracking-[-0.02em] text-foreground">
                {title}
              </h1>
              {badge}
              {extraLeft}
            </div>
            {subtitle ? (
              <p className="mt-0.5 truncate text-[12px] text-muted-foreground">{subtitle}</p>
            ) : null}
          </div>
        </div>
        {actions ? (
          <div className="flex shrink-0 flex-wrap items-center gap-2">{actions}</div>
        ) : null}
      </div>

      {filterBar ? (
        <div
          data-slot="filter-toolbar"
          className="flex min-h-[42px] flex-wrap items-center justify-between gap-2 border-t border-border/80 bg-[#FAFAFA] px-3.5 py-2 sm:px-5 dark:bg-[#161618]"
        >
          {filterBar}
        </div>
      ) : null}
    </div>
  );
}
