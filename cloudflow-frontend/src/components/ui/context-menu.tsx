import * as React from 'react';
import { cn } from '@/lib/utils';

export interface ContextMenuItemDef {
  key: string;
  label: string;
  icon?: React.ReactNode;
  shortcut?: string;
  danger?: boolean;
  disabled?: boolean;
  separatorBefore?: boolean;
  onSelect: () => void;
}

export interface ContextMenuProps {
  items: ContextMenuItemDef[];
  children: React.ReactNode;
  disabled?: boolean;
  className?: string;
}

export function ContextMenu({ items, children, disabled = false, className }: ContextMenuProps) {
  const [pos, setPos] = React.useState<{ x: number; y: number } | null>(null);
  const menuRef = React.useRef<HTMLDivElement>(null);

  React.useEffect(() => {
    if (!pos) return;
    const handleClose = (event: MouseEvent | KeyboardEvent) => {
      if (event instanceof KeyboardEvent) {
        if (event.key === 'Escape') setPos(null);
        return;
      }
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
        setPos(null);
      }
    };
    const handleScroll = () => setPos(null);
    window.addEventListener('mousedown', handleClose);
    window.addEventListener('keydown', handleClose);
    window.addEventListener('scroll', handleScroll, true);
    return () => {
      window.removeEventListener('mousedown', handleClose);
      window.removeEventListener('keydown', handleClose);
      window.removeEventListener('scroll', handleScroll, true);
    };
  }, [pos]);

  const handleContextMenu = (e: React.MouseEvent<HTMLDivElement>) => {
    if (disabled || items.length === 0) return;
    e.preventDefault();
    const maxX = Math.max(12, window.innerWidth - 208);
    const maxY = Math.max(12, window.innerHeight - Math.min(items.length * 36 + 20, 320));
    setPos({ x: Math.min(e.clientX, maxX), y: Math.min(e.clientY, maxY) });
  };

  return (
    <div onContextMenu={handleContextMenu} className={className}>
      {children}
      {pos ? (
        <div
          ref={menuRef}
          role="menu"
          style={{ left: `${pos.x}px`, top: `${pos.y}px` }}
          className="fixed z-50 min-w-[180px] rounded-[10px] border border-border bg-popover p-1 text-popover-foreground shadow-lg"
        >
          {items.map((item) => (
            <React.Fragment key={item.key}>
              {item.separatorBefore ? <div className="my-1 h-px bg-border" /> : null}
              <button
                type="button"
                role="menuitem"
                disabled={item.disabled}
                onClick={() => {
                  setPos(null);
                  item.onSelect();
                }}
                className={cn(
                  'flex w-full items-center justify-between gap-2 rounded-[7px] px-2.5 py-1.5 text-left text-xs font-medium transition-colors disabled:pointer-events-none disabled:opacity-45',
                  item.danger
                    ? 'text-destructive hover:bg-destructive/10'
                    : 'text-foreground hover:bg-muted',
                )}
              >
                <span className="flex min-w-0 items-center gap-2 truncate">
                  {item.icon ? <span className="shrink-0 opacity-80">{item.icon}</span> : null}
                  <span className="truncate">{item.label}</span>
                </span>
                {item.shortcut ? (
                  <span className="shrink-0 font-mono text-[10px] text-muted-foreground">{item.shortcut}</span>
                ) : null}
              </button>
            </React.Fragment>
          ))}
        </div>
      ) : null}
    </div>
  );
}
