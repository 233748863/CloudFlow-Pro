import * as React from 'react';
import { Input as BaseInput } from '@base-ui/react/input';
import { DateTimePicker, type DateTimePickerMode } from '@/components/ui/date-time-picker';
import { cn } from '@/lib/utils';

export type InputProps = React.ComponentPropsWithoutRef<typeof BaseInput> & {
  controlSize?: 'default' | 'lg';
};

function isPickerType(type: string | undefined): type is DateTimePickerMode {
  return type === 'date' || type === 'datetime-local' || type === 'time';
}

export const Input = React.forwardRef<HTMLInputElement, InputProps>(
  ({ className, type = 'text', controlSize = 'default', onChange, value, defaultValue, ...props }, ref) => {
    if (isPickerType(type)) {
      const strValue = value !== undefined && value !== null ? String(value) : undefined;
      const strDefault =
        defaultValue !== undefined && defaultValue !== null ? String(defaultValue) : undefined;
      return (
        <DateTimePicker
          mode={type}
          value={strValue}
          defaultValue={strDefault}
          placeholder={props.placeholder}
          disabled={props.disabled}
          controlSize={controlSize}
          className={typeof className === 'string' ? className : undefined}
          id={props.id}
          name={props.name}
          required={props.required}
          aria-label={props['aria-label']}
          aria-invalid={props['aria-invalid']}
          onValueChange={(next) => {
            if (!onChange) return;
            const synthetic = {
              target: { value: next, name: props.name ?? '' },
              currentTarget: { value: next, name: props.name ?? '' },
              preventBaseUIHandler: () => {},
              baseUIHandlerPrevented: false,
            } as unknown as Parameters<NonNullable<InputProps['onChange']>>[0];
            onChange(synthetic);
          }}
        />
      );
    }

    return (
      <BaseInput
        ref={ref}
        type={type}
        value={value}
        defaultValue={defaultValue}
        onChange={onChange}
        data-slot="input"
        className={cn(
          'focus-field w-full min-w-0 rounded-[8px] border border-[#E5E5E5] bg-card px-2.5 text-[13px] text-foreground shadow-[0_1px_2px_rgba(0,0,0,0.04)] placeholder:text-[#A3A3A3] disabled:pointer-events-none disabled:cursor-not-allowed disabled:bg-muted/60 disabled:opacity-60 aria-invalid:border-destructive aria-invalid:ring-2 aria-invalid:ring-destructive/20 dark:border-[#2E2E32]',
          controlSize === 'lg' ? 'h-9' : 'h-8',
          className,
        )}
        {...props}
      />
    );
  },
);
Input.displayName = 'Input';
