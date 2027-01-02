import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCheck, IconRefresh, IconSearch, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { AgentOverview } from '@/components/ui/agent-overview';
import { Card, CardContent } from '@/components/ui/card';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  deleteCacheKey,
  getApiErrorDetail,
  getApiErrorPage,
  getCacheKeyDetail,
  getCacheKeysPage,
  getCacheMonitorInfo,
  getSlowEndpoints,
  getTraceBundle,
  processApiError,
  type SlowEndpointVO,
  type SysApiErrorLogVO,
} from '@/services/system/security';
import { getErrorMessage } from '@/utils/errorMessage';
import { OBSERVABILITY_ERROR_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

function isErrorDone(status?: string | null): boolean {
  return status === 'DONE' || status === 'RESOLVED' || status === 'IGNORED';
}

export default function ObservabilityPage({ defaultTab = 'errors' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['errors', 'slow', 'trace', 'cache']);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [traceIdInput, setTraceIdInput] = React.useState('');
  const [queriedTraceId, setQueriedTraceId] = React.useState('');
  const [selectedError, setSelectedError] = React.useState<SysApiErrorLogVO | null>(null);

  const [cachePattern, setCachePattern] = React.useState('*');
  const [selectedCacheKey, setSelectedCacheKey] = React.useState<string | null>(null);
  const [deleteCacheKeyTarget, setDeleteCacheKeyTarget] = React.useState<string | null>(null);

  const errorsQuery = useQuery({
    queryKey: ['obs', 'errors', pageNum, pageSize],
    queryFn: () => getApiErrorPage({ pageNum, pageSize }),
  });

  const slowQuery = useQuery({
    queryKey: ['obs', 'slow'],
    queryFn: getSlowEndpoints,
  });

  const traceQuery = useQuery({
    queryKey: ['obs', 'trace', queriedTraceId],
    queryFn: () => getTraceBundle(queriedTraceId),
    enabled: activeTab === 'trace' && Boolean(queriedTraceId),
  });

  const cacheInfoQuery = useQuery({
    queryKey: ['obs', 'cache-info'],
    queryFn: getCacheMonitorInfo,
  });

  const cacheKeysQuery = useQuery({
    queryKey: ['obs', 'cache-keys', pageNum, pageSize, cachePattern],
    queryFn: () => getCacheKeysPage({ pageNum, pageSize, pattern: cachePattern.trim() || '*' }),
    enabled: activeTab === 'cache',
  });

  const cacheDetailQuery = useQuery({
    queryKey: ['obs', 'cache-detail', selectedCacheKey],
    queryFn: () => getCacheKeyDetail(selectedCacheKey!),
    enabled: Boolean(selectedCacheKey),
  });

  const errorDetailQuery = useQuery({
    queryKey: ['obs', 'error-detail', selectedError?.errorId],
    queryFn: () => getApiErrorDetail(selectedError!.errorId),
    enabled: Boolean(selectedError?.errorId),
  });

  const activeErrorDetail = errorDetailQuery.data ?? selectedError;

  const processErrorMutation = useMutation({
    mutationFn: (err: SysApiErrorLogVO) =>
      processApiError(err.errorId, err.processStatus || 'TODO', 'DONE', '管理员已确认处理'),
    onSuccess: async () => {
      toast.success('异常已标记为已处理');
      setSelectedError(null);
      await queryClient.invalidateQueries({ queryKey: ['obs', 'errors'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '处理异常失败')),
  });

  const deleteCacheKeyMutation = useMutation({
    mutationFn: (key: string) => deleteCacheKey(key),
    onSuccess: async () => {
      toast.success('缓存键已删除');
      setDeleteCacheKeyTarget(null);
      setSelectedCacheKey(null);
      await queryClient.invalidateQueries({ queryKey: ['obs', 'cache-keys'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除缓存键失败')),
  });

  const errorColumns: DataTableColumn<SysApiErrorLogVO>[] = [
    {
      key: 'requestUrl',
      title: '异常接口',
      render: (row) => (
        <div>
          <div className="font-mono text-xs font-medium">{row.requestMethod} {row.requestUrl}</div>
          <div className="truncate text-xs text-muted-foreground">{row.exceptionClass}</div>
        </div>
      ),
    },
    { key: 'serviceName', title: '服务', width: 130, render: (row) => <Badge tone="info">{row.serviceName || '-'}</Badge> },
    { key: 'traceId', title: 'Trace ID', render: (row) => <span className="font-mono text-xs">{row.traceId || '-'}</span> },
    {
      key: 'processStatus',
      title: '状态',
      width: 95,
      render: (row) => (
        <Badge tone={isErrorDone(row.processStatus) ? 'success' : row.processStatus === 'PROCESSING' ? 'warning' : 'danger'}>
          {labelOf(row.processStatus, OBSERVABILITY_ERROR_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'occurTime', title: '发生时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.occurTime || '-'}</span> },
  ];

  const slowColumns: DataTableColumn<SlowEndpointVO>[] = [
    { key: 'serviceName', title: '微服务', width: 150, render: (row) => <Badge tone="info">{row.serviceName}</Badge> },
    { key: 'requestUrl', title: '接口路径', render: (row) => <span className="font-mono text-xs">{row.requestMethod} {row.requestUrl}</span> },
    { key: 'avgDurationMs', title: '平均耗时', width: 110, render: (row) => <span className="tabular-nums">{row.avgDurationMs ?? 0} ms</span> },
    { key: 'maxDurationMs', title: '峰值耗时', width: 110, render: (row) => <Badge tone="warning">{row.maxDurationMs ?? 0} ms</Badge> },
    { key: 'slowCount', title: '慢请求次数', width: 100, render: (row) => <span className="tabular-nums">{row.slowCount ?? 0}</span> },
  ];

  const cacheKeyColumns: DataTableColumn<string>[] = [
    { key: 'key', title: 'Redis 键名（非阻塞 SCAN 隔离）', render: (key) => <span className="font-mono text-xs">{key}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 80,
      align: 'right',
      render: (key) => (
        <Button
          size="icon-xs"
          variant="ghost"
          title="删除缓存键"
          onClick={(e) => {
            e.stopPropagation();
            setDeleteCacheKeyTarget(key);
          }}
        >
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="可观测性与缓存监控"
        subtitle="汇聚接口异常工单、慢请求剖析、分布式链路追踪与 Redis 缓存隔离巡检"
        actions={
          <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['obs'] })}>
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-4">
        <AgentOverview
          title="系统可观测性态势总览"
          subtitle="异常处置构成 · 慢接口响应区间 · 缓存运行水位"
          timeSplit={{
            title: '异常台账与慢请求构成',
            live: true,
            slices: [
              {
                id: 'unresolved',
                label: '待处理异常',
                value: (errorsQuery.data?.items ?? []).filter((e) => !isErrorDone(e.processStatus)).length,
                unit: '条',
                tone: 'amber',
              },
              {
                id: 'resolved',
                label: '已处置异常',
                value: (errorsQuery.data?.items ?? []).filter((e) => isErrorDone(e.processStatus)).length,
                unit: '条',
                tone: 'teal',
              },
              {
                id: 'slow',
                label: '慢接口条目',
                value: (slowQuery.data ?? []).length,
                unit: '个',
                tone: 'blue',
              },
            ],
            actionLabel: '查看台账',
            onAction: () => setActiveTab('errors'),
          }}
          latency={{
            title: '慢接口平均 / 峰值耗时分布',
            targetMs: 1000,
            targetLabel: '慢请求线',
            points: (slowQuery.data ?? []).slice(0, 12).map((row, idx) => ({
              label: row.serviceName?.replace(/^cloudflow-/, '').slice(0, 8) || `API${idx + 1}`,
              p50: Math.round(row.avgDurationMs ?? 0),
              p95: Math.round(row.maxDurationMs ?? row.avgDurationMs ?? 0),
            })),
            actionLabel: '慢接口排行',
            onAction: () => setActiveTab('slow'),
          }}
        />

        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="errors">接口异常台账</TabsTrigger>
            <TabsTrigger value="slow">慢接口排行</TabsTrigger>
            <TabsTrigger value="trace">Trace 链路追踪</TabsTrigger>
            <TabsTrigger value="cache">Redis 缓存监控</TabsTrigger>
          </TabsList>

          <TabsContent value="errors" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={errorColumns}
              data={errorsQuery.data?.items ?? []}
              rowKey={(row) => row.errorId}
              loading={errorsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={errorsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
              onRowClick={(row) => setSelectedError(row)}
              activeRowKey={selectedError?.errorId}
            />
          </TabsContent>

          <TabsContent value="slow" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={slowColumns}
              data={slowQuery.data ?? []}
              rowKey={(row, idx) => `${row.serviceName}-${row.requestUrl}-${idx}`}
              loading={slowQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="trace" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="flex items-center gap-2">
              <Input
                value={traceIdInput}
                onChange={(e) => setTraceIdInput(e.target.value)}
                placeholder="输入完整 Trace ID 排查调用链…"
                className="w-80 font-mono text-xs"
              />
              <Button size="sm" onClick={() => setQueriedTraceId(traceIdInput.trim())}>
                <IconSearch className="size-3.5" />
                追踪
              </Button>
            </div>
            {traceQuery.data ? (
              <div className="space-y-3 overflow-y-auto">
                <Card>
                  <CardContent className="space-y-1.5 py-3 text-xs">
                    <div className="font-semibold">关联操作记录 ({traceQuery.data.operations?.length ?? 0})</div>
                    {(traceQuery.data.operations ?? []).map((op) => (
                      <div key={op.logId} className="flex items-center justify-between rounded-[5px] border border-border px-2.5 py-1.5 font-mono">
                        <span>{op.serviceName} · {op.requestMethod} {op.requestUrl}</span>
                        <span className="tabular-nums text-muted-foreground">{op.durationMs ?? 0} ms</span>
                      </div>
                    ))}
                  </CardContent>
                </Card>
                <Card>
                  <CardContent className="space-y-1.5 py-3 text-xs">
                    <div className="font-semibold text-destructive">关联异常记录 ({traceQuery.data.errors?.length ?? 0})</div>
                    {(traceQuery.data.errors ?? []).map((err) => (
                      <div key={err.errorId} className="rounded-[5px] border border-red-200 bg-red-50/50 p-2 font-mono text-red-700">
                        {err.exceptionClass}: {err.exceptionMessage}
                      </div>
                    ))}
                  </CardContent>
                </Card>
              </div>
            ) : null}
          </TabsContent>

          <TabsContent value="cache" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">Redis 版本</div><div className="mt-0.5 text-sm font-semibold">{cacheInfoQuery.data?.redisVersion || '-'}</div></CardContent></Card>
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">内存占用</div><div className="mt-0.5 text-sm font-semibold tabular-nums">{cacheInfoQuery.data?.usedMemoryHuman || '-'}</div></CardContent></Card>
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">活跃连接 / DB Keys</div><div className="mt-0.5 text-sm font-semibold tabular-nums">{cacheInfoQuery.data?.connectedClients || '-'} / {cacheInfoQuery.data?.dbSize ?? 0}</div></CardContent></Card>
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">当前隔离前缀</div><div className="mt-0.5 truncate font-mono text-xs font-semibold text-primary">{cacheInfoQuery.data?.tenantScopePrefix || '*'}</div></CardContent></Card>
            </div>
            <div className="flex items-center gap-2">
              <Input
                value={cachePattern}
                onChange={(e) => { setCachePattern(e.target.value); setPageNum(1); }}
                placeholder="键名模式（如 *dict*）"
                className="w-64 font-mono text-xs"
              />
            </div>
            <DataTablePro
              className="min-h-0 flex-1"
              columns={cacheKeyColumns}
              data={cacheKeysQuery.data?.items ?? []}
              rowKey={(key) => key}
              loading={cacheKeysQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={cacheKeysQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
              onRowClick={(key) => setSelectedCacheKey(key)}
              activeRowKey={selectedCacheKey}
            />
          </TabsContent>
        </Tabs>
      </div>

      <DetailDrawer
        open={Boolean(selectedError)}
        onOpenChange={(open) => { if (!open) setSelectedError(null); }}
        title={activeErrorDetail?.exceptionClass || '异常堆栈详情'}
        description={`${activeErrorDetail?.requestMethod || ''} ${activeErrorDetail?.requestUrl || ''}`}
        size="lg"
        footer={
          activeErrorDetail && !isErrorDone(activeErrorDetail.processStatus) ? (
            <Button size="sm" disabled={processErrorMutation.isPending} onClick={() => processErrorMutation.mutate(activeErrorDetail)}>
              <IconCheck className="size-3.5" />
              标记已处理
            </Button>
          ) : undefined
        }
      >
        <div className="space-y-3 text-xs">
          <div className="flex flex-wrap items-center gap-2 text-muted-foreground">
            <Badge tone="info">{activeErrorDetail?.serviceName || '-'}</Badge>
            <Badge tone={isErrorDone(activeErrorDetail?.processStatus) ? 'success' : 'danger'}>
              {labelOf(activeErrorDetail?.processStatus, OBSERVABILITY_ERROR_STATUS_LABELS)}
            </Badge>
            {activeErrorDetail?.traceId ? <span className="font-mono">Trace: {activeErrorDetail.traceId}</span> : null}
            {activeErrorDetail?.occurTime ? <span>时间：{activeErrorDetail.occurTime}</span> : null}
          </div>
          <div className="rounded-[6px] border border-red-200 bg-red-50/70 p-3 text-red-700">
            {activeErrorDetail?.exceptionMessage || '无异常消息'}
          </div>
          {activeErrorDetail?.requestParams ? (
            <div className="space-y-1">
              <div className="font-medium text-muted-foreground">请求参数</div>
              <pre className="max-h-36 overflow-auto rounded-[6px] border border-border bg-muted/40 p-2.5 font-mono text-[11px] whitespace-pre-wrap break-all">
                {activeErrorDetail.requestParams}
              </pre>
            </div>
          ) : null}
          <div className="space-y-1">
            <div className="font-medium text-muted-foreground">异常堆栈</div>
            <pre className="max-h-96 overflow-auto rounded-[6px] border border-border bg-slate-950 p-3 font-mono text-[11px] leading-relaxed text-slate-100">
              {errorDetailQuery.isLoading
                ? '正在加载完整异常堆栈…'
                : activeErrorDetail?.exceptionStack || '该记录未采集到堆栈信息（可能为业务校验拦截或演示记录）'}
            </pre>
          </div>
        </div>
      </DetailDrawer>

      <DetailDrawer
        open={Boolean(selectedCacheKey)}
        onOpenChange={(open) => { if (!open) setSelectedCacheKey(null); }}
        title="缓存键值详情"
        description={selectedCacheKey || ''}
        size="md"
      >
        {cacheDetailQuery.data ? (
          <div className="space-y-3 text-xs">
            <div className="flex flex-wrap gap-2">
              <Badge tone="info">类型：{cacheDetailQuery.data.type}</Badge>
              <Badge tone="neutral">TTL：{cacheDetailQuery.data.ttl} s</Badge>
              {cacheDetailQuery.data.masked ? <Badge tone="warning">敏感值已脱敏</Badge> : null}
            </div>
            <pre className="max-h-96 overflow-auto rounded-[6px] border border-border bg-muted/40 p-3 font-mono text-xs whitespace-pre-wrap break-all">
              {cacheDetailQuery.data.value || '-'}
            </pre>
          </div>
        ) : null}
      </DetailDrawer>

      <ConfirmAlertDialog
        open={Boolean(deleteCacheKeyTarget)}
        onOpenChange={(open) => { if (!open) setDeleteCacheKeyTarget(null); }}
        title="删除 Redis 缓存键"
        description={`确定立即删除缓存键「${deleteCacheKeyTarget ?? ''}」吗？删除后对应缓存将失效并触发回源加载。`}
        destructive
        confirmLabel="确认删除"
        loading={deleteCacheKeyMutation.isPending}
        onConfirm={() => {
          if (deleteCacheKeyTarget) deleteCacheKeyMutation.mutate(deleteCacheKeyTarget);
        }}
      />
    </div>
  );
}
