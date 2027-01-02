import * as React from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  IconCheck,
  IconChecks,
  IconClock,
  IconLayoutGrid,
  IconLayoutList,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconStack2,
  IconTrash,
  IconUserShare,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Checkbox } from '@/components/ui/checkbox';
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { FilterChips } from '@/components/ui/filter-chips';
import { FilterMenuClean, type FilterFacet } from '@/components/ui/filter-menu-clean';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { GroupedTable, type GroupedTableColumn, type GroupedTableGroup } from '@/components/ui/grouped-table';
import { ReviewCenter, type ReviewCenterItem } from '@/components/ui/review-center';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Pagination } from '@/components/ui/pagination';
import { toast } from '@/components/ui/toast';
import {
  approveApprovalTask,
  batchApproveTasks,
  deleteLaunchDraft,
  listApprovalTasks,
  markCopiesRead,
  rejectApprovalTask,
} from '@/services/workflow';
import type { ApprovalTabKey, ApprovalTaskItemVO } from '@/services/workflow/types';
import {
  AgentRuleDrawer,
  ApprovalDrawer,
  BUSINESS_MODULE_LABELS,
  WorkflowLaunchDrawer,
  formatStayMinutes,
  getInstanceStatusMeta,
  getPriorityMeta,
} from '@/components/patterns/workflow';
import { cn } from '@/lib/utils';
import { captureMobileScope, saveMobileSnapshot } from '@/utils/mobileSnapshots';

type ViewMode = 'table' | 'grouped' | 'review';

export interface ApprovalCenterPageProps {
  defaultTab?: ApprovalTabKey;
  defaultOpenAgents?: boolean;
}

const FILTER_FACETS: FilterFacet[] = [
  {
    key: 'businessModule',
    label: '所属业务域',
    options: [
      { value: 'OA', label: '协同办公 OA' },
      { value: 'HR', label: '人力资源 HR' },
      { value: 'CRM', label: '客户经营 CRM' },
      { value: 'WORKFLOW', label: '通用流程' },
    ],
  },
  {
    key: 'priority',
    label: '紧急程度',
    options: [
      { value: 'URGENT', label: '特急' },
      { value: 'HIGH', label: '紧急' },
      { value: 'NORMAL', label: '普通' },
    ],
  },
  {
    key: 'status',
    label: '实例状态',
    options: [
      { value: 'RUNNING', label: '审批中' },
      { value: 'PASSED', label: '已通过' },
      { value: 'REJECTED', label: '已驳回' },
      { value: 'WITHDRAWN', label: '已撤回' },
    ],
  },
];

export default function ApprovalCenterPage({
  defaultTab = 'TODO',
  defaultOpenAgents = false,
}: ApprovalCenterPageProps) {
  const navigate = useNavigate();
  const params = useParams<{ taskId?: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const urlInstanceId = searchParams.get('instanceId');
  const urlTaskId = params.taskId || searchParams.get('taskId');

  const [tab, setTab] = React.useState<ApprovalTabKey>(defaultTab);
  const [viewMode, setViewMode] = React.useState<ViewMode>('table');
  const [keyword, setKeyword] = React.useState('');
  const [debouncedKw, setDebouncedKw] = React.useState('');
  const [quickFilter, setQuickFilter] = React.useState<string>('ALL');
  const [facets, setFacets] = React.useState<Record<string, string | undefined>>({});
  const [pageNum, setPageNum] = React.useState(1);
  const pageSize = 20;

  const [selectedTaskIds, setSelectedTaskIds] = React.useState<string[]>([]);
  const [batchConfirmOpen, setBatchConfirmOpen] = React.useState(false);
  const [agentOpen, setAgentOpen] = React.useState(defaultOpenAgents);

  const [drawerOpen, setDrawerOpen] = React.useState(Boolean(urlTaskId || urlInstanceId));
  const [drawerInstanceId, setDrawerInstanceId] = React.useState<string | null>(urlInstanceId);
  const [drawerTaskId, setDrawerTaskId] = React.useState<string | null>(urlTaskId);

  const [draftLaunch, setDraftLaunch] = React.useState<{ definitionId: string; draftId: string } | null>(null);
  const [deleteDraftTarget, setDeleteDraftTarget] = React.useState<ApprovalTaskItemVO | null>(null);
  const [reviewActiveId, setReviewActiveId] = React.useState<string | null>(null);
  const [skippedIds, setSkippedIds] = React.useState<Set<string>>(() => new Set());

  React.useEffect(() => {
    setTab(defaultTab);
    setPageNum(1);
    setSelectedTaskIds([]);
  }, [defaultTab]);

  React.useEffect(() => {
    if (urlTaskId || urlInstanceId) {
      setDrawerTaskId(urlTaskId);
      setDrawerInstanceId(urlInstanceId);
      setDrawerOpen(true);
    }
  }, [urlInstanceId, urlTaskId]);

  React.useEffect(() => {
    const t = window.setTimeout(() => {
      setDebouncedKw(keyword.trim());
      setPageNum(1);
    }, 260);
    return () => window.clearTimeout(t);
  }, [keyword]);

  const listQuery = useQuery({
    queryKey: ['workflow', 'approvals', tab, debouncedKw, quickFilter, facets, pageNum, pageSize],
    queryFn: () =>
      listApprovalTasks({
        tab,
        keyword: debouncedKw || undefined,
        businessModule: facets.businessModule,
        priority: quickFilter === 'URGENT' ? 'URGENT' : facets.priority,
        status: facets.status,
        timeoutOnly: quickFilter === 'TIMEOUT' ? true : undefined,
        nearTimeoutOnly: quickFilter === 'NEAR_TIMEOUT' ? true : undefined,
        proxyOnly: quickFilter === 'PROXY' ? true : undefined,
        pageNum,
        pageSize,
      }),
    placeholderData: keepPreviousData,
  });

  const lastCountsRef = React.useRef<NonNullable<typeof listQuery.data>['counts'] | undefined>(undefined);
  if (listQuery.data?.counts) {
    lastCountsRef.current = listQuery.data.counts;
  }
  const counts = listQuery.data?.counts ?? lastCountsRef.current;
  const items = listQuery.data?.page.items ?? [];
  const total = listQuery.data?.page.total ?? 0;

  React.useEffect(() => {
    if (tab !== 'TODO' || !listQuery.data) return;
    const scope = captureMobileScope();
    if (!scope) return;
    const pageItems = listQuery.data.page.items ?? [];
    saveMobileSnapshot(scope, 'todo', {
      total: listQuery.data.page.total ?? pageItems.length,
      counts: {
        pending: listQuery.data.counts?.todoCount ?? pageItems.length,
        completed: listQuery.data.counts?.doneCount ?? 0,
        myApplications: listQuery.data.counts?.initiatedCount ?? 0,
      },
      tasks: pageItems.slice(0, 20).map((row) => {
        const mappedPriority: 'high' | 'medium' | 'low' =
          row.priority === 'URGENT' || row.priority === 'HIGH'
            ? 'high'
            : row.priority === 'LOW'
              ? 'low'
              : 'medium';
        return {
          id: String(row.taskId || row.instanceId || ''),
          taskName: row.title || row.nodeName || '待处理审批',
          processName: row.processName || '流程审批',
          applicantName: row.startUserName || '同事',
          createTime: row.createTime || '',
          dueDate: row.dueTime || undefined,
          priority: mappedPriority,
          status: row.status || 'RUNNING',
        };
      }),
    });
  }, [listQuery.data, tab]);

  const batchApproveMutation = useMutation({
    mutationFn: (reason: string) =>
      batchApproveTasks({ taskIds: selectedTaskIds, comment: reason || '批量审批同意' }),
    onSuccess: (res) => {
      setBatchConfirmOpen(false);
      setSelectedTaskIds([]);
      if (res.failedCount > 0) {
        toast.warning(`成功同意 ${res.successCount} 项，跳过 ${res.failedCount} 项（${res.errors[0] ?? '需人工确认'}）`);
      } else {
        toast.success(`已批量同意 ${res.successCount} 项待办`);
      }
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
    },
  });

  const quickApproveMutation = useMutation({
    mutationFn: (taskId: string) => approveApprovalTask(taskId, { comment: '快速批阅同意' }),
    onSuccess: () => {
      toast.success('已同意并切换至下一条');
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
    },
  });

  const quickRejectMutation = useMutation({
    mutationFn: (taskId: string) =>
      rejectApprovalTask(taskId, { rejectStrategy: 'TO_INITIATOR', comment: '快速批阅退回发起人修改' }),
    onSuccess: () => {
      toast.success('已退回发起人修改');
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
    },
  });

  const markAllReadMutation = useMutation({
    mutationFn: () => markCopiesRead({ markAll: true }),
    onSuccess: () => {
      toast.success('全部抄送已标为已读');
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'approvals'] });
    },
  });

  const deleteDraftMutation = useMutation({
    mutationFn: (draftId: string) => deleteLaunchDraft(draftId),
    onSuccess: () => {
      toast.success('草稿已删除');
      setDeleteDraftTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
    },
  });

  const openRow = (row: ApprovalTaskItemVO) => {
    if (tab === 'DRAFTS' && row.definitionId && row.draftId) {
      setDraftLaunch({ definitionId: row.definitionId, draftId: row.draftId });
      return;
    }
    if (tab === 'CC' && row.copyId && row.isRead === 0) {
      void markCopiesRead({ copyIds: [row.copyId] }).then(() =>
        queryClient.invalidateQueries({ queryKey: ['workflow', 'approvals'] }),
      );
    }
    setDrawerInstanceId(row.instanceId ?? null);
    setDrawerTaskId(row.taskId ?? null);
    setDrawerOpen(true);
  };

  const toggleSelectRow = (taskId: string, checked: boolean) => {
    setSelectedTaskIds((prev) => (checked ? Array.from(new Set([...prev, taskId])) : prev.filter((x) => x !== taskId)));
  };

  const tableColumns: CrmTableColumn<ApprovalTaskItemVO>[] = [
    ...(tab === 'TODO'
      ? [
          {
            key: '_select',
            title: '',
            width: 40,
            render: (row: ApprovalTaskItemVO) =>
              row.taskId ? (
                <div onClick={(e) => e.stopPropagation()}>
                  <Checkbox
                    checked={selectedTaskIds.includes(row.taskId)}
                    onCheckedChange={(c) => toggleSelectRow(row.taskId!, Boolean(c))}
                  />
                </div>
              ) : null,
          } as CrmTableColumn<ApprovalTaskItemVO>,
        ]
      : []),
    {
      key: 'title',
      title: '审批单标题 / 单号',
      render: (row) => {
        const prio = getPriorityMeta(row.priority);
        return (
          <div className="min-w-0 py-0.5">
            <div className="flex items-center gap-1.5">
              {tab === 'CC' && row.isRead === 0 ? (
                <span className="size-2 shrink-0 rounded-full bg-primary" />
              ) : null}
              <span className="truncate font-medium text-foreground">{row.title}</span>
              {row.priority && row.priority !== 'NORMAL' ? (
                <Badge tone="neutral" className={cn('h-4 shrink-0 px-1 text-[10px]', prio.className)}>
                  {prio.label}
                </Badge>
              ) : null}
              {row.isTimeout === 1 ? (
                <Badge tone="neutral" className="h-4 shrink-0 bg-red-500/15 px-1 text-[10px] text-red-700 dark:text-red-400">
                  已超时
                </Badge>
              ) : null}
              {row.isProxyTask ? (
                <Badge tone="neutral" className="h-4 shrink-0 px-1 text-[10px]">
                  代理
                </Badge>
              ) : null}
            </div>
            <div className="mt-0.5 flex items-center gap-2 text-[11px] text-muted-foreground">
              <span className="font-mono">{row.processNo || row.draftId}</span>
              <span>{row.processName}</span>
              {row.businessTypeLabel ? (
                <Badge tone="neutral" className="h-4 px-1 text-[10px] font-normal">
                  {row.businessTypeLabel}
                </Badge>
              ) : null}
            </div>
          </div>
        );
      },
    },
    {
      key: 'node',
      title: tab === 'DRAFTS' ? '最近保存' : '当前节点',
      width: 150,
      render: (row) =>
        tab === 'DRAFTS' ? (
          <span className="font-mono text-xs text-muted-foreground">{row.createTime?.slice(5, 16) ?? '-'}</span>
        ) : (
          <div className="text-xs">
            <div className="font-medium text-foreground">{row.nodeName || '-'}</div>
            {row.taskKind === 'HANDLING' ? (
              <span className="text-[10px] text-primary">经办办理</span>
            ) : null}
          </div>
        ),
    },
    {
      key: 'starter',
      title: '发起人',
      width: 120,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.startUserName || '-'}</div>
          {row.startDeptName ? <div className="truncate text-[11px] text-muted-foreground">{row.startDeptName}</div> : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态 / 停留',
      width: 140,
      render: (row) => {
        const meta = getInstanceStatusMeta(row.instanceStatus || row.status);
        return (
          <div className="space-y-0.5">
            <Badge tone="neutral" className={cn('h-5 px-1.5 text-[10px]', meta.className)}>
              {meta.label}
            </Badge>
            {tab === 'TODO' && row.stayMinutes !== undefined ? (
              <div className="flex items-center gap-1 font-mono text-[11px] text-muted-foreground">
                <IconClock className="size-3" />
                {formatStayMinutes(row.stayMinutes)}
              </div>
            ) : null}
          </div>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 120,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          {tab === 'DRAFTS' ? (
            <>
              <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs" onClick={() => openRow(row)}>
                继续填报
              </Button>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="size-7 text-muted-foreground hover:text-destructive"
                onClick={() => setDeleteDraftTarget(row)}
              >
                <IconTrash className="size-3.5" />
              </Button>
            </>
          ) : (
            <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs text-primary" onClick={() => openRow(row)}>
              {tab === 'TODO' ? '办理' : '查看'}
            </Button>
          )}
        </div>
      ),
    },
  ];

  const groupedData = React.useMemo<GroupedTableGroup<ApprovalTaskItemVO>[]>(() => {
    const map = new Map<string, ApprovalTaskItemVO[]>();
    for (const item of items) {
      const key = item.businessModule || 'WORKFLOW';
      const arr = map.get(key) ?? [];
      arr.push(item);
      map.set(key, arr);
    }
    return Array.from(map.entries()).map(([key, groupItems]) => ({
      key,
      label: BUSINESS_MODULE_LABELS[key] ?? key,
      tone: groupItems.some((i) => i.isTimeout === 1) ? 'danger' : 'info',
      items: groupItems,
    }));
  }, [items]);

  const groupedColumns: GroupedTableColumn<ApprovalTaskItemVO>[] = tableColumns
    .filter((c) => c.key !== '_select')
    .map((c) => ({
      key: c.key,
      title: c.title,
      width: c.width,
      align: c.align,
      render: c.render,
    }));

  const reviewItems: ReviewCenterItem[] = React.useMemo(
    () =>
      items
        .filter((i) => Boolean(i.taskId) && !skippedIds.has(i.taskId!))
        .map((i) => ({
          id: i.taskId!,
          title: i.title,
          processName: i.processName || '审批流程',
          nodeName: i.nodeName || '审批节点',
          starterName: i.startUserName || '-',
          businessModule: i.businessModule,
          risk:
            i.isTimeout === 1 || i.priority === 'URGENT'
              ? 'high'
              : i.priority === 'HIGH'
                ? 'medium'
                : 'low',
          slaText: i.dueTime ? `截止 ${i.dueTime.slice(5, 16)}` : formatStayMinutes(i.stayMinutes),
          isTimeout: i.isTimeout === 1,
          isHandling: i.taskKind === 'HANDLING',
          createdAt: i.createTime?.slice(5, 16),
          summaryFields: [
            { label: '流程单号', value: i.processNo || '-' },
            { label: '所属业务域', value: BUSINESS_MODULE_LABELS[i.businessModule ?? ''] ?? (i.businessTypeLabel || '通用流程') },
            { label: '发起部门', value: i.startDeptName || '-' },
            { label: '已停留时长', value: formatStayMinutes(i.stayMinutes) },
          ],
        })),
    [items, skippedIds],
  );

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-background">
      <PageHeader
        title="审批中心"
        subtitle="统一处理全站待办、经办、抄送与发起草稿，支持快速批阅与个人代理配置"
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button type="button" variant="outline" size="sm" onClick={() => setAgentOpen(true)}>
              <IconUserShare className="mr-1.5 size-3.5" />
              审批代理设置
            </Button>
            <Button type="button" size="sm" onClick={() => navigate('/workflow/launch')}>
              <IconPlus className="mr-1.5 size-3.5" />
              发起申请
            </Button>
          </div>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => {
          const nextTab = String(v) as ApprovalTabKey;
          setTab(nextTab);
          setPageNum(1);
          setSelectedTaskIds([]);
          if (nextTab !== 'TODO' && viewMode === 'review') setViewMode('table');
        }}
        className="min-h-0 flex-1"
      >
        <TabsList
          extra={
            <>
              {tab === 'TODO' && selectedTaskIds.length > 0 ? (
                <Button type="button" size="sm" onClick={() => setBatchConfirmOpen(true)}>
                  <IconChecks className="mr-1.5 size-3.5" />
                  批量同意 ({selectedTaskIds.length})
                </Button>
              ) : null}
              {tab === 'CC' && (counts?.ccUnreadCount ?? 0) > 0 ? (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="bg-card"
                  disabled={markAllReadMutation.isPending}
                  onClick={() => markAllReadMutation.mutate()}
                >
                  <IconCheck className="mr-1.5 size-3.5" />
                  全部标为已读
                </Button>
              ) : null}
              <Button
                type="button"
                variant="outline"
                size="icon"
                className="size-8 bg-card"
                onClick={() => void listQuery.refetch()}
              >
                <IconRefresh className="size-4" />
              </Button>
            </>
          }
        >
          <TabsTrigger value="TODO" className="tabular-nums">
            待我审批 ({counts?.todoCount ?? 0})
          </TabsTrigger>
          <TabsTrigger value="DONE" className="tabular-nums">
            我已处理 ({counts?.doneCount ?? 0})
          </TabsTrigger>
          <TabsTrigger value="INITIATED" className="tabular-nums">
            我发起的 ({counts?.initiatedCount ?? 0})
          </TabsTrigger>
          <TabsTrigger value="CC" className="tabular-nums">
            抄送我的 ({counts?.ccUnreadCount ?? 0}/{counts?.ccTotalCount ?? 0})
          </TabsTrigger>
          <TabsTrigger value="DRAFTS" className="tabular-nums">
            我的草稿 ({counts?.draftCount ?? 0})
          </TabsTrigger>
        </TabsList>

        <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-5">
          <div className="flex flex-wrap items-center justify-between gap-2.5">
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative w-64">
            <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground" />
            <Input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="搜索标题、单号、流程名…"
              className="h-8 pl-8 text-xs"
            />
          </div>

          {tab === 'TODO' ? (
            <FilterChips
              value={quickFilter}
              onChange={(v) => {
                setQuickFilter(v);
                setPageNum(1);
              }}
              options={[
                { value: 'ALL', label: '全部待办' },
                { value: 'TIMEOUT', label: `已超时 (${counts?.timeoutCount ?? 0})` },
                { value: 'NEAR_TIMEOUT', label: '即将超期' },
                { value: 'URGENT', label: `特急 (${counts?.urgentCount ?? 0})` },
                { value: 'PROXY', label: '代理转来' },
              ]}
            />
          ) : null}

          <FilterMenuClean
            facets={FILTER_FACETS}
            values={facets}
            onChange={(key, val) => {
              setFacets((prev) => ({ ...prev, [key]: val }));
              setPageNum(1);
            }}
            onReset={() => {
              setFacets({});
              setQuickFilter('ALL');
              setPageNum(1);
            }}
          />
        </div>

        <div className="inline-flex items-center rounded-[8px] border border-border bg-card p-0.5">
          <Button
            type="button"
            variant={viewMode === 'table' ? 'secondary' : 'ghost'}
            size="sm"
            className="h-7 px-2 text-xs"
            onClick={() => setViewMode('table')}
          >
            <IconLayoutList className="mr-1 size-3.5" />
            高密列表
          </Button>
          <Button
            type="button"
            variant={viewMode === 'grouped' ? 'secondary' : 'ghost'}
            size="sm"
            className="h-7 px-2 text-xs"
            onClick={() => setViewMode('grouped')}
          >
            <IconStack2 className="mr-1 size-3.5" />
            按业务域分组
          </Button>
          {tab === 'TODO' ? (
            <Button
              type="button"
              variant={viewMode === 'review' ? 'secondary' : 'ghost'}
              size="sm"
              className="h-7 px-2 text-xs"
              onClick={() => setViewMode('review')}
            >
              <IconLayoutGrid className="mr-1 size-3.5" />
              快速批阅
            </Button>
          ) : null}
        </div>
      </div>

      {viewMode === 'review' && tab === 'TODO' ? (
        <ReviewCenter
          items={reviewItems}
          activeId={reviewActiveId}
          busy={quickApproveMutation.isPending || quickRejectMutation.isPending}
          onSelect={(item) => setReviewActiveId(item.id)}
          onApprove={(item) => {
            if (item.isHandling) {
              setDrawerTaskId(item.id);
              setDrawerInstanceId(null);
              setDrawerOpen(true);
              return;
            }
            quickApproveMutation.mutate(item.id);
          }}
          onReject={(item) => quickRejectMutation.mutate(item.id)}
          onSkip={(item) => setSkippedIds((prev) => new Set(prev).add(item.id))}
          onOpenDetail={(item) => {
            setDrawerTaskId(item.id);
            setDrawerInstanceId(null);
            setDrawerOpen(true);
          }}
        />
      ) : viewMode === 'grouped' ? (
        <GroupedTable
          columns={groupedColumns}
          groups={groupedData}
          rowKey={(r) => r.taskId || r.instanceId || r.draftId || String(r.copyId)}
          onRowClick={openRow}
        />
      ) : (
        <CrmTable
          columns={tableColumns}
          data={items}
          loading={listQuery.isLoading}
          rowKey={(r) => r.taskId || r.instanceId || r.draftId || String(r.copyId)}
          onRowClick={openRow}
          emptyState={
            <div className="py-8 text-center text-xs text-muted-foreground">
              {tab === 'TODO' ? '当前没有待审批事项' : '暂无符合条件的记录'}
            </div>
          }
        />
      )}

      {total > pageSize && viewMode !== 'review' ? (
        <div className="flex justify-end">
          <Pagination
            pageNum={pageNum}
            pageSize={pageSize}
            total={total}
            onPageChange={setPageNum}
          />
        </div>
      ) : null}
        </div>
      </Tabs>

      <ApprovalDrawer
        open={drawerOpen}
        onOpenChange={(next) => {
          setDrawerOpen(next);
          if (!next && (params.taskId || urlInstanceId || urlTaskId)) {
            if (params.taskId) navigate('/workflow/tasks', { replace: true });
            else setSearchParams({}, { replace: true });
          }
        }}
        instanceId={drawerInstanceId}
        taskId={drawerTaskId}
        onActionCompleted={() => void listQuery.refetch()}
      />

      <WorkflowLaunchDrawer
        open={Boolean(draftLaunch)}
        onOpenChange={(o) => !o && setDraftLaunch(null)}
        definitionId={draftLaunch?.definitionId ?? null}
        draftId={draftLaunch?.draftId ?? null}
        onSubmitted={() => void listQuery.refetch()}
      />

      <AgentRuleDrawer open={agentOpen} onOpenChange={setAgentOpen} />

      <ConfirmAlertDialog
        open={batchConfirmOpen}
        onOpenChange={setBatchConfirmOpen}
        title={`批量同意 ${selectedTaskIds.length} 项审批待办`}
        description="需要手写签名、二次核验或经办补录字段的任务将被安全跳过并提示明细。"
        alertMessage="批量同意后审批立即推进至下一节点或触发终态业务回写，请确认无误。"
        tone="info"
        requireReason={false}
        confirmLabel="确认批量同意"
        loading={batchApproveMutation.isPending}
        onConfirm={(reason) => batchApproveMutation.mutate(reason)}
      />

      <ConfirmAlertDialog
        open={Boolean(deleteDraftTarget)}
        onOpenChange={(o) => !o && setDeleteDraftTarget(null)}
        title="删除未提交草稿"
        description={`确定删除草稿「${deleteDraftTarget?.title ?? ''}」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={deleteDraftMutation.isPending}
        onConfirm={() => {
          if (deleteDraftTarget?.draftId) deleteDraftMutation.mutate(deleteDraftTarget.draftId);
        }}
      />
    </div>
  );
}
