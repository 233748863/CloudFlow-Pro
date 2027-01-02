import * as React from 'react';
import { Dialog as BaseDialog } from '@base-ui/react/dialog';
import { IconX } from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { useBreakpoint } from '@/hooks/useBreakpoint';

export function Sheet(props: React.ComponentProps<typeof BaseDialog.Root>) {
  return <BaseDialog.Root data-slot="sheet" {...props} />;
}

export function SheetTrigger(props: React.ComponentProps<typeof BaseDialog.Trigger>) {
  return <BaseDialog.Trigger data-slot="sheet-trigger" {...props} />;
}

export function SheetClose(props: React.ComponentProps<typeof BaseDialog.Close>) {
  return <BaseDialog.Close data-slot="sheet-close" {...props} />;
}

export function SheetPortal(props: React.ComponentProps<typeof BaseDialog.Portal>) {
  return <BaseDialog.Portal data-slot="sheet-portal" {...props} />;
}

export function SheetOverlay({
  className,
  ...props
}: React.ComponentProps<typeof BaseDialog.Backdrop>) {
  return (
    <BaseDialog.Backdrop
      data-slot="sheet-overlay"
      className={cn(
        'fixed inset-0 z-50 bg-slate-900/28 backdrop-blur-[1.5px] transition-opacity duration-200 data-ending-style:opacity-0 data-starting-style:opacity-0',
        className,
      )}
      {...props}
    />
  );
}

const sheetWidthMap = {
  sm: 'w-[420px]',
  md: 'w-[680px]',
  lg: 'w-[860px]',
  xl: 'w-[880px]',
} as const;

export function SheetContent({
  className,
  children,
  side = 'right',
  size = 'md',
  showCloseButton = true,
  ...props
}: React.ComponentProps<typeof BaseDialog.Popup> & {
  side?: 'left' | 'right' | 'top' | 'bottom';
  size?: keyof typeof sheetWidthMap;
  showCloseButton?: boolean;
}) {
  const isMobile = useBreakpoint() === 'mobile';
  return (
    <SheetPortal>
      <SheetOverlay />
      <BaseDialog.Popup
        data-slot="sheet-content"
        data-side={side}
        className={cn(
          'smooth-shadow-ring-xl fixed z-50 flex flex-col overflow-hidden bg-popover text-[13px] text-popover-foreground transition duration-250 ease-[cubic-bezier(0.32,0.72,0,1)] data-ending-style:opacity-0 data-starting-style:opacity-0',
          side === 'right' &&
            (isMobile
              ? 'inset-0 w-screen max-w-none rounded-none pt-[env(safe-area-inset-top)] pb-[env(safe-area-inset-bottom)] data-ending-style:translate-x-5 data-starting-style:translate-x-5'
              : cn(
                  'inset-y-2 right-2 max-w-[calc(100vw-16px)] rounded-[12px] data-ending-style:translate-x-5 data-starting-style:translate-x-5',
                  sheetWidthMap[size],
                )),
          side === 'left' &&
            (isMobile
              ? 'inset-y-0 left-0 w-[84vw] max-w-[300px] rounded-r-[14px] pt-[env(safe-area-inset-top)] pb-[env(safe-area-inset-bottom)] data-ending-style:-translate-x-5 data-starting-style:-translate-x-5'
              : 'inset-y-2 left-2 w-[280px] max-w-[calc(100vw-16px)] rounded-[12px] data-ending-style:-translate-x-5 data-starting-style:-translate-x-5'),
          side === 'bottom' &&
            (isMobile
              ? 'inset-x-0 bottom-0 max-h-[88dvh] rounded-t-[16px] rounded-b-none pb-[env(safe-area-inset-bottom)] data-ending-style:translate-y-4 data-starting-style:translate-y-4'
              : 'inset-x-2 bottom-2 max-h-[85vh] rounded-[12px] data-ending-style:translate-y-4 data-starting-style:translate-y-4'),
          side === 'top' &&
            (isMobile
              ? 'inset-x-0 top-0 max-h-[88dvh] rounded-b-[16px] rounded-t-none pt-[env(safe-area-inset-top)] data-ending-style:-translate-y-4 data-starting-style:-translate-y-4'
              : 'inset-x-2 top-2 max-h-[85vh] rounded-[12px] data-ending-style:-translate-y-4 data-starting-style:-translate-y-4'),
          className,
        )}
        {...props}
      >
        {children}
        {showCloseButton ? (
          <BaseDialog.Close
            data-slot="sheet-close"
            className="absolute right-3.5 top-3.5 inline-flex size-7 cursor-pointer items-center justify-center rounded-[6px] text-muted-foreground transition-colors hover:bg-muted hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring/40 focus-visible:outline-none"
          >
            <IconX className="size-4" stroke={1.75} />
            <span className="sr-only">关闭</span>
          </BaseDialog.Close>
        ) : null}
      </BaseDialog.Popup>
    </SheetPortal>
  );
}

export function SheetHeader({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="sheet-header"
      className={cn('flex shrink-0 flex-col gap-1 border-b border-border bg-card px-5 py-3.5 pr-12', className)}
      {...props}
    />
  );
}

export function SheetTitle({
  className,
  ...props
}: React.ComponentProps<typeof BaseDialog.Title>) {
  return (
    <BaseDialog.Title
      data-slot="sheet-title"
      className={cn('text-[15px] font-semibold tracking-tight text-foreground', className)}
      {...props}
    />
  );
}

export function SheetDescription({
  className,
  ...props
}: React.ComponentProps<typeof BaseDialog.Description>) {
  return (
    <BaseDialog.Description
      data-slot="sheet-description"
      className={cn('text-xs text-muted-foreground', className)}
      {...props}
    />
  );
}

export function SheetFooter({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="sheet-footer"
      className={cn('flex shrink-0 items-center justify-between gap-2 border-t border-border bg-card px-5 py-3', className)}
      {...props}
    />
  );
}
