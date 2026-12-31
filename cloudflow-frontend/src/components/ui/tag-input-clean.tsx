import * as React from 'react';
import { IconX } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export interface TagInputCleanProps {
  value: string[];
  onChange: (tags: string[]) => void;
  placeholder?: string;
  maxTags?: number;
  disabled?: boolean;
  className?: string;
}

export function TagInputClean({
  value = [],
  onChange,
  placeholder = '输入标签后按回车…',
  maxTags = 12,
  disabled = false,
  className,
}: TagInputCleanProps) {
  const [draft, setDraft] = React.useState('');

  const commit = (raw: string) => {
    const cleaned = raw.trim();
    if (!cleaned || disabled) return;
    if (value.includes(cleaned) || value.length >= maxTags) {
      setDraft('');
      return;
    }
    onChange([...value, cleaned]);
    setDraft('');
  };

  return (
    <div
      className={cn(
        'flex min-h-8 flex-wrap items-center gap-1.5 rounded-[8px] border border-input bg-card px-2 py-1 text-[13px] focus-within:border-primary',
        disabled && 'cursor-not-allowed opacity-55',
        className,
      )}
    >
      {value.map((tag) => (
        <Badge key={tag} tone="neutral" className="gap-1 px-2 py-0 text-xs font-normal">
          <span>{tag}</span>
          {!disabled ? (
            <button
              type="button"
              onClick={() => onChange(value.filter((t) => t !== tag))}
              className="rounded-full p-0.5 hover:bg-foreground/10"
            >
              <IconX className="size-2.5" stroke={2.2} />
            </button>
          ) : null}
        </Badge>
      ))}
      {!disabled && value.length < maxTags ? (
        <input
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          onBlur={() => commit(draft)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ',') {
              e.preventDefault();
              commit(draft);
            } else if (e.key === 'Backspace' && !draft && value.length > 0) {
              onChange(value.slice(0, -1));
            }
          }}
          placeholder={value.length === 0 ? placeholder : ''}
          className="min-w-[96px] flex-1 bg-transparent text-xs text-foreground placeholder:text-muted-foreground focus:outline-none"
        />
      ) : null}
    </div>
  );
}
