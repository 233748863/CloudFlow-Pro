import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconEdit,
  IconHistory,
  IconPlayerPlay,
  IconPlus,
  IconRefresh,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { ScheduledRuns, type ScheduledJobCard } from '@/components/ui/scheduled-runs';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { toast } from '@/components/ui/toast';
import {
  deleteJobs,
  getJobLogPage,
  getJobPage,
  saveJob,
  toggleJob,
  triggerJob,
  validateCron,
  type SysJobLogVO,
  type SysJobVO,
} from '@/services/system/job';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

function isJobEnabled(status?: string): boolean {
  return status === 'ENABLED' || status === '0';
}

function formatScheduleSpec(row: SysJobVO): string {
  if (row.cronExpression && row.cronExpression.trim()) {
    return row.cronExpression.trim();
  }
  if (row.intervalMs && row.intervalMs > 0) {
    const sec = Math.round(row.intervalMs / 1000);
    return sec >= 60 && sec % 60 === 0 ? `每 ${sec / 60} 分钟` : `每 ${sec} 秒`;
  }
  return row.triggerType === 'FIXED_DELAY' || row.triggerType === 'FIXED_RATE' ? '固定间隔调度' : '未配置';
}

export default function JobSchedulePage({ defaultViewMode = 'schedule' }: { defaultViewMode?: 'schedule' | 'table' } = {}) {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [viewMode, setViewMode] = React.useState<'schedule' | 'table'>(defaultViewMode);

  React.useEffect(() => {
    setViewMode(defaultViewMode);
  }, [defaultViewMode]);
  const [logJob, setLogJob] = React.useState<SysJobVO | null>(null);
  const [logPageNum, setLogPageNum] = React.useState(1);
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<SysJobVO | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<SysJobVO | null>(null);
  const [cronPreview, setCronPreview] = React.useState<string[]>([]);
  const [form, setForm] = React.useState({
    jobName: '',
    serviceName: 'cloudflow-auth',
    handlerName: '',
    cronExpression: '0 0/30 * * * ?',
    jobParams: '',
    status: 'ENABLED',
    remark: '',
  });

  const jobsQuery = useQuery({
    queryKey: ['job', 'list', pageNum, pageSize, keyword],
    queryFn: () => getJobPage({ pageNum, pageSize, jobName: keyword.trim() || undefined }),
  });

  const logsQuery = useQuery({
    queryKey: ['job', 'logs', logJob?.jobId, logPageNum],
    queryFn: () => getJobLogPage({ pageNum: logPageNum, pageSize: 20, jobId: logJob?.jobId }),
    enabled: Boolean(logJob),
  });

  const saveMutation = useMutation({
    mutationFn: () =>
      saveJob(editing ? { ...form, jobId: editing.jobId, version: editing.version } : form, Boolean(editing)),
    onSuccess: async () => {
      toast.success(editing ? '定时任务已更新' : '定时任务已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['job', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存定时任务失败')),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ job, status }: { job: SysJobVO; status: 'ENABLED' | 'PAUSED' }) =>
      toggleJob(job.jobId, status, job.criticalFlag === 1 ? true : undefined),
    onSuccess: async () => {
      toast.success('任务调度状态已更新');
      await queryClient.invalidateQueries({ queryKey: ['job', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '切换状态失败')),
  });

  const triggerMutation = useMutation({
    mutationFn: (jobId: number) => triggerJob(jobId),
    onSuccess: () => toast.success('已触发立即执行'),
    onError: (err) => toast.error(getErrorMessage(err, '触发执行失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (jobId: number) => deleteJobs([jobId]),
    onSuccess: async () => {
      toast.success('任务已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['job', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除任务失败')),
  });

  const jobRows = jobsQuery.data?.items ?? [];
  const enabledJobCount = React.useMemo(
    () => jobRows.filter((row) => isJobEnabled(row.status)).length,
    [jobRows],
  );
  const failedJobCount = React.useMemo(
    () => jobRows.filter((row) => row.lastExecuteStatus && row.lastExecuteStatus !== 'SUCCESS').length,
    [jobRows],
  );
  const uniqueServiceCount = React.useMemo(
    () => new Set(jobRows.map((row) => row.serviceName).filter(Boolean)).size,
    [jobRows],
  );

  const handleValidateCron = async () => {
    try {
      const res = await validateCron(form.cronExpression);
      if (res.valid) {
        setCronPreview(res.nextFireTimes ?? []);
        toast.success('Cron 表达式校验通过');
      } else {
        setCronPreview([]);
        toast.error(res.message || 'Cron 表达式无效');
      }
    } catch (err) {
      toast.error(getErrorMessage(err, '校验失败'));
    }
  };

  const columns: DataTableColumn<SysJobVO>[] = [
    {
      key: 'jobName',
      title: '任务名称 / 处理器',
      render: (row) => (
        <div>
          <div className="font-medium">{row.jobName}</div>
          <div className="font-mono text-xs text-muted-foreground">{row.serviceName} · {row.handlerName}</div>
        </div>
      ),
    },
    { key: 'cronExpression', title: '调度周期 / Cron', render: (row) => <span className="font-mono text-xs">{formatScheduleSpec(row)}</span> },
    {
      key: 'lastExecuteStatus',
      title: '最近执行',
      render: (row) => (
        <div className="text-xs">
          {row.lastExecuteStatus ? (
            <Badge tone={row.lastExecuteStatus === 'SUCCESS' ? 'success' : 'danger'}>
              {labelOf(row.lastExecuteStatus, COMMON_STATUS_LABELS)}
            </Badge>
          ) : (
            <span className="text-muted-foreground">未执行</span>
          )}
          {row.lastExecuteTime ? <div className="mt-0.5 text-muted-foreground">{row.lastExecuteTime}</div> : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '调度状态',
      width: 85,
      render: (row) => (
        <Switch
          checked={isJobEnabled(row.status)}
          onCheckedChange={(checked) => toggleMutation.mutate({ job: row, status: checked ? 'ENABLED' : 'PAUSED' })}
        />
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 170,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="立即执行" onClick={() => triggerMutation.mutate(row.jobId)}>
            <IconPlayerPlay className="size-3.5 text-emerald-600" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="执行日志" onClick={() => { setLogJob(row); setLogPageNum(1); }}>
            <IconHistory className="size-3.5" />
          </Button>
          <Button
            size="icon-xs"
            variant="ghost"
            title="编辑"
            onClick={() => {
              setEditing(row);
              setCronPreview([]);
              setForm({
                jobName: row.jobName,
                serviceName: row.serviceName,
                handlerName: row.handlerName,
                cronExpression: row.cronExpression || '',
                jobParams: row.jobParams || '',
                status: isJobEnabled(row.status) ? 'ENABLED' : 'PAUSED',
                remark: row.remark || '',
              });
              setDialogOpen(true);
            }}
          >
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget(row)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const logColumns: DataTableColumn<SysJobLogVO>[] = [
    {
      key: 'status',
      title: '结果',
      width: 90,
      render: (row) => (
        <Badge tone={row.status === 'SUCCESS' ? 'success' : 'danger'}>
          {labelOf(row.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'startTime', title: '开始时间', width: 165, render: (row) => <span className="text-xs">{row.startTime || '-'}</span> },
    { key: 'durationMs', title: '耗时(ms)', width: 85, render: (row) => <span className="tabular-nums">{row.durationMs ?? 0}</span> },
    { key: 'resultMsg', title: '输出信息', render: (row) => <span className="truncate text-xs text-muted-foreground">{row.resultMsg || '-'}</span> },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="定时任务调度中心"
        subtitle="集中编排跨微服务定时作业、校验 Cron 触发窗口、手动即时触发并追溯执行日志"
        actions={
          <>
            <SegmentedControl<'schedule' | 'table'>
              size="sm"
              value={viewMode}
              onChange={setViewMode}
              options={[
                { value: 'schedule', label: '调度时间窗' },
                { value: 'table', label: '任务台账' },
              ]}
            />
            <Button size="sm" variant="outline" onClick={() => void jobsQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button
              size="sm"
              onClick={() => {
                setEditing(null);
                setCronPreview([]);
                setForm({
                  jobName: '',
                  serviceName: 'cloudflow-auth',
                  handlerName: '',
                  cronExpression: '0 0/30 * * * ?',
                  jobParams: '',
                  status: 'ENABLED',
                  remark: '',
                });
                setDialogOpen(true);
              }}
            >
              <IconPlus className="size-3.5" />
              新建任务
            </Button>
          </>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
            placeholder="搜索任务名称…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-4">
        <KpiBoard
          items={[
            { id: 'total', label: '调度任务总数', value: jobsQuery.data?.total ?? jobRows.length, tone: 'info' },
            { id: 'enabled', label: '运行启用中', value: enabledJobCount, tone: 'success' },
            { id: 'services', label: '覆盖微服务数', value: uniqueServiceCount, tone: 'default' },
            { id: 'failed', label: '最近执行异常', value: failedJobCount, tone: failedJobCount > 0 ? 'danger' : 'warning' },
          ]}
        />
        {viewMode === 'schedule' ? (
          <ScheduledRuns
            jobs={(jobsQuery.data?.items ?? []).map<ScheduledJobCard>((row) => ({
              id: String(row.jobId),
              title: row.jobName,
              service: row.serviceName || 'system',
              cron: row.cronExpression ?? '',
              scheduleLabel: formatScheduleSpec(row),
              enabled: isJobEnabled(row.status),
              lastStatus: row.lastExecuteStatus,
              lastTime: row.lastExecuteTime,
              detail: `${row.serviceName || 'system'} · ${row.handlerName || '-'}`,
              payload: row,
            }))}
            onTrigger={(card) => {
              const row = card.payload as SysJobVO | undefined;
              if (row) triggerMutation.mutate(row.jobId);
            }}
            onToggle={(card) => {
              const row = card.payload as SysJobVO | undefined;
              if (row) toggleMutation.mutate({ job: row, status: isJobEnabled(row.status) ? 'PAUSED' : 'ENABLED' });
            }}
            onViewLogs={(card) => {
              const row = card.payload as SysJobVO | undefined;
              if (row) {
                setLogJob(row);
                setLogPageNum(1);
              }
            }}
          />
        ) : (
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={jobsQuery.data?.items ?? []}
            rowKey={(row) => row.jobId}
            loading={jobsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={jobsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
          />
        )}
      </div>

      <DetailDrawer
        open={Boolean(logJob)}
        onOpenChange={(open) => { if (!open) setLogJob(null); }}
        title={`执行日志 - ${logJob?.jobName || ''}`}
        description={`${logJob?.serviceName || ''} · ${logJob?.handlerName || ''}`}
        size="lg"
      >
        <DataTablePro
          columns={logColumns}
          data={logsQuery.data?.items ?? []}
          rowKey={(row) => row.logId}
          loading={logsQuery.isLoading}
          pageNum={logPageNum}
          pageSize={20}
          total={logsQuery.data?.total ?? 0}
          onPageChange={setLogPageNum}
        />
      </DetailDrawer>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader><DialogTitle>{editing ? '编辑定时任务' : '新建定时任务'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">任务名称</label>
              <Input value={form.jobName} onChange={(e) => setForm((p) => ({ ...p, jobName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">目标微服务</label>
              <Input value={form.serviceName} onChange={(e) => setForm((p) => ({ ...p, serviceName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">处理器名称</label>
              <Input value={form.handlerName} onChange={(e) => setForm((p) => ({ ...p, handlerName: e.target.value }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">Cron 表达式</label>
              <div className="flex gap-2">
                <Input value={form.cronExpression} onChange={(e) => setForm((p) => ({ ...p, cronExpression: e.target.value }))} />
                <Button type="button" variant="outline" size="sm" onClick={() => void handleValidateCron()}>校验</Button>
              </div>
              {cronPreview.length > 0 ? (
                <div className="rounded-[6px] bg-muted/60 p-2 font-mono text-[11px] text-muted-foreground">
                  近次触发：{cronPreview.slice(0, 3).join(' / ')}
                </div>
              ) : null}
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">任务参数 (JSON)</label>
              <Input value={form.jobParams} onChange={(e) => setForm((p) => ({ ...p, jobParams: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title="删除定时任务"
        description={`确定删除定时任务「${deleteTarget?.jobName ?? ''}」吗？删除后将停止后续自动调度。`}
        destructive
        confirmLabel="确认删除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.jobId);
        }}
      />
    </div>
  );
}
