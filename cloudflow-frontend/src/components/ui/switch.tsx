import * as React from 'react';
import { cn } from '@/lib/utils';

export function Switch({
  className,
  checked,
  defaultChecked = false,
  onCheckedChange,
  onClick,
  ...props
}: Omit<React.ComponentProps<'button'>, 'onChange'> & {
  checked?: boolean;
  defaultChecked?: boolean;
  onCheckedChange?: (checked: boolean) => void;
}) {
  const [inner, setInner] = React.useState(defaultChecked);
  const isOn = checked ?? inner;

  return (
    <button
      type="button"
      role="switch"
      aria-checked={isOn}
      data-slot="switch"
      data-on={isOn ? 'true' : 'false'}
      className={cn(
        't-toggle peer relative inline-flex h-[18px] w-[32px] shrink-0 cursor-pointer items-center rounded-full border border-transparent outline-none focus-visible:ring-2 focus-visible:ring-ring/40 disabled:cursor-not-allowed disabled:opacity-50 data-[on=false]:bg-slate-300 data-[on=true]:bg-primary',
        className,
      )}
      onClick={(event) => {
        if (checked === undefined) setInner(!isOn);
        onCheckedChange?.(!isOn);
        onClick?.(event);
      }}
      {...props}
    >
      <span
        aria-hidden="true"
        data-slot="switch-thumb"
        className="t-toggle-thumb pointer-events-none block h-3.5 rounded-full bg-white"
      />
    </button>
  );
}
