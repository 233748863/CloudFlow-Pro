import * as React from 'react';
import { Tabs as BaseTabs } from '@base-ui/react/tabs';
import { cn } from '@/lib/utils';

export function Tabs({ className, ...props }: React.ComponentProps<typeof BaseTabs.Root>) {
  return (
    <BaseTabs.Root
      data-slot="tabs"
      className={cn('flex min-h-0 flex-col', className)}
      {...props}
    />
  );
}

export function TabsList({ className, ...props }: React.ComponentProps<typeof BaseTabs.List>) {
  return (
    <BaseTabs.List
      data-slot="tabs-list"
      className={cn(
        'flex shrink-0 items-center gap-4 overflow-x-auto border-b border-border bg-card px-5 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden',
        className,
      )}
      {...props}
    />
  );
}

export function TabsTrigger({ className, ...props }: React.ComponentProps<typeof BaseTabs.Tab>) {
  return (
    <BaseTabs.Tab
      data-slot="tabs-trigger"
      className={cn(
        'relative inline-flex h-10 shrink-0 cursor-pointer items-center gap-1.5 px-0.5 text-[13px] font-medium whitespace-nowrap text-[#737373] transition-colors outline-none hover:text-[#171717] data-selected:font-semibold data-selected:text-[var(--aui-primary)] dark:text-[#8F8F96] dark:hover:text-[#F4F4F5] dark:data-selected:text-[var(--aui-primary)] after:pointer-events-none after:absolute after:inset-x-0 after:bottom-0 after:h-[2px] after:rounded-t-full after:bg-[var(--aui-primary)] after:opacity-0 after:scale-x-50 after:transition-all after:duration-200 data-selected:after:opacity-100 data-selected:after:scale-x-100',
        className,
      )}
      {...props}
    />
  );
}

export function TabsContent({ className, ...props }: React.ComponentProps<typeof BaseTabs.Panel>) {
  return (
    <BaseTabs.Panel
      data-slot="tabs-content"
      className={cn('min-h-0 flex-1 overflow-y-auto pt-3 outline-none', className)}
      {...props}
    />
  );
}
