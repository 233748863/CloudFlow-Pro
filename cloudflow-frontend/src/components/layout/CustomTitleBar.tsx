import React from 'react';
import { getCurrentWindow } from '@tauri-apps/api/window';
import { listen } from '@tauri-apps/api/event';
import {
  IconArrowLeft,
  IconArrowRight,
  IconCloudDownload,
  IconMinus,
  IconRefresh,
  IconServer,
  IconSettings,
  IconSquare,
  IconX,
} from '@tabler/icons-react';
import { cn } from '@/utils/cn';
import { BrandMark } from '@/components/common/BrandLogo';
import { MobileServerConfigDialog } from '@/components/mobile';
import { loadDesktopRuntimeConfig } from '@/services/desktopConfig';
import type { DesktopReleaseCheckVO } from '@/services/system/desktopRelease';
import { navigateTo } from '@/utils/navigation';

const titlebarBtnClass =
  'flex h-8 w-10 cursor-pointer items-center justify-center text-muted-foreground transition-colors hover:text-foreground';

const navBtnClass =
  'flex h-6 w-6 cursor-pointer items-center justify-center rounded-[5px] text-muted-foreground transition-colors hover:bg-muted hover:text-foreground';

function formatServerLabel(apiBaseUrl: string): string {
  try {
    const parsed = new URL(apiBaseUrl);
    return parsed.host;
  } catch {
    return apiBaseUrl || '未配置服务器';
  }
}

export const CustomTitleBar: React.FC = () => {
  const [isMaximized, setIsMaximized] = React.useState(false);
  const [serverDialogOpen, setServerDialogOpen] = React.useState(false);
  const [serverHost, setServerHost] = React.useState<string>('');
  const [availableUpdateVersion, setAvailableUpdateVersion] = React.useState<string | null>(null);
  const isTogglingMaximizeRef = React.useRef(false);

  React.useEffect(() => {
    void loadDesktopRuntimeConfig().then((cfg) => {
      setServerHost(formatServerLabel(cfg.apiBaseUrl));
    });
  }, []);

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

    const unlistenResize = appWindow.onResized(() => {
      void checkMaximized();
    });
    const unlistenServer = listen('cloudflow://open-server-config', () => {
      setServerDialogOpen(true);
    });
    const handleOpenServerUi = () => setServerDialogOpen(true);
    const handleUpdateStatus = (event: Event) => {
      const detail = (event as CustomEvent<DesktopReleaseCheckVO>).detail;
      if (detail?.hasUpdate && detail.latest?.versionName) {
        setAvailableUpdateVersion(detail.latest.versionName);
      } else {
        setAvailableUpdateVersion(null);
      }
    };

    window.addEventListener('cloudflow:open-server-config-ui', handleOpenServerUi);
    window.addEventListener('cloudflow:desktop-update-status', handleUpdateStatus);

    return () => {
      void unlistenResize.then((fn) => fn());
      void unlistenServer.then((fn) => fn());
      window.removeEventListener('cloudflow:open-server-config-ui', handleOpenServerUi);
      window.removeEventListener('cloudflow:desktop-update-status', handleUpdateStatus);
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

  const dragCleanupRef = React.useRef<(() => void) | null>(null);

  React.useEffect(() => {
    return () => {
      dragCleanupRef.current?.();
      dragCleanupRef.current = null;
    };
  }, []);

  const handleTitleBarMouseDown = (event: React.MouseEvent<HTMLDivElement>) => {
    if (event.button !== 0) {
      return;
    }

    const target = event.target as HTMLElement | null;
    if (target?.closest('button, a, input, [role="button"]')) {
      return;
    }

    // MouseEvent.detail 在 Windows WebView2 中精确计数连击次数（PointerEvent.detail 恒为 0）
    if (event.detail >= 2) {
      dragCleanupRef.current?.();
      dragCleanupRef.current = null;
      event.preventDefault();
      void handleMaximize();
      return;
    }

    // 单击后移动达到 4px 阈值再进入 Win32 原生拖动，避免第一次按下立即启动拖动循环吞掉紧随其后的双击
    const startX = event.clientX;
    const startY = event.clientY;
    let started = false;

    const cleanup = () => {
      window.removeEventListener('mousemove', onMouseMove);
      window.removeEventListener('mouseup', onMouseUp);
      window.removeEventListener('blur', onMouseUp);
      if (dragCleanupRef.current === cleanup) {
        dragCleanupRef.current = null;
      }
    };

    const onMouseMove = (moveEvent: MouseEvent) => {
      if (started) return;
      if ((moveEvent.buttons & 1) === 0) {
        cleanup();
        return;
      }
      const dx = moveEvent.clientX - startX;
      const dy = moveEvent.clientY - startY;
      if (dx * dx + dy * dy >= 16) {
        started = true;
        cleanup();
        void getCurrentWindow().startDragging().catch(() => undefined);
      }
    };

    const onMouseUp = () => {
      cleanup();
    };

    dragCleanupRef.current?.();
    dragCleanupRef.current = cleanup;
    window.addEventListener('mousemove', onMouseMove);
    window.addEventListener('mouseup', onMouseUp);
    window.addEventListener('blur', onMouseUp);
  };

  return (
    <>
      <div
        onMouseDown={handleTitleBarMouseDown}
        className="fixed left-0 right-0 top-0 z-50 flex h-8 select-none items-center justify-between border-b border-border bg-card transition-colors"
      >
        <div className="flex h-full items-center gap-2 px-3">
          <BrandMark size={18} variant="tile" />
          <span className="text-[12.5px] font-semibold tracking-tight text-foreground">
            CloudFlow Pro
          </span>

          <div
            className="ml-2 flex items-center gap-0.5 border-l border-border pl-2"
            onDoubleClick={(event) => event.stopPropagation()}
          >
            <button
              type="button"
              onClick={() => window.history.back()}
              className={navBtnClass}
              title="后退"
              aria-label="后退"
            >
              <IconArrowLeft size={13} stroke={1.8} />
            </button>
            <button
              type="button"
              onClick={() => window.history.forward()}
              className={navBtnClass}
              title="前进"
              aria-label="前进"
            >
              <IconArrowRight size={13} stroke={1.8} />
            </button>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className={navBtnClass}
              title="刷新页面"
              aria-label="刷新页面"
            >
              <IconRefresh size={13} stroke={1.8} />
            </button>
          </div>
        </div>

        <div className="flex h-full items-center" onDoubleClick={(event) => event.stopPropagation()}>
          {availableUpdateVersion ? (
            <button
              type="button"
              onClick={() => window.dispatchEvent(new CustomEvent('cloudflow:open-update-modal'))}
              title={`发现桌面客户端新版本 v${availableUpdateVersion}，点击查看更新`}
              className="mr-1.5 inline-flex h-6 cursor-pointer items-center gap-1 rounded-[6px] border border-primary/30 bg-primary/10 px-2 text-[11px] font-medium text-primary transition-colors hover:bg-primary/15"
            >
              <IconCloudDownload size={12} stroke={1.9} />
              <span>升级 v{availableUpdateVersion}</span>
            </button>
          ) : null}

          <button
            type="button"
            onClick={() => navigateTo('/profile?tab=desktop')}
            title="桌面客户端设置（提醒、热键、开机自启与更新）"
            aria-label="桌面客户端设置"
            className={cn(navBtnClass, 'mr-1')}
          >
            <IconSettings size={13} stroke={1.8} />
          </button>

          <button
            type="button"
            onClick={() => setServerDialogOpen(true)}
            title="点击切换私有化企业服务器"
            aria-label="切换企业服务器"
            className="mr-1.5 inline-flex h-6 max-w-[200px] cursor-pointer items-center gap-1.5 rounded-[6px] border border-border bg-muted/40 px-2 text-[11px] text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
          >
            <span className="size-1.5 shrink-0 rounded-full bg-emerald-500" />
            <IconServer size={12} stroke={1.75} className="shrink-0" />
            <span className="truncate font-mono">{serverHost || '配置服务器'}</span>
          </button>

          <button
            type="button"
            onClick={handleMinimize}
            className={cn(titlebarBtnClass, 'hover:bg-muted')}
            title="最小化"
            aria-label="最小化"
          >
            <IconMinus size={14} stroke={2.2} />
          </button>

          <button
            type="button"
            onClick={handleMaximize}
            className={cn(titlebarBtnClass, 'hover:bg-muted')}
            title={isMaximized ? '还原窗口' : '最大化'}
            aria-label={isMaximized ? '还原窗口' : '最大化'}
          >
            {isMaximized ? (
              <svg width="14" height="14" viewBox="0 0 14 14" fill="none" stroke="currentColor" strokeWidth="1.5">
                <rect x="3" y="3" width="8" height="8" rx="1" />
                <path d="M5 3V1.5C5 1.22 5.22 1 5.5 1H12.5C12.78 1 13 1.22 13 1.5V8.5C13 8.78 12.78 9 12.5 9H11" />
              </svg>
            ) : (
              <IconSquare size={13} stroke={1.6} />
            )}
          </button>

          <button
            type="button"
            onClick={handleClose}
            className={cn(titlebarBtnClass, 'hover:bg-destructive hover:text-destructive-foreground')}
            title="关闭到系统托盘"
            aria-label="关闭到系统托盘"
          >
            <IconX size={15} stroke={2} />
          </button>
        </div>
      </div>

      <MobileServerConfigDialog
        open={serverDialogOpen}
        onOpenChange={setServerDialogOpen}
        onSaved={(profile) => {
          setServerHost(formatServerLabel(profile.apiBaseUrl));
          window.location.href = '/login';
        }}
      />
    </>
  );
};
