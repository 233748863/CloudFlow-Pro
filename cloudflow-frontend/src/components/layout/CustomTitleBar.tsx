import React from 'react';
import { getCurrentWindow } from '@tauri-apps/api/window';
import { IconMinus, IconSquare, IconX } from '@tabler/icons-react';
import { cn } from '@/utils/cn';

const titlebarBtnClass =
  'flex h-8 w-10 items-center justify-center text-muted-foreground transition-colors hover:text-foreground';

export const CustomTitleBar: React.FC = () => {
  const [isMaximized, setIsMaximized] = React.useState(false);
  const isTogglingMaximizeRef = React.useRef(false);

  React.useEffect(() => {
    const appWindow = getCurrentWindow();

    const checkMaximized = async () => {
      try {
        const maximized = await appWindow.isMaximized();
        setIsMaximized(maximized);
      } catch {
        setIsMaximized(false);
      }
    };

    void checkMaximized();

    const unlisten = appWindow.onResized(() => {
      void checkMaximized();
    });

    return () => {
      void unlisten.then((fn) => fn());
    };
  }, []);

  const handleMinimize = async () => {
    const appWindow = getCurrentWindow();
    await appWindow.minimize().catch(() => undefined);
  };

  const handleMaximize = async () => {
    if (isTogglingMaximizeRef.current) {
      return;
    }

    isTogglingMaximizeRef.current = true;
    const appWindow = getCurrentWindow();
    try {
      await appWindow.toggleMaximize();
      const maximized = await appWindow.isMaximized();
      setIsMaximized(maximized);
    } catch {
      setIsMaximized(false);
    } finally {
      window.setTimeout(() => {
        isTogglingMaximizeRef.current = false;
      }, 180);
    }
  };

  const handleClose = async () => {
    const appWindow = getCurrentWindow();
    await appWindow.close().catch(() => undefined);
  };

  const handleDragStart = async (event: React.PointerEvent<HTMLDivElement>) => {
    if (event.button !== 0 || event.detail > 1) {
      return;
    }

    const target = event.target as HTMLElement | null;
    if (target?.closest('button')) {
      return;
    }

    await getCurrentWindow().startDragging().catch(() => undefined);
  };

  return (
    <div
      onPointerDown={handleDragStart}
      onDoubleClick={handleMaximize}
      className="fixed left-0 right-0 top-0 z-50 flex h-8 select-none items-center justify-between border-b border-border bg-card transition-colors"
    >
      <div className="flex h-full items-center gap-2 px-3">
        <div className="flex h-5 w-5 items-center justify-center overflow-hidden rounded-md border border-border bg-card">
          <img src="/icon.svg" alt="CloudFlow Pro" className="h-4 w-4 object-contain" />
        </div>
        <span className="text-[13px] font-semibold text-foreground">
          CloudFlow Pro
        </span>
      </div>

      <div className="flex h-full" onDoubleClick={(event) => event.stopPropagation()}>
        <button
          type="button"
          onClick={handleMinimize}
          className={cn(titlebarBtnClass, 'hover:bg-muted')}
          data-tooltip="最小化"
          aria-label="最小化"
        >
          <IconMinus size={14} stroke={2.2} />
        </button>

        <button
          type="button"
          onClick={handleMaximize}
          className={cn(titlebarBtnClass, 'hover:bg-muted')}
          data-tooltip={isMaximized ? '还原' : '最大化'}
          aria-label={isMaximized ? '还原' : '最大化'}
        >
          {isMaximized ? (
            <svg width="14" height="14" viewBox="0 0 14 14" fill="none" stroke="currentColor" strokeWidth="1.5">
              <rect x="3" y="3" width="8" height="8" rx="1" />
              <path d="M5 3V1.5C5 1.22 5.22 1 5.5 1H12.5C12.78 1 13 1.22 13 1.5V8.5C13 8.78 12.78 9 12.5 9H11" />
            </svg>
          ) : (
            <IconSquare size={14} stroke={1.6} />
          )}
        </button>

        <button
          type="button"
          onClick={handleClose}
          className={cn(titlebarBtnClass, 'hover:bg-destructive hover:text-destructive-foreground')}
          data-tooltip="关闭"
          aria-label="关闭"
        >
          <IconX size={16} stroke={2} />
        </button>
      </div>
    </div>
  );
};
