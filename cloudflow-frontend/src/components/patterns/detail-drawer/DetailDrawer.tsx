import * as React from 'react';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { EmbeddedApprovalTimeline } from '@/components/patterns/workflow/EmbeddedApprovalTimeline';
import { cn } from '@/lib/utils';

export interface DetailDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: React.ReactNode;
  description?: React.ReactNode;
  headerExtra?: React.ReactNode;
  footer?: React.ReactNode;
  size?: 'sm' | 'md' | 'lg' | 'xl';
  approvalInstanceId?: string | null;
  onApprovalActionCompleted?: () => void;
  className?: string;
  bodyClassName?: string;
  children: React.ReactNode;
}

export function DetailDrawer({
  open,
  onOpenChange,
  title,
  description,
  headerExtra,
  footer,
  size = 'lg',
  approvalInstanceId,
  onApprovalActionCompleted,
  className,
  bodyClassName,
  children,
}: DetailDrawerProps) {
  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent side="right" size={size} className={className}>
        <SheetHeader>
          <div className="flex items-start justify-between gap-3 pr-7">
            <div className="min-w-0 flex-1">
              <SheetTitle className="truncate">{title}</SheetTitle>
              {description ? (
                <SheetDescription className="mt-0.5 truncate">
                  {description}
                </SheetDescription>
              ) : null}
            </div>
            {headerExtra ? (
              <div className="flex shrink-0 items-center gap-1.5">{headerExtra}</div>
            ) : null}
          </div>
        </SheetHeader>

        <div className={cn('min-h-0 flex-1 overflow-y-auto px-4 py-3 sm:px-5 sm:py-4', bodyClassName)}>
          {approvalInstanceId ? (
            <Tabs defaultValue="detail" className="space-y-3">
              <TabsList variant="tray">
                <TabsTrigger value="detail" className="text-xs">业务单据详情</TabsTrigger>
                <TabsTrigger value="approval" className="text-xs">审批进度与轨迹</TabsTrigger>
              </TabsList>
              <TabsContent value="detail">{children}</TabsContent>
              <TabsContent value="approval">
                <EmbeddedApprovalTimeline
                  instanceId={approvalInstanceId}
                  onActionCompleted={onApprovalActionCompleted}
                />
              </TabsContent>
            </Tabs>
          ) : (
            children
          )}
        </div>

        {footer ? (
          <div className="flex shrink-0 items-center justify-end gap-2 border-t border-border bg-card px-5 py-3">
            {footer}
          </div>
        ) : null}
      </SheetContent>
    </Sheet>
  );
}
