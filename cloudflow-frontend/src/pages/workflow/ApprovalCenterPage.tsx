import * as React from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconCheck,
  IconChevronRight,
  IconClock,
  IconGitBranch,
  IconInbox,
  IconLayoutGrid,
  IconList,
  IconMail,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconStack2,
  IconTrash,
  IconUserCog,
} from '@tabler/icons-react';
import {
  approveApprovalTask,
  getApprovalTasks,
  getTodoTaskMeta,
  markApprovalCopyRead,
  rejectApprovalTask,
  type ApprovalListItem,
  type ApprovalTabKey,
} from '@/services/workflow/approvals';
import { deleteLaunchDraft } from '@/services/workflow/launch';
import {
  createAgentSetting,
  deleteAgentSetting,
  listMyAgentSettings,
  type AgentSettingPayload,
} from '@/services/workflow/agents';
import { getUsers } from '@/services/api/workflow/users';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { ApprovalGates, type ApprovalGateDecision, type ApprovalGateItem } from '@/components/ui/approval-gates';
import { HandoffSwimlanes, type SwimlaneLane, type SwimlaneTask } from '@/components/ui/handoff-swimlanes';
import { Skeleton } from '@/components/ui/skeleton';
import { FilterChips, type FilterChipOption } from '@/components/ui/filter-chips';
import { Pagination } from '@/components/ui/pagination';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { toast } from '@/components/ui/toast';
import { ApprovalDrawer } from './_components/ApprovalDrawer';
import { WorkflowLaunchDrawer } from './_components/WorkflowLaunchDrawer';

function priorityMeta(priority?: string): { label: string; tone: BadgeTone } {
  const p = (priority || 'NORMAL').toUpperCase();
  if (p === 'URGENT') return { label: '紧急', tone: 'danger' };
  if (p === 'HIGH') return { label: '高优', tone: 'warning' };
  if (p === 'LOW') return { label: '低', tone: 'neutral' };
  return { label: '普通', tone: 'info' };
}

function statusMeta(status?: string): { label: string; tone: BadgeTone } {
  const s = (status || '').toUpperCase();
  switch (s) {
    case 'TODO':
    case 'RUNNING':
    case 'APPROVING':
      return { label: '审批中', tone: 'info' };
    case 'APPROVED':
    case 'COMPLETED':
    case 'APPROVE':
    case 'PASS':
      return { label: '已通过', tone: 'success' };
    case 'REJECTED':
    case 'REJECT':
      return { label: '已驳回', tone: 'danger' };
    case 'CANCELLED':
    case 'TERMINATED':
    case 'WITHDRAWN':
      return { label: '已撤回/终止', tone: 'neutral' };
    case 'UNREAD':
      return { label: '未读', tone: 'warning' };
    case 'READ':
      return { label: '已读', tone: 'neutral' };
    case 'DRAFT':
      return { label: '草稿', tone: 'warning' };
    default:
      return { label: status || '-', tone: 'neutral' };
  }
}

function agentEffectiveStatusMeta(status?: string): { label: string; tone: BadgeTone } {
  const s = (status || '').toUpperCase();
  switch (s) {
    case 'ACTIVE':
    case 'EFFECTIVE':
    case 'ENABLED':
      return { label: '生效中', tone: 'success' };
    case 'PENDING':
    case 'UPCOMING':
    case 'NOT_STARTED':
    case 'SCHEDULED':
      return { label: '待生效', tone: 'warning' };
    case 'EXPIRED':
    case 'ENDED':
      return { label: '已过期', tone: 'neutral' };
    case 'DISABLED':
    case 'INACTIVE':
    case 'REVOKED':
    case 'CANCELLED':
      return { label: '已停用', tone: 'neutral' };
    default:
      return { label: status || '-', tone: 'neutral' };
  }
}

function normalizeTab(raw?: string | null): ApprovalTabKey {
  const up = (raw || '').toUpperCase();
  if (up === 'DONE' || up === 'INITIATED' || up === 'CC' || up === 'DRAFTS') return up;
  return 'TODO';
}

export function ApprovalCenterPage({
  defaultOpenAgents = false,
  defaultTab,
}: {
  defaultOpenAgents?: boolean;
  defaultTab?: ApprovalTabKey;
}) {
  const navigate = useNavigate();
  const params = useParams<{ taskId?: string; instanceId?: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();

  const [tab, setTab] = React.useState<ApprovalTabKey>(() =>
    searchParams.get('tab') ? normalizeTab(searchParams.get('tab')) : (defaultTab ?? 'TODO'),
  );
  const [viewMode, setViewMode] = React.useState<'TABLE' | 'GATES' | 'SWIMLANE' | 'CARDS'>('TABLE');
  const [busyGateId, setBusyGateId] = React.useState<string | null>(null);
  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [priority, setPriority] = React.useState<string>('ALL');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  const [activeApproval, setActiveApproval] = React.useState<{
    instanceId: string;
    taskId?: string | null;
    readOnly?: boolean;
  } | null>(() => {
    const inst = params.instanceId || searchParams.get('instanceId');
    return inst ? { instanceId: inst, taskId: params.taskId || searchParams.get('taskId') } : null;
  });

  const [activeDraft, setActiveDraft] = React.useState<{
    definitionId: string;
    draftId: string;
  } | null>(null);

  const [agentModalOpen, setAgentModalOpen] = React.useState(defaultOpenAgents);
  const [agentForm, setAgentForm] = React.useState<{
    agentUserId: string;
    agentMode: 'AGENT' | 'AGENT_ASSIST';
    startTime: string;
    endTime: string;
    reason: string;
  }>({
    agentUserId: '',
    agentMode: 'AGENT',
    startTime: '',
    endTime: '',
    reason: '',
  });

  // 支持 /workflow/task/:taskId 深链自动解析 instanceId 并打开办理抽屉
  React.useEffect(() => {
    if (!params.taskId || params.instanceId) return;
    let cancelled = false;
    void getTodoTaskMeta(params.taskId)
      .then((meta) => {
        if (!cancelled && meta?.instanceId) {
          setActiveApproval({ instanceId: meta.instanceId, taskId: meta.taskId });
        }
      })
      .catch(() => {
        toast({ message: '未找到对应审批任务或已处理', state: 'warning' });
      });
    return () => {
      cancelled = true;
    };
  }, [params.taskId, params.instanceId]);

  React.useEffect(() => {
    const tabParam = searchParams.get('tab');
    if (tabParam) {
      setTab(normalizeTab(tabParam));
    }
  }, [searchParams]);

  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setKeyword(keywordInput.trim());
      setPageNum(1);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [keywordInput]);

  const listQuery = useQuery({
    queryKey: ['stage0', 'approval-tasks', tab, keyword, priority, pageNum, pageSize],
    queryFn: () =>
      getApprovalTasks({
        tab,
        keyword: keyword || undefined,
        priority: priority === 'ALL' ? undefined : priority,
        pageNum,
        pageSize,
      }),
    placeholderData: (prev) => prev,
  });

  const agentQuery = useQuery({
    queryKey: ['workflow', 'my-agents'],
    queryFn: () => listMyAgentSettings({ pageNum: 1, pageSize: 50 }),
    enabled: agentModalOpen,
  });

  const agentUsersQuery = useQuery({
    queryKey: ['workflow', 'agent-user-options'],
    queryFn: getUsers,
    enabled: agentModalOpen,
    staleTime: 5 * 60 * 1000,
  });

  const createAgentMutation = useMutation({
    mutationFn: () => {
      const uid = Number(agentForm.agentUserId.trim());
      if (!Number.isFinite(uid) || uid <= 0) throw new Error('请选择代理同事或输入有效用户 ID');
      if (!agentForm.startTime || !agentForm.endTime) throw new Error('请填写代理生效起止时间');
      const fmt = (raw: string) =>
        raw.includes('T') ? `${raw.replace('T', ' ')}${raw.length === 16 ? ':00' : ''}` : raw;
      const payload: AgentSettingPayload = {
        agentUserId: uid,
        agentMode: agentForm.agentMode,
        definitionIds: [],
        startTime: fmt(agentForm.startTime),
        endTime: fmt(agentForm.endTime),
        reason: agentForm.reason.trim() || undefined,
      };
      return createAgentSetting(payload);
    },
    onSuccess: () => {
      toast({ message: '代理规则已创建', state: 'success' });
      setAgentForm({ agentUserId: '', agentMode: 'AGENT', startTime: '', endTime: '', reason: '' });
      void agentQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '创建代理规则失败', state: 'error' }),
  });

  const deleteAgentMutation = useMutation({
    mutationFn: ({ settingId, version }: { settingId: string; version: number }) =>
      deleteAgentSetting(settingId, version),
    onSuccess: () => {
      toast({ message: '代理规则已删除', state: 'success' });
      void agentQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除失败', state: 'error' }),
  });

  const deleteDraftMutation = useMutation({
    mutationFn: ({ draftId, version }: { draftId: string; version?: number }) =>
      deleteLaunchDraft(draftId, version),
    onSuccess: () => {
      toast({ message: '草稿已删除', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除草稿失败', state: 'error' }),
  });

  const quickDecideMutation = useMutation({
    mutationFn: async ({
      taskId,
      decision,
      comment,
    }: {
      taskId: string;
      decision: ApprovalGateDecision;
      comment?: string;
    }) => {
      if (decision === 'rejected') {
        await rejectApprovalTask(taskId, { comment: comment || '审批叠卡快捷驳回' });
      } else {
        await approveApprovalTask(taskId, { comment: comment || '审批叠卡快捷同意' });
      }
    },
    onMutate: ({ taskId }) => setBusyGateId(taskId),
    onSuccess: (_data, vars) => {
      toast({
        message: vars.decision === 'rejected' ? '已驳回该审批单' : '已同意该审批单',
        state: 'success',
      });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
    },
    onError: (err) => {
      toast({ message: err instanceof Error ? err.message : '审批操作失败，请进入单据详情办理', state: 'error' });
    },
    onSettled: () => setBusyGateId(null),
  });

  const gateItems = React.useMemo<ApprovalGateItem[]>(() => {
    const rows = listQuery.data?.items ?? [];
    return rows
      .filter((r) => Boolean(r.taskId || r.instanceId))
      .map((row) => {
        const id = row.taskId || row.instanceId || `${row.title}-${row.createTime}`;
        const rawStatus = (tab === 'DONE' ? row.instanceStatus || row.status : row.status || '').toUpperCase();
        const gateStatus: ApprovalGateItem['status'] =
          tab === 'TODO'
            ? 'open'
            : rawStatus === 'REJECTED' || rawStatus === 'REJECT'
              ? 'rejected'
              : 'approved';
        const pm = priorityMeta(row.priority);
        return {
          id,
          agent: row.startUserName || '发起人',
          kind: row.category?.includes('CONTRACT') ? 'file' : 'agent',
          action: row.title,
          reason: `${row.processName || row.processDefKey || '标准流程'} · 当前节点「${row.nodeName || '审批节点'}」· 优先级 ${pm.label}`,
          input: `流程编号：${row.processNo || row.instanceId || '-'}\n发起人：${row.startUserName || '-'}\n到达时间：${row.createTime?.slice(0, 16) || '-'}${row.dueTime ? `\n截止时限：${row.dueTime.slice(0, 16)}` : ''}`,
          context: [
            `申请人 ${row.startUserName || '-'} 发起「${row.processName || row.title}」`,
            `流程流转至「${row.nodeName || '待审节点'}」等待您审核`,
            row.isTimeout === 1 ? '当前节点已超过预设 SLA 时限，建议优先处理' : '流程正常流转中，审批通过后将自动推向下一节点',
          ],
          files: [row.processNo || row.instanceId || '审批单', row.nodeName || '审核节点'].filter(Boolean),
          holds: tab === 'TODO' ? ['后续审批与归档通知'] : undefined,
          status: gateStatus,
          at: row.createTime?.slice(5, 16),
          payload: row,
        };
      });
  }, [listQuery.data?.items, tab]);

  const swimlaneData = React.useMemo<{ lanes: SwimlaneLane[]; tasks: SwimlaneTask[] }>(() => {
    const rows = (listQuery.data?.items ?? []).slice(0, 4);
    const lanes: SwimlaneLane[] = [
      { id: 'lane-starter', name: '业务发起人', role: '提交申请', kind: 'person' },
      { id: 'lane-approver', name: '当前审批关口', role: '审核与会签', kind: 'agent' },
      { id: 'lane-system', name: '流程协同引擎', role: '自动归档与回调', kind: 'tool' },
    ];
    const tasks: SwimlaneTask[] = [];
    rows.forEach((row, idx) => {
      const baseId = row.taskId || row.instanceId || `r${idx}`;
      const startId = `st-${baseId}`;
      const gateId = `gt-${baseId}`;
      const endId = `ed-${baseId}`;
      const prevEnd = idx > 0 ? `ed-${rows[idx - 1].taskId || rows[idx - 1].instanceId || `r${idx - 1}`}` : undefined;
      const isTodo = tab === 'TODO';
      const rawSt = (row.status || row.instanceStatus || '').toUpperCase();
      const gateSt: SwimlaneTask['status'] = isTodo
        ? 'waiting'
        : rawSt === 'REJECTED' || rawSt === 'REJECT'
          ? 'failed'
          : 'done';

      tasks.push(
        {
          id: startId,
          lane: 'lane-starter',
          title: `${row.startUserName || '同事'} · ${row.title}`,
          kind: 'task',
          status: 'done',
          after: prevEnd ? [prevEnd] : [],
          detail: `流程：${row.processName || '-'} · 单号：${row.processNo || row.instanceId || '-'}`,
          duration: row.createTime?.slice(5, 16),
          payload: row,
        },
        {
          id: gateId,
          lane: 'lane-approver',
          title: row.nodeName || '待我审批',
          kind: 'gate',
          status: gateSt,
          after: [startId],
          detail: `${row.title}（${row.isTimeout === 1 ? '已超时' : '待批复'}）`,
          payload: row,
        },
        {
          id: endId,
          lane: 'lane-system',
          title: gateSt === 'done' ? '已归档通知' : '待放行归档',
          kind: 'task',
          status: gateSt === 'done' ? 'done' : 'queued',
          after: [gateId],
          detail: '审批通过后自动触发业务状态回写与抄送通知',
          payload: row,
        },
      );
    });
    return { lanes, tasks };
  }, [listQuery.data?.items, tab]);

  const handleOpenRow = (row: ApprovalListItem) => {
    if (tab === 'DRAFTS') {
      if (row.definitionId && row.draftId) {
        setActiveDraft({ definitionId: row.definitionId, draftId: row.draftId });
      }
      return;
    }
    if (tab === 'CC' && row.copyId && row.isRead === 0) {
      void markApprovalCopyRead(row.copyId).then(() => {
        void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
      });
    }
    if (row.instanceId) {
      setActiveApproval({
        instanceId: row.instanceId,
        taskId: row.taskId,
        readOnly: tab === 'DONE' || tab === 'CC',
      });
    }
  };

  const closeApprovalDrawer = () => {
    setActiveApproval(null);
    if (searchParams.has('instanceId') || searchParams.has('taskId')) {
      const next = new URLSearchParams(searchParams);
      next.delete('instanceId');
      next.delete('taskId');
      setSearchParams(next, { replace: true });
    }
  };

  const counts = listQuery.data?.counts;
  const approvalKpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'todo',
        label: '待我审批',
        value: counts?.todoCount ?? 0,
        unit: '件',
        tone: 'info',
        hint: '点击切换待办视图',
        icon: <IconClock className="size-4" stroke={1.75} />,
        onClick: () => {
          setTab('TODO');
          setPageNum(1);
        },
      },
      {
        id: 'overdue',
        label: '超期预警任务',
        value: counts?.overdueTodoCount ?? 0,
        unit: '件',
        tone: (counts?.overdueTodoCount ?? 0) > 0 ? 'danger' : 'success',
        hint: (counts?.overdueTodoCount ?? 0) > 0 ? '建议优先处理超期单据' : '暂无超期积压',
        icon: <IconAlertTriangle className="size-4" stroke={1.75} />,
        onClick: () => {
          setTab('TODO');
          setPageNum(1);
        },
      },
      {
        id: 'done',
        label: '我已审批',
        value: counts?.doneCount ?? 0,
        unit: '件',
        tone: 'success',
        hint: `我发起的 ${counts?.initiatedCount ?? 0} 件`,
        icon: <IconCheck className="size-4" stroke={1.75} />,
        onClick: () => {
          setTab('DONE');
          setPageNum(1);
        },
      },
      {
        id: 'cc',
        label: '未读抄送',
        value: counts?.unreadCcCount ?? counts?.ccCount ?? 0,
        unit: '条',
        tone: (counts?.unreadCcCount ?? 0) > 0 ? 'warning' : 'default',
        hint: `草稿箱共 ${counts?.draftCount ?? 0} 份`,
        icon: <IconMail className="size-4" stroke={1.75} />,
        onClick: () => {
          setTab('CC');
          setPageNum(1);
        },
      },
    ],
    [counts],
  );

  const priorityChips: FilterChipOption<string>[] = [
    { value: 'ALL', label: '全部优先级' },
    { value: 'URGENT', label: '紧急', tone: 'danger' },
    { value: 'HIGH', label: '高优', tone: 'warning' },
    { value: 'NORMAL', label: '普通' },
  ];

  const columns = React.useMemo<CrmTableColumn<ApprovalListItem>[]>(
    () => [
      {
        key: 'title',
        title: tab === 'DRAFTS' ? '草稿标题' : '审批单标题 / 编号',
        width: 280,
        minWidth: 200,
        pinned: 'left',
        render: (row) => (
          <div className="min-w-0">
            <div className="flex items-center gap-1.5">
              {tab === 'CC' && row.isRead === 0 ? (
                <span className="size-1.5 shrink-0 rounded-full bg-primary" />
              ) : null}
              <span className="truncate font-medium text-foreground group-hover:text-primary">
                {row.title}
              </span>
              {row.isTimeout === 1 ? <Badge tone="danger">超时</Badge> : null}
            </div>
            <div className="truncate text-[11px] text-slate-400">
              {row.processNo || row.instanceId || row.draftId || '-'}
            </div>
          </div>
        ),
      },
      {
        key: 'processName',
        title: '流程类型',
        width: 150,
        render: (row) => (
          <span className="truncate text-slate-700">{row.processName || row.processDefKey || '-'}</span>
        ),
      },
      {
        key: 'nodeName',
        title: tab === 'DRAFTS' ? '版本锁' : tab === 'DONE' ? '处理节点' : '当前节点',
        width: 135,
        render: (row) =>
          tab === 'DRAFTS' ? (
            <Badge tone="neutral">v{row.lockVersion ?? 1}</Badge>
          ) : (
            <Badge tone="neutral">{row.nodeName || '-'}</Badge>
          ),
      },
      {
        key: 'startUserName',
        title: '发起人',
        width: 105,
        render: (row) => <span className="text-slate-700">{row.startUserName || '-'}</span>,
      },
      {
        key: 'priority',
        title: '优先级',
        width: 85,
        render: (row) => {
          const pm = priorityMeta(row.priority);
          return <Badge tone={pm.tone}>{pm.label}</Badge>;
        },
      },
      {
        key: 'status',
        title: '状态',
        width: 100,
        render: (row) => {
          const sm = statusMeta(tab === 'DRAFTS' ? 'DRAFT' : tab === 'DONE' ? row.instanceStatus : row.status);
          return (
            <Badge tone={sm.tone} dot>
              {sm.label}
            </Badge>
          );
        },
      },
      {
        key: 'createTime',
        title: tab === 'TODO' ? '到达 / 截止时间' : '更新时间',
        width: 155,
        render: (row) => (
          <div className="text-xs text-muted-foreground tabular-nums">
            <div>{row.createTime ? row.createTime.slice(0, 16) : '-'}</div>
            {tab === 'TODO' && row.dueTime ? (
              <div className="text-[11px] text-[var(--warning)]">截止 {row.dueTime.slice(5, 16)}</div>
            ) : null}
          </div>
        ),
      },
      {
        key: 'action',
        title: '操作',
        width: 120,
        pinned: 'right',
        resizable: false,
        align: 'right',
        render: (row) => (
          <div className="flex items-center justify-end gap-1">
            {tab === 'DRAFTS' && row.draftId ? (
              <Button
                variant="ghost"
                size="icon-xs"
                onClick={(e) => {
                  e.stopPropagation();
                  deleteDraftMutation.mutate({
                    draftId: row.draftId!,
                    version: row.lockVersion ?? undefined,
                  });
                }}
              >
                <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
              </Button>
            ) : null}
            <Button
              variant={tab === 'TODO' || tab === 'DRAFTS' ? 'default' : 'ghost'}
              size="xs"
              onClick={(event) => {
                event.stopPropagation();
                handleOpenRow(row);
              }}
            >
              <span>{tab === 'TODO' ? '去办理' : tab === 'DRAFTS' ? '继续填写' : '查看'}</span>
              {tab !== 'TODO' && tab !== 'DRAFTS' ? (
                <IconChevronRight className="size-3" stroke={1.75} />
              ) : null}
            </Button>
          </div>
        ),
      },
    ],
    [tab],
  );

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="流程审批中心"
        extraLeft={
          <SegmentedControl
            size="sm"
            value={tab}
            onChange={(next) => {
              setTab(next);
              setPageNum(1);
            }}
            options={[
              { value: 'TODO', label: '待我审批', count: counts?.todoCount ?? 0 },
              { value: 'DONE', label: '我已审批', count: counts?.doneCount ?? 0 },
              { value: 'INITIATED', label: '我发起的', count: counts?.initiatedCount ?? 0 },
              { value: 'CC', label: '抄送我的', count: counts?.unreadCcCount ?? counts?.ccCount ?? 0 },
              { value: 'DRAFTS', label: '草稿箱', count: counts?.draftCount ?? 0 },
            ]}
          />
        }
        actions={
          <>
            <Button variant="outline" size="default" onClick={() => setAgentModalOpen(true)}>
              <IconUserCog className="size-3.5" stroke={1.75} />
              <span>代理人设置</span>
            </Button>
            <Button
              variant="outline"
              size="default"
              disabled={listQuery.isFetching}
              onClick={() => void listQuery.refetch()}
            >
              <IconRefresh
                className={listQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'}
                stroke={1.75}
              />
              <span>刷新</span>
            </Button>
            <Button size="default" onClick={() => navigate('/workflow/launch')}>
              <IconPlus className="size-3.5" stroke={2} />
              <span>发起申请</span>
            </Button>
          </>
        }
        filterBar={
          <>
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60 shrink-0">
                <IconSearch
                  className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400"
                  stroke={1.75}
                />
                <Input
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  placeholder="搜索单据标题、编号、发起人…"
                  className="pl-8"
                />
              </div>
              {tab === 'TODO' ? (
                <FilterChips
                  options={priorityChips}
                  value={priority}
                  onChange={(next) => {
                    setPriority(next);
                    setPageNum(1);
                  }}
                />
              ) : null}
            </div>
            <div className="flex shrink-0 items-center gap-2">
              {(counts?.overdueTodoCount ?? 0) > 0 && tab === 'TODO' ? (
                <Badge tone="danger" dot live>
                  {counts?.overdueTodoCount} 条任务已超时，请优先处理
                </Badge>
              ) : null}
              <SegmentedControl<'TABLE' | 'GATES' | 'SWIMLANE' | 'CARDS'>
                size="sm"
                value={viewMode}
                onChange={setViewMode}
                options={[
                  { value: 'TABLE', label: '列表', icon: <IconList className="size-3.5" stroke={1.8} /> },
                  { value: 'GATES', label: '叠卡快批', icon: <IconStack2 className="size-3.5" stroke={1.8} /> },
                  { value: 'SWIMLANE', label: '泳道流转', icon: <IconGitBranch className="size-3.5" stroke={1.8} /> },
                  { value: 'CARDS', label: '卡片', icon: <IconLayoutGrid className="size-3.5" stroke={1.8} /> },
                ]}
              />
            </div>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto p-5">
        <KpiBoard items={approvalKpis} />

        {viewMode === 'GATES' ? (
          <div className="rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
            <div className="rounded-[14px] border border-[#E5E5E5] bg-card px-4 py-5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
              <ApprovalGates
                title="审批门禁叠卡快批"
                task={tab === 'TODO' ? '逐单快速审核，批完自动浮升下一单（支持 ← / → 切换）' : '当前视图历史审批记录'}
                gates={gateItems}
                live={tab === 'TODO'}
                busyId={busyGateId}
                onDecide={(id, decision, comment) => {
                  const hit = (listQuery.data?.items ?? []).find((r) => (r.taskId || r.instanceId) === id);
                  if (hit?.taskId) {
                    quickDecideMutation.mutate({ taskId: hit.taskId, decision, comment });
                  } else if (hit) {
                    handleOpenRow(hit);
                  }
                }}
                onOpenDetail={(item) => {
                  const row = item.payload as ApprovalListItem | undefined;
                  if (row) handleOpenRow(row);
                }}
              />
            </div>
          </div>
        ) : viewMode === 'SWIMLANE' ? (
          <div className="rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
            <HandoffSwimlanes
              title="跨人跨节点审批泳道流转图（点击菱形节点可就地审批）"
              lanes={swimlaneData.lanes}
              tasks={swimlaneData.tasks}
              onApprove={(t) => {
                const row = t.payload as ApprovalListItem | undefined;
                if (row?.taskId) {
                  quickDecideMutation.mutate({ taskId: row.taskId, decision: 'approved' });
                } else if (row) {
                  handleOpenRow(row);
                }
              }}
              onReject={(t) => {
                const row = t.payload as ApprovalListItem | undefined;
                if (row?.taskId) {
                  quickDecideMutation.mutate({ taskId: row.taskId, decision: 'rejected' });
                } else if (row) {
                  handleOpenRow(row);
                }
              }}
            />
          </div>
        ) : viewMode === 'CARDS' ? (
          <div className="flex min-h-0 flex-1 flex-col gap-3">
            {listQuery.isLoading ? (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {Array.from({ length: 6 }).map((_, idx) => (
                  <Skeleton key={idx} className="h-[152px] rounded-[16px]" />
                ))}
              </div>
            ) : (listQuery.data?.items ?? []).length === 0 ? (
              <div className="rounded-[16px] border border-border bg-card py-10">
                <Empty>
                  <EmptyIcon>
                    <IconInbox className="size-5" stroke={1.75} />
                  </EmptyIcon>
                  <EmptyTitle>当前视图暂无记录</EmptyTitle>
                  <EmptyDescription>可切换上方分段标签查看待办、已办、我发起的、抄送或草稿箱。</EmptyDescription>
                </Empty>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {(listQuery.data?.items ?? []).map((row) => {
                  const pm = priorityMeta(row.priority);
                  const sm = statusMeta(tab === 'DRAFTS' ? 'DRAFT' : tab === 'DONE' ? row.instanceStatus : row.status);
                  return (
                    <div
                      key={row.taskId || row.draftId || `${row.instanceId || 'row'}-${row.copyId || row.createTime || ''}`}
                      onClick={() => handleOpenRow(row)}
                      className="group cursor-pointer rounded-[18px] bg-[#F0F0F0] p-1 transition-colors hover:bg-[#E8E8E8] dark:bg-[#161618]"
                    >
                      <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                        <div className="flex items-start justify-between gap-2">
                          <div className="min-w-0">
                            <div className="truncate text-[13.5px] font-medium text-foreground">
                              {row.title}
                            </div>
                            <div className="mt-0.5 truncate text-[11.5px] text-muted-foreground">
                              {row.processName || row.processDefKey || '通用流程'} · {row.processNo || row.instanceId || '-'}
                            </div>
                          </div>
                          <Badge tone={pm.tone}>{pm.label}</Badge>
                        </div>

                        <div className="mt-3 flex flex-wrap items-center gap-1.5 text-xs">
                          <Badge tone={sm.tone} dot>{sm.label}</Badge>
                          {row.nodeName ? <Badge tone="neutral">{row.nodeName}</Badge> : null}
                          {row.isTimeout === 1 ? <Badge tone="danger">已超时</Badge> : null}
                        </div>

                        <div className="mt-3 flex items-center justify-between border-t border-border pt-2.5 text-xs text-muted-foreground">
                          <span className="truncate">
                            发起人：{row.startUserName || '-'} · {row.createTime?.slice(5, 16) || '-'}
                          </span>
                          <Button
                            variant={tab === 'TODO' || tab === 'DRAFTS' ? 'default' : 'ghost'}
                            size="xs"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleOpenRow(row);
                            }}
                          >
                            {tab === 'TODO' ? '去办理' : tab === 'DRAFTS' ? '继续填写' : '查看'}
                          </Button>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
            <div className="rounded-[14px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
              <Pagination
                pageNum={listQuery.data?.pageNum ?? pageNum}
                pageSize={listQuery.data?.pageSize ?? pageSize}
                total={listQuery.data?.total ?? 0}
                onPageChange={setPageNum}
                onPageSizeChange={(nextSize) => {
                  setPageSize(nextSize);
                  setPageNum(1);
                }}
                className="border-t-0"
              />
            </div>
          </div>
        ) : (
          <CrmTable
            trayTitle={`审批记录（共 ${listQuery.data?.total ?? 0} 条）`}
            columns={columns}
            data={listQuery.data?.items ?? []}
            rowKey={(row) =>
              row.taskId || row.draftId || `${row.instanceId || 'row'}-${row.copyId || row.createTime || ''}`
            }
            loading={listQuery.isLoading}
            selectedRowKey={activeApproval?.taskId || activeApproval?.instanceId}
            onRowClick={handleOpenRow}
            emptyState={
              <Empty>
                <EmptyIcon>
                  <IconInbox className="size-5" stroke={1.75} />
                </EmptyIcon>
                <EmptyTitle>当前视图暂无记录</EmptyTitle>
                <EmptyDescription>可切换上方分段标签查看待办、已办、我发起的、抄送或草稿箱。</EmptyDescription>
              </Empty>
            }
            footer={
              <Pagination
                pageNum={listQuery.data?.pageNum ?? pageNum}
                pageSize={listQuery.data?.pageSize ?? pageSize}
                total={listQuery.data?.total ?? 0}
                onPageChange={setPageNum}
                onPageSizeChange={(nextSize) => {
                  setPageSize(nextSize);
                  setPageNum(1);
                }}
                className="border-t-0 px-2.5 pt-2 pb-1"
              />
            }
          />
        )}
      </div>

      <ApprovalDrawer
        open={activeApproval !== null}
        instanceId={activeApproval?.instanceId}
        taskId={activeApproval?.taskId}
        readOnly={activeApproval?.readOnly}
        onClose={closeApprovalDrawer}
      />

      <WorkflowLaunchDrawer
        open={activeDraft !== null}
        definitionId={activeDraft?.definitionId}
        draftId={activeDraft?.draftId}
        onClose={() => setActiveDraft(null)}
      />

      {/* 个人定时审批代理设置弹窗 */}
      <Dialog open={agentModalOpen} onOpenChange={setAgentModalOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>个人审批代理设置</DialogTitle>
            <DialogDescription>
              出差或休假期间可将本人待办自动代理或协办给指定同事，按生效时间段自动启停。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4">
            <div className="grid grid-cols-1 gap-2.5 rounded-[8px] border border-border bg-muted/40 p-3 text-xs sm:grid-cols-2">
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">代理同事 *</label>
                {(agentUsersQuery.data ?? []).length > 0 ? (
                  <Select
                    value={agentForm.agentUserId}
                    onValueChange={(value) =>
                      setAgentForm((p) => ({ ...p, agentUserId: value ?? '' }))
                    }
                  >
                    <SelectTrigger className="h-8 text-xs">
                      <SelectValue placeholder="请选择代理同事" />
                    </SelectTrigger>
                    <SelectContent>
                      {(agentUsersQuery.data ?? []).map((u) => (
                        <SelectItem key={u.id} value={u.id}>
                          {u.deptName ? `${u.name}（${u.deptName}）` : u.name}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                ) : (
                  <Input
                    value={agentForm.agentUserId}
                    onChange={(e) => setAgentForm((p) => ({ ...p, agentUserId: e.target.value }))}
                    placeholder={agentUsersQuery.isLoading ? '正在加载企业成员…' : '输入代理人用户 ID'}
                  />
                )}
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">代理模式</label>
                <Select
                  value={agentForm.agentMode}
                  onValueChange={(value) =>
                    setAgentForm((p) => ({
                      ...p,
                      agentMode: value as 'AGENT' | 'AGENT_ASSIST',
                    }))
                  }
                >
                  <SelectTrigger className="h-8 text-xs">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="AGENT">全权代理（代理人直接办理）</SelectItem>
                    <SelectItem value="AGENT_ASSIST">辅助协办（本人与代理人均可办理）</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">开始时间 *</label>
                <Input
                  type="datetime-local"
                  value={agentForm.startTime}
                  onChange={(e) => setAgentForm((p) => ({ ...p, startTime: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">结束时间 *</label>
                <Input
                  type="datetime-local"
                  value={agentForm.endTime}
                  onChange={(e) => setAgentForm((p) => ({ ...p, endTime: e.target.value }))}
                />
              </div>
              <div className="space-y-1 sm:col-span-2">
                <label className="font-medium text-muted-foreground">代理原因</label>
                <div className="flex gap-2">
                  <Input
                    value={agentForm.reason}
                    onChange={(e) => setAgentForm((p) => ({ ...p, reason: e.target.value }))}
                    placeholder="如：年假 / 客户现场交付"
                  />
                  <Button
                    size="default"
                    disabled={createAgentMutation.isPending}
                    onClick={() => createAgentMutation.mutate()}
                  >
                    添加规则
                  </Button>
                </div>
              </div>
            </div>

            <div className="max-h-60 space-y-2 overflow-y-auto">
              {(agentQuery.data?.items ?? []).length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">
                  暂无生效或历史代理规则
                </div>
              ) : (
                (agentQuery.data?.items ?? []).map((item) => (
                  <div
                    key={item.settingId}
                    className="flex items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2 text-xs"
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5 font-medium text-foreground">
                        <span>代理人：{item.agentUserName || item.agentUserId}</span>
                        <Badge tone={item.agentMode === 'AGENT' ? 'info' : 'neutral'}>
                          {item.agentMode === 'AGENT' ? '全权代理' : '协办'}
                        </Badge>
                        {item.effectiveStatus ? (() => {
                          const meta = agentEffectiveStatusMeta(item.effectiveStatus);
                          return <Badge tone={meta.tone}>{meta.label}</Badge>;
                        })() : null}
                      </div>
                      <div className="mt-0.5 text-[11px] text-muted-foreground tabular-nums">
                        {item.startTime} ~ {item.endTime}
                        {item.reason ? ` · ${item.reason}` : ''}
                      </div>
                    </div>
                    <Button
                      variant="ghost"
                      size="icon-xs"
                      disabled={deleteAgentMutation.isPending}
                      onClick={() =>
                        deleteAgentMutation.mutate({
                          settingId: item.settingId,
                          version: item.version,
                        })
                      }
                    >
                      <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                    </Button>
                  </div>
                ))
              )}
            </div>
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setAgentModalOpen(false)}>
              关闭
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

export default ApprovalCenterPage;
