import * as React from 'react';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface MobileFilterDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title?: string;
  description?: string;
  onReset?: () => void;
  onConfirm?: () => void;
  confirmText?: string;
  resetText?: string;
  children: React.ReactNode;
  className?: string;
}

export function MobileFilterDrawer({
  open,
  onOpenChange,
  title = '筛选条件',
  description,
  onReset,
  onConfirm,
  confirmText = '应用筛选',
  resetText = '重置',
  children,
  className,
}: MobileFilterDrawerProps) {
  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent
        side="bottom"
        className={cn(
          'inset-x-0 bottom-0 max-h-[85dvh] rounded-t-[16px] rounded-b-none pb-[env(safe-area-inset-bottom)]',
          className,
        )}
      >
        <div className="mx-auto mt-2 h-1 w-10 rounded-full bg-border" aria-hidden="true" />
        <SheetHeader className="border-b border-border px-4 py-3">
          <SheetTitle className="text-[15px]">{title}</SheetTitle>
          {description ? <SheetDescription>{description}</SheetDescription> : null}
        </SheetHeader>

        <div className="min-h-0 flex-1 space-y-4 overflow-y-auto px-4 py-4">
          {children}
        </div>

        <div className="flex shrink-0 items-center gap-2.5 border-t border-border bg-card px-4 py-3">
          {onReset ? (
            <Button
              type="button"
              variant="outline"
              className="min-h-11 flex-1 text-sm"
              onClick={onReset}
            >
              {resetText}
            </Button>
          ) : null}
          <Button
            type="button"
            className="min-h-11 flex-1 text-sm"
            onClick={() => {
              onConfirm?.();
              onOpenChange(false);
            }}
          >
            {confirmText}
          </Button>
        </div>
      </SheetContent>
    </Sheet>
  );
}
