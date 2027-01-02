import * as React from 'react';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { cn } from '@/lib/utils';

export interface MobileActionSheetItem {
  key: string;
  label: string;
  description?: string;
  icon?: React.ReactNode;
  destructive?: boolean;
  disabled?: boolean;
  onSelect: () => void;
}

export interface MobileActionSheetProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title?: string;
  description?: string;
  actions: MobileActionSheetItem[];
  cancelText?: string;
}

export function MobileActionSheet({
  open,
  onOpenChange,
  title,
  description,
  actions,
  cancelText = '取消',
}: MobileActionSheetProps) {
  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent
        side="bottom"
        showCloseButton={false}
        className="inset-x-0 bottom-0 max-h-[80dvh] rounded-t-[16px] rounded-b-none pb-[env(safe-area-inset-bottom)]"
      >
        <div className="mx-auto mt-2 h-1 w-10 rounded-full bg-border" aria-hidden="true" />
        {title || description ? (
          <SheetHeader className="border-b border-border px-4 py-3 text-center">
            {title ? <SheetTitle className="text-sm">{title}</SheetTitle> : null}
            {description ? <SheetDescription>{description}</SheetDescription> : null}
          </SheetHeader>
        ) : null}

        <div className="max-h-[55dvh] divide-y divide-border/70 overflow-y-auto px-2 py-1">
          {actions.map((item) => (
            <button
              key={item.key}
              type="button"
              disabled={item.disabled}
              onClick={() => {
                onOpenChange(false);
                item.onSelect();
              }}
              className={cn(
                'flex min-h-12 w-full cursor-pointer items-center gap-3 rounded-[10px] px-3 py-2.5 text-left text-sm transition-colors hover:bg-muted/70 disabled:cursor-not-allowed disabled:opacity-45',
                item.destructive ? 'text-destructive' : 'text-foreground',
              )}
            >
              {item.icon ? <span className="shrink-0">{item.icon}</span> : null}
              <span className="min-w-0 flex-1">
                <span className="block truncate font-medium">{item.label}</span>
                {item.description ? (
                  <span className="mt-0.5 block truncate text-xs text-muted-foreground">
                    {item.description}
                  </span>
                ) : null}
              </span>
            </button>
          ))}
        </div>

        <div className="border-t border-border bg-card px-3 py-2.5">
          <button
            type="button"
            onClick={() => onOpenChange(false)}
            className="flex min-h-11 w-full cursor-pointer items-center justify-center rounded-[10px] bg-muted text-sm font-medium text-foreground transition-colors hover:bg-muted/80"
          >
            {cancelText}
          </button>
        </div>
      </SheetContent>
    </Sheet>
  );
}
