import * as React from 'react';
import {
  IconBell,
  IconCheckbox,
  IconLayoutDashboard,
  IconUser,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';

export interface MobileTabItem {
  id: 'workplace' | 'tasks' | 'messages' | 'mine';
  label: string;
  path: string;
  badgeCount?: number;
  visible?: boolean;
}

export interface MobileTabBarProps {
  currentPath: string;
  pendingTasksCount?: number;
  unreadMessagesCount?: number;
  canViewMessages?: boolean;
  messagesOpen?: boolean;
  minePath?: string;
  onNavigate: (path: string) => void;
  onOpenMessages?: () => void;
  className?: string;
}

const TAB_ICON_MAP: Record<MobileTabItem['id'], React.ComponentType<{ className?: string; stroke?: number }>> = {
  workplace: IconLayoutDashboard,
  tasks: IconCheckbox,
  messages: IconBell,
  mine: IconUser,
};

function isTabActive(tabId: MobileTabItem['id'], currentPath: string, messagesOpen = false): boolean {
  if (tabId === 'messages') {
    return messagesOpen;
  }
  if (messagesOpen) {
    return false;
  }
  const p = currentPath.toLowerCase();
  if (tabId === 'workplace') {
    return p === '/' || p === '/dashboard';
  }
  if (tabId === 'tasks') {
    return p.startsWith('/workflow/tasks') || p === '/tasks' || p === '/my-apps' || p.startsWith('/workflow/drafts') || p.startsWith('/workflow/launch');
  }
  return p.startsWith('/hr/ess') || p.startsWith('/profile') || p.startsWith('/workspace/im-bindings');
}

export function MobileTabBar({
  currentPath,
  pendingTasksCount = 0,
  unreadMessagesCount = 0,
  canViewMessages = true,
  messagesOpen = false,
  minePath = '/hr/ess',
  onNavigate,
  onOpenMessages,
  className,
}: MobileTabBarProps) {
  const allTabs: MobileTabItem[] = [
    { id: 'workplace', label: '工作台', path: '/dashboard', visible: true },
    { id: 'tasks', label: '待办', path: '/workflow/tasks', badgeCount: pendingTasksCount, visible: true },
    { id: 'messages', label: '消息', path: '#messages', badgeCount: unreadMessagesCount, visible: canViewMessages },
    { id: 'mine', label: '我的', path: minePath, visible: true },
  ];
  const tabs: MobileTabItem[] = allTabs.filter((tab) => tab.visible !== false);

  return (
    <nav
      data-slot="mobile-tab-bar"
      aria-label="移动端底部主导航"
      className={cn(
        'fixed inset-x-0 bottom-0 z-40 border-t border-border bg-card/95 backdrop-blur-md pb-[env(safe-area-inset-bottom)]',
        className,
      )}
    >
      <div
        className="grid h-14 items-stretch"
        style={{ gridTemplateColumns: `repeat(${tabs.length}, minmax(0, 1fr))` }}
      >
        {tabs.map((tab) => {
          const Icon = TAB_ICON_MAP[tab.id];
          const active = isTabActive(tab.id, currentPath, messagesOpen);
          const badge = tab.badgeCount && tab.badgeCount > 0 ? (tab.badgeCount > 99 ? '99+' : String(tab.badgeCount)) : null;

          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => {
                if (tab.id === 'messages' && onOpenMessages) {
                  onOpenMessages();
                  return;
                }
                onNavigate(tab.path);
              }}
              aria-current={active ? 'page' : undefined}
              className={cn(
                'relative flex min-h-11 min-w-11 cursor-pointer flex-col items-center justify-center gap-0.5 px-1 text-[11px] font-medium transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring/40',
                active ? 'text-[var(--aui-primary)]' : 'text-muted-foreground hover:text-foreground',
              )}
            >
              <span className="relative flex size-6 items-center justify-center">
                <Icon className="size-5" stroke={active ? 2 : 1.75} />
                {badge ? (
                  <span className="absolute -top-1 -right-2.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-[var(--aui-primary)] px-1 text-[9.5px] font-semibold leading-none text-[var(--aui-on-primary)] tabular-nums">
                    {badge}
                  </span>
                ) : null}
              </span>
              <span className="truncate leading-tight">{tab.label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
