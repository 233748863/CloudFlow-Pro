import * as React from 'react';
import {
  IconAlertCircle,
  IconAlertTriangle,
  IconCircleCheck,
  IconInfoCircle,
} from '@tabler/icons-react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

export type AlertTone = 'error' | 'warning' | 'success' | 'info';

export const ALERT_MARKS: Record<
  AlertTone,
  React.ComponentType<{ className?: string; 'aria-hidden'?: boolean; stroke?: number }>
> = {
  error: IconAlertCircle,
  warning: IconAlertTriangle,
  success: IconCircleCheck,
  info: IconInfoCircle,
};

const alertVariants = cva(
  'group/alert relative grid w-full grid-cols-[auto_1fr] items-start gap-x-2.5 gap-y-0.5 rounded-[8px] border px-3 py-2 text-start text-[13px]',
  {
    variants: {
      variant: {
        error: 'border-red-200 bg-red-50/80 text-red-700',
        warning: 'border-amber-200 bg-amber-50/80 text-amber-800',
        success: 'border-emerald-200 bg-emerald-50/80 text-emerald-800',
        info: 'border-blue-200 bg-blue-50/80 text-blue-800',
      },
    },
    defaultVariants: {
      variant: 'info',
    },
  },
);

export function Alert({
  className,
  variant = 'info',
  children,
  ...props
}: React.ComponentProps<'div'> & VariantProps<typeof alertVariants>) {
  const tone: AlertTone = variant ?? 'info';
  const Mark = ALERT_MARKS[tone];
  return (
    <div
      data-slot="alert"
      role="alert"
      className={cn(alertVariants({ variant: tone }), className)}
      {...props}
    >
      <Mark
        data-slot="alert-mark"
        aria-hidden
        stroke={1.75}
        className="row-span-2 mt-0.5 size-4 shrink-0"
      />
      {children}
    </div>
  );
}

export function AlertTitle({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="alert-title"
      className={cn('col-start-2 font-semibold leading-5', className)}
      {...props}
    />
  );
}

export function AlertDescription({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="alert-description"
      className={cn('col-start-2 text-xs leading-relaxed opacity-90', className)}
      {...props}
    />
  );
}

export function AlertAction({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="alert-action"
      className={cn('absolute end-2.5 top-2 flex items-center gap-1', className)}
      {...props}
    />
  );
}
