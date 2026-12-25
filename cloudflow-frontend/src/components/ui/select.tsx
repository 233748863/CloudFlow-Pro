import * as React from 'react';
import { Select as BaseSelect } from '@base-ui/react/select';
import { IconCheck, IconChevronDown } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

function collectSelectItems(
  nodes: React.ReactNode,
  acc: Array<{ value: unknown; label: React.ReactNode }>,
): void {
  React.Children.forEach(nodes, (child) => {
    if (!React.isValidElement<{ value?: unknown; children?: React.ReactNode }>(child)) {
      return;
    }
    if (child.type === SelectItem && 'value' in child.props && child.props.value !== undefined) {
      acc.push({
        value: child.props.value,
        label: child.props.children,
      });
      return;
    }
    if (child.props.children) {
      collectSelectItems(child.props.children, acc);
    }
  });
}

export function Select<Value = string, Multiple extends boolean | undefined = false>({
  children,
  items,
  value,
  ...props
}: BaseSelect.Root.Props<Value, Multiple>) {
  const derivedItems = React.useMemo(() => {
    if (items !== undefined) return items;
    const collected: Array<{ value: unknown; label: React.ReactNode }> = [];
    collectSelectItems(children, collected);
    return collected.length > 0 ? collected : undefined;
  }, [children, items]);

  const normalizedValue = React.useMemo(() => {
    if (value !== '') return value;
    if (items !== undefined) return value;
    const hasEmptyOption =
      Array.isArray(derivedItems) &&
      derivedItems.some((item) => item != null && 'value' in item && item.value === '');
    return hasEmptyOption ? value : null;
  }, [value, items, derivedItems]);

  return (
    <BaseSelect.Root<Value, Multiple>
      items={derivedItems}
      value={normalizedValue as BaseSelect.Root.Props<Value, Multiple>['value']}
      {...props}
    >
      {children}
    </BaseSelect.Root>
  );
}

export const SelectGroup = BaseSelect.Group;
export const SelectValue = BaseSelect.Value;

export function SelectTrigger({
  className,
  children,
  controlSize = 'default',
  ...props
}: React.ComponentProps<typeof BaseSelect.Trigger> & {
  controlSize?: 'default' | 'lg';
}) {
  return (
    <BaseSelect.Trigger
      data-slot="select-trigger"
      className={cn(
        'focus-field inline-flex w-full cursor-pointer items-center justify-between gap-2 rounded-[6px] border border-input bg-card px-2.5 text-[13px] text-foreground transition-colors hover:border-slate-300 disabled:pointer-events-none disabled:opacity-50 data-placeholder:text-slate-400',
        controlSize === 'lg' ? 'h-9' : 'h-8',
        className,
      )}
      {...props}
    >
      <span className="min-w-0 flex-1 truncate text-left">{children}</span>
      <BaseSelect.Icon className="shrink-0 text-muted-foreground">
        <IconChevronDown className="size-3.5" stroke={1.75} />
      </BaseSelect.Icon>
    </BaseSelect.Trigger>
  );
}

export function SelectContent({
  className,
  children,
  sideOffset = 4,
  align = 'start',
  ...props
}: React.ComponentProps<typeof BaseSelect.Popup> & {
  sideOffset?: number;
  align?: 'start' | 'center' | 'end';
}) {
  return (
    <BaseSelect.Portal>
      <BaseSelect.Positioner
        side="bottom"
        align={align}
        sideOffset={sideOffset}
        alignItemWithTrigger={false}
        className="z-[70] outline-none"
      >
        <BaseSelect.Popup
          data-slot="select-content"
          className={cn(
            'smooth-shadow-ring-xl max-h-60 w-[var(--anchor-width)] max-w-[calc(100vw-24px)] overflow-y-auto rounded-[8px] border border-border bg-popover p-1 text-[13px] text-popover-foreground transition duration-150 data-ending-style:scale-[0.98] data-ending-style:opacity-0 data-starting-style:scale-[0.98] data-starting-style:opacity-0',
            className,
          )}
          {...props}
        >
          <BaseSelect.List className="space-y-0.5">{children}</BaseSelect.List>
        </BaseSelect.Popup>
      </BaseSelect.Positioner>
    </BaseSelect.Portal>
  );
}

export function SelectItem({
  className,
  children,
  ...props
}: React.ComponentProps<typeof BaseSelect.Item>) {
  return (
    <BaseSelect.Item
      data-slot="select-item"
      className={cn(
        'relative flex h-8 cursor-pointer items-center justify-between gap-2 rounded-[5px] px-2.5 text-[13px] text-foreground outline-none select-none data-disabled:pointer-events-none data-disabled:opacity-50 data-highlighted:bg-muted data-selected:bg-primary/8 data-selected:font-medium data-selected:text-primary',
        className,
      )}
      {...props}
    >
      <BaseSelect.ItemText className="min-w-0 flex-1 truncate">{children}</BaseSelect.ItemText>
      <BaseSelect.ItemIndicator className="shrink-0 text-primary">
        <IconCheck className="size-3.5" stroke={2} />
      </BaseSelect.ItemIndicator>
    </BaseSelect.Item>
  );
}

export function SelectLabel({
  className,
  ...props
}: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      role="presentation"
      data-slot="select-label"
      className={cn('px-2.5 py-1 text-[11px] font-medium text-muted-foreground', className)}
      {...props}
    />
  );
}
