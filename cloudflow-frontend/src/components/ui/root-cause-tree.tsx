import * as React from 'react';
import { IconAlertCircle, IconAlertTriangle, IconGitFork, IconInfoCircle, IconTool } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface RootCauseNode {
  id: string;
  label: string;
  severity?: string;
  detail?: string;
  suggestedAction?: string;
  children?: RootCauseNode[];
}

export interface RootCauseTreeProps {
  root: RootCauseNode | null | undefined;
  onAction?: (action: string, node: RootCauseNode) => void;
  className?: string;
}

const SEVERITY_STYLE: Record<string, { badge: string; border: string; icon: React.ReactNode }> = {
  CRITICAL: {
    badge: 'bg-red-500/12 text-red-700 dark:text-red-400',
    border: 'border-red-500/40',
    icon: <IconAlertCircle className="size-4 text-red-500" />,
  },
  HIGH: {
    badge: 'bg-red-500/12 text-red-700 dark:text-red-400',
    border: 'border-red-500/35',
    icon: <IconAlertCircle className="size-4 text-red-500" />,
  },
  MEDIUM: {
    badge: 'bg-amber-500/12 text-amber-700 dark:text-amber-400',
    border: 'border-amber-500/35',
    icon: <IconAlertTriangle className="size-4 text-amber-500" />,
  },
  LOW: {
    badge: 'bg-blue-500/12 text-blue-700 dark:text-blue-400',
    border: 'border-blue-500/30',
    icon: <IconInfoCircle className="size-4 text-blue-500" />,
  },
};

export function RootCauseTree({ root, onAction, className }: RootCauseTreeProps) {
  if (!root) {
    return (
      <div className={cn('rounded-[10px] border border-border bg-card p-4 text-xs text-muted-foreground', className)}>
        暂无结构化根因诊断树
      </div>
    );
  }

  const renderNode = (node: RootCauseNode, depth: number): React.ReactNode => {
    const sev = SEVERITY_STYLE[(node.severity ?? 'MEDIUM').toUpperCase()] ?? SEVERITY_STYLE.MEDIUM;
    return (
      <div key={node.id} className={cn(depth > 0 && 'ml-5 border-l border-border pl-3.5 pt-2')}>
        <div className={cn('rounded-[10px] border bg-card p-3', sev.border)}>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              {depth === 0 ? <IconGitFork className="size-4 text-primary" /> : sev.icon}
              <span className="text-xs font-semibold text-foreground">{node.label}</span>
              {node.severity ? (
                <Badge tone="neutral" className={cn('h-4 px-1.5 text-[10px]', sev.badge)}>
                  {node.severity}
                </Badge>
              ) : null}
            </div>
            {node.suggestedAction && onAction ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-6 px-2 text-[11px]"
                onClick={() => onAction(node.suggestedAction!, node)}
              >
                <IconTool className="mr-1 size-3" />
                {node.suggestedAction}
              </Button>
            ) : null}
          </div>
          {node.detail ? (
            <p className="mt-1.5 text-xs leading-relaxed text-muted-foreground">{node.detail}</p>
          ) : null}
        </div>
        {node.children && node.children.length > 0 ? (
          <div className="space-y-0">{node.children.map((child) => renderNode(child, depth + 1))}</div>
        ) : null}
      </div>
    );
  };

  return <div className={className}>{renderNode(root, 0)}</div>;
}
