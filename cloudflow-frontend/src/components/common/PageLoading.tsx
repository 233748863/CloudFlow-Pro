import React from 'react';
import { cn } from '@/lib/utils';
import { BrandMark } from '@/components/common/BrandLogo';
import { ShimmerText } from '@/components/ui/skeleton';

type PageLoadingSize = 'md' | 'lg' | 'xl';

interface PageLoadingProps {
  /** 主文案，默认"加载中…" */
  tip?: string;
  /** 次级说明，默认无 */
  description?: string;
  /** 图标尺寸，默认 lg */
  size?: PageLoadingSize;
  /** true 时 fixed 全屏蒙层，否则嵌入式填充父容器 */
  fullscreen?: boolean;
  /** 嵌入式模式下的最小高度，默认 min-h-[60vh] */
  minHeight?: string;
  className?: string;
}

export const PageLoading: React.FC<PageLoadingProps> = ({
  tip = '正在加载工作区…',
  description,
  size = 'lg',
  fullscreen = false,
  minHeight = 'min-h-[60vh]',
  className,
}) => {
  const container = fullscreen
    ? 'fixed inset-0 z-[60] bg-[#F8F8F8]/85 backdrop-blur-xs dark:bg-[#0E0E10]/85'
    : `flex w-full ${minHeight}`;

  const markSize = size === 'xl' ? 44 : size === 'md' ? 30 : 36;

  return (
    <div
      role="status"
      aria-live="polite"
      aria-busy="true"
      className={cn('flex items-center justify-center px-4', container, className)}
    >
      <div className="rounded-[20px] bg-[#EFEFEF] p-1.5 dark:bg-[#161618]">
        <div className="flex min-w-[200px] max-w-sm flex-col items-center justify-center gap-3 rounded-[15px] border border-[#E5E5E5] bg-card px-7 py-6 text-center shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
          <BrandMark size={markSize} variant="tile" className="animate-pulse" />
          <div className="space-y-1">
            {tip ? (
              <div className="text-[13.5px] font-semibold">
                <ShimmerText>{tip}</ShimmerText>
              </div>
            ) : null}
            {description ? (
              <p className="max-w-xs text-xs text-muted-foreground">{description}</p>
            ) : null}
          </div>
        </div>
      </div>
    </div>
  );
};

export default PageLoading;
