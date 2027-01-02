import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCalendarEvent,
  IconCheck,
  IconLifebuoy,
  IconMail,
  IconPlus,
  IconRefresh,
  IconSend,
  IconShieldCheck,
} from '@tabler/icons-react';
import {
  completeCrmActivity,
  createCrmActivity,
  listCrmActivities,
  listCrmEmails,
  sendCrmEmail,
  type CrmActivityVO,
  type CrmEmailRecordVO,
} from '@/services/crm/activities';
import {
  createCrmServiceTicket,
  listCrmServiceTickets,
  listCrmSlaPolicies,
  resolveCrmServiceTicket,
  updateCrmServiceTicket,
  type CrmServiceTicketVO,
  type CrmSlaPolicyVO,
} from '@/services/crm/tickets';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import {
  COMMON_STATUS_LABELS,
  CRM_ACTIVITY_TYPE_LABELS,
  CRM_SEVERITY_LABELS,
  CRM_SOURCE_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { DecisionInbox, type DecisionInboxItem } from '@/components/ui/decision-inbox';
import { ProgressTracker } from '@/components/ui/progress-tracker';
import { TaskBoard, type TaskBoardCard, type TaskBoardLabel, type TaskBoardStatus } from '@/components/ui/task-board';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { toast } from '@/components/ui/toast';
import { locateForAttendance } from '@/utils/attendanceCheckin';

function ticketTone(status?: string): BadgeTone {
  if (status === 'RESOLVED' || status === 'CLOSED') return 'success';
  if (status === 'PENDING_ASSIGNMENT') return 'warning';
  return 'info';
}

export function CrmActivityTicketPage({
  defaultTab = 'activities',
}: {
  defaultTab?: 'activities' | 'emails' | 'tickets' | 'sla';
} = {}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab<'activities' | 'emails' | 'tickets' | 'sla'>(defaultTab, ['activities', 'emails', 'tickets', 'sla']);
  const [ticketViewMode, setTicketViewMode] = React.useState<'board' | 'table'>('board');
  const [showActAssist, setShowActAssist] = React.useState(false);
  const [actPage, setActPage] = React.useState(1);
  const [ticketPage, setTicketPage] = React.useState(1);

  // Activity create
  const [actOpen, setActOpen] = React.useState(false);
  const [actForm, setActForm] = React.useState({ subject: '', activityType: 'CALL', customerId: '', description: '' });
  const [locatingAct, setLocatingAct] = React.useState(false);

  const handleAppendActivityLocation = async () => {
    setLocatingAct(true);
    try {
      const pos = await locateForAttendance();
      const stamp = `[外勤定位 ${pos.coords.latitude.toFixed(5)}, ${pos.coords.longitude.toFixed(5)}]`;
      setActForm((p) => ({
        ...p,
        description: p.description.trim() ? `${p.description.trim()}\n${stamp}` : stamp,
      }));
      toast({ message: '已填入当前外勤定位坐标', state: 'success' });
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '定位获取失败', state: 'error' });
    } finally {
      setLocatingAct(false);
    }
  };

  // Email send (multi-to + CC)
  const [emailOpen, setEmailOpen] = React.useState(false);
  const [emailForm, setEmailForm] = React.useState({ to: '', cc: '', subject: '', bodyHtml: '' });

  // Ticket create / edit & resolve
  const [ticketOpen, setTicketOpen] = React.useState(false);
  const [editingTicket, setEditingTicket] = React.useState<CrmServiceTicketVO | null>(null);
  const [ticketForm, setTicketForm] = React.useState({ ticketTitle: '', customerId: '', severity: 'P3', description: '' });
  const [resolveTarget, setResolveTarget] = React.useState<CrmServiceTicketVO | null>(null);
  const [solutionText, setSolutionText] = React.useState('');
  const [publishToPortal, setPublishToPortal] = React.useState(true);

  const openCreateTicket = () => {
    setEditingTicket(null);
    setTicketForm({ ticketTitle: '', customerId: '', severity: 'P3', description: '' });
    setTicketOpen(true);
  };

  const openEditTicket = (tk: CrmServiceTicketVO) => {
    setEditingTicket(tk);
    setTicketForm({
      ticketTitle: tk.ticketTitle ?? '',
      customerId: tk.customerId ? String(tk.customerId) : '',
      severity: tk.severity ?? 'P3',
      description: tk.description ?? '',
    });
    setTicketOpen(true);
  };

  const activitiesQuery = useQuery({
    queryKey: ['crm', 'activities', actPage],
    queryFn: () => listCrmActivities({ pageNum: actPage, pageSize: 20 }),
    enabled: tab === 'activities',
  });

  const emailsQuery = useQuery({
    queryKey: ['crm', 'emails'],
    queryFn: () => listCrmEmails({ pageNum: 1, pageSize: 30 }),
    enabled: tab === 'emails',
  });

  const ticketsQuery = useQuery({
    queryKey: ['crm', 'tickets', ticketPage],
    queryFn: () => listCrmServiceTickets({ pageNum: ticketPage, pageSize: 20 }),
    enabled: tab === 'tickets',
  });

  const slaQuery = useQuery({
    queryKey: ['crm', 'sla-policies'],
    queryFn: listCrmSlaPolicies,
    enabled: tab === 'sla',
  });

  const createActMutation = useMutation({
    mutationFn: createCrmActivity,
    onSuccess: () => {
      toast({ message: '客户活动已创建', state: 'success' });
      setActOpen(false);
      setActForm({ subject: '', activityType: 'CALL', customerId: '', description: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'activities'] });
    },
  });

  const completeActMutation = useMutation({
    mutationFn: (row: CrmActivityVO) =>
      completeCrmActivity(row.activityId, { resultSummary: '已完成客户跟进', version: row.version }),
    onSuccess: () => {
      toast({ message: '活动已标记完成', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'activities'] });
    },
  });

  const sendEmailMutation = useMutation({
    mutationFn: () =>
      sendCrmEmail({
        toAddresses: emailForm.to.split(/[,;\s]+/).map((s) => s.trim()).filter(Boolean),
        ccAddresses: emailForm.cc.split(/[,;\s]+/).map((s) => s.trim()).filter(Boolean),
        subject: emailForm.subject.trim(),
        bodyHtml: emailForm.bodyHtml,
      }),
    onSuccess: () => {
      toast({ message: '邮件已发送并归档', state: 'success' });
      setEmailOpen(false);
      setEmailForm({ to: '', cc: '', subject: '', bodyHtml: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'emails'] });
    },
  });

  const createTicketMutation = useMutation({
    mutationFn: createCrmServiceTicket,
    onSuccess: () => {
      toast({ message: '服务工单已创建并自动计算 SLA 截止时间', state: 'success' });
      setTicketOpen(false);
      setTicketForm({ ticketTitle: '', customerId: '', severity: 'P3', description: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'tickets'] });
    },
  });

  const resolveTicketMutation = useMutation({
    mutationFn: () =>
      resolveCrmServiceTicket(resolveTarget!.ticketId, {
        solution: solutionText.trim(),
        publishToPortal,
        version: resolveTarget!.version,
      }),
    onSuccess: () => {
      toast({ message: publishToPortal ? '工单已解决并同步发布方案至客户门户' : '工单已标记解决', state: 'success' });
      setResolveTarget(null);
      setSolutionText('');
      void queryClient.invalidateQueries({ queryKey: ['crm', 'tickets'] });
    },
  });

  const activityColumns: CrmTableColumn<CrmActivityVO>[] = [
    {
      key: 'subject',
      title: '活动主题 / 客户',
      width: 240,
      render: (r) => (
        <div>
          <div className="font-medium text-foreground">{r.subject}</div>
          <div className="text-xs text-muted-foreground">
            {r.customerName || '—'} · {labelOf(r.activityType, CRM_ACTIVITY_TYPE_LABELS)}
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 110,
      render: (r) => (
        <Badge tone={r.status === 'COMPLETED' ? 'success' : 'info'}>
          {labelOf(r.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'time', title: '计划时间', width: 160, render: (r) => r.startTime || '—' },
    {
      key: 'owner',
      title: '负责人',
      width: 120,
      render: (r) =>
        r.ownerName ? (
          <div className="flex items-center gap-1.5">
            <Avatar size="xs">
              <AvatarFallback seed={r.ownerName}>{r.ownerName.slice(0, 1)}</AvatarFallback>
            </Avatar>
            <span className="truncate text-xs font-medium">{r.ownerName}</span>
          </div>
        ) : (
          '—'
        ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 130,
      pinned: 'right',
      render: (r) =>
        r.status !== 'COMPLETED' ? (
          <Button size="sm" variant="outline" onClick={() => completeActMutation.mutate(r)}>
            <IconCheck className="mr-1 size-3.5" />
            标记完成
          </Button>
        ) : (
          <span className="text-xs text-muted-foreground">已归档</span>
        ),
    },
  ];

function formatAddressList(raw?: string | null): string {
  if (!raw || !raw.trim()) return '—';
  const trimmed = raw.trim();
  if (trimmed.startsWith('[')) {
    try {
      const parsed = JSON.parse(trimmed);
      if (Array.isArray(parsed)) {
        return parsed.map((v) => String(v).trim()).filter(Boolean).join('、') || '—';
      }
    } catch {
      // 回退原文
    }
  }
  return trimmed;
}

  const emailColumns: CrmTableColumn<CrmEmailRecordVO>[] = [
    { key: 'subject', title: '邮件主题', width: 240, render: (r) => <span className="font-medium">{r.subject}</span> },
    {
      key: 'to',
      title: '收件人 / 抄送',
      width: 220,
      render: (r) => (
        <div className="text-xs">
          <div>{formatAddressList(r.toAddress)}</div>
          {r.ccAddress && <div className="text-muted-foreground">抄送：{formatAddressList(r.ccAddress)}</div>}
        </div>
      ),
    },
    { key: 'status', title: '投递状态', width: 110, render: (r) => <Badge tone="info">{labelOf(r.sendStatus, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'track', title: '打开 / 点击', width: 100, render: (r) => `${r.openCount ?? 0} / ${r.clickCount ?? 0}` },
    { key: 'sentTime', title: '发送时间', width: 160, render: (r) => r.sentTime || '—' },
  ];

  const ticketColumns: CrmTableColumn<CrmServiceTicketVO>[] = [
    {
      key: 'title',
      title: '工单标题 / 客户',
      width: 240,
      render: (r) => (
        <div>
          <div className="font-medium text-foreground">{r.ticketTitle}</div>
          <div className="text-xs text-muted-foreground">{r.ticketNo} · {r.customerName || `客户 #${r.customerId}`}</div>
        </div>
      ),
    },
    {
      key: 'severity',
      title: '级别 / 来源',
      width: 140,
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Badge tone={r.severity === 'P1' ? 'danger' : r.severity === 'P2' ? 'warning' : 'neutral'}>
            {labelOf(r.severity, CRM_SEVERITY_LABELS)}
          </Badge>
          <span className="text-xs text-muted-foreground">
            {labelOf(r.sourceChannel || 'INTERNAL', CRM_SOURCE_LABELS)}
          </span>
        </div>
      ),
    },
    { key: 'status', title: '状态', width: 110, render: (r) => <Badge tone={ticketTone(r.status)}>{labelOf(r.status, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'due', title: '处理截止', width: 160, render: (r) => r.dueTime || '—' },
    {
      key: 'actions',
      title: '处理',
      width: 150,
      pinned: 'right',
      render: (r) =>
        r.status !== 'RESOLVED' && r.status !== 'CLOSED' ? (
          <Button size="sm" onClick={() => setResolveTarget(r)}>
            解决并发布方案
          </Button>
        ) : (
          <Badge tone="success">已解决</Badge>
        ),
    },
  ];

  const slaColumns: CrmTableColumn<CrmSlaPolicyVO>[] = [
    { key: 'name', title: '服务时限策略', width: 200, render: (r) => <span className="font-medium">{r.policyName}</span> },
    { key: 'severity', title: '适用级别', width: 110, render: (r) => <Badge tone={r.severity === 'P1' ? 'danger' : r.severity === 'P2' ? 'warning' : 'neutral'}>{labelOf(r.severity, CRM_SEVERITY_LABELS)}</Badge> },
    { key: 'first', title: '首次响应时限', width: 130, render: (r) => r.firstResponseMinutes != null ? `${r.firstResponseMinutes} 分钟` : '—' },
    { key: 'res', title: '解决时限', width: 130, render: (r) => r.resolutionMinutes != null ? `${r.resolutionMinutes} 分钟` : '—' },
  ];

  const actItems = activitiesQuery.data?.items ?? [];
  const ticketItems = ticketsQuery.data?.items ?? [];
  const emailItems = emailsQuery.data?.items ?? [];
  const slaItems = slaQuery.data ?? [];

  const serviceKpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'acts',
        label: '客户跟进活动',
        value: activitiesQuery.data?.total ?? actItems.length,
        unit: '项',
        tone: 'info',
        hint: `已完成 ${actItems.filter((a) => a.status === 'COMPLETED').length} 项`,
        icon: <IconCalendarEvent className="size-4" stroke={1.75} />,
        onClick: () => setTab('activities'),
      },
      {
        id: 'tickets',
        label: '服务工单总量',
        value: ticketsQuery.data?.total ?? ticketItems.length,
        unit: '单',
        tone: 'warning',
        hint: '含客户门户直提工单',
        icon: <IconLifebuoy className="size-4" stroke={1.75} />,
        onClick: () => setTab('tickets'),
      },
      {
        id: 'emails',
        label: '归档商务邮件',
        value: emailItems.length,
        unit: '封',
        tone: 'success',
        hint: '支持多人抄送与打开追踪',
        icon: <IconMail className="size-4" stroke={1.75} />,
        onClick: () => setTab('emails'),
      },
      {
        id: 'sla',
        label: '时限保障策略',
        value: slaItems.length,
        unit: '条',
        tone: 'default',
        hint: '按 P1~P4 自动倒计时',
        icon: <IconShieldCheck className="size-4" stroke={1.75} />,
        onClick: () => setTab('sla'),
      },
    ],
    [activitiesQuery.data?.total, actItems, ticketsQuery.data?.total, ticketItems.length, emailItems.length, slaItems.length],
  );

  const actDecisions = React.useMemo<DecisionInboxItem[]>(
    () =>
      actItems
        .filter((a) => a.status !== 'COMPLETED')
        .slice(0, 4)
        .map((a, idx) => ({
          id: String(a.activityId),
          title: a.subject,
          badge: labelOf(a.activityType, CRM_ACTIVITY_TYPE_LABELS),
          detail: `${a.customerName || '未关联客户'} · 计划 ${a.startTime || '今日'} · 负责人 ${a.ownerName || '—'}`,
          primary: '标记已完成',
          secondary: '稍后处理',
          collapsed: idx > 0,
        })),
    [actItems],
  );

  const actSteps = React.useMemo(
    () =>
      actItems.slice(0, 5).map((a) => ({
        id: String(a.activityId),
        label: `${a.subject}${a.customerName ? `（${a.customerName}）` : ''}`,
        done: a.status === 'COMPLETED',
        disabled: a.status === 'COMPLETED',
        meta: labelOf(a.activityType, CRM_ACTIVITY_TYPE_LABELS),
      })),
    [actItems],
  );

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="互动活动、邮件与服务工单"
        subtitle="统一客户互动时间线、商务邮件归档与门户工单协同闭环"
        extraLeft={
          <SegmentedControl<'activities' | 'emails' | 'tickets' | 'sla'>
            size="sm"
            value={tab}
            onChange={setTab}
            options={[
              { value: 'activities', label: '客户活动', icon: <IconCalendarEvent className="size-3.5" />, count: activitiesQuery.data?.total ?? actItems.length },
              { value: 'emails', label: '商务邮件', icon: <IconMail className="size-3.5" /> },
              { value: 'tickets', label: '服务工单', icon: <IconLifebuoy className="size-3.5" /> },
              { value: 'sla', label: '时限策略', icon: <IconShieldCheck className="size-3.5" /> },
            ]}
          />
        }
        actions={
          <div className="flex items-center gap-2">
            {tab === 'activities' && actSteps.length > 0 ? (
              <Button size="default" variant="outline" onClick={() => setShowActAssist((v) => !v)}>
                <span>{showActAssist ? '收起快处面板' : '待办快处与进度'}</span>
              </Button>
            ) : null}
            <Button size="default" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['crm'] })}>
              <IconRefresh className="size-3.5" />
              <span>刷新</span>
            </Button>
            {tab === 'activities' && (
              <Button size="default" onClick={() => setActOpen(true)}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新建活动</span>
              </Button>
            )}
            {tab === 'emails' && (
              <Button size="default" onClick={() => setEmailOpen(true)}>
                <IconSend className="size-3.5" />
                <span>发送商务邮件</span>
              </Button>
            )}
            {tab === 'tickets' && (
              <Button size="default" onClick={openCreateTicket}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新建工单</span>
              </Button>
            )}
          </div>
        }
      />

      <div className="min-h-0 min-w-0 flex-1 space-y-3 overflow-y-auto p-4">
        <KpiBoard items={serviceKpis} />

        {tab === 'activities' ? (
          <>
            {showActAssist && actSteps.length > 0 ? (
              <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
                <ProgressTracker
                  className="lg:col-span-6"
                  title="客户跟进完成进度（点击勾选即刻完成）"
                  steps={actSteps}
                  onToggle={(step, nextDone) => {
                    if (!nextDone) return;
                    const hit = actItems.find((a) => String(a.activityId) === step.id);
                    if (hit && hit.status !== 'COMPLETED') completeActMutation.mutate(hit);
                  }}
                />
                <div className="lg:col-span-6">
                  <DecisionInbox
                    title="待办跟进快处箱"
                    emptyText="当前待办客户跟进已全部完成"
                    decisions={actDecisions}
                    onDecide={(item, answer) => {
                      if (answer !== 'primary') return;
                      const hit = actItems.find((a) => String(a.activityId) === item.id);
                      if (hit && hit.status !== 'COMPLETED') completeActMutation.mutate(hit);
                    }}
                  />
                </div>
              </div>
            ) : null}
            <CrmTable
              columns={activityColumns}
              data={actItems}
              rowKey={(r) => r.activityId}
              loading={activitiesQuery.isLoading}
              footer={
                <Pagination
                  pageNum={actPage}
                  pageSize={20}
                  total={activitiesQuery.data?.total ?? 0}
                  onPageChange={setActPage}
                  className="border-t-0 px-2.5 pt-2 pb-1"
                />
              }
            />
          </>
        ) : null}

        {tab === 'emails' ? (
          <CrmTable columns={emailColumns} data={emailItems} rowKey={(r) => r.emailId} loading={emailsQuery.isLoading} />
        ) : null}

        {tab === 'tickets' ? (
          <div className="space-y-3">
            <div className="flex items-center justify-end">
              <SegmentedControl<'board' | 'table'>
                size="sm"
                value={ticketViewMode}
                onChange={setTicketViewMode}
                options={[
                  { value: 'board', label: '工单任务板' },
                  { value: 'table', label: '台账列表' },
                ]}
              />
            </div>
            {ticketViewMode === 'board' ? (
              <TaskBoard
                path={['客户服务', '工单协同', '处理看板']}
                statuses={[
                  { id: 'PENDING_ASSIGNMENT', label: '待分派', dotColor: 'var(--aui-orange)' },
                  { id: 'IN_PROGRESS', label: '处理中', dotColor: 'var(--aui-blue)' },
                  { id: 'RESOLVED', label: '已解决', dotColor: 'var(--aui-success)' },
                  { id: 'CLOSED', label: '已关闭', dotColor: 'var(--aui-muted)' },
                ] satisfies TaskBoardStatus[]}
                labels={[
                  { id: 'P1', label: 'P1 紧急', color: 'var(--aui-danger)' },
                  { id: 'P2', label: 'P2 高优', color: 'var(--aui-orange)' },
                  { id: 'P3', label: 'P3 常规', color: 'var(--aui-blue)' },
                ] satisfies TaskBoardLabel[]}
                tasks={ticketItems.map<TaskBoardCard>((tk) => ({
                  id: String(tk.ticketId),
                  key: tk.ticketNo || `TK-${tk.ticketId}`,
                  title: tk.ticketTitle,
                  status: tk.status || 'PENDING_ASSIGNMENT',
                  priority: tk.severity === 'P1' ? 'URGENT' : tk.severity === 'P2' ? 'HIGH' : 'MEDIUM',
                  labels: tk.severity ? [tk.severity] : [],
                  assignee: tk.ownerName || undefined,
                  subText: tk.customerName || '门户客户',
                  metaText: tk.dueTime ? `SLA ${tk.dueTime.slice(5, 16)}` : '',
                  payload: tk,
                }))}
                primaryActionLabel="填写方案并解决"
                onMoveStatus={(card, nextStatus) => {
                  const tk = card.payload as CrmServiceTicketVO | undefined;
                  if (tk && (nextStatus === 'RESOLVED' || nextStatus === 'CLOSED')) {
                    setResolveTarget(tk);
                    setSolutionText('');
                  } else {
                    toast({ message: '请在工单详情中完成分派或结单操作', state: 'info' });
                  }
                }}
                onCardAction={(card, action) => {
                  const tk = card.payload as CrmServiceTicketVO | undefined;
                  if (!tk) return;
                  if (action === 'edit') {
                    openEditTicket(tk);
                    return;
                  }
                  if (tk.status !== 'RESOLVED' && tk.status !== 'CLOSED') {
                    setResolveTarget(tk);
                    setSolutionText('');
                  } else {
                    toast({ message: '该工单已解决或已关闭，如需调整请点击编辑', state: 'info' });
                  }
                }}
              />
            ) : (
              <CrmTable
                columns={ticketColumns}
                data={ticketItems}
                rowKey={(r) => r.ticketId}
                loading={ticketsQuery.isLoading}
                footer={
                  <Pagination
                    pageNum={ticketPage}
                    pageSize={20}
                    total={ticketsQuery.data?.total ?? 0}
                    onPageChange={setTicketPage}
                    className="border-t-0 px-2.5 pt-2 pb-1"
                  />
                }
              />
            )}
          </div>
        ) : null}

        {tab === 'sla' ? (
          <div className="space-y-3">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
              {slaItems.map((s) => (
                <div
                  key={s.policyId}
                  className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]"
                >
                  <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-[13.5px] font-medium text-foreground">{s.policyName}</span>
                      <Badge tone={s.severity === 'P1' ? 'danger' : s.severity === 'P2' ? 'warning' : 'neutral'}>
                        {labelOf(s.severity, CRM_SEVERITY_LABELS)}
                      </Badge>
                    </div>
                    <div className="mt-3 grid grid-cols-2 gap-2 text-xs">
                      <div className="rounded-[8px] bg-[#F5F5F5] p-2 dark:bg-[#222226]">
                        <div className="text-[10.5px] text-muted-foreground">首次响应</div>
                        <div className="mt-0.5 text-sm font-semibold text-foreground tabular-nums">
                          {s.firstResponseMinutes != null ? `${s.firstResponseMinutes} 分钟` : '—'}
                        </div>
                      </div>
                      <div className="rounded-[8px] bg-[#F5F5F5] p-2 dark:bg-[#222226]">
                        <div className="text-[10.5px] text-muted-foreground">解决时限</div>
                        <div className="mt-0.5 text-sm font-semibold text-foreground tabular-nums">
                          {s.resolutionMinutes != null ? `${s.resolutionMinutes} 分钟` : '—'}
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
            <CrmTable columns={slaColumns} data={slaItems} rowKey={(r) => r.policyId} loading={slaQuery.isLoading} />
          </div>
        ) : null}
      </div>

      {/* 新建活动 */}
      <Dialog open={actOpen} onOpenChange={setActOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建客户活动</DialogTitle></DialogHeader>
          <div className="space-y-3">
            <Input placeholder="活动主题 *" value={actForm.subject} onChange={(e) => setActForm((p) => ({ ...p, subject: e.target.value }))} />
            <Select value={actForm.activityType} onValueChange={(v) => { if (v) setActForm((p) => ({ ...p, activityType: v })); }}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="CALL">电话沟通</SelectItem>
                <SelectItem value="MEETING">客户拜访/会议</SelectItem>
                <SelectItem value="DEMO">方案演示</SelectItem>
                <SelectItem value="TASK">内部跟进任务</SelectItem>
              </SelectContent>
            </Select>
            <BusinessEntityPicker
              entityType="customer"
              placeholder="选择关联客户（可选）"
              value={actForm.customerId ? Number(actForm.customerId) : undefined}
              onChange={(id) => setActForm((p) => ({ ...p, customerId: id ? String(id) : '' }))}
            />
            <Textarea rows={3} placeholder="活动说明" value={actForm.description} onChange={(e) => setActForm((p) => ({ ...p, description: e.target.value }))} />
            <div className="flex justify-end">
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={locatingAct}
                onClick={() => void handleAppendActivityLocation()}
              >
                {locatingAct ? '正在定位…' : '填入当前外勤定位'}
              </Button>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setActOpen(false)}>取消</Button>
            <Button
              disabled={!actForm.subject.trim()}
              onClick={() =>
                createActMutation.mutate({
                  subject: actForm.subject.trim(),
                  activityType: actForm.activityType,
                  customerId: actForm.customerId ? Number(actForm.customerId) : undefined,
                  description: actForm.description || undefined,
                })
              }
            >
              创建活动
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发送商务邮件 */}
      <Dialog open={emailOpen} onOpenChange={setEmailOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>发送商务邮件</DialogTitle>
            <DialogDescription>支持多收件人、抄送（CC）及自由正文，发送后自动归档至客户互动时间线。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="收件人邮箱（多个用逗号分隔）*" value={emailForm.to} onChange={(e) => setEmailForm((p) => ({ ...p, to: e.target.value }))} />
            <Input placeholder="抄送邮箱 CC（可选，多个用逗号分隔）" value={emailForm.cc} onChange={(e) => setEmailForm((p) => ({ ...p, cc: e.target.value }))} />
            <Input placeholder="邮件主题 *" value={emailForm.subject} onChange={(e) => setEmailForm((p) => ({ ...p, subject: e.target.value }))} />
            <Textarea rows={5} placeholder="邮件正文 *" value={emailForm.bodyHtml} onChange={(e) => setEmailForm((p) => ({ ...p, bodyHtml: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setEmailOpen(false)}>取消</Button>
            <Button disabled={!emailForm.to.trim() || !emailForm.subject.trim() || sendEmailMutation.isPending} onClick={() => sendEmailMutation.mutate()}>
              立即发送
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑工单 */}
      <Dialog
        open={ticketOpen}
        onOpenChange={(open) => {
          setTicketOpen(open);
          if (!open) setEditingTicket(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingTicket ? `编辑服务工单 · ${editingTicket.ticketNo || `#${editingTicket.ticketId}`}` : '新建服务工单'}</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="工单标题 *" value={ticketForm.ticketTitle} onChange={(e) => setTicketForm((p) => ({ ...p, ticketTitle: e.target.value }))} />
            <BusinessEntityPicker
              entityType="customer"
              placeholder="选择关联客户 *"
              value={ticketForm.customerId ? Number(ticketForm.customerId) : undefined}
              onChange={(id) => setTicketForm((p) => ({ ...p, customerId: id ? String(id) : '' }))}
            />
            <Select value={ticketForm.severity} onValueChange={(v) => { if (v) setTicketForm((p) => ({ ...p, severity: v })); }}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="P1">P1 · 紧急阻断</SelectItem>
                <SelectItem value="P2">P2 · 高优先级</SelectItem>
                <SelectItem value="P3">P3 · 常规支持</SelectItem>
                <SelectItem value="P4">P4 · 低优先级</SelectItem>
              </SelectContent>
            </Select>
            <Textarea rows={3} placeholder="问题描述" value={ticketForm.description} onChange={(e) => setTicketForm((p) => ({ ...p, description: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTicketOpen(false)}>取消</Button>
            <Button
              disabled={!ticketForm.ticketTitle.trim() || !ticketForm.customerId || createTicketMutation.isPending}
              onClick={async () => {
                if (editingTicket) {
                  try {
                    await updateCrmServiceTicket({
                      ticketId: editingTicket.ticketId,
                      ticketTitle: ticketForm.ticketTitle.trim(),
                      customerId: Number(ticketForm.customerId),
                      severity: ticketForm.severity,
                      description: ticketForm.description || undefined,
                      version: editingTicket.version,
                    });
                    toast({ message: '服务工单已更新', state: 'success' });
                    setTicketOpen(false);
                    setEditingTicket(null);
                    void queryClient.invalidateQueries({ queryKey: ['crm', 'tickets'] });
                  } catch (err) {
                    toast({ message: err instanceof Error ? err.message : '更新工单失败', state: 'error' });
                  }
                  return;
                }
                createTicketMutation.mutate({
                  ticketTitle: ticketForm.ticketTitle.trim(),
                  customerId: Number(ticketForm.customerId),
                  severity: ticketForm.severity,
                  description: ticketForm.description || undefined,
                });
              }}
            >
              {editingTicket ? '保存修改' : '提交工单'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 解决工单并可选同步客户门户 */}
      <Dialog open={Boolean(resolveTarget)} onOpenChange={(open) => !open && setResolveTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>解决服务工单</DialogTitle>
            <DialogDescription>填写最终解决方案，可同步向客户门户发布该解决方案。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <Textarea rows={4} placeholder="请输入详细解决方案 *" value={solutionText} onChange={(e) => setSolutionText(e.target.value)} />
            <div className="flex items-center justify-between rounded-[8px] border border-border p-2.5">
              <span className="text-xs font-medium text-foreground">同步发布解决方案至客户门户</span>
              <Switch checked={publishToPortal} onCheckedChange={setPublishToPortal} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setResolveTarget(null)}>取消</Button>
            <Button disabled={!solutionText.trim() || resolveTicketMutation.isPending} onClick={() => resolveTicketMutation.mutate()}>
              确认解决
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

export default CrmActivityTicketPage;
