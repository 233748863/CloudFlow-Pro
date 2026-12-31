import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { IconExternalLink } from '@tabler/icons-react';
import { AgentTrail, type AgentTrailState, type AgentTrailStep } from '@/components/ui/agent-trail';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { getApprovalWorkspace, getFormFileDownloadUrl } from '@/services/workflow';
import type { TrailStepVO } from '@/services/workflow/types';
import { formatDurationMs } from './workflowFormatters';
import { ApprovalDrawer } from './ApprovalDrawer';

export interface EmbeddedApprovalTimelineProps {
  instanceId?: string | null;
  title?: string;
  compact?: boolean;
  onActionCompleted?: () => void;
  className?: string;
}

function mapTrailState(step: TrailStepVO): AgentTrailState {
  const status = (step.status ?? step.actionType ?? '').toUpperCase();
  if (['REJECT', 'REJECT_JUMP', 'TERMINATE', 'AUTO_REJECT'].includes(status)) return 'failed';
  if (['WITHDRAW', 'CANCEL', 'INVALIDATE'].includes(status)) return 'declined';
  if (['PENDING', 'WAITING', 'RUNNING'].includes(status)) return 'waiting';
  if (status === 'SKIP') return 'skipped';
  return 'done';
}

export function EmbeddedApprovalTimeline({
  instanceId,
  title = '审批流转进度',
  compact = true,
  onActionCompleted,
  className,
}: EmbeddedApprovalTimelineProps) {
  const [drawerOpen, setDrawerOpen] = React.useState(false);

  const wsQuery = useQuery({
    queryKey: ['workflow', 'embedded-workspace', instanceId],
    queryFn: () => getApprovalWorkspace(instanceId!),
    enabled: Boolean(instanceId),
    staleTime: 15_000,
  });

  if (!instanceId) {
    return (
      <div className="rounded-[10px] border border-dashed border-border p-4 text-center text-xs text-muted-foreground">
        该业务单据尚未发起审批流程
      </div>
    );
  }

  if (wsQuery.isLoading) {
    return (
      <div className="space-y-2 rounded-[10px] border border-border p-4">
        <Skeleton className="h-4 w-32" />
        <Skeleton className="h-12 w-full" />
        <Skeleton className="h-12 w-full" />
      </div>
    );
  }

  const ws = wsQuery.data;
  const steps: AgentTrailStep[] = (ws?.trail ?? []).map((t) => ({
    id: t.actionId,
    title: t.nodeName || t.actionLabel || '审批节点',
    tag: t.actionLabel || t.actionType,
    state: mapTrailState(t),
    actorName: t.operatorName,
    actorDept: t.operatorDeptName,
    onBehalfOf: t.onBehalfOfUserName,
    timestamp: t.createTime?.slice(5, 16),
    durationText: t.durationMs ? formatDurationMs(t.durationMs) : undefined,
    comment: t.comment,
    signatureUrl: t.signatureFileId ? getFormFileDownloadUrl(t.signatureFileId) : undefined,
    verifiedLabel: t.verifiedMode && t.verifiedMode !== 'NONE' ? `核验: ${t.verifiedMode}` : undefined,
  }));

  return (
    <div className={className}>
      <div className="mb-2 flex items-center justify-between">
        <span className="text-xs font-semibold text-foreground">{title}</span>
        <Button type="button" variant="outline" size="sm" className="h-7 px-2 text-xs" onClick={() => setDrawerOpen(true)}>
          <IconExternalLink className="mr-1 size-3.5" />
          打开审批详情
        </Button>
      </div>
      <AgentTrail steps={steps} compact={compact} />

      {drawerOpen ? (
        <ApprovalDrawer
          open={drawerOpen}
          onOpenChange={setDrawerOpen}
          instanceId={instanceId}
          onActionCompleted={() => {
            void wsQuery.refetch();
            onActionCompleted?.();
          }}
        />
      ) : null}
    </div>
  );
}
