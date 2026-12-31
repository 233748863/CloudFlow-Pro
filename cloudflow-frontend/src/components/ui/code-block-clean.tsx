import * as React from 'react';
import { IconCheck, IconCopy } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface CodeBlockCleanProps {
  code: string;
  language?: string;
  title?: string;
  editable?: boolean;
  onChange?: (next: string) => void;
  maxHeight?: number;
  className?: string;
}

export function CodeBlockClean({
  code,
  language = 'json',
  title,
  editable = false,
  onChange,
  maxHeight = 360,
  className,
}: CodeBlockCleanProps) {
  const [copied, setCopied] = React.useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1600);
    } catch {
      // Clipboard unavailable in restricted contexts
    }
  };

  const lines = code.split('\n');

  return (
    <div className={cn('overflow-hidden rounded-[10px] border border-border bg-muted/30', className)}>
      <div className="flex items-center justify-between border-b border-border bg-muted/50 px-3 py-1.5">
        <div className="flex items-center gap-2 text-[11px] font-medium text-muted-foreground">
          {title ? <span className="text-foreground">{title}</span> : null}
          <span className="rounded bg-background px-1.5 py-0.5 font-mono uppercase">{language}</span>
        </div>
        <Button type="button" variant="ghost" size="sm" className="h-6 px-2 text-[11px]" onClick={() => void handleCopy()}>
          {copied ? <IconCheck className="mr-1 size-3 text-emerald-600" /> : <IconCopy className="mr-1 size-3" />}
          {copied ? '已复制' : '复制'}
        </Button>
      </div>

      {editable ? (
        <textarea
          value={code}
          onChange={(e) => onChange?.(e.target.value)}
          spellCheck={false}
          style={{ maxHeight: `${maxHeight}px` }}
          className="min-h-[160px] w-full resize-y bg-transparent p-3 font-mono text-xs leading-5 text-foreground focus:outline-none"
        />
      ) : (
        <div style={{ maxHeight: `${maxHeight}px` }} className="overflow-auto p-3 font-mono text-xs leading-5">
          {lines.map((line, i) => (
            <div key={i} className="flex gap-3">
              <span className="w-7 shrink-0 select-none text-right text-muted-foreground/55 tabular-nums">
                {i + 1}
              </span>
              <pre className="m-0 whitespace-pre-wrap break-all text-foreground/90">{line || ' '}</pre>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
