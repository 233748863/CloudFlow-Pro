import * as React from 'react';
import { IconChevronDown } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

interface AccordionContextValue {
  openValues: string[];
  toggle: (value: string) => void;
}

const AccordionContext = React.createContext<AccordionContextValue | null>(null);

export interface AccordionProps extends React.HTMLAttributes<HTMLDivElement> {
  type?: 'single' | 'multiple';
  defaultValue?: string | string[];
  value?: string | string[];
  onValueChange?: (value: string[]) => void;
  collapsible?: boolean;
}

function normalizeValues(v?: string | string[]): string[] {
  if (!v) return [];
  return Array.isArray(v) ? v : [v];
}

export function Accordion({
  type = 'multiple',
  defaultValue,
  value,
  onValueChange,
  collapsible = true,
  className,
  children,
  ...props
}: AccordionProps) {
  const [internal, setInternal] = React.useState<string[]>(() => normalizeValues(defaultValue));
  const isControlled = value !== undefined;
  const openValues = isControlled ? normalizeValues(value) : internal;

  const toggle = React.useCallback(
    (itemValue: string) => {
      const exists = openValues.includes(itemValue);
      let next: string[];
      if (type === 'single') {
        next = exists ? (collapsible ? [] : [itemValue]) : [itemValue];
      } else {
        next = exists ? openValues.filter((v) => v !== itemValue) : [...openValues, itemValue];
      }
      if (!isControlled) {
        setInternal(next);
      }
      onValueChange?.(next);
    },
    [collapsible, isControlled, onValueChange, openValues, type],
  );

  return (
    <AccordionContext.Provider value={{ openValues, toggle }}>
      <div className={cn('divide-y divide-border rounded-[10px] border border-border bg-card', className)} {...props}>
        {children}
      </div>
    </AccordionContext.Provider>
  );
}

const AccordionItemContext = React.createContext<{ value: string; isOpen: boolean } | null>(null);

export interface AccordionItemProps extends React.HTMLAttributes<HTMLDivElement> {
  value: string;
}

export function AccordionItem({ value, className, children, ...props }: AccordionItemProps) {
  const ctx = React.useContext(AccordionContext);
  const isOpen = ctx ? ctx.openValues.includes(value) : false;
  return (
    <AccordionItemContext.Provider value={{ value, isOpen }}>
      <div data-state={isOpen ? 'open' : 'closed'} className={cn('overflow-hidden', className)} {...props}>
        {children}
      </div>
    </AccordionItemContext.Provider>
  );
}

export interface AccordionTriggerProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  badge?: React.ReactNode;
}

export function AccordionTrigger({ className, children, badge, ...props }: AccordionTriggerProps) {
  const ctx = React.useContext(AccordionContext);
  const item = React.useContext(AccordionItemContext);
  const isOpen = item?.isOpen ?? false;

  return (
    <button
      type="button"
      aria-expanded={isOpen}
      onClick={() => item && ctx?.toggle(item.value)}
      className={cn(
        'flex w-full items-center justify-between gap-2 px-3.5 py-2.5 text-left text-[13px] font-medium text-foreground transition-colors hover:bg-muted/50',
        className,
      )}
      {...props}
    >
      <span className="flex min-w-0 items-center gap-2 truncate">{children}</span>
      <span className="flex shrink-0 items-center gap-2">
        {badge}
        <IconChevronDown
          className={cn('size-4 text-muted-foreground transition-transform duration-200', isOpen && 'rotate-180')}
          stroke={1.75}
        />
      </span>
    </button>
  );
}

export function AccordionContent({ className, children, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  const item = React.useContext(AccordionItemContext);
  if (!item?.isOpen) return null;
  return (
    <div className={cn('border-t border-border/60 bg-background/40 px-3.5 py-3 text-[13px]', className)} {...props}>
      {children}
    </div>
  );
}
