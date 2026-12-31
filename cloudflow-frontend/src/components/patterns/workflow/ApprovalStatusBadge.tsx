import * as React from 'react';
import { IconClock } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';
import { getInstanceStatusMeta } from './workflowFormatters';
import { ApprovalDrawer } from './ApprovalDrawer';

export interface ApprovalStatusBadgeProps {
  instanceId?: string | null;
  taskId?: string | null;
  status?: string | null;
  clickable?: boolean;
  size?: 'sm' | 'md';
  onActionCompleted?: () => void;
  className?: string;
}

export function ApprovalStatusBadge({
  instanceId,
  taskId,
  status,
  clickable = true,
  size = 'sm',
  onActionCompleted,
  className,
}: ApprovalStatusBadgeProps) {
  const [drawerOpen, setDrawerOpen] = React.useState(false);
  const meta = getInstanceStatusMeta(status);
  const canOpen = clickable && Boolean(instanceId || taskId);

  return (
    <>
      <button
        type="button"
        disabled={!canOpen}
        onClick={(e) => {
          if (!canOpen) return;
          e.stopPropagation();
          setDrawerOpen(true);
        }}
        className={cn(
          'inline-flex items-center focus:outline-none',
          canOpen ? 'cursor-pointer' : 'cursor-default',
          className,
        )}
        title={canOpen ? '点击原地查看审批进度与操作' : undefined}
      >
        <Badge tone="neutral"
          className={cn(
            'gap-1 font-medium transition-opacity',
            size === 'sm' ? 'h-5 px-1.5 text-[11px]' : 'h-6 px-2 text-xs',
            canOpen && 'hover:opacity-80',
            meta.className,
          )}
        >
          {status?.toUpperCase() === 'RUNNING' ? <IconClock className="size-3" /> : null}
          {meta.label}
        </Badge>
      </button>

      {drawerOpen && (instanceId || taskId) ? (
        <ApprovalDrawer
          open={drawerOpen}
          onOpenChange={setDrawerOpen}
          instanceId={instanceId}
          taskId={taskId}
          onActionCompleted={onActionCompleted}
        />
      ) : null}
    </>
  );
}
