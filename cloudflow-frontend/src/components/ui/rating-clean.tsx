import * as React from 'react';
import { IconStar, IconStarFilled } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

export interface RatingCleanProps {
  value?: number;
  onChange?: (value: number) => void;
  max?: number;
  disabled?: boolean;
  readOnly?: boolean;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

const ICON_SIZES = {
  sm: 'size-4',
  md: 'size-5',
  lg: 'size-6',
};

export function RatingClean({
  value = 0,
  onChange,
  max = 5,
  disabled = false,
  readOnly = false,
  size = 'md',
  className,
}: RatingCleanProps) {
  const [hover, setHover] = React.useState<number | null>(null);
  const current = hover ?? value;
  const interactive = !disabled && !readOnly;

  return (
    <div
      className={cn('inline-flex items-center gap-1', disabled && 'opacity-50', className)}
      onMouseLeave={() => setHover(null)}
    >
      {Array.from({ length: max }, (_, idx) => {
        const starVal = idx + 1;
        const filled = starVal <= current;
        return (
          <button
            key={starVal}
            type="button"
            disabled={!interactive}
            aria-label={`${starVal} 星`}
            onMouseEnter={() => interactive && setHover(starVal)}
            onClick={() => interactive && onChange?.(starVal === value ? 0 : starVal)}
            className={cn(
              'rounded p-0.5 transition-transform focus:outline-none',
              interactive ? 'cursor-pointer hover:scale-110' : 'cursor-default',
            )}
          >
            {filled ? (
              <IconStarFilled className={cn(ICON_SIZES[size], 'text-amber-500')} />
            ) : (
              <IconStar className={cn(ICON_SIZES[size], 'text-muted-foreground/50')} stroke={1.6} />
            )}
          </button>
        );
      })}
      {value > 0 ? (
        <span className="ml-1 font-mono text-xs tabular-nums text-muted-foreground">
          {value}/{max}
        </span>
      ) : null}
    </div>
  );
}
