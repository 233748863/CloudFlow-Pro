import * as React from 'react';
import { Input as BaseInput } from '@base-ui/react/input';
import { cn } from '@/lib/utils';

export type InputProps = React.ComponentPropsWithoutRef<typeof BaseInput> & {
  controlSize?: 'default' | 'lg';
};

export const Input = React.forwardRef<HTMLInputElement, InputProps>(
  ({ className, type = 'text', controlSize = 'default', ...props }, ref) => (
    <BaseInput
      ref={ref}
      type={type}
      data-slot="input"
      className={cn(
        'focus-field w-full min-w-0 rounded-[8px] border border-[#E5E5E5] bg-card px-2.5 text-[13px] text-foreground shadow-[0_1px_2px_rgba(0,0,0,0.04)] placeholder:text-[#A3A3A3] disabled:pointer-events-none disabled:cursor-not-allowed disabled:bg-muted/60 disabled:opacity-60 aria-invalid:border-destructive aria-invalid:ring-2 aria-invalid:ring-destructive/20 dark:border-[#2E2E32]',
        controlSize === 'lg' ? 'h-9' : 'h-8',
        className,
      )}
      {...props}
    />
  ),
);
Input.displayName = 'Input';
