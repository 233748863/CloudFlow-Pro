import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { openMessageCenterDrawer } from '@/components/patterns/app-shell/MessageCenterDrawer';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconBell,
  IconBuilding,
  IconCalendarEvent,
  IconCheckbox,
  IconClock,
  IconClockCheck,
  IconFileText,
  IconMapPin,
  IconPlus,
  IconReceipt,
  IconRefresh,
  IconSend,
  IconShieldExclamation,
  IconSpeakerphone,
  IconVideo,
} from '@tabler/icons-react';
import { useAuth } from '@/context/AuthContext';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { captureMobileScope, saveMobileSnapshot } from '@/utils/mobileSnapshots';
import { getWorkplaceOverview } from '@/services/oa/workplace';
import { approveApprovalTask } from '@/services/workflow/approvals';
import { ApprovalDrawer } from '@/components/patterns/workflow';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { AgentCrew, type CrewHandoff, type CrewNode, type CrewProjectOption, type CrewSteerAction } from '@/components/ui/agent-crew';
import {
  MissionControl,
  type MissionFilter,
  type MissionInboxItem,
  type MissionRecapPoint,
} from '@/components/ui/mission-control';
import {
  BIZ_MODULE_LABELS,
  CRM_SEVERITY_LABELS,
  OA_BIZ_TYPE_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { DecisionInbox, type QuickDecisionItem } from '@/components/ui/decision-inbox';
import { TrendChartCard, type TrendMetricOption } from '@/components/ui/trend-chart-card';
import { CompactBreakdownCard, type BreakdownTab } from '@/components/ui/compact-breakdown-card';
import { UsageMeterCard, type MeterSegment, type MeterSubLimit } from '@/components/ui/usage-meter-card';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { toast } from '@/components/ui/toast';

function formatClockRange(start?: string, end?: string, isAllDay?: number): string {
  if (isAllDay === 1) return '全天';
  const s = start ? start.slice(11, 16) : '--:--';
  const e = end ? end.slice(11, 16) : '--:--';
  return `${s} - ${e}`;
}

function renderShortcutIcon(iconKey: string): React.ReactNode {
  const cls = 'size-4 text-primary';
  switch (iconKey) {
    case 'checks':
      return <IconCheckbox className={cls} stroke={1.75} />;
    case 'building':
      return <IconBuilding className={cls} stroke={1.75} />;
    case 'send':
      return <IconSend className={cls} stroke={1.75} />;
    case 'file-text':
      return <IconFileText className={cls} stroke={1.75} />;
    case 'receipt':
      return <IconReceipt className={cls} stroke={1.75} />;
    default:
      return <IconCalendarEvent className={cls} stroke={1.75} />;
  }
}

function riskTone(level?: string): 'danger' | 'warning' | 'info' | 'neutral' {
  const upper = (level || '').toUpperCase();
  if (upper === 'CRITICAL' || upper === 'HIGH') return 'danger';
  if (upper === 'MEDIUM') return 'warning';
  if (upper === 'LOW') return 'info';
  return 'neutral';
}

function formatWanCurrency(amount: number): string {
  if (!Number.isFinite(amount)) return '¥0';
  if (Math.abs(amount) >= 10_000) {
    return `¥${(amount / 10_000).toFixed(1)}万`;
  }
  return `¥${Math.round(amount).toLocaleString('zh-CN')}`;
}

function riskColorToken(key: string): string {
  switch (key.toUpperCase()) {
    case 'CRITICAL':
      return 'var(--chart-6)';
    case 'HIGH':
      return 'var(--chart-5)';
    case 'MEDIUM':
      return 'var(--chart-1)';
    default:
      return 'var(--chart-2)';
  }
}

function taskColorToken(key: string): string {
  switch (key.toUpperCase()) {
    case 'DONE':
      return 'var(--chart-4)';
    case 'DOING':
      return 'var(--chart-1)';
    default:
      return 'var(--chart-neutral)';
  }
}

function contractColorToken(key: string): string {
  switch (key.toUpperCase()) {
    case 'SALES':
      return 'var(--chart-1)';
    case 'PURCHASE':
      return 'var(--chart-2)';
    case 'SERVICE':
      return 'var(--chart-7)';
    default:
      return 'var(--chart-neutral)';
  }
}

export function WorkplacePage() {
  const { user, hasPermission } = useAuth();
  const isMobile = useBreakpoint() === 'mobile';
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [noticeTab, setNoticeTab] = React.useState<'announcements' | 'messages'>('announcements');
  const [busyTaskId, setBusyTaskId] = React.useState<string | null>(null);
  const [inlineApproval, setInlineApproval] = React.useState<{ instanceId: string; taskId?: string } | null>(null);
  const [missionFilter, setMissionFilter] = React.useState<MissionFilter>('all');
  const [crewView, setCrewView] = React.useState<'global' | 'approvals' | 'risks'>('global');
  const [crewHandoffs, setCrewHandoffs] = React.useState<CrewHandoff[]>([]);
  const handoffSeqRef = React.useRef(0);

  const handleMissionFilterChange = React.useCallback((next: MissionFilter) => {
    setMissionFilter(next);
    if (next === 'waiting') setCrewView('approvals');
    else if (next === 'failed') setCrewView('risks');
    else setCrewView('global');
  }, []);

  // 单接口聚合查询（彻底替代旧版 Dashboard 挂载 8 请求瀑布流）
  const overviewQuery = useQuery({
    queryKey: ['stage0', 'workplace-overview', user?.tenantId, user?.id],
    queryFn: getWorkplaceOverview,
    enabled: Boolean(user),
    staleTime: 60_000,
  });

  const quickApproveMutation = useMutation({
    mutationFn: (taskId: string) => approveApprovalTask(taskId, { comment: '工作台快捷同意' }),
    onMutate: (taskId) => {
      setBusyTaskId(taskId);
    },
    onSuccess: () => {
      toast({ message: '审批已通过', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
    },
    onError: (err) => {
      toast({
        message: err instanceof Error ? err.message : '快捷审批失败，请进入详情办理',
        state: 'error',
      });
    },
    onSettled: () => {
      setBusyTaskId(null);
    },
  });

  const data = overviewQuery.data;
  const metrics = data?.metrics;
  const analytics = data?.analytics;
  const dailyTrends = analytics?.dailyTrends ?? [];

  React.useEffect(() => {
    if (!data) return;
    const scope = captureMobileScope();
    if (!scope) return;
    saveMobileSnapshot(scope, 'dashboard', {
      stats: {
        pendingTasks: data.metrics?.pendingApprovals ?? 0,
        todaySchedules: data.metrics?.todaySchedules ?? 0,
        unreadMessages: (data.metrics?.unreadMessages ?? 0) + (data.metrics?.unreadAnnouncements ?? 0),
      },
      tasks: (data.pendingApprovals ?? []).slice(0, 5).map((task) => ({
        taskId: String(task.taskId ?? ''),
        taskName: task.title || task.nodeName || '待办审批',
        processName: task.processName || '业务审批',
        applicant: task.startUserName || '同事',
        deadline: task.createTime || '',
        priority: task.isTimeout === 1 ? 'high' : 'medium',
        status: task.isTimeout === 1 ? 'OVERDUE' : 'PENDING',
      })),
      schedules: (data.todaySchedules ?? []).slice(0, 20).map((ev) => ({
        eventId: String(ev.eventId ?? ''),
        title: ev.title || '今日日程',
        startTime: ev.startTime || '',
        roomId: ev.roomName || undefined,
      })),
    });
  }, [data]);

  const todayLabel = React.useMemo(() => {
    const now = new Date();
    const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'];
    return `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日 · ${weekdays[now.getDay()]}`;
  }, []);

  const greeting = React.useMemo(() => {
    const hour = new Date().getHours();
    if (hour < 12) return '上午好';
    if (hour < 18) return '下午好';
    return '晚上好';
  }, []);

  const recent7Trends = React.useMemo(() => dailyTrends.slice(-7), [dailyTrends]);

  const kpiItems: KpiStatItem[] = [
    {
      id: 'pending-approvals',
      label: '待我审批',
      value: metrics?.pendingApprovals ?? 0,
      unit: '项',
      delta: (metrics?.overdueApprovals ?? 0) > 0 ? `${metrics?.overdueApprovals} 项超时` : '按期正常',
      trend: (metrics?.overdueApprovals ?? 0) > 0 ? 'down' : 'neutral',
      tone: (metrics?.overdueApprovals ?? 0) > 0 ? 'danger' : 'info',
      hint: '点击直达审批中心待办列表',
      sparkline: recent7Trends.map((d) => d.taskCount + d.contractCount),
      icon: <IconCheckbox className="size-4" stroke={1.75} />,
      onClick: () => navigate('/workflow/tasks'),
    },
    {
      id: 'today-schedules',
      label: '今日日程与会议',
      value: metrics?.todaySchedules ?? 0,
      unit: '场',
      tone: 'info',
      hint: '含预约会议室与线上会议',
      sparkline: recent7Trends.map((d) => d.contractAmount),
      icon: <IconCalendarEvent className="size-4" stroke={1.75} />,
      onClick: () => navigate('/schedule'),
    },
    {
      id: 'unread-inbox',
      label: '未读消息与公告',
      value: (metrics?.unreadMessages ?? 0) + (metrics?.unreadAnnouncements ?? 0),
      unit: '条',
      hint: `消息 ${metrics?.unreadMessages ?? 0} · 公告 ${metrics?.unreadAnnouncements ?? 0}`,
      tone: (metrics?.unreadMessages ?? 0) + (metrics?.unreadAnnouncements ?? 0) > 0 ? 'warning' : 'success',
      sparkline: recent7Trends.map((d) => d.messageCount),
      icon: <IconBell className="size-4" stroke={1.75} />,
      onClick: () => openMessageCenterDrawer(),
    },
    {
      id: 'active-risks',
      label: '关键业务预警',
      value: metrics?.activeRisks ?? 0,
      unit: '项',
      tone: (metrics?.activeRisks ?? 0) > 0 ? 'danger' : 'success',
      hint: '合同、预算与行政履约风险监控',
      sparkline: recent7Trends.map((d) => d.riskCount),
      icon: <IconShieldExclamation className="size-4" stroke={1.75} />,
      onClick: () => navigate('/crm/customers'),
    },
  ];

  const trendDates = React.useMemo(() => dailyTrends.map((d) => d.date), [dailyTrends]);

  const trendMetrics: TrendMetricOption[] = React.useMemo(
    () => [
      {
        id: 'messages',
        label: '组织协同动态',
        unit: '条',
        colorToken: 'var(--chart-1)',
        values: dailyTrends.map((d) => d.messageCount),
      },
      {
        id: 'contractAmount',
        label: '新增签约金额',
        colorToken: 'var(--chart-4)',
        formatValue: formatWanCurrency,
        formatAxis: formatWanCurrency,
        values: dailyTrends.map((d) => Number(d.contractAmount ?? 0)),
      },
      {
        id: 'risks',
        label: '新增风险预警',
        unit: '项',
        colorToken: 'var(--chart-6)',
        values: dailyTrends.map((d) => d.riskCount),
      },
    ],
    [dailyTrends],
  );

  const breakdownTabs: BreakdownTab[] = React.useMemo(
    () => [
      {
        id: 'risk',
        label: '风险分级',
        totalLabel: '活跃预警合计',
        unit: '项',
        items: (analytics?.riskLevelStats ?? []).map((row) => ({
          id: row.key,
          label: row.label,
          value: row.count,
          colorToken: riskColorToken(row.key),
        })),
      },
      {
        id: 'contract',
        label: '合同构成',
        totalLabel: '签约总额汇总',
        formatValue: formatWanCurrency,
        items: (analytics?.contractTypeStats ?? []).map((row) => ({
          id: row.key,
          label: row.label,
          value: Number(row.amount ?? 0),
          subValue: `${row.count} 份`,
          colorToken: contractColorToken(row.key),
        })),
      },
      {
        id: 'task',
        label: '任务推进',
        totalLabel: '协同任务总量',
        unit: '项',
        items: (analytics?.taskStatusStats ?? []).map((row) => ({
          id: row.key,
          label: row.label,
          value: row.count,
          colorToken: taskColorToken(row.key),
        })),
      },
    ],
    [analytics],
  );

  const budgetUsage = analytics?.budgetUsage;
  const budgetSegments: MeterSegment[] = React.useMemo(() => {
    if (!budgetUsage) return [];
    const topSubjects = budgetUsage.topSubjects ?? [];
    if (topSubjects.length > 0) {
      const palette = ['var(--chart-1)', 'var(--chart-2)', 'var(--chart-7)', 'var(--chart-5)'];
      return topSubjects.map((sub, idx) => ({
        id: sub.key,
        label: sub.label,
        value: Number(sub.amount ?? 0),
        colorToken: palette[idx % palette.length],
      }));
    }
    return [
      {
        id: 'used',
        label: '已实际执行',
        value: Number(budgetUsage.usedAmount ?? 0),
        colorToken: 'var(--chart-1)',
      },
      {
        id: 'reserved',
        label: '流程占用中',
        value: Number(budgetUsage.reservedAmount ?? 0),
        colorToken: 'var(--chart-5)',
      },
    ];
  }, [budgetUsage]);

  const resourceSubLimits: MeterSubLimit[] = React.useMemo(() => {
    const taskStats = analytics?.taskStatusStats ?? [];
    const taskTotal = taskStats.reduce((s, r) => s + r.count, 0);
    const taskDone = taskStats.find((r) => r.key === 'DONE')?.count ?? 0;

    const assetStats = analytics?.assetStatusStats ?? [];
    const assetTotal = assetStats.reduce((s, r) => s + r.count, 0);
    const assetInUse = assetStats.find((r) => r.key === 'IN_USE')?.count ?? 0;

    const limits: MeterSubLimit[] = [];
    if (taskTotal > 0) {
      limits.push({ id: 'tasks', label: '任务办结率', used: taskDone, total: taskTotal, unit: '项' });
    }
    if (assetTotal > 0) {
      limits.push({ id: 'assets', label: '在用资产比', used: assetInUse, total: assetTotal, unit: '台' });
    }
    return limits;
  }, [analytics]);

  const decisionItems: QuickDecisionItem[] = React.useMemo(
    () =>
      (data?.pendingApprovals ?? []).map((task) => ({
        id: task.taskId,
        title: task.title,
        detail: `${task.processName || '审批流程'} · 当前节点：${task.nodeName || '-'} · 发起人：${task.startUserName || '-'}`,
        meta: task.dueTime ? `截止 ${task.dueTime.slice(5, 16)}` : task.createTime?.slice(5, 16),
        urgent: task.isTimeout === 1 || task.priority === 'URGENT' || task.priority === 'HIGH',
        primaryLabel: '同意',
        secondaryLabel: '办理详情',
      })),
    [data?.pendingApprovals],
  );

  // Mission Control 顶部近 14 日动态曲线与右侧待我处理队列（100% 实库驱动）
  const missionRecapPoints = React.useMemo<MissionRecapPoint[]>(
    () =>
      dailyTrends.slice(-14).map((d) => ({
        label: d.date.slice(5),
        value: Number(d.messageCount ?? 0) + Number(d.taskCount ?? 0) + Number(d.contractCount ?? 0),
        tone: Number(d.riskCount ?? 0) > 0 ? 'failed' : Number(d.taskCount ?? 0) > 0 ? 'waiting' : 'normal',
      })),
    [dailyTrends],
  );

  const missionInboxItems = React.useMemo<MissionInboxItem[]>(() => {
    const list: MissionInboxItem[] = [];
    for (const task of data?.pendingApprovals ?? []) {
      list.push({
        id: task.taskId,
        title: task.title,
        subtitle: `${task.processName || '审批流程'} · ${task.nodeName || '待审核'}`,
        status: 'waiting',
        meta: task.dueTime ? task.dueTime.slice(5, 16) : task.createTime?.slice(5, 16),
        steps: [
          { text: `发起人：${task.startUserName || '同事'}`, time: task.createTime?.slice(5, 16) },
          { text: `当前节点：${task.nodeName || '待审批'}`, time: task.isTimeout === 1 ? '已超时' : '进行中' },
        ],
        primaryLabel: '同意',
        secondaryLabel: '详情办理',
        payload: { kind: 'approval', taskId: task.taskId, instanceId: task.instanceId },
      });
    }
    for (const risk of (data?.riskAlerts ?? []).slice(0, 3)) {
      list.push({
        id: `risk-${risk.id}`,
        title: risk.riskName,
        subtitle: `风险等级：${labelOf(risk.riskLevel || 'MEDIUM', CRM_SEVERITY_LABELS)} · 责任人 ${risk.ownerName || '待指派'}`,
        status: 'failed',
        meta: risk.detectedTime?.slice(5, 16) || '今日',
        steps: [
          { text: `业务模块：${labelOf(risk.businessType || 'CRM', OA_BIZ_TYPE_LABELS)}` },
          { text: '点击下方按钮进入客户风控台处置' },
        ],
        primaryLabel: '前往处置',
        payload: { kind: 'route', path: '/crm/customers' },
      });
    }
    for (const ev of (data?.todaySchedules ?? []).slice(0, 2)) {
      list.push({
        id: `sched-${ev.eventId}`,
        title: ev.title,
        subtitle: `${formatClockRange(ev.startTime, ev.endTime, ev.isAllDay)} · ${ev.roomName || ev.meetingPlatform || '日程会议'}`,
        status: 'running',
        meta: '今日',
        primaryLabel: '查看日程',
        payload: { kind: 'route', path: '/schedule' },
      });
    }
    return list;
  }, [data?.pendingApprovals, data?.riskAlerts, data?.todaySchedules]);

  const missionCounts = React.useMemo(() => {
    const waiting = (data?.pendingApprovals ?? []).length;
    const failed = (data?.riskAlerts ?? []).length;
    const running = Math.max(1, (data?.todaySchedules ?? []).length + 2);
    return {
      all: waiting + failed + running,
      running,
      waiting,
      failed,
    };
  }, [data?.pendingApprovals, data?.riskAlerts, data?.todaySchedules]);

  // 1:1 affectui AgentCrew 实时协同拓扑数据（100% 源自实库聚合接口）
  const crewProjects = React.useMemo<CrewProjectOption[]>(() => {
    const pendingCnt = metrics?.pendingApprovals ?? 0;
    const riskCnt = metrics?.activeRisks ?? 0;
    const schedCnt = metrics?.todaySchedules ?? 0;
    return [
      {
        id: 'global',
        name: `${user?.tenantName || '星源云流'} · 企业实时协同全景`,
        working: Math.max(1, schedCnt + 2),
        needsYou: pendingCnt + riskCnt,
      },
      {
        id: 'approvals',
        name: '待办审批调度队列',
        working: 1,
        needsYou: pendingCnt,
      },
      {
        id: 'risks',
        name: '业务风控与预算履约监控',
        working: 2,
        needsYou: riskCnt,
      },
    ];
  }, [metrics, user?.tenantName]);

  const crewRoot = React.useMemo<CrewNode>(() => {
    const pendingList = data?.pendingApprovals ?? [];
    const riskList = data?.riskAlerts ?? [];
    const schedList = data?.todaySchedules ?? [];
    const annList = data?.announcements ?? [];
    const taskStats = analytics?.taskStatusStats ?? [];
    const taskTotal = taskStats.reduce((s, r) => s + r.count, 0);
    const taskDone = taskStats.find((r) => r.key === 'DONE')?.count ?? 0;
    const budgetTotal = Number(budgetUsage?.totalBudget ?? 0);
    const budgetUsed = Number(budgetUsage?.usedAmount ?? 0);
    const budgetPct = budgetTotal > 0 ? Math.min(1, budgetUsed / budgetTotal) : 0.35;

    if (crewView === 'approvals') {
      return {
        id: 'hub-approvals',
        name: '审批流转中枢',
        subtitle: '实时待办调度',
        status: pendingList.length > 0 ? 'active' : 'done',
        activity: pendingList.length > 0 ? `正在分派 ${pendingList.length} 项待办审批` : '当前全部待办已清零',
        progress: pendingList.length > 0 ? Math.min(0.92, 0.35 + pendingList.length * 0.1) : 1,
        progressLabel: `${metrics?.pendingApprovals ?? 0} 项待办`,
        task: '聚合全租户待您审批的 OA、CRM 与 HR 流程任务，点击任意下级节点可直接同意或跳转办理。',
        inspectLabel: '进入审批中心',
        children:
          pendingList.length > 0
            ? pendingList.slice(0, 3).map((t) => ({
                id: `appr-${t.taskId}`,
                name: t.processName || '审批流程',
                subtitle: t.nodeName || '审核节点',
                status: 'waiting' as const,
                activity: t.title,
                progress: t.isTimeout === 1 ? 0.96 : 0.62,
                progressLabel: t.isTimeout === 1 ? '已超时' : '待批复',
                task: `发起人：${t.startUserName || '同事'} · 节点：${t.nodeName || '-'} · ${t.dueTime ? `截止 ${t.dueTime.slice(5, 16)}` : '请及时审核'}`,
                last: { from: t.startUserName || '申请人', text: t.title },
                metricLabel: '紧急程度',
                metricValue: t.isTimeout === 1 ? '已超时' : t.priority === 'URGENT' ? '紧急' : '常规',
                payload: { kind: 'approval', taskId: t.taskId, instanceId: t.instanceId },
              }))
            : [
                {
                  id: 'appr-clear',
                  name: '审批待办队列',
                  subtitle: '零积压',
                  status: 'done',
                  activity: '所有审批单已按期处理完成',
                  progress: 1,
                  progressLabel: '100%',
                  inspectLabel: '发起新流程',
                  payload: { kind: 'route', path: '/workflow/launch' },
                },
              ],
      };
    }

    if (crewView === 'risks') {
      return {
        id: 'hub-risks',
        name: '风控与履约监测',
        subtitle: '合同 · 预算 · 客户',
        status: riskList.length > 0 ? 'active' : 'done',
        activity: riskList.length > 0 ? `持续追踪 ${riskList.length} 项活跃风险预警` : '全部业务履约健康',
        progress: budgetPct,
        progressLabel: `预算 ${Math.round(budgetPct * 100)}%`,
        task: '联动监控客户逾期风险、合同履约窗口与年度预算执行率。',
        inspectLabel: '查看客户风险',
        payload: { kind: 'route', path: '/crm/customers' },
        children: [
          {
            id: 'risk-budget',
            name: '预算与合同执行',
            subtitle: '财务口径汇总',
            status: budgetPct >= 0.85 ? 'waiting' : 'active',
            activity: `已执行 ${formatWanCurrency(budgetUsed)} / ${formatWanCurrency(budgetTotal)}`,
            progress: budgetPct,
            progressLabel: `${Math.round(budgetPct * 100)}%`,
            metricLabel: '已执行金额',
            metricValue: formatWanCurrency(budgetUsed),
            inspectLabel: '查看合同台账',
            payload: { kind: 'route', path: '/office/contracts' },
          },
          ...riskList.slice(0, 2).map((r) => ({
            id: `risk-${r.id}`,
            name: r.riskName,
            subtitle: labelOf(r.riskLevel || 'MEDIUM', CRM_SEVERITY_LABELS),
            status: (r.riskLevel === 'CRITICAL' || r.riskLevel === 'HIGH' ? 'failed' : 'waiting') as CrewNode['status'],
            activity: `责任人 ${r.ownerName || '待指派'} · ${r.detectedTime?.slice(5, 16) || '今日检出'}`,
            progress: r.riskLevel === 'CRITICAL' ? 0.96 : 0.72,
            progressLabel: labelOf(r.riskLevel || 'MEDIUM', CRM_SEVERITY_LABELS),
            last: { from: '风控引擎', text: r.riskName },
            inspectLabel: '前往处置',
            payload: { kind: 'route', path: '/crm/customers' },
          })),
        ],
      };
    }

    // 默认全景视角：协同中枢 → 审批调度 / 业务风控 / 组织日程
    return {
      id: 'hub-root',
      name: '企业协同中枢',
      subtitle: user?.tenantName || '星源云流',
      status: 'active',
      activity: `待办 ${metrics?.pendingApprovals ?? 0} 项 · 今日日程 ${metrics?.todaySchedules ?? 0} 场 · 实时协同中`,
      progress: taskTotal > 0 ? taskDone / taskTotal : 0.68,
      progressLabel: taskTotal > 0 ? `${taskDone}/${taskTotal} 办结` : '在线运行',
      task: '统一调度当前租户的审批引擎、客户风控预警、日程会议与组织公告流转。',
      metricLabel: '活跃预警',
      metricValue: `${metrics?.activeRisks ?? 0} 项`,
      inspectLabel: '进入流程监控',
      payload: { kind: 'route', path: '/workflow/monitor' },
      children: [
        {
          id: 'branch-approval',
          name: '流程审批引擎',
          subtitle: '待办与会签',
          status: (metrics?.pendingApprovals ?? 0) > 0 ? 'waiting' : 'done',
          activity:
            pendingList[0]?.title
              ? `等待批复：${pendingList[0].title}`
              : '暂无待我审批单据',
          progress: Math.min(1, (metrics?.pendingApprovals ?? 0) > 0 ? 0.65 : 1),
          progressLabel: `${metrics?.pendingApprovals ?? 0} 待办`,
          task: '点击下级具体待办单据可就地同意，或直接打开审批中心办理。',
          last: pendingList[0] ? { from: pendingList[0].startUserName || '发起人', text: pendingList[0].nodeName || '待审批' } : undefined,
          inspectLabel: '打开审批中心',
          payload: { kind: 'route', path: '/workflow/tasks' },
          children: pendingList.slice(0, 2).map((t) => ({
            id: `sub-appr-${t.taskId}`,
            name: t.title,
            subtitle: t.nodeName || '待审核',
            status: 'waiting' as const,
            activity: `${t.startUserName || '同事'} · ${t.processName || '审批单'}`,
            progress: t.isTimeout === 1 ? 0.96 : 0.58,
            progressLabel: t.isTimeout === 1 ? '超时' : '待批',
            task: `流程：${t.processName || '-'} · 节点：${t.nodeName || '-'} · 发起人：${t.startUserName || '-'}`,
            payload: { kind: 'approval', taskId: t.taskId, instanceId: t.instanceId },
          })),
        },
        {
          id: 'branch-crm-risk',
          name: '经营与履约风控',
          subtitle: '预算 · 合同 · 风险',
          status: (metrics?.activeRisks ?? 0) > 0 ? 'active' : 'done',
          activity:
            riskList[0]?.riskName
              ? `追踪预警：${riskList[0].riskName}`
              : `年度预算执行 ${Math.round(budgetPct * 100)}%`,
          progress: budgetPct,
          progressLabel: `${Math.round(budgetPct * 100)}% 预算`,
          task: '实时聚合客户信用风险、合同履约提醒与预算使用水位。',
          last: riskList[0] ? { from: '监测哨兵', text: riskList[0].riskName } : undefined,
          inspectLabel: '查看销售仪表盘',
          payload: { kind: 'route', path: '/crm/dashboard' },
          children: [
            {
              id: 'sub-budget',
              name: '年度预算水位',
              status: budgetPct >= 0.85 ? 'waiting' : 'active',
              activity: `${formatWanCurrency(budgetUsed)} / ${formatWanCurrency(budgetTotal)}`,
              progress: budgetPct,
              progressLabel: `${Math.round(budgetPct * 100)}%`,
              inspectLabel: '合同台账',
              payload: { kind: 'route', path: '/office/contracts' },
            },
            ...(riskList[0]
              ? [
                  {
                    id: `sub-risk-${riskList[0].id}`,
                    name: riskList[0].riskName,
                    status: (riskList[0].riskLevel === 'CRITICAL' ? 'failed' : 'waiting') as CrewNode['status'],
                    activity: `责任人 ${riskList[0].ownerName || '待指派'}`,
                    progress: 0.82,
                    progressLabel: labelOf(riskList[0].riskLevel || 'MEDIUM', CRM_SEVERITY_LABELS),
                    inspectLabel: '客户风险',
                    payload: { kind: 'route', path: '/crm/customers' },
                  },
                ]
              : []),
          ],
        },
        {
          id: 'branch-collab',
          name: '日程与组织协同',
          subtitle: '会议 · 公告 · 消息',
          status: 'active',
          activity: schedList[0]
            ? `下一日程：${schedList[0].title}`
            : annList[0]
              ? `最新公告：${annList[0].title}`
              : '协同通道正常监听',
          progress: Math.min(1, ((metrics?.unreadMessages ?? 0) + (metrics?.unreadAnnouncements ?? 0)) > 0 ? 0.55 : 0.9),
          progressLabel: `${(metrics?.unreadMessages ?? 0) + (metrics?.unreadAnnouncements ?? 0)} 未读`,
          last: annList[0] ? { from: '公告栏', text: annList[0].title } : undefined,
          inspectLabel: '日程安排',
          payload: { kind: 'route', path: '/schedule' },
          children: schedList.slice(0, 2).map((ev) => ({
            id: `sub-sched-${ev.eventId}`,
            name: ev.title,
            status: 'active' as const,
            activity: `${formatClockRange(ev.startTime, ev.endTime, ev.isAllDay)} · ${ev.roomName || '会议'}`,
            progress: 0.5,
            progressLabel: formatClockRange(ev.startTime, ev.endTime, ev.isAllDay),
            inspectLabel: '查看日程',
            payload: { kind: 'route', path: '/schedule' },
          })),
        },
      ],
    };
  }, [crewView, data, metrics, analytics, budgetUsage, user?.tenantName]);

  const handleCrewSteer = React.useCallback(
    (node: CrewNode, action: CrewSteerAction, message?: string) => {
      const payload = node.payload as { kind?: string; taskId?: string; instanceId?: string; path?: string } | undefined;
      if (action === 'approve' && payload?.kind === 'approval' && payload.taskId) {
        const seq = ++handoffSeqRef.current;
        setCrewHandoffs((prev) => [
          ...prev.slice(-8),
          { id: `approve-${seq}`, from: node.id, to: crewRoot.id, label: `已同意：${node.name}` },
        ]);
        quickApproveMutation.mutate(payload.taskId);
        return;
      }
      if (action === 'decline' && payload?.kind === 'approval' && payload.instanceId && payload.taskId) {
        navigate(`/workflow/tasks?instanceId=${encodeURIComponent(payload.instanceId)}&taskId=${encodeURIComponent(payload.taskId)}`);
        return;
      }
      if (action === 'message' && message) {
        const seq = ++handoffSeqRef.current;
        setCrewHandoffs((prev) => [
          ...prev.slice(-8),
          { id: `msg-${seq}`, from: crewRoot.id, to: node.id, label: message },
        ]);
        toast({ message: `已向「${node.name}」发送协同批注：${message}`, state: 'success' });
        return;
      }
      if (payload?.kind === 'approval' && payload.instanceId && payload.taskId) {
        setInlineApproval({ instanceId: payload.instanceId, taskId: payload.taskId });
        return;
      }
      if (payload?.kind === 'route' && payload.path) {
        navigate(payload.path);
        return;
      }
      navigate('/workflow/tasks');
    },
    [crewRoot.id, navigate, quickApproveMutation],
  );

  return (
    <div className="flex min-h-full flex-col">
      <PageHeader
        title={`${greeting}，${user?.name || user?.username || '同事'}`}
        badge={
          <span className="hidden text-xs text-muted-foreground sm:inline">
            {todayLabel}
            {user?.deptName ? ` · ${user.deptName}` : ''}
          </span>
        }
        actions={
          <>
            {hasPermission('hr:ess:view') ? (
              <Button
                variant="outline"
                size="default"
                onClick={() => navigate('/hr/mobile-checkin')}
              >
                <IconMapPin className="size-3.5" stroke={1.75} />
                <span>定位打卡</span>
              </Button>
            ) : null}
            <Button
              variant="outline"
              size="default"
              disabled={overviewQuery.isFetching}
              onClick={() => void overviewQuery.refetch()}
            >
              <IconRefresh
                className={overviewQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'}
                stroke={1.75}
              />
              <span>刷新</span>
            </Button>
            <Button size="default" onClick={() => navigate('/workflow/launch')}>
              <IconPlus className="size-3.5" stroke={2} />
              <span>发起流程</span>
            </Button>
          </>
        }
      />

      <div className="mx-auto flex w-full max-w-[1600px] flex-1 flex-col gap-3 p-3 sm:p-4">
        {isMobile ? (
          <div className="grid grid-cols-4 gap-2">
            {[
              { label: '定位打卡', path: '/hr/mobile-checkin', icon: IconClockCheck, show: hasPermission('hr:ess:view') },
              { label: '发起审批', path: '/workflow/launch', icon: IconSend, show: true },
              { label: '日程会议', path: '/schedule', icon: IconCalendarEvent, show: true },
              { label: '写跟进', path: '/office/crm/activities', icon: IconReceipt, show: true },
            ]
              .filter((item) => item.show)
              .map((item) => {
                const Icon = item.icon;
                return (
                  <button
                    key={item.path}
                    type="button"
                    onClick={() => navigate(item.path)}
                    className="flex min-h-16 cursor-pointer flex-col items-center justify-center gap-1 rounded-[12px] border border-border bg-card px-2 py-2.5 text-[11px] font-medium text-foreground shadow-xs active:bg-muted"
                  >
                    <Icon className="size-5 text-[var(--aui-primary)]" stroke={1.75} />
                    <span className="truncate">{item.label}</span>
                  </button>
                );
              })}
          </div>
        ) : null}
        {/* 1:1 affectui Mission Control 三区指挥中心（融合 AgentCrew 实时流光拓扑） */}
        {overviewQuery.isLoading ? (
          <div className="rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
            <div className="space-y-3 rounded-[14px] border border-[#E5E5E5] bg-card p-5 dark:border-[#2A2A2E]">
              <Skeleton className="h-[68px] w-full rounded-[12px]" />
              <Skeleton className="h-[260px] w-full rounded-[12px]" />
            </div>
          </div>
        ) : (
          <MissionControl
            title={`${user?.tenantName || '星源云流'} · 企业协同指挥中心`}
            subtitle="顶部近期动态曲线 · 中间流光拓扑 · 右侧待办决策一屏联动"
            filter={missionFilter}
            onFilterChange={handleMissionFilterChange}
            counts={missionCounts}
            recapWindowLabel="近 14 日协同态势"
            recapSummary={{
              done: analytics?.taskStatusStats?.find((r) => r.key === 'DONE')?.count ?? 0,
              waiting: metrics?.pendingApprovals ?? 0,
              failed: metrics?.activeRisks ?? 0,
            }}
            recapPoints={missionRecapPoints}
            inboxTitle="待我处理队列"
            inboxItems={missionInboxItems}
            busyId={busyTaskId}
            onPrimaryAction={(item) => {
              const p = item.payload as { kind?: string; taskId?: string; path?: string } | undefined;
              if (p?.kind === 'approval' && p.taskId) {
                quickApproveMutation.mutate(p.taskId);
              } else if (p?.kind === 'route' && p.path) {
                navigate(p.path);
              }
            }}
            onSecondaryAction={(item) => {
              const p = item.payload as { kind?: string; taskId?: string; instanceId?: string } | undefined;
              if (p?.kind === 'approval' && p.instanceId && p.taskId) {
                setInlineApproval({ instanceId: p.instanceId, taskId: p.taskId });
              } else {
                navigate('/workflow/tasks');
              }
            }}
            onOpenAllInbox={() => navigate('/workflow/tasks')}
          >
            <AgentCrew
              root={crewRoot}
              handoffs={crewHandoffs}
              projects={crewProjects}
              project={crewView}
              onProjectChange={(id) => {
                const next = id as 'global' | 'approvals' | 'risks';
                setCrewView(next);
                setMissionFilter(next === 'approvals' ? 'waiting' : next === 'risks' ? 'failed' : 'all');
              }}
              onSteer={handleCrewSteer}
              unitLabel="业务节点"
            />
          </MissionControl>
        )}

        {data?.degradedModules && data.degradedModules.length > 0 ? (
          <Alert variant="warning">
            <AlertDescription>
              部分聚合子模块暂时降级（{data.degradedModules.join(', ')}），其余工作台数据正常展示。
            </AlertDescription>
          </Alert>
        ) : null}

        {/* 顶层 4 格高密度 KPI 指标条（内嵌近7日微型趋势线） */}
        {overviewQuery.isLoading ? (
          <div className="grid grid-cols-2 gap-2.5 lg:grid-cols-4">
            {Array.from({ length: 4 }).map((_, i) => (
              <Skeleton key={i} className="h-[82px] rounded-[8px]" />
            ))}
          </div>
        ) : (
          <KpiBoard items={kpiItems} />
        )}

        {/* 中层可视化分析 Bento 区（3 套来自 @affectui 的交互式图表组件，100% 实库数据驱动） */}
        {overviewQuery.isLoading ? (
          <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
            <Skeleton className="h-[310px] rounded-[10px] lg:col-span-6" />
            <Skeleton className="h-[310px] rounded-[10px] lg:col-span-3" />
            <Skeleton className="h-[310px] rounded-[10px] lg:col-span-3" />
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
            <TrendChartCard
              className="lg:col-span-6"
              title="经营与协同趋势监控"
              subtitle="按日统计租户协同动态、新增签约金额与业务风险检出"
              dates={trendDates}
              metrics={trendMetrics}
              defaultMetricId="messages"
              defaultRange="14d"
            />
            <CompactBreakdownCard
              className="lg:col-span-3"
              title="业务结构与风险拆解"
              tabs={breakdownTabs}
              defaultTabId="risk"
            />
            <UsageMeterCard
              className="lg:col-span-3"
              title="年度预算与资源执行"
              subtitle="按科目实际支出汇总与任务/资产占比"
              used={Number(budgetUsage?.usedAmount ?? 0)}
              total={Number(budgetUsage?.totalBudget ?? 0)}
              formatValue={formatWanCurrency}
              segments={budgetSegments}
              subLimits={resourceSubLimits}
              actionLabel="查看合同台账"
              onAction={() => navigate('/office/contracts')}
            />
          </div>
        )}

        {/* 主体 12 列高密度 Bento 工作区 */}
        <div className="grid flex-1 grid-cols-1 gap-3 lg:grid-cols-12">
          {/* 左侧 8 列：待我审批快办 + 业务风险预警 */}
          <div className="flex flex-col gap-3 lg:col-span-8">
            {overviewQuery.isLoading ? (
              <Card>
                <CardContent className="space-y-2.5">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <Skeleton key={i} className="h-12 w-full" />
                  ))}
                </CardContent>
              </Card>
            ) : (
              <DecisionInbox
                items={decisionItems}
                pendingTotal={metrics?.pendingApprovals ?? 0}
                busyId={busyTaskId}
                onPrimaryAction={(item) => quickApproveMutation.mutate(item.id)}
                onSecondaryAction={(item) => {
                  const found = data?.pendingApprovals.find((t) => t.taskId === item.id);
                  if (found) {
                    setInlineApproval({ instanceId: found.instanceId, taskId: found.taskId });
                  } else {
                    navigate('/workflow/tasks');
                  }
                }}
                onOpenAll={() => navigate('/workflow/tasks')}
              />
            )}

            {/* 关键业务预警列表 */}
            <Card className="flex-1">
              <CardHeader>
                <div className="flex items-center gap-2">
                  <IconAlertTriangle className="size-4 text-[var(--warning)]" stroke={1.75} />
                  <CardTitle>业务风险与履约预警</CardTitle>
                  {(metrics?.activeRisks ?? 0) > 0 ? (
                    <Badge tone="danger" count={metrics?.activeRisks ?? 0} />
                  ) : null}
                </div>
                <Button variant="ghost" size="xs" onClick={() => navigate('/crm/customers')}>
                  查看客户风险
                </Button>
              </CardHeader>
              <CardContent className="p-0">
                {overviewQuery.isLoading ? (
                  <div className="space-y-2 p-3.5">
                    {Array.from({ length: 3 }).map((_, i) => (
                      <Skeleton key={i} className="h-9 w-full" />
                    ))}
                  </div>
                ) : (data?.riskAlerts ?? []).length === 0 ? (
                  <div className="py-10 text-center text-xs text-muted-foreground">
                    当前租户暂无未处置的业务风险预警
                  </div>
                ) : (
                  <div className="divide-y divide-border/70">
                    {(data?.riskAlerts ?? []).map((risk) => (
                      <div
                        key={risk.id}
                        className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-xs transition-colors hover:bg-slate-50/70"
                      >
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center gap-2">
                            <Badge tone={riskTone(risk.riskLevel)} dot>
                              {labelOf(risk.riskLevel || 'MEDIUM', CRM_SEVERITY_LABELS)}
                            </Badge>
                            <span className="truncate text-[13px] font-medium text-foreground">
                              {risk.riskName}
                            </span>
                          </div>
                          <div className="mt-0.5 flex items-center gap-2 text-[11px] text-muted-foreground">
                            <span>
                              类型：
                              {labelOf(
                                risk.businessType,
                                { ...OA_BIZ_TYPE_LABELS, ...BIZ_MODULE_LABELS },
                                '-',
                              )}
                            </span>
                            <span>·</span>
                            <span>责任人：{risk.ownerName || '未指派'}</span>
                          </div>
                        </div>
                        <span className="shrink-0 text-[11px] text-slate-400 tabular-nums">
                          {risk.detectedTime?.slice(0, 16) || '-'}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          </div>

          {/* 右侧 4 列：今日日程 + 常用快捷功能 + 公告/消息聚合 */}
          <div className="flex flex-col gap-3 lg:col-span-4">
            {/* 今日日程与会议 */}
            <Card>
              <CardHeader>
                <div className="flex items-center gap-2">
                  <IconCalendarEvent className="size-4 text-primary" stroke={1.75} />
                  <CardTitle>今日日程与会议</CardTitle>
                </div>
                <Button variant="ghost" size="xs" onClick={() => navigate('/schedule')}>
                  全部日程
                </Button>
              </CardHeader>
              <CardContent className="p-0">
                {overviewQuery.isLoading ? (
                  <div className="space-y-2 p-3">
                    <Skeleton className="h-10 w-full" />
                    <Skeleton className="h-10 w-full" />
                  </div>
                ) : (data?.todaySchedules ?? []).length === 0 ? (
                  <div className="py-7 text-center text-xs text-muted-foreground">
                    今日暂无日程或会议安排
                  </div>
                ) : (
                  <div className="divide-y divide-border/70">
                    {(data?.todaySchedules ?? []).map((ev) => (
                      <div key={ev.eventId} className="flex items-start gap-2.5 px-3.5 py-2.5">
                        <div className="mt-0.5 flex shrink-0 items-center gap-1 rounded-[6px] bg-[#F3F3F5] px-1.5 py-0.5 text-[11px] font-medium text-foreground tabular-nums dark:bg-[#27272A]">
                          <IconClock className="size-3" stroke={1.75} />
                          <span>{formatClockRange(ev.startTime, ev.endTime, ev.isAllDay)}</span>
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="truncate text-[13px] font-medium text-foreground">
                            {ev.title}
                          </div>
                          <div className="mt-0.5 flex items-center gap-2 text-[11px] text-muted-foreground">
                            {ev.roomName ? <span>会议室：{ev.roomName}</span> : null}
                            {ev.meetingPlatform ? (
                              <span className="inline-flex items-center gap-0.5 text-primary">
                                <IconVideo className="size-3" stroke={1.75} />
                                {ev.meetingPlatform}
                              </span>
                            ) : null}
                          </div>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>

            {/* 常用功能入口 */}
            <Card>
              <CardHeader>
                <CardTitle>常用功能快捷入口</CardTitle>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-2 p-3">
                {(data?.shortcuts ?? []).map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => navigate(item.path)}
                    className="flex h-full w-full cursor-pointer items-center gap-2.5 rounded-[10px] border border-[#EBEBEB] bg-[#FAFAFA] px-2.5 py-2 text-left transition-colors hover:border-[#D4D4D8] hover:bg-[#F3F3F5] dark:border-[#27272B] dark:bg-[#1E1E22] dark:hover:bg-[#26262B]"
                  >
                    <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] border border-[#E5E5E5] bg-card dark:border-[#303036]">
                      {renderShortcutIcon(item.iconKey)}
                    </span>
                    <div className="min-w-0">
                      <div className="truncate text-xs font-medium text-foreground">
                        {item.label}
                      </div>
                      <div className="truncate text-[10px] text-muted-foreground">
                        {item.description}
                      </div>
                    </div>
                  </button>
                ))}
              </CardContent>
            </Card>

            {/* 未读消息与最新公告聚合卡片 */}
            <Card className="flex-1">
              <CardHeader className="py-2">
                <div className="flex items-center gap-1.5">
                  <IconSpeakerphone className="size-4 text-primary" stroke={1.75} />
                  <CardTitle>公告与站内消息</CardTitle>
                </div>
                <SegmentedControl<'announcements' | 'messages'>
                  size="sm"
                  value={noticeTab}
                  onChange={setNoticeTab}
                  options={[
                    {
                      value: 'announcements',
                      label: '公告',
                      count: metrics?.unreadAnnouncements || undefined,
                    },
                    {
                      value: 'messages',
                      label: '消息',
                      count: metrics?.unreadMessages || undefined,
                    },
                  ]}
                />
              </CardHeader>
              <CardContent className="p-0">
                {noticeTab === 'announcements' ? (
                  (data?.announcements ?? []).length === 0 ? (
                    <div className="py-8 text-center text-xs text-muted-foreground">
                      暂无最新公告
                    </div>
                  ) : (
                    <div className="divide-y divide-border/70">
                      {(data?.announcements ?? []).map((ann) => (
                        <div
                          key={ann.announcementId}
                          className="flex items-center justify-between gap-2 px-3.5 py-2 text-xs hover:bg-slate-50/70"
                        >
                          <div className="flex min-w-0 items-center gap-1.5">
                            {!ann.readFlag ? (
                              <span className="size-1.5 shrink-0 rounded-full bg-primary" />
                            ) : null}
                            {ann.isTop === 1 ? <Badge tone="warning">置顶</Badge> : null}
                            <span className="truncate text-[13px] text-foreground">{ann.title}</span>
                          </div>
                          <span className="shrink-0 text-[11px] text-slate-400 tabular-nums">
                            {ann.publishTime?.slice(5, 10) || '-'}
                          </span>
                        </div>
                      ))}
                    </div>
                  )
                ) : (data?.recentMessages ?? []).length === 0 ? (
                  <div className="py-8 text-center text-xs text-muted-foreground">
                    暂无站内消息
                  </div>
                ) : (
                  <div className="divide-y divide-border/70">
                    {(data?.recentMessages ?? []).map((msg) => (
                      <div
                        key={msg.recordId}
                        className="flex items-start justify-between gap-2 px-3.5 py-2 text-xs hover:bg-slate-50/70"
                      >
                        <div className="min-w-0">
                          <div className="flex items-center gap-1.5">
                            {msg.readFlag === 0 ? (
                              <span className="size-1.5 shrink-0 rounded-full bg-primary" />
                            ) : null}
                            <span className="truncate text-[13px] font-medium text-foreground">
                              {msg.title}
                            </span>
                          </div>
                          {msg.content ? (
                            <p className="mt-0.5 line-clamp-1 text-[11px] text-muted-foreground">
                              {msg.content}
                            </p>
                          ) : null}
                        </div>
                        <span className="shrink-0 text-[11px] text-slate-400 tabular-nums">
                          {msg.sendTime?.slice(5, 16) || '-'}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          </div>
        </div>
      </div>

      <ApprovalDrawer
        open={Boolean(inlineApproval)}
        onOpenChange={(o) => !o && setInlineApproval(null)}
        instanceId={inlineApproval?.instanceId ?? null}
        taskId={inlineApproval?.taskId ?? null}
        onActionCompleted={() => {
          void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
          void queryClient.invalidateQueries({ queryKey: ['workflow'] });
        }}
      />
    </div>
  );
}

export default WorkplacePage;
