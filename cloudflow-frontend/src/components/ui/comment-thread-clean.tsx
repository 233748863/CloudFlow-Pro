import * as React from 'react';
import { IconLoader2, IconSend } from '@tabler/icons-react';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';
import { cn } from '@/lib/utils';

export interface CommentThreadMessage {
  id: string;
  authorName: string;
  content: string;
  createdAt?: string;
}

export interface CommentThreadCleanProps {
  messages: CommentThreadMessage[];
  onSubmit?: (content: string) => void | Promise<void>;
  submitting?: boolean;
  placeholder?: string;
  emptyText?: string;
  readOnly?: boolean;
  className?: string;
}

export function CommentThreadClean({
  messages,
  onSubmit,
  submitting = false,
  placeholder = '输入审批讨论意见或补充说明，Ctrl+Enter 快速发送…',
  emptyText = '暂无评论讨论',
  readOnly = false,
  className,
}: CommentThreadCleanProps) {
  const [draft, setDraft] = React.useState('');

  const handleSend = async () => {
    const trimmed = draft.trim();
    if (!trimmed || !onSubmit || submitting) return;
    await onSubmit(trimmed);
    setDraft('');
  };

  return (
    <div className={cn('flex flex-col gap-3', className)}>
      <div className="space-y-2.5">
        {messages.length === 0 ? (
          <div className="rounded-[10px] border border-dashed border-border py-8 text-center text-xs text-muted-foreground">
            {emptyText}
          </div>
        ) : (
          messages.map((msg) => (
            <div key={msg.id} className="flex items-start gap-2.5 rounded-[10px] border border-border bg-card p-3">
              <Avatar className="size-7 shrink-0">
                <AvatarFallback className="bg-primary/10 text-[11px] font-medium text-primary">
                  {(msg.authorName || '?').slice(0, 1)}
                </AvatarFallback>
              </Avatar>
              <div className="min-w-0 flex-1">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-foreground">{msg.authorName}</span>
                  {msg.createdAt ? (
                    <span className="font-mono text-[11px] text-muted-foreground">{msg.createdAt}</span>
                  ) : null}
                </div>
                <p className="mt-1 whitespace-pre-wrap break-words text-[13px] leading-relaxed text-foreground/90">
                  {msg.content}
                </p>
              </div>
            </div>
          ))
        )}
      </div>

      {!readOnly && onSubmit ? (
        <div className="rounded-[10px] border border-border bg-card p-2.5">
          <Textarea
            rows={2}
            value={draft}
            disabled={submitting}
            onChange={(e) => setDraft(e.target.value)}
            onKeyDown={(e) => {
              if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
                e.preventDefault();
                void handleSend();
              }
            }}
            placeholder={placeholder}
            className="resize-none border-0 bg-transparent p-1 text-[13px] shadow-none focus-visible:ring-0"
          />
          <div className="mt-2 flex items-center justify-between border-t border-border/60 pt-2">
            <span className="text-[11px] text-muted-foreground">所有审批参与人可见</span>
            <Button
              type="button"
              size="sm"
              className="h-7 px-3 text-xs"
              disabled={!draft.trim() || submitting}
              onClick={() => void handleSend()}
            >
              {submitting ? (
                <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
              ) : (
                <IconSend className="mr-1.5 size-3.5" />
              )}
              发送评论
            </Button>
          </div>
        </div>
      ) : null}
    </div>
  );
}
