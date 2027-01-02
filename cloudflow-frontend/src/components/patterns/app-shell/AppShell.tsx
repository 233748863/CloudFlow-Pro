import * as React from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowBackUp,
  IconBell,
  IconBuilding,
  IconBuildingSkyscraper,
  IconCheck,
  IconCheckbox,
  IconChevronDown,
  IconChevronRight,
  IconCommand,
  IconLayoutDashboard,
  IconLayoutSidebarLeftCollapse,
  IconLayoutSidebarLeftExpand,
  IconLogout,
  IconMenu2,
  IconMoon,
  IconSearch,
  IconSettings,
  IconShieldCheck,
  IconSun,
  IconUser,
  IconUsers,
  IconBriefcase,
  IconGitBranch,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { useAuth } from '@/context/AuthContext';
import { ACCENT_THEME_OPTIONS, useTheme } from '@/context/ThemeContext';
import { useBackendMenus } from '@/hooks/useBackendMenus';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { useWebSocket } from '@/hooks/useWebSocket';
import { isMobileDevice } from '@/utils/device';
import {
  allowRouteTemporarily,
  isRouteTemporarilyAllowed,
  matchUnsupportedMobileRoute,
} from '@/config/mobileUnsupportedRoutes';
import { MobileDesktopGuide, MobileHeader, MobileTabBar } from '@/components/mobile';
import { convertApiMenusToMenuTree, flattenMenuItems, buildMenuRouteKey, type MenuTreeItem } from '@/utils/menuSearch';
import { getTenantSwitchOptions } from '@/services/auth/session';
import { getWorkplaceOverview } from '@/services/oa/workplace';
import { getInboxSummary } from '@/services/system/message';
import { Sidebar, SidebarInset, SidebarProvider, useSidebar } from '@/components/ui/sidebar';
import {
  Breadcrumb,
  BreadcrumbItem,
  BreadcrumbLink,
  BreadcrumbList,
  BreadcrumbPage,
  BreadcrumbSeparator,
} from '@/components/ui/breadcrumb';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Kbd } from '@/components/ui/kbd';
import { Avatar, AvatarFallback, AvatarImage } from '@/components/ui/avatar';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from '@/components/ui/popover';
import { CommandMenu, openCommandMenu, type CommandMenuAction } from '@/components/ui/command-menu';
import {
  MessageCenterDrawer,
  OPEN_MESSAGE_CENTER_EVENT,
  type MessageCenterTab,
  type OpenMessageCenterOptions,
} from './MessageCenterDrawer';
import { RunningNow, type RunningNowTask } from '@/components/ui/running-now';
import { BrandWordmark } from '@/components/common/BrandLogo';
import { toast } from '@/components/ui/toast';
import { Input } from '@/components/ui/input';
import { ScrollArea } from '@/components/ui/scroll-area';
import { tenantStorage } from '@/utils/tenantStorage';
import { isWindowsDesktopRuntime, syncUnreadTaskbarBadge } from '@/services/desktop/desktopBridge';

const SIDEBAR_KEY = 'cf-v2-sidebar-collapsed';

/** 已统一收口至顶栏消息中心抽屉、不再占用左侧独立路由的路径 */
const RETIRED_MESSAGE_PATHS = new Set<string>([
  '/message/mine',
  '/message/subscribe',
  '/announcement',
]);

/** 仅平台总管理员处于平台总控空间时可展示的平台级控制面路由 */
const PLATFORM_ONLY_PATHS = new Set<string>([
  '/system/tenant',
  '/system/tenant-packages',
  '/system/data-sources',
  '/system/oauth2-clients',
]);

interface NavGroupItem {
  id: string;
  label: string;
  path: string;
  badgeCount?: number;
}

interface NavGroup {
  id: string;
  label: string;
  icon: React.ReactNode;
  items: NavGroupItem[];
}

function resolveGroupIcon(key: string): React.ReactNode {
  const cls = 'size-4 shrink-0';
  switch (key) {
    case 'workplace':
      return <IconLayoutDashboard className={cls} stroke={1.75} />;
    case 'workflow':
      return <IconGitBranch className={cls} stroke={1.75} />;
    case 'crm':
      return <IconBuilding className={cls} stroke={1.75} />;
    case 'oa':
      return <IconBriefcase className={cls} stroke={1.75} />;
    case 'hr':
      return <IconUsers className={cls} stroke={1.75} />;
    default:
      return <IconSettings className={cls} stroke={1.75} />;
  }
}

function classifyGroup(path: string, name: string): string {
  const p = path.toLowerCase();
  if (p === '/' || p.startsWith('/dashboard') || p.startsWith('/profile') || p === '/schedule' || p === '/hr/ess') {
    return 'workplace';
  }
  if (p.startsWith('/workflow') || p.startsWith('/tasks') || p.startsWith('/my-apps') || p.startsWith('/workplace') || p.startsWith('/form') || p.startsWith('/template')) {
    return 'workflow';
  }
  if (p.startsWith('/crm') || p.startsWith('/office/crm')) {
    return 'crm';
  }
  if (p.startsWith('/hr') || p.startsWith('/leave')) {
    return 'hr';
  }
  if (p.startsWith('/system') || p.startsWith('/admin/dict') || p.startsWith('/codegen') || p.startsWith('/message/') || p.startsWith('/holiday') || name.includes('系统')) {
    return 'system';
  }
  return 'oa';
}

const GROUP_META: Array<{ id: string; label: string }> = [
  { id: 'workplace', label: '工作台' },
  { id: 'workflow', label: '流程与审批' },
  { id: 'crm', label: '客户经营 CRM' },
  { id: 'oa', label: '协同办公 OA' },
  { id: 'hr', label: '人力资源 HR' },
  { id: 'system', label: '系统治理' },
];

function AppShellInner() {
  const { user, logout, switchTenant, hasPermission } = useAuth();
  const queryClient = useQueryClient();
  const { resolvedTheme, setThemeMode, accentTheme, setAccentTheme } = useTheme();
  const { collapsed, toggleCollapsed, setMobileOpen } = useSidebar();
  const breakpoint = useBreakpoint();
  const isMobileViewport = breakpoint === 'mobile';
  const location = useLocation();
  const navigate = useNavigate();
  const [allowedVersion, setAllowedVersion] = React.useState(0);

  const unsupportedRule = React.useMemo(
    () => matchUnsupportedMobileRoute(location.pathname),
    [location.pathname],
  );
  const showDesktopGuide = React.useMemo(() => {
    void allowedVersion;
    if (!unsupportedRule) return false;
    if (!isMobileViewport || !isMobileDevice()) return false;
    return !isRouteTemporarilyAllowed(location.pathname);
  }, [allowedVersion, isMobileViewport, location.pathname, unsupportedRule]);

  const isMobileRootTab = React.useMemo(() => {
    const p = location.pathname.toLowerCase();
    return (
      p === '/' ||
      p === '/dashboard' ||
      p === '/workflow/tasks' ||
      p === '/tasks' ||
      p === '/hr/ess' ||
      p === '/profile'
    );
  }, [location.pathname]);

  const isPlatformConsoleMode = Boolean(user?.platformAdmin && !user?.impersonatingTenant);
  const canViewMessages = hasPermission('system:message:mine:list');
  const canViewSchedule = !isPlatformConsoleMode && hasPermission('oa:schedule:list');
  const canViewEss = !isPlatformConsoleMode && hasPermission('hr:ess:view');
  const canViewProfile = hasPermission('system:user:profile:view');
  const mineTabPath = canViewEss ? '/hr/ess' : '/profile';

  useWebSocket();

  const { data: backendMenus = [] } = useBackendMenus(Boolean(user));
  const permissions = user?.permissions ?? [];
  const menuTree = React.useMemo(
    () => convertApiMenusToMenuTree(backendMenus, permissions),
    [backendMenus, permissions],
  );
  const flatMenus = React.useMemo(() => flattenMenuItems(menuTree, ''), [menuTree]);

  // 仅工作台汇总缓存（与 WorkplacePage 共享 React Query 缓存，不重复发起请求）
  const overviewQuery = useQuery({
    queryKey: ['stage0', 'workplace-overview', user?.tenantId, user?.id],
    queryFn: getWorkplaceOverview,
    enabled: Boolean(user),
    staleTime: 60_000,
  });

  // 统一消息收件箱汇总（替代双通知体系）
  const inboxSummaryQuery = useQuery({
    queryKey: ['inbox', 'summary', user?.tenantId, user?.id],
    queryFn: () => getInboxSummary(10),
    enabled: Boolean(user),
    staleTime: 30_000,
  });

  const pendingApprovalsCount = overviewQuery.data?.metrics?.pendingApprovals ?? 0;
  const unreadTotal = inboxSummaryQuery.data?.totalUnread ?? 0;

  // V2-DESK-01：防抖 300ms 同步待办与未读总数至 Windows 任务栏角标与托盘悬停文案
  React.useEffect(() => {
    if (!isWindowsDesktopRuntime()) return;
    if (!user) {
      void syncUnreadTaskbarBadge(0);
      return;
    }
    const total = pendingApprovalsCount + unreadTotal;
    const timer = window.setTimeout(() => {
      void syncUnreadTaskbarBadge(total);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [pendingApprovalsCount, unreadTotal, user]);

  // 顶栏 RunningNow 实时协同运行胶囊（直接复用水合工作台聚合缓存，零多余请求）
  const liveRunningTasks = React.useMemo<RunningNowTask[]>(() => {
    const ov = overviewQuery.data;
    const list: RunningNowTask[] = [];
    for (const task of (ov?.pendingApprovals ?? []).slice(0, 4)) {
      list.push({
        id: `appr:${task.instanceId}:${task.taskId}`,
        title: task.title,
        state: 'needs-you',
        done: 1,
        total: 2,
        step: `${task.processName || '审批流'} · ${task.nodeName || '待审核'}（${task.startUserName || '同事'}）`,
        actionLabel: '去审批',
      });
    }
    for (const risk of (ov?.riskAlerts ?? []).slice(0, 2)) {
      list.push({
        id: `risk:${risk.id}`,
        title: risk.riskName,
        state: 'needs-you',
        done: 1,
        total: 3,
        step: `风险预警 · 责任人 ${risk.ownerName || '待指派'}`,
        actionLabel: '处置',
      });
    }
    for (const ev of (ov?.todaySchedules ?? []).slice(0, 2)) {
      list.push({
        id: `sched:${ev.eventId}`,
        title: ev.title,
        state: 'running',
        done: 1,
        total: 2,
        step: `${ev.startTime?.slice(11, 16) || '今日'} · ${ev.roomName || ev.meetingPlatform || '日程会议'}`,
      });
    }
    const taskStats = ov?.analytics?.taskStatusStats ?? [];
    const totalTasks = taskStats.reduce((s, r) => s + r.count, 0);
    const doneTasks = taskStats.find((r) => r.key === 'DONE')?.count ?? 0;
    list.push({
      id: 'engine:sync',
      title: '租户协同与流程引擎',
      state: 'running',
      done: totalTasks > 0 ? doneTasks : Math.max(1, ov?.metrics?.todaySchedules ?? 1),
      total: totalTasks > 0 ? totalTasks : Math.max(2, (ov?.metrics?.pendingApprovals ?? 0) + 2),
      step: `待办 ${pendingApprovalsCount} 项 · 未读 ${unreadTotal} 条 · 引擎实时在线`,
    });
    return list;
  }, [overviewQuery.data, pendingApprovalsCount, unreadTotal]);

  const handleOpenRunningTask = React.useCallback(
    (taskId: string) => {
      if (taskId.startsWith('appr:')) {
        const [, instanceId, tid] = taskId.split(':');
        navigate(`/workflow/tasks?instanceId=${encodeURIComponent(instanceId)}&taskId=${encodeURIComponent(tid)}`);
      } else if (taskId.startsWith('risk:')) {
        const riskId = taskId.slice('risk:'.length);
        navigate(riskId ? `/admin/risk-alerts?alertId=${encodeURIComponent(riskId)}` : '/admin/risk-alerts');
      } else if (taskId.startsWith('sched:')) {
        navigate('/schedule');
      } else {
        navigate('/workflow/monitor');
      }
    },
    [navigate],
  );

  // 收敛后的高密度二级分组导航（核心 4 大样板页固定置顶，其余原菜单按业务域折叠收纳）
  const navGroups = React.useMemo<NavGroup[]>(() => {
    const map = new Map<string, NavGroupItem[]>();
    for (const meta of GROUP_META) {
      map.set(meta.id, []);
    }

    const pinnedByPath = new Set<string>([
      '/dashboard',
      '/',
      '/schedule',
      '/hr/ess',
      '/profile',
      '/workflow/tasks',
      '/tasks',
      '/my-apps',
      '/crm/customers',
      '/office/crm',
      '/office/crm/customers',
    ]);

    const workplaceBucket = map.get('workplace')!;
    workplaceBucket.push({
      id: 'stage0-dashboard',
      label: '综合工作台',
      path: '/dashboard',
    });
    if (canViewSchedule) {
      workplaceBucket.push({
        id: 'workplace-schedule',
        label: '我的日程',
        path: '/schedule',
      });
    }
    if (canViewEss) {
      workplaceBucket.push({
        id: 'workplace-ess',
        label: '员工自助',
        path: '/hr/ess',
      });
    }
    if (canViewProfile) {
      workplaceBucket.push({
        id: 'workplace-profile',
        label: '个人中心',
        path: '/profile',
      });
    }

    if (!isPlatformConsoleMode) {
      map.get('workflow')!.push(
        {
          id: 'stage0-approvals',
          label: '审批中心',
          path: '/workflow/tasks',
          badgeCount: pendingApprovalsCount > 0 ? pendingApprovalsCount : undefined,
        },
        {
          id: 'launch-catalog',
          label: '发起申请',
          path: '/workflow/launch',
        },
      );
      map.get('crm')!.push({
        id: 'stage0-crm-customers',
        label: '客户管理',
        path: '/crm/customers',
      });
    }

    const seenPaths = new Set<string>([
      '/dashboard',
      '/schedule',
      '/hr/ess',
      '/profile',
      '/workflow/tasks',
      '/workflow/launch',
      '/workplace',
      '/crm/customers',
    ]);
    for (const item of flatMenus) {
      const target = buildMenuRouteKey(item.path, item.query);
      const basePath = target.split('?')[0].toLowerCase();
      if (!target || RETIRED_MESSAGE_PATHS.has(basePath) || pinnedByPath.has(target) || seenPaths.has(target)) continue;
      if (!isPlatformConsoleMode && PLATFORM_ONLY_PATHS.has(basePath)) continue;
      seenPaths.add(target);
      const groupId = classifyGroup(target, item.label);
      const bucket = map.get(groupId);
      if (bucket && (groupId === 'system' || bucket.length < 24)) {
        bucket.push({
          id: item.id,
          label: item.label,
          path: target,
        });
      }
    }

    return GROUP_META.map((meta) => ({
      id: meta.id,
      label: meta.label,
      icon: resolveGroupIcon(meta.id),
      items: map.get(meta.id) ?? [],
    })).filter((g) => g.items.length > 0);
  }, [flatMenus, pendingApprovalsCount, canViewSchedule, canViewEss, canViewProfile, isPlatformConsoleMode]);

  const [expandedGroups, setExpandedGroups] = React.useState<Record<string, boolean>>({
    workplace: true,
    workflow: true,
    crm: true,
    oa: false,
    hr: false,
    system: isPlatformConsoleMode,
  });

  React.useEffect(() => {
    if (isPlatformConsoleMode) {
      setExpandedGroups((prev) => (prev.system ? prev : { ...prev, system: true }));
    }
  }, [isPlatformConsoleMode]);

  const isRouteActive = React.useCallback(
    (targetPath: string) => {
      if (targetPath === '/dashboard') {
        return location.pathname === '/' || location.pathname === '/dashboard';
      }
      if (targetPath === '/workflow/tasks') {
        return (
          location.pathname === '/workflow/tasks' ||
          location.pathname === '/tasks' ||
          location.pathname === '/my-apps'
        );
      }
      if (targetPath === '/crm/customers') {
        return (
          location.pathname === '/crm/customers' ||
          location.pathname === '/office/crm' ||
          location.pathname.startsWith('/office/crm/customer')
        );
      }
      return location.pathname === targetPath;
    },
    [location.pathname],
  );

  // 自动展开当前路由所在分组
  React.useEffect(() => {
    for (const group of navGroups) {
      if (group.items.some((item) => isRouteActive(item.path))) {
        setExpandedGroups((prev) => (prev[group.id] ? prev : { ...prev, [group.id]: true }));
        break;
      }
    }
  }, [location.pathname, navGroups, isRouteActive]);

  const currentBreadcrumb = React.useMemo(() => {
    for (const group of navGroups) {
      for (const item of group.items) {
        if (isRouteActive(item.path)) {
          return { groupId: group.id, group: group.label, page: item.label };
        }
      }
    }
    const found = flatMenus.find((m) => m.path === location.pathname);
    return {
      groupId: classifyGroup(location.pathname, found?.label ?? ''),
      group: '工作空间',
      page: found?.label ?? '业务视图',
    };
  }, [navGroups, flatMenus, location.pathname, isRouteActive]);

  // 消息中心抽屉（统一承接消息、企业公告与订阅设置）
  const [inboxOpen, setInboxOpen] = React.useState(false);
  const [inboxTab, setInboxTab] = React.useState<MessageCenterTab>('ALL');
  const [inboxSubscribeView, setInboxSubscribeView] = React.useState(false);

  const openInboxDrawer = React.useCallback((options?: OpenMessageCenterOptions) => {
    setInboxTab(options?.tab ?? 'ALL');
    setInboxSubscribeView(Boolean(options?.openSubscribe));
    setInboxOpen(true);
  }, []);

  React.useEffect(() => {
    const onOpenInbox = (event: Event) => {
      const custom = event as CustomEvent<OpenMessageCenterOptions | undefined>;
      openInboxDrawer(custom.detail);
    };
    const onNoticeReceived = () => {
      void queryClient.invalidateQueries({ queryKey: ['inbox'] });
    };
    window.addEventListener(OPEN_MESSAGE_CENTER_EVENT, onOpenInbox);
    window.addEventListener('sys-notice-received', onNoticeReceived);
    return () => {
      window.removeEventListener(OPEN_MESSAGE_CENTER_EVENT, onOpenInbox);
      window.removeEventListener('sys-notice-received', onNoticeReceived);
    };
  }, [openInboxDrawer, queryClient]);

  // ⌘K 全局命令菜单动作
  const commandActions = React.useMemo<CommandMenuAction[]>(() => {
    const actions: CommandMenuAction[] = [
      {
        id: 'cmd-dashboard',
        label: '综合办公工作台',
        group: '核心样板视图',
        badge: '阶段 0',
        keywords: ['工作台', '首页', 'dashboard'],
        icon: <IconLayoutDashboard className="size-4" stroke={1.75} />,
        action: () => navigate('/dashboard'),
      },
      {
        id: 'cmd-approvals',
        label: '流程审批中心（待办 / 已办 / 抄送）',
        group: '核心样板视图',
        badge: pendingApprovalsCount > 0 ? `${pendingApprovalsCount} 待办` : undefined,
        keywords: ['审批', '待办', '流程', 'workflow', 'tasks'],
        icon: <IconCheckbox className="size-4" stroke={1.75} />,
        action: () => navigate('/workflow/tasks'),
      },
      {
        id: 'cmd-crm-customers',
        label: 'CRM 客户管理与 360 详情',
        group: '核心样板视图',
        keywords: ['客户', 'crm', '公海', '360'],
        icon: <IconBuilding className="size-4" stroke={1.75} />,
        action: () => navigate('/crm/customers'),
      },
      {
        id: 'cmd-messages',
        label: '消息与公告中心（侧滑抽屉）',
        group: '快捷操作',
        badge: unreadTotal > 0 ? `${unreadTotal} 未读` : undefined,
        keywords: ['消息', '公告', '通知', '收件箱', '未读', 'message', 'inbox'],
        icon: <IconBell className="size-4" stroke={1.75} />,
        action: () => openInboxDrawer(),
      },
      {
        id: 'cmd-toggle-theme',
        label: resolvedTheme === 'dark' ? '切换为浅色主题' : '切换为深色主题',
        group: '快捷操作',
        keywords: ['主题', '暗色', '深色', '浅色', 'theme'],
        icon: resolvedTheme === 'dark' ? <IconSun className="size-4" stroke={1.75} /> : <IconMoon className="size-4" stroke={1.75} />,
        action: () => setThemeMode(resolvedTheme === 'dark' ? 'light' : 'dark'),
      },
    ];

    for (const item of flatMenus.slice(0, 40)) {
      const target = buildMenuRouteKey(item.path, item.query);
      const basePath = target.split('?')[0].toLowerCase();
      if (!target || RETIRED_MESSAGE_PATHS.has(basePath)) continue;
      actions.push({
        id: `menu-${item.id}`,
        label: item.label,
        group: '业务菜单导航',
        hint: target,
        keywords: [item.label, target],
        icon: <IconChevronRight className="size-3.5" stroke={1.75} />,
        action: () => navigate(target),
      });
    }
    return actions;
  }, [flatMenus, navigate, pendingApprovalsCount, unreadTotal, resolvedTheme, setThemeMode, openInboxDrawer]);

  // 租户切换（仅独立平台总管理员可切换，普通企业租户管理员完全隐藏）
  const canSwitchTenant = Boolean(user?.platformAdmin);
  const [tenantOpen, setTenantOpen] = React.useState(false);
  const [tenantKeyword, setTenantKeyword] = React.useState('');
  const [returningPlatform, setReturningPlatform] = React.useState(false);
  const tenantOptionsQuery = useQuery({
    queryKey: ['stage0', 'tenant-switch-options', tenantKeyword],
    queryFn: ({ signal }) => getTenantSwitchOptions({ pageNum: 1, pageSize: 20, keyword: tenantKeyword }, signal),
    enabled: canSwitchTenant && tenantOpen,
    staleTime: 30_000,
  });

  const handleReturnPlatformConsole = async () => {
    if (!user?.platformTenantId) return;
    setReturningPlatform(true);
    try {
      await switchTenant(user.platformTenantId);
      navigate('/system/tenant', { replace: true });
    } finally {
      setReturningPlatform(false);
    }
  };

  const handleNavigate = (path: string) => {
    navigate(path);
    setMobileOpen(false);
  };

  const handleLogout = async () => {
    if (isWindowsDesktopRuntime()) {
      void syncUnreadTaskbarBadge(0);
    }
    await logout();
    toast({ message: '已安全退出登录', state: 'info' });
    navigate('/login', { replace: true });
  };

  const userInitial = (user?.name || user?.username || 'U').slice(0, 1).toUpperCase();

  return (
    <>
      <Sidebar>
        {/* CloudFlow Pro 专属几何云流品牌标识 + 顶栏一键折叠 */}
        <div className="flex h-[52px] shrink-0 items-center justify-between px-3">
          <button
            type="button"
            onClick={() => handleNavigate('/dashboard')}
            className="flex min-w-0 cursor-pointer items-center rounded-[8px] px-1 py-1 text-left transition-colors hover:bg-black/[0.035] dark:hover:bg-white/[0.05] outline-none"
          >
            <BrandWordmark size="md" compact={collapsed} />
          </button>
          {!collapsed ? (
            <button
              type="button"
              onClick={toggleCollapsed}
              title="折叠为紧凑图标栏"
              aria-label="折叠侧边栏"
              className="grid size-7 shrink-0 cursor-pointer place-items-center rounded-[7px] text-[#8F8F8F] transition-colors hover:bg-black/[0.045] hover:text-foreground dark:hover:bg-white/[0.06]"
            >
              <IconLayoutSidebarLeftCollapse className="size-4" stroke={1.75} />
            </button>
          ) : null}
        </div>

        {/* 1:1 affectui 极简稳定树形导航（固定结构，零抖动） */}
        <ScrollArea className="flex-1 px-2.5 py-1.5">
          <nav aria-label="主导航" className="space-y-1">
            {navGroups.map((group) => {
              const isOpen = expandedGroups[group.id] ?? false;
              const groupActive = group.items.some((item) => isRouteActive(item.path));

              if (collapsed) {
                const firstItem = group.items[0];
                return (
                  <button
                    key={group.id}
                    type="button"
                    title={group.label}
                    onClick={() => firstItem && handleNavigate(firstItem.path)}
                    className={cn(
                      'relative mx-auto flex size-9 cursor-pointer items-center justify-center rounded-[8px] transition-colors',
                      groupActive
                        ? 'cf-nav-item-active'
                        : 'text-muted-foreground hover:bg-black/[0.035] hover:text-foreground dark:hover:bg-white/[0.05]',
                    )}
                  >
                    {group.icon}
                    {group.id === 'workflow' && pendingApprovalsCount > 0 ? (
                      <span className="absolute right-1.5 top-1.5 size-1.5 rounded-full bg-[#E5484D]" />
                    ) : null}
                  </button>
                );
              }

              return (
                <div key={group.id} className="pt-1">
                  <button
                    type="button"
                    onClick={() =>
                      setExpandedGroups((prev) => ({ ...prev, [group.id]: !isOpen }))
                    }
                    className={cn(
                      'flex h-7 w-full cursor-pointer items-center justify-between rounded-[7px] px-2 text-[12px] font-medium transition-colors',
                      groupActive
                        ? 'text-[var(--sidebar-accent-foreground)]'
                        : 'text-[#737373] hover:bg-black/[0.035] hover:text-foreground dark:text-[#8F8F96] dark:hover:bg-white/[0.05]',
                    )}
                  >
                    <span className="flex min-w-0 items-center gap-2">
                      <span className={cn('[&_svg]:size-3.5', groupActive ? 'text-[var(--sidebar-accent-foreground)]' : 'text-[#8F8F96]')}>
                        {group.icon}
                      </span>
                      <span className="truncate">{group.label}</span>
                    </span>
                    <IconChevronDown
                      className={cn(
                        'size-3 shrink-0 text-[#A3A3A3] transition-transform duration-150',
                        !isOpen && '-rotate-90',
                      )}
                      stroke={1.75}
                    />
                  </button>

                  {isOpen ? (
                    <div className="mt-0.5 space-y-0.5 pl-2">
                      {group.items.map((item) => {
                        const active = isRouteActive(item.path);
                        return (
                          <button
                            key={item.id}
                            type="button"
                            onClick={() => handleNavigate(item.path)}
                            className={cn(
                              'flex h-[30px] w-full cursor-pointer items-center justify-between gap-2 rounded-[8px] px-2.5 text-[13px] transition-colors',
                              active
                                ? 'cf-nav-item-active'
                                : 'text-[#404040] hover:bg-black/[0.035] hover:text-[#171717] dark:text-[#C4C4C8] dark:hover:bg-white/[0.05] dark:hover:text-[#F4F4F5]',
                            )}
                          >
                            <span className="truncate">{item.label}</span>
                            {item.badgeCount ? (
                              <span className="text-[11px] font-medium text-[#737373] tabular-nums">
                                {item.badgeCount}
                              </span>
                            ) : null}
                          </button>
                        );
                      })}
                    </div>
                  ) : null}
                </div>
              );
            })}
          </nav>
        </ScrollArea>

        {/* 1:1 affectui 侧栏底部极简待办与折叠条 */}
        <div className="shrink-0 p-2.5 pt-1.5">
          {!collapsed ? (
            <div className="flex items-center justify-between gap-2 rounded-[10px] bg-white px-2.5 py-2 shadow-[0_0_0_1px_#EBEBEB,0_1px_2px_rgba(0,0,0,0.03)] dark:bg-[#1B1B1E] dark:shadow-[0_0_0_1px_#29292D]">
              <div className="min-w-0 flex-1 text-left">
                <button
                  type="button"
                  onClick={() => handleNavigate('/workflow/tasks')}
                  className="block w-full cursor-pointer truncate text-left text-[12px] font-medium text-foreground outline-none hover:text-primary"
                >
                  待办与消息
                </button>
                <div className="flex items-center gap-1.5 truncate text-[11px] text-muted-foreground tabular-nums">
                  <button
                    type="button"
                    onClick={() => handleNavigate('/workflow/tasks')}
                    className="cursor-pointer hover:text-foreground"
                  >
                    {pendingApprovalsCount} 待办
                  </button>
                  <span>·</span>
                  <button
                    type="button"
                    onClick={() => openInboxDrawer({ tab: unreadTotal > 0 ? 'UNREAD' : 'ALL' })}
                    className={cn(
                      'cursor-pointer hover:text-foreground',
                      unreadTotal > 0 && 'font-medium text-primary',
                    )}
                  >
                    {unreadTotal} 未读
                  </button>
                </div>
              </div>
              <Button
                variant="ghost"
                size="icon-sm"
                onClick={toggleCollapsed}
                title="折叠侧边栏"
                className="shrink-0 rounded-[7px]"
              >
                <IconLayoutSidebarLeftCollapse className="size-4 text-muted-foreground" stroke={1.75} />
              </Button>
            </div>
          ) : (
            <Button
              variant="ghost"
              size="icon-sm"
              onClick={toggleCollapsed}
              title="展开侧边栏"
              className="mx-auto flex rounded-[8px]"
            >
              <IconLayoutSidebarLeftExpand className="size-4 text-muted-foreground" stroke={1.75} />
            </Button>
          )}
        </div>
      </Sidebar>

      <SidebarInset>
        {isMobileViewport ? (
          <MobileHeader
            title={currentBreadcrumb.page}
            subtitle={user?.tenantName}
            showBack={!isMobileRootTab}
            onBack={() => {
              if (window.history.length > 1) {
                navigate(-1);
              } else {
                navigate('/dashboard');
              }
            }}
            onOpenMenu={() => setMobileOpen(true)}
            onOpenSearch={() => openCommandMenu()}
            rightSlot={
              <Button
                variant="ghost"
                size="icon"
                onClick={() => openInboxDrawer()}
                aria-label="消息与公告中心"
                className="relative size-11 rounded-[10px]"
              >
                <IconBell className="size-5 text-muted-foreground" stroke={1.75} />
                {unreadTotal > 0 ? (
                  <span className="absolute right-2 top-2 flex h-4 min-w-4 items-center justify-center rounded-full bg-[var(--aui-primary)] px-1 text-[9.5px] font-semibold text-[var(--aui-on-primary)]">
                    {unreadTotal > 99 ? '99+' : unreadTotal}
                  </span>
                ) : null}
              </Button>
            }
          />
        ) : (
        /* 1:1 affectui 极简 48px 顶栏 */
        <header className="flex h-[48px] shrink-0 items-center justify-between gap-3 border-b border-border bg-card px-5">
          <div className="flex min-w-0 items-center gap-2.5">
            <Button
              variant="ghost"
              size="icon-sm"
              className="lg:hidden"
              onClick={() => setMobileOpen(true)}
              aria-label="打开导航"
            >
              <IconMenu2 className="size-4" stroke={1.75} />
            </Button>

            <Breadcrumb className="min-w-0">
              <BreadcrumbList>
                <BreadcrumbItem className="hidden sm:inline-flex">
                  <BreadcrumbLink
                    onClick={() => navigate('/dashboard')}
                    className="text-[12.5px] font-normal text-muted-foreground transition-colors hover:text-foreground"
                  >
                    {currentBreadcrumb.group}
                  </BreadcrumbLink>
                </BreadcrumbItem>
                <BreadcrumbSeparator className="hidden sm:inline-flex" />
                <BreadcrumbItem>
                  <BreadcrumbPage className="truncate text-[13px] font-medium text-foreground">
                    {currentBreadcrumb.page}
                  </BreadcrumbPage>
                </BreadcrumbItem>
              </BreadcrumbList>
            </Breadcrumb>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            {/* 1:1 affectui 顶栏 RunningNow 实时运行胶囊 */}
            <RunningNow
              className="hidden xl:inline-block"
              tasks={liveRunningTasks}
              onOpen={handleOpenRunningTask}
              onOpenAll={() => navigate('/workflow/tasks')}
            />

            {/* 1:1 affectui 极简白底细框搜索栏 */}
            <button
              type="button"
              onClick={() => openCommandMenu()}
              className="flex h-8 w-44 cursor-pointer items-center justify-between gap-2 rounded-[9px] bg-card px-2.5 text-xs text-muted-foreground shadow-[0_0_0_1px_var(--border),0_1px_2px_rgba(0,0,0,0.04)] transition-shadow hover:shadow-[0_0_0_1px_#D4D4D4,0_1px_2px_rgba(0,0,0,0.05)] hover:text-foreground sm:w-56"
            >
              <span className="flex items-center gap-1.5 truncate">
                <IconSearch className="size-3.5 shrink-0 text-[#A3A3A3]" stroke={1.75} />
                <span className="truncate">搜索菜单或单据…</span>
              </span>
              <Kbd className="hidden sm:inline-flex">
                <IconCommand className="size-3" stroke={1.75} />K
              </Kbd>
            </button>

            {/* 企业租户标识 / 切换 */}
            {canSwitchTenant ? (
              <Popover open={tenantOpen} onOpenChange={setTenantOpen}>
                <PopoverTrigger
                  render={
                    <button
                      type="button"
                      className="hidden h-8 max-w-[188px] cursor-pointer items-center gap-1.5 rounded-[9px] bg-card px-2.5 text-xs font-medium text-foreground shadow-[0_0_0_1px_var(--border),0_1px_2px_rgba(0,0,0,0.04)] transition-colors hover:bg-muted md:inline-flex"
                    />
                  }
                >
                  <IconBuildingSkyscraper className="size-3.5 shrink-0 text-muted-foreground" stroke={1.75} />
                  <span className="truncate">{user?.tenantName || '当前企业'}</span>
                  <IconChevronDown className="size-3 shrink-0 text-[#A3A3A3]" stroke={1.75} />
                </PopoverTrigger>
                <PopoverContent align="end" className="w-64 p-2.5">
                  <div className="mb-2 flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-foreground">切换平台 / 企业租户</span>
                    {user?.impersonatingTenant && user?.platformTenantId ? (
                      <button
                        type="button"
                        onClick={() => {
                          setTenantOpen(false);
                          void handleReturnPlatformConsole();
                        }}
                        className="cursor-pointer text-[11px] font-medium text-primary hover:underline"
                      >
                        返回平台
                      </button>
                    ) : null}
                  </div>
                  <Input
                    value={tenantKeyword}
                    onChange={(e) => setTenantKeyword(e.target.value)}
                    placeholder="搜索企业名称或编码…"
                    className="mb-2 h-7 text-xs"
                  />
                  <div className="max-h-52 space-y-0.5 overflow-y-auto">
                    {(tenantOptionsQuery.data?.items ?? []).map((item) => {
                      const active = item.tenantId === user?.tenantId;
                      return (
                        <button
                          key={item.tenantId}
                          type="button"
                          onClick={async () => {
                            setTenantOpen(false);
                            if (!active) {
                              await switchTenant(item.tenantId);
                            }
                          }}
                          className={cn(
                            'flex w-full cursor-pointer items-center justify-between gap-2 rounded-[7px] px-2 py-1.5 text-left text-xs transition-colors',
                            active ? 'bg-muted font-medium text-foreground' : 'hover:bg-muted/70',
                          )}
                        >
                          <div className="min-w-0">
                            <div className="flex items-center gap-1.5">
                              <span className="truncate">{item.tenantName}</span>
                              {item.platform ? (
                                <Badge tone="info" className="shrink-0 px-1 py-0 text-[10px]">平台总控</Badge>
                              ) : null}
                            </div>
                            <div className="truncate text-[11px] text-muted-foreground">{item.tenantCode}</div>
                          </div>
                          {active ? <IconCheck className="size-3.5 shrink-0" stroke={2} /> : null}
                        </button>
                      );
                    })}
                  </div>
                </PopoverContent>
              </Popover>
            ) : user?.tenantName ? (
              <div className="hidden h-8 max-w-[170px] items-center gap-1.5 rounded-[9px] border border-border bg-card px-2.5 text-xs text-muted-foreground md:inline-flex">
                <IconBuildingSkyscraper className="size-3.5 shrink-0 text-[#A3A3A3]" stroke={1.75} />
                <span className="truncate">{user.tenantName}</span>
              </div>
            ) : null}

            {/* 一键深浅色外观切换 */}
            <Button
              variant="ghost"
              size="icon"
              onClick={() => setThemeMode(resolvedTheme === 'dark' ? 'light' : 'dark')}
              aria-label={resolvedTheme === 'dark' ? '切换浅色外观' : '切换深色外观'}
              title={resolvedTheme === 'dark' ? '切换浅色外观' : '切换深色外观'}
              className="rounded-[8px]"
            >
              {resolvedTheme === 'dark' ? (
                <IconSun className="size-4 text-muted-foreground" stroke={1.75} />
              ) : (
                <IconMoon className="size-4 text-muted-foreground" stroke={1.75} />
              )}
            </Button>

            {/* 消息中心抽屉触发器 */}
            <Button
              variant="ghost"
              size="icon"
              onClick={() => openInboxDrawer()}
              aria-label="消息与公告中心"
              className="relative rounded-[8px]"
            >
              <IconBell className="size-4 text-muted-foreground" stroke={1.75} />
              {unreadTotal > 0 ? (
                <span className="absolute right-1.5 top-1.5 flex h-3.5 min-w-3.5 items-center justify-center rounded-full bg-[var(--aui-primary)] px-1 text-[9px] font-semibold text-[var(--aui-on-primary)]">
                  {unreadTotal > 99 ? '99+' : unreadTotal}
                </span>
              ) : null}
            </Button>

            {/* 用户菜单 */}
            <DropdownMenu>
              <DropdownMenuTrigger
                render={
                  <button
                    type="button"
                    className="flex h-8 cursor-pointer items-center gap-2 rounded-[8px] px-1.5 transition-colors hover:bg-muted outline-none"
                  />
                }
              >
                <Avatar size="sm">
                  {user?.avatar ? <AvatarImage src={user.avatar} alt={user.name} /> : null}
                  <AvatarFallback seed={user?.username || 'u'}>{userInitial}</AvatarFallback>
                </Avatar>
                <span className="hidden max-w-[96px] truncate text-[13px] font-medium text-foreground sm:inline">
                  {user?.name || user?.username}
                </span>
                <IconChevronDown className="hidden size-3.5 text-[#A3A3A3] sm:inline" stroke={1.75} />
              </DropdownMenuTrigger>

              <DropdownMenuContent align="end" className="w-52">
                <DropdownMenuLabel>
                  <div className="text-[13px] font-semibold text-foreground">{user?.name}</div>
                  <div className="truncate text-[11px] font-normal text-muted-foreground">
                    {user?.deptName ? `${user.deptName} · ` : ''}
                    {user?.username}
                  </div>
                </DropdownMenuLabel>
                <DropdownMenuSeparator />
                <DropdownMenuItem onClick={() => navigate('/profile')}>
                  <IconUser className="size-4 text-muted-foreground" stroke={1.75} />
                  <span>个人中心与安全设置</span>
                </DropdownMenuItem>
                <DropdownMenuItem
                  onClick={() => setThemeMode(resolvedTheme === 'dark' ? 'light' : 'dark')}
                >
                  {resolvedTheme === 'dark' ? (
                    <IconSun className="size-4 text-muted-foreground" stroke={1.75} />
                  ) : (
                    <IconMoon className="size-4 text-muted-foreground" stroke={1.75} />
                  )}
                  <span>{resolvedTheme === 'dark' ? '切换浅色外观' : '切换深色外观'}</span>
                </DropdownMenuItem>
                <DropdownMenuSeparator />
                <div className="px-2.5 py-2">
                  <div className="mb-2 flex items-center justify-between text-[11px] text-muted-foreground">
                    <span>主题强调色</span>
                    <span className="font-medium text-[var(--aui-primary)]">
                      {ACCENT_THEME_OPTIONS.find((opt) => opt.id === accentTheme)?.label ?? '极简炭黑'}
                    </span>
                  </div>
                  <div className="flex items-center gap-2">
                    {ACCENT_THEME_OPTIONS.map((opt) => {
                      const selected = accentTheme === opt.id;
                      return (
                        <button
                          key={opt.id}
                          type="button"
                          title={opt.label}
                          aria-label={opt.label}
                          aria-pressed={selected}
                          onClick={() => setAccentTheme(opt.id)}
                          className={cn(
                            'flex size-6 cursor-pointer items-center justify-center rounded-full border transition-all hover:scale-105',
                            selected
                              ? 'border-[var(--aui-primary)] ring-2 ring-[var(--aui-accent-ring)]'
                              : 'border-border',
                          )}
                        >
                          <span
                            className="size-3.5 rounded-full"
                            style={{ backgroundColor: opt.swatch }}
                          />
                        </button>
                      );
                    })}
                  </div>
                </div>
                <DropdownMenuSeparator />
                <DropdownMenuItem destructive onClick={() => void handleLogout()}>
                  <IconLogout className="size-4" stroke={1.75} />
                  <span>退出登录</span>
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        </header>
        )}

        {/* 平台总管跨租户托管排障提示条 */}
        {user?.impersonatingTenant && user?.platformTenantId ? (
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-b border-amber-500/30 bg-amber-500/10 px-4 py-2 text-xs text-amber-900 dark:text-amber-200">
            <div className="flex min-w-0 items-center gap-2">
              <IconShieldCheck className="size-4 shrink-0 text-amber-600 dark:text-amber-400" stroke={1.8} />
              <span className="truncate font-medium">
                平台总管托管排障中：当前正在查看「{user.tenantName || `租户 #${user.tenantId}`}」企业空间（跨租户操作已记入安全审计）
              </span>
            </div>
            <div className="flex shrink-0 items-center gap-2">
              <Button
                type="button"
                size="xs"
                variant="outline"
                onClick={() => setTenantOpen(true)}
              >
                切换企业
              </Button>
              <Button
                type="button"
                size="xs"
                disabled={returningPlatform}
                onClick={() => void handleReturnPlatformConsole()}
              >
                <IconArrowBackUp className="size-3.5" />
                {returningPlatform ? '返回中…' : `返回${user.platformTenantName || '云流平台总控台'}`}
              </Button>
            </div>
          </div>
        ) : null}

        {/* 主内容视口 */}
        <main
          className={cn(
            'cf-main-stage flex min-h-0 min-w-0 flex-1 flex-col overflow-y-auto overflow-x-hidden',
            isMobileViewport && 'pb-[calc(64px+env(safe-area-inset-bottom))]',
          )}
        >
          <div key={location.pathname} className="cf-page-enter flex min-h-0 min-w-0 flex-1 flex-col">
            {showDesktopGuide && unsupportedRule ? (
              <MobileDesktopGuide
                rule={unsupportedRule}
                onGoHome={() => navigate('/dashboard')}
                onContinueAnyway={() => {
                  allowRouteTemporarily(location.pathname);
                  setAllowedVersion((v) => v + 1);
                }}
              />
            ) : (
              <Outlet />
            )}
          </div>
        </main>

        {isMobileViewport ? (
          <MobileTabBar
            currentPath={location.pathname}
            pendingTasksCount={pendingApprovalsCount}
            unreadMessagesCount={unreadTotal}
            canViewMessages={canViewMessages}
            messagesOpen={inboxOpen}
            minePath={mineTabPath}
            onNavigate={handleNavigate}
            onOpenMessages={() => openInboxDrawer()}
          />
        ) : null}
      </SidebarInset>

      {/* 全局 ⌘K 命令面板 */}
      <CommandMenu actions={commandActions} placeholder="输入菜单名称、功能或指令… (支持模糊检索)" />

      {/* 顶部右侧统一消息与公告中心抽屉（全端统一，彻底替代独立整页） */}
      <MessageCenterDrawer
        open={inboxOpen}
        onOpenChange={setInboxOpen}
        summary={inboxSummaryQuery.data}
        initialTab={inboxTab}
        initialSubscribeView={inboxSubscribeView}
      />
    </>
  );
}

export function AppShell() {
  const [collapsed, setCollapsed] = React.useState<boolean>(() => {
    if (typeof window === 'undefined') return false;
    return tenantStorage.get(SIDEBAR_KEY) === '1';
  });

  const handleCollapsedChange = (next: boolean) => {
    setCollapsed(next);
    tenantStorage.set(SIDEBAR_KEY, next ? '1' : '0');
  };

  return (
    <SidebarProvider collapsed={collapsed} onCollapsedChange={handleCollapsedChange}>
      <AppShellInner />
    </SidebarProvider>
  );
}
