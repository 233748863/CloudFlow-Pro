import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconCheck,
  IconCopy,
  IconEdit,
  IconHistory,
  IconKey,
  IconPlus,
  IconRefresh,
  IconRotateClockwise,
  IconSearch,
  IconSend,
  IconShieldCheck,
  IconTrash,
  IconWebhook,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Checkbox } from '@/components/ui/checkbox';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import {
  changeWebhookEndpointStatus,
  createWebhookEndpoint,
  deleteWebhookEndpoint,
  getWebhookEndpoints,
  getWebhookEventCatalog,
  getWebhookMessageAttempts,
  getWebhookMessages,
  replayWebhookMessage,
  replayWebhookWindow,
  rotateWebhookSecret,
  sendWebhookTestEvent,
  updateWebhookEndpoint,
  type WebhookAttemptVO,
  type WebhookEndpointVO,
  type WebhookHeaderItem,
  type WebhookMessageVO,
  type WebhookTestPushVO,
} from '@/services/system/webhook';
import { getErrorMessage } from '@/utils/errorMessage';

interface EndpointFormState {
  endpointId?: number;
  version?: number;
  endpointName: string;
  description: string;
  targetUrl: string;
  subscribedEvents: string[];
  customHeaders: WebhookHeaderItem[];
  timeoutMs: string;
  maxConcurrency: string;
}

const DEFAULT_ENDPOINT_FORM: EndpointFormState = {
  endpointName: '',
  description: '',
  targetUrl: '',
  subscribedEvents: [],
  customHeaders: [],
  timeoutMs: '10000',
  maxConcurrency: '5',
};

function endpointStatusBadge(status: string): { label: string; tone: BadgeTone } {
  switch (status) {
    case 'ACTIVE':
      return { label: '运行中', tone: 'success' };
    case 'CIRCUIT_OPEN':
      return { label: '已熔断', tone: 'danger' };
    default:
      return { label: '已停用', tone: 'neutral' };
  }
}

function messageStatusBadge(status: string): { label: string; tone: BadgeTone } {
  switch (status) {
    case 'DELIVERED':
      return { label: '已送达', tone: 'success' };
    case 'RETRYING':
      return { label: '退避重试中', tone: 'warning' };
    case 'PENDING':
      return { label: '待投递', tone: 'info' };
    case 'CIRCUIT_SKIPPED':
      return { label: '熔断跳过', tone: 'purple' };
    default:
      return { label: '已耗尽', tone: 'danger' };
  }
}

function formatDateTimeInput(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

export default function WebhookCenterPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('endpoints');
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('ALL');

  const [msgPageNum, setMsgPageNum] = React.useState(1);
  const [msgPageSize, setMsgPageSize] = React.useState(20);
  const [msgEndpointId, setMsgEndpointId] = React.useState<number | undefined>(undefined);
  const [msgStatusFilter, setMsgStatusFilter] = React.useState('ALL');

  const [endpointDialogOpen, setEndpointDialogOpen] = React.useState(false);
  const [isEdit, setIsEdit] = React.useState(false);
  const [form, setForm] = React.useState<EndpointFormState>(DEFAULT_ENDPOINT_FORM);

  const [secretRevealDialog, setSecretRevealDialog] = React.useState<{
    open: boolean;
    title: string;
    plainSecret: string;
    expireTime?: string | null;
  }>({ open: false, title: '', plainSecret: '', expireTime: null });

  const [rotateTarget, setRotateTarget] = React.useState<WebhookEndpointVO | null>(null);
  const [rotateGraceHours, setRotateGraceHours] = React.useState('24');
  const [rotateReason, setRotateReason] = React.useState('');

  const [testTarget, setTestTarget] = React.useState<WebhookEndpointVO | null>(null);
  const [testEventType, setTestEventType] = React.useState('');
  const [testResult, setTestResult] = React.useState<WebhookTestPushVO | null>(null);
  const [snippetTab, setSnippetTab] = React.useState('java');

  const [replayWindowTarget, setReplayWindowTarget] = React.useState<WebhookEndpointVO | null>(null);
  const [replayStartTime, setReplayStartTime] = React.useState(() =>
    formatDateTimeInput(new Date(Date.now() - 24 * 3600 * 1000)),
  );
  const [replayEndTime, setReplayEndTime] = React.useState(() => formatDateTimeInput(new Date()));
  const [replayLimit, setReplayLimit] = React.useState('500');

  const [activeMessage, setActiveMessage] = React.useState<WebhookMessageVO | null>(null);
  const [attemptsDrawerOpen, setAttemptsDrawerOpen] = React.useState(false);
  const [attemptsData, setAttemptsData] = React.useState<WebhookAttemptVO[]>([]);
  const [attemptsLoading, setAttemptsLoading] = React.useState(false);

  const [deleteTarget, setDeleteTarget] = React.useState<WebhookEndpointVO | null>(null);

  const catalogQuery = useQuery({
    queryKey: ['webhook', 'catalog'],
    queryFn: () => getWebhookEventCatalog(),
  });

  const endpointsQuery = useQuery({
    queryKey: ['webhook', 'endpoints', keyword, statusFilter],
    queryFn: () =>
      getWebhookEndpoints({
        keyword: keyword.trim() || undefined,
        status: statusFilter === 'ALL' ? undefined : statusFilter,
      }),
  });

  const messagesQuery = useQuery({
    queryKey: ['webhook', 'messages', msgPageNum, msgPageSize, msgEndpointId, msgStatusFilter],
    queryFn: () =>
      getWebhookMessages({
        pageNum: msgPageNum,
        pageSize: msgPageSize,
        endpointId: msgEndpointId,
        status: msgStatusFilter === 'ALL' ? undefined : msgStatusFilter,
      }),
  });

  const eventsByModule = React.useMemo(() => {
    const groups = new Map<string, Array<{ eventType: string; eventName: string }>>();
    for (const item of catalogQuery.data ?? []) {
      const list = groups.get(item.module) ?? [];
      list.push({ eventType: item.eventType, eventName: item.eventName });
      groups.set(item.module, list);
    }
    return Array.from(groups.entries());
  }, [catalogQuery.data]);

  const saveEndpointMutation = useMutation({
    mutationFn: async () => {
      if (!form.endpointName.trim() || !form.targetUrl.trim()) {
        throw new Error('请填写端点名称和目标 HTTPS URL');
      }
      if (form.subscribedEvents.length === 0) {
        throw new Error('请至少订阅一个领域事件');
      }
      const payload = {
        endpointName: form.endpointName.trim(),
        description: form.description.trim() || undefined,
        targetUrl: form.targetUrl.trim(),
        subscribedEvents: form.subscribedEvents,
        customHeaders: form.customHeaders.filter((h) => h.key.trim().length > 0),
        timeoutMs: Math.max(1000, Math.min(15000, Number(form.timeoutMs) || 10000)),
        maxConcurrency: Math.max(1, Math.min(20, Number(form.maxConcurrency) || 5)),
        version: isEdit ? form.version : undefined,
      };
      if (isEdit && form.endpointId) {
        const updated = await updateWebhookEndpoint(form.endpointId, payload);
        return { endpoint: updated, plainSecret: null };
      }
      return createWebhookEndpoint(payload);
    },
    onSuccess: async (res) => {
      toast.success(isEdit ? 'Webhook 端点已更新' : 'Webhook 端点已创建');
      setEndpointDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['webhook'] });
      if (res.plainSecret) {
        setSecretRevealDialog({
          open: true,
          title: '新端点签名密钥已生成（仅显示一次）',
          plainSecret: res.plainSecret,
          expireTime: null,
        });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存端点失败')),
  });

  const toggleStatusMutation = useMutation({
    mutationFn: (params: { endpoint: WebhookEndpointVO; status: 'ACTIVE' | 'DISABLED' }) =>
      changeWebhookEndpointStatus(params.endpoint.endpointId, params.status, params.endpoint.version),
    onSuccess: async () => {
      toast.success('端点状态已更新');
      await queryClient.invalidateQueries({ queryKey: ['webhook', 'endpoints'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新端点状态失败')),
  });

  const deleteEndpointMutation = useMutation({
    mutationFn: (endpointId: number) => deleteWebhookEndpoint(endpointId),
    onSuccess: async () => {
      toast.success('Webhook 端点已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['webhook'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除端点失败')),
  });

  const rotateSecretMutation = useMutation({
    mutationFn: () => {
      if (!rotateTarget) throw new Error('未选择目标端点');
      return rotateWebhookSecret(rotateTarget.endpointId, {
        graceHours: Number(rotateGraceHours) || 24,
        reason: rotateReason.trim() || undefined,
      });
    },
    onSuccess: async (res) => {
      toast.success('已启动双密钥平滑轮换');
      setRotateTarget(null);
      setRotateReason('');
      setSecretRevealDialog({
        open: true,
        title: `新签名密钥已生效（旧密钥宽限 ${res.graceHours} 小时）`,
        plainSecret: res.plainSecret,
        expireTime: res.previousSecretExpireTime,
      });
      await queryClient.invalidateQueries({ queryKey: ['webhook', 'endpoints'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '密钥轮换失败')),
  });

  const testPushMutation = useMutation({
    mutationFn: () => {
      if (!testTarget) throw new Error('未选择目标端点');
      return sendWebhookTestEvent(testTarget.endpointId, {
        eventType: testEventType || undefined,
      });
    },
    onSuccess: (res) => {
      setTestResult(res);
      if (res.success) {
        toast.success(`测试推送成功（HTTP ${res.httpStatus}，${res.durationMs}ms）`);
      } else {
        toast.warning(`测试推送未返回 2xx：${res.errorReason || res.httpStatus}`);
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '发送测试事件失败')),
  });

  const replaySingleMutation = useMutation({
    mutationFn: (msgId: number) => replayWebhookMessage(msgId),
    onSuccess: async (attempt) => {
      toast.success(
        attempt.responseStatus && attempt.responseStatus >= 200 && attempt.responseStatus < 300
          ? `重放成功（HTTP ${attempt.responseStatus}）`
          : `已执行重放（状态：${attempt.responseStatus ?? attempt.errorReason ?? '失败'}）`,
      );
      await queryClient.invalidateQueries({ queryKey: ['webhook', 'messages'] });
      if (activeMessage) {
        await loadAttempts(activeMessage);
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '单条重放失败')),
  });

  const replayWindowMutation = useMutation({
    mutationFn: () => {
      if (!replayWindowTarget) throw new Error('未选择目标端点');
      return replayWebhookWindow(replayWindowTarget.endpointId, {
        startTime: replayStartTime.trim(),
        endTime: replayEndTime.trim(),
        limit: Math.max(1, Math.min(5000, Number(replayLimit) || 500)),
      });
    },
    onSuccess: async (res) => {
      toast.success(res.message);
      setReplayWindowTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['webhook', 'messages'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '时间窗批量重放失败')),
  });

  const loadAttempts = async (msg: WebhookMessageVO) => {
    setActiveMessage(msg);
    setAttemptsDrawerOpen(true);
    setAttemptsLoading(true);
    try {
      const list = await getWebhookMessageAttempts(msg.msgId);
      setAttemptsData(list);
    } catch (err) {
      toast.error(getErrorMessage(err, '加载投递尝试明细失败'));
    } finally {
      setAttemptsLoading(false);
    }
  };

  const openCreateEndpoint = () => {
    setIsEdit(false);
    setForm(DEFAULT_ENDPOINT_FORM);
    setEndpointDialogOpen(true);
  };

  const openEditEndpoint = (ep: WebhookEndpointVO) => {
    setIsEdit(true);
    setForm({
      endpointId: ep.endpointId,
      version: ep.version,
      endpointName: ep.endpointName,
      description: ep.description || '',
      targetUrl: ep.targetUrl,
      subscribedEvents: ep.subscribedEvents ?? [],
      customHeaders: ep.customHeaders ?? [],
      timeoutMs: String(ep.timeoutMs ?? 10000),
      maxConcurrency: String(ep.maxConcurrency ?? 5),
    });
    setEndpointDialogOpen(true);
  };

  const openTestDialog = (ep: WebhookEndpointVO) => {
    setTestTarget(ep);
    setTestEventType(ep.subscribedEvents?.[0] || 'oa.contract.signed');
    setTestResult(null);
  };

  const toggleSubscribedEvent = (eventType: string, checked: boolean) => {
    setForm((prev) => ({
      ...prev,
      subscribedEvents: checked
        ? Array.from(new Set([...prev.subscribedEvents, eventType]))
        : prev.subscribedEvents.filter((e) => e !== eventType),
    }));
  };

  const copyText = async (text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(`${label}已复制`);
    } catch {
      toast.error('复制失败，请手动复制');
    }
  };

  const endpointColumns: CrmTableColumn<WebhookEndpointVO>[] = [
    {
      key: 'endpointName',
      title: '端点名称 / 目标 HTTPS URL',
      minWidth: 260,
      render: (row) => (
        <div className="space-y-0.5">
          <div className="font-medium text-foreground">{row.endpointName}</div>
          <div className="truncate font-mono text-[11px] text-muted-foreground">{row.targetUrl}</div>
        </div>
      ),
    },
    {
      key: 'events',
      title: '订阅事件',
      width: 220,
      render: (row) => (
        <div className="flex flex-wrap gap-1">
          {(row.subscribedEvents ?? []).slice(0, 2).map((evt) => (
            <Badge key={evt} tone="info" className="font-mono text-[10px]">
              {evt}
            </Badge>
          ))}
          {(row.subscribedEvents?.length ?? 0) > 2 ? (
            <Badge tone="neutral">+{(row.subscribedEvents?.length ?? 0) - 2}</Badge>
          ) : null}
        </div>
      ),
    },
    {
      key: 'secret',
      title: '签名密钥 / 轮换状态',
      width: 200,
      render: (row) => (
        <div className="space-y-0.5">
          <div className="font-mono text-[11px]">{row.secretMasked || 'whsec_****'}</div>
          {row.hasPreviousSecret ? (
            <Badge tone="purple">双密钥宽限至 {row.previousSecretExpireTime}</Badge>
          ) : (
            <span className="text-[11px] text-muted-foreground">单主密钥运行</span>
          )}
        </div>
      ),
    },
    {
      key: 'health',
      title: '状态 / 连续失败',
      width: 160,
      render: (row) => {
        const badge = endpointStatusBadge(row.status);
        return (
          <div className="flex items-center gap-2">
            <Switch
              checked={row.status === 'ACTIVE'}
              onCheckedChange={(checked) =>
                toggleStatusMutation.mutate({ endpoint: row, status: checked ? 'ACTIVE' : 'DISABLED' })
              }
            />
            <Badge tone={badge.tone}>{badge.label}</Badge>
            {row.consecutiveFailCount > 0 ? (
              <span className="text-[11px] tabular-nums text-destructive">失败 {row.consecutiveFailCount}</span>
            ) : null}
          </div>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 210,
      pinned: 'right',
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="发送测试事件" onClick={() => openTestDialog(row)}>
            <IconSend className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="双密钥平滑轮换" onClick={() => setRotateTarget(row)}>
            <IconKey className="size-3.5" />
          </Button>
          <Button
            size="icon-xs"
            variant="ghost"
            title="按故障时间窗批量重放"
            onClick={() => setReplayWindowTarget(row)}
          >
            <IconRotateClockwise className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑端点" onClick={() => openEditEndpoint(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除端点" onClick={() => setDeleteTarget(row)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const messageColumns: CrmTableColumn<WebhookMessageVO>[] = [
    {
      key: 'webhookUid',
      title: '消息 ID / 事件',
      minWidth: 230,
      render: (row) => (
        <div className="space-y-0.5">
          <div className="font-mono text-xs font-medium">{row.webhookUid}</div>
          <div className="font-mono text-[11px] text-muted-foreground">{row.eventType}</div>
        </div>
      ),
    },
    {
      key: 'endpointName',
      title: '目标端点',
      width: 170,
      render: (row) => <span className="text-xs">{row.endpointName}</span>,
    },
    {
      key: 'status',
      title: '投递状态',
      width: 120,
      render: (row) => {
        const badge = messageStatusBadge(row.status);
        return <Badge tone={badge.tone}>{badge.label}</Badge>;
      },
    },
    {
      key: 'attempts',
      title: '尝试次数 / HTTP码',
      width: 140,
      align: 'center',
      render: (row) => (
        <span className="tabular-nums text-xs">
          {row.attemptCount} / 8 · {row.lastHttpStatus ?? '-'}
        </span>
      ),
    },
    {
      key: 'createTime',
      title: '创建时间',
      width: 165,
      render: (row) => <span className="tabular-nums text-xs text-muted-foreground">{row.createTime}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 145,
      pinned: 'right',
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => void loadAttempts(row)}>
            尝试详情
          </Button>
          <Button
            size="icon-xs"
            variant="ghost"
            title="立即重放"
            onClick={() => replaySingleMutation.mutate(row.msgId)}
          >
            <IconRotateClockwise className="size-3.5" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="企业级出站 Webhook 开放交付平台"
        subtitle="Standard Webhooks HMAC-SHA256 双密钥轮换 · SSRF 出口防御 · 8 阶指数退避重试与时间窗批量重放"
        domain="system"
        actions={
          <>
            <Button
              size="sm"
              variant="outline"
              onClick={() => void queryClient.invalidateQueries({ queryKey: ['webhook'] })}
            >
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={openCreateEndpoint}>
              <IconPlus className="size-3.5" />
              新增 Webhook 端点
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="endpoints">
              <IconWebhook className="mr-1 size-3.5" />
              出站端点管理 ({endpointsQuery.data?.length ?? 0})
            </TabsTrigger>
            <TabsTrigger value="messages">
              <IconHistory className="mr-1 size-3.5" />
              投递台账与重放
            </TabsTrigger>
          </TabsList>

          <TabsContent value="endpoints" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-64">
                <IconSearch className="pointer-events-none absolute top-2 left-2.5 size-3.5 text-muted-foreground" />
                <Input
                  className="pl-8"
                  placeholder="搜索端点名称或目标 URL…"
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                />
              </div>
              <Select value={statusFilter} onValueChange={(v) => setStatusFilter(String(v ?? 'ALL'))}>
                <SelectTrigger className="w-36">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="ACTIVE">运行中</SelectItem>
                  <SelectItem value="DISABLED">已停用</SelectItem>
                  <SelectItem value="CIRCUIT_OPEN">已熔断</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <CrmTable
              columns={endpointColumns}
              data={endpointsQuery.data ?? []}
              rowKey={(row) => row.endpointId}
              loading={endpointsQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="messages" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <Select
                value={msgEndpointId ? String(msgEndpointId) : 'ALL'}
                onValueChange={(v) => {
                  const val = String(v ?? 'ALL');
                  setMsgEndpointId(val === 'ALL' ? undefined : Number(val));
                  setMsgPageNum(1);
                }}
              >
                <SelectTrigger className="w-52">
                  <SelectValue placeholder="全部端点" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部出站端点</SelectItem>
                  {(endpointsQuery.data ?? []).map((ep) => (
                    <SelectItem key={ep.endpointId} value={String(ep.endpointId)}>
                      {ep.endpointName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Select
                value={msgStatusFilter}
                onValueChange={(v) => {
                  setMsgStatusFilter(String(v ?? 'ALL'));
                  setMsgPageNum(1);
                }}
              >
                <SelectTrigger className="w-40">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="DELIVERED">已送达</SelectItem>
                  <SelectItem value="RETRYING">退避重试中</SelectItem>
                  <SelectItem value="PENDING">待投递</SelectItem>
                  <SelectItem value="EXHAUSTED">已耗尽</SelectItem>
                  <SelectItem value="CIRCUIT_SKIPPED">熔断跳过</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <CrmTable
              columns={messageColumns}
              data={messagesQuery.data?.items ?? []}
              rowKey={(row) => row.msgId}
              loading={messagesQuery.isLoading}
              onRowClick={(row) => void loadAttempts(row)}
              footer={
                <Pagination
                  pageNum={msgPageNum}
                  pageSize={msgPageSize}
                  total={messagesQuery.data?.total ?? 0}
                  onPageChange={setMsgPageNum}
                  onPageSizeChange={(size) => {
                    setMsgPageSize(size);
                    setMsgPageNum(1);
                  }}
                />
              }
            />
          </TabsContent>
        </Tabs>
      </div>

      {/* 新增/编辑 Webhook 端点弹窗 */}
      <Dialog open={endpointDialogOpen} onOpenChange={setEndpointDialogOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>{isEdit ? '编辑出站 Webhook 端点' : '新增出站 Webhook 端点'}</DialogTitle>
            <DialogDescription>
              生产强制 HTTPS 并开启 SSRF 防护（禁止内网、回环及云元数据地址）；禁止覆写系统保留请求头。
            </DialogDescription>
          </DialogHeader>
          <div className="max-h-[65vh] space-y-3 overflow-y-auto pr-1 text-xs">
            <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">端点名称 *</label>
                <Input
                  value={form.endpointName}
                  onChange={(e) => setForm((p) => ({ ...p, endpointName: e.target.value }))}
                  placeholder="如 ERP 合同同步接收器"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">目标 HTTPS URL *</label>
                <Input
                  value={form.targetUrl}
                  onChange={(e) => setForm((p) => ({ ...p, targetUrl: e.target.value }))}
                  placeholder="https://hooks.partner.example.com/cloudflow"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">单次请求超时 (1000~15000 ms)</label>
                <Input
                  type="number"
                  min={1000}
                  max={15000}
                  value={form.timeoutMs}
                  onChange={(e) => setForm((p) => ({ ...p, timeoutMs: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">单端点最大并发 (1~20)</label>
                <Input
                  type="number"
                  min={1}
                  max={20}
                  value={form.maxConcurrency}
                  onChange={(e) => setForm((p) => ({ ...p, maxConcurrency: e.target.value }))}
                />
              </div>
              <div className="space-y-1 md:col-span-2">
                <label className="font-medium text-muted-foreground">说明</label>
                <Input
                  value={form.description}
                  onChange={(e) => setForm((p) => ({ ...p, description: e.target.value }))}
                  placeholder="描述该订阅端点的业务用途与接收方负责人"
                />
              </div>
            </div>

            <div className="space-y-2 rounded border border-border p-3">
              <div className="font-medium text-foreground">
                订阅领域事件（已选 {form.subscribedEvents.length} 项）*
              </div>
              <div className="space-y-2.5">
                {eventsByModule.map(([mod, list]) => (
                  <div key={mod} className="space-y-1.5">
                    <div className="text-[11px] font-semibold text-muted-foreground">{mod}</div>
                    <div className="grid grid-cols-1 gap-1.5 md:grid-cols-2">
                      {list.map((evt) => {
                        const checked = form.subscribedEvents.includes(evt.eventType);
                        return (
                          <label
                            key={evt.eventType}
                            className="flex cursor-pointer items-center gap-2 rounded border border-border/60 px-2 py-1.5 hover:bg-muted/30"
                          >
                            <Checkbox
                              checked={checked}
                              onCheckedChange={(v) => toggleSubscribedEvent(evt.eventType, Boolean(v))}
                            />
                            <div className="min-w-0 flex-1">
                              <div className="truncate font-medium">{evt.eventName}</div>
                              <div className="truncate font-mono text-[10px] text-muted-foreground">
                                {evt.eventType}
                              </div>
                            </div>
                          </label>
                        );
                      })}
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="space-y-2 rounded border border-border p-3">
              <div className="flex items-center justify-between">
                <span className="font-medium text-foreground">自定义静态请求头（禁止 webhook-* / Host）</span>
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() =>
                    setForm((p) => ({ ...p, customHeaders: [...p.customHeaders, { key: '', value: '' }] }))
                  }
                >
                  + 添加请求头
                </Button>
              </div>
              {form.customHeaders.map((header, idx) => (
                <div key={idx} className="grid grid-cols-12 items-center gap-2">
                  <Input
                    className="col-span-5"
                    placeholder="Header Name，如 X-Partner-Key"
                    value={header.key}
                    onChange={(e) =>
                      setForm((p) => ({
                        ...p,
                        customHeaders: p.customHeaders.map((h, i) => (i === idx ? { ...h, key: e.target.value } : h)),
                      }))
                    }
                  />
                  <Input
                    className="col-span-6"
                    placeholder="Header Value"
                    value={header.value}
                    onChange={(e) =>
                      setForm((p) => ({
                        ...p,
                        customHeaders: p.customHeaders.map((h, i) => (i === idx ? { ...h, value: e.target.value } : h)),
                      }))
                    }
                  />
                  <Button
                    type="button"
                    size="icon-xs"
                    variant="ghost"
                    className="col-span-1"
                    onClick={() =>
                      setForm((p) => ({
                        ...p,
                        customHeaders: p.customHeaders.filter((_, i) => i !== idx),
                      }))
                    }
                  >
                    <IconTrash className="size-3.5 text-destructive" />
                  </Button>
                </div>
              ))}
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setEndpointDialogOpen(false)}>
              取消
            </Button>
            <Button size="sm" disabled={saveEndpointMutation.isPending} onClick={() => saveEndpointMutation.mutate()}>
              {isEdit ? '保存更新' : '创建端点'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 双密钥平滑轮换二次确认弹窗 */}
      <Dialog open={Boolean(rotateTarget)} onOpenChange={(open) => !open && setRotateTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>双密钥平滑轮换确认</DialogTitle>
            <DialogDescription>
              为端点「{rotateTarget?.endpointName}」生成新的主签名密钥，并在宽限期内同时输出新旧双签名。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <Alert variant="warning">
              <AlertTitle>高危密钥操作（写入 @Audit 审计日志）</AlertTitle>
              <AlertDescription>
                宽限期内 webhook-signature 请求头将携带空格分隔的新旧双签名（v1,&lt;new&gt; v1,&lt;old&gt;），旧密钥到期后自动失效清除。
              </AlertDescription>
            </Alert>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">旧密钥宽限保留时长</label>
              <Select value={rotateGraceHours} onValueChange={(v) => setRotateGraceHours(String(v ?? '24'))}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="1">1 小时（紧急切换）</SelectItem>
                  <SelectItem value="24">24 小时（推荐平滑窗口）</SelectItem>
                  <SelectItem value="72">72 小时（长周期灰度切换）</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">轮换原因（记入审计）</label>
              <Textarea
                rows={2}
                value={rotateReason}
                onChange={(e) => setRotateReason(e.target.value)}
                placeholder="如 季度例行密钥安全轮换"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setRotateTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              variant="destructive"
              disabled={rotateSecretMutation.isPending}
              onClick={() => rotateSecretMutation.mutate()}
            >
              <IconKey className="size-3.5" />
              确认执行双密钥轮换
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 一次性明文密钥展示弹窗 */}
      <Dialog
        open={secretRevealDialog.open}
        onOpenChange={(open) => setSecretRevealDialog((p) => ({ ...p, open }))}
      >
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{secretRevealDialog.title}</DialogTitle>
            <DialogDescription>
              系统仅存储 AES-GCM 密文，关闭此窗口后将不再展示明文密钥，请立即安全保存。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="flex items-center gap-2">
              <Input readOnly value={secretRevealDialog.plainSecret} className="font-mono" />
              <Button
                size="sm"
                variant="outline"
                onClick={() => void copyText(secretRevealDialog.plainSecret, 'Webhook 签名密钥')}
              >
                <IconCopy className="size-3.5" />
                复制
              </Button>
            </div>
            {secretRevealDialog.expireTime ? (
              <Alert variant="info">
                <AlertTitle>双签名宽限截止时间</AlertTitle>
                <AlertDescription>{secretRevealDialog.expireTime}</AlertDescription>
              </Alert>
            ) : null}
          </div>
          <DialogFooter>
            <Button size="sm" onClick={() => setSecretRevealDialog((p) => ({ ...p, open: false }))}>
              我已保存密钥
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 测试推送与验签代码片段弹窗 */}
      <Dialog open={Boolean(testTarget)} onOpenChange={(open) => !open && setTestTarget(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>发送测试事件：{testTarget?.endpointName}</DialogTitle>
            <DialogDescription>
              实时发出带 Standard Webhooks HMAC-SHA256 签名的模拟事件包，并校验目标连通性。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="flex items-end gap-2">
              <div className="flex-1 space-y-1">
                <label className="font-medium text-muted-foreground">测试事件类型</label>
                <Input value={testEventType} onChange={(e) => setTestEventType(e.target.value)} />
              </div>
              <Button size="sm" disabled={testPushMutation.isPending} onClick={() => testPushMutation.mutate()}>
                <IconSend className="size-3.5" />
                发送测试包
              </Button>
            </div>

            {testResult ? (
              <div className="space-y-3">
                <Alert variant={testResult.success ? 'success' : 'error'}>
                  <AlertTitle className="flex items-center gap-1.5">
                    {testResult.success ? <IconCheck className="size-4" /> : <IconAlertTriangle className="size-4" />}
                    {testResult.success
                      ? `投递成功 · HTTP ${testResult.httpStatus} · ${testResult.durationMs} ms`
                      : `投递失败 · ${testResult.errorReason || `HTTP ${testResult.httpStatus ?? '-'}`} · ${testResult.durationMs} ms`}
                  </AlertTitle>
                  <AlertDescription className="font-mono text-[11px]">
                    webhook-id: {testResult.webhookId} · webhook-timestamp: {testResult.timestamp}
                  </AlertDescription>
                </Alert>

                {testResult.responseSnippet ? (
                  <div className="space-y-1">
                    <div className="font-medium text-muted-foreground">接收端响应片段</div>
                    <pre className="max-h-24 overflow-auto rounded border border-border bg-muted/20 p-2 font-mono text-[11px]">
                      {testResult.responseSnippet}
                    </pre>
                  </div>
                ) : null}

                <Tabs value={snippetTab} onValueChange={(v) => setSnippetTab(String(v))}>
                  <div className="flex items-center justify-between">
                    <TabsList variant="tray">
                      <TabsTrigger value="java">Java 验签</TabsTrigger>
                      <TabsTrigger value="node">Node.js 验签</TabsTrigger>
                      <TabsTrigger value="python">Python 验签</TabsTrigger>
                    </TabsList>
                    <Button
                      size="xs"
                      variant="outline"
                      onClick={() => {
                        const code =
                          snippetTab === 'java'
                            ? testResult.javaVerifySnippet
                            : snippetTab === 'node'
                              ? testResult.nodeVerifySnippet
                              : testResult.pythonVerifySnippet;
                        void copyText(code, '验签示例代码');
                      }}
                    >
                      <IconCopy className="size-3.5" />
                      复制代码
                    </Button>
                  </div>
                  <TabsContent value="java">
                    <pre className="max-h-40 overflow-auto rounded border border-border bg-muted/25 p-2.5 font-mono text-[11px]">
                      {testResult.javaVerifySnippet}
                    </pre>
                  </TabsContent>
                  <TabsContent value="node">
                    <pre className="max-h-40 overflow-auto rounded border border-border bg-muted/25 p-2.5 font-mono text-[11px]">
                      {testResult.nodeVerifySnippet}
                    </pre>
                  </TabsContent>
                  <TabsContent value="python">
                    <pre className="max-h-40 overflow-auto rounded border border-border bg-muted/25 p-2.5 font-mono text-[11px]">
                      {testResult.pythonVerifySnippet}
                    </pre>
                  </TabsContent>
                </Tabs>
              </div>
            ) : null}
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTestTarget(null)}>
              关闭
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 按故障时间窗批量重放弹窗 */}
      <Dialog open={Boolean(replayWindowTarget)} onOpenChange={(open) => !open && setReplayWindowTarget(null)}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>按时间窗批量补发：{replayWindowTarget?.endpointName}</DialogTitle>
            <DialogDescription>
              最多回溯 7 天、单次上限 5,000 条失败/熔断跳过消息，重放时将使用最新时间戳重新签名。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">开始时间 (yyyy-MM-dd HH:mm:ss)</label>
              <Input value={replayStartTime} onChange={(e) => setReplayStartTime(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">结束时间 (yyyy-MM-dd HH:mm:ss)</label>
              <Input value={replayEndTime} onChange={(e) => setReplayEndTime(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">最大补发条数 (1~5000)</label>
              <Input
                type="number"
                min={1}
                max={5000}
                value={replayLimit}
                onChange={(e) => setReplayLimit(e.target.value)}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setReplayWindowTarget(null)}>
              取消
            </Button>
            <Button size="sm" disabled={replayWindowMutation.isPending} onClick={() => replayWindowMutation.mutate()}>
              <IconRotateClockwise className="size-3.5" />
              发起批量重放
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 投递尝试详情抽屉 */}
      <DetailDrawer
        open={attemptsDrawerOpen}
        onOpenChange={setAttemptsDrawerOpen}
        size="lg"
        title={activeMessage ? `投递详情 · ${activeMessage.webhookUid}` : '投递尝试详情'}
        description={activeMessage ? `${activeMessage.endpointName} · ${activeMessage.eventType}` : undefined}
        headerExtra={
          activeMessage ? (
            <Button
              size="xs"
              disabled={replaySingleMutation.isPending}
              onClick={() => replaySingleMutation.mutate(activeMessage.msgId)}
            >
              <IconRotateClockwise className="size-3.5" />
              立即重放
            </Button>
          ) : null
        }
      >
        {activeMessage ? (
          <div className="space-y-4 text-xs">
            <div className="space-y-1">
              <div className="font-medium text-muted-foreground">事件载荷 JSON</div>
              <pre className="max-h-36 overflow-auto rounded border border-border bg-muted/25 p-2.5 font-mono text-[11px]">
                {activeMessage.payloadJson}
              </pre>
            </div>

            <div className="space-y-2">
              <div className="flex items-center gap-1.5 font-medium text-foreground">
                <IconShieldCheck className="size-4 text-primary" />
                历史投递尝试记录（{attemptsData.length}）
              </div>
              {attemptsLoading ? (
                <div className="py-6 text-center text-muted-foreground">正在加载尝试明细…</div>
              ) : attemptsData.length === 0 ? (
                <div className="rounded border border-dashed border-border p-4 text-center text-muted-foreground">
                  暂无投递尝试记录
                </div>
              ) : (
                attemptsData.map((att) => {
                  const ok = Boolean(att.responseStatus && att.responseStatus >= 200 && att.responseStatus < 300);
                  return (
                    <Card key={att.attemptId}>
                      <CardHeader className="pb-1.5">
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <Badge tone="neutral">第 {att.attemptNo} 次</Badge>
                            {att.replayFlag ? <Badge tone="purple">人工重放</Badge> : null}
                            <Badge tone={ok ? 'success' : 'danger'}>HTTP {att.responseStatus ?? 'ERR'}</Badge>
                          </div>
                          <div className="text-[11px] tabular-nums text-muted-foreground">
                            {att.durationMs} ms · {att.attemptTime}
                          </div>
                        </div>
                      </CardHeader>
                      <CardContent className="space-y-2">
                        {att.errorReason ? (
                          <div className="rounded bg-destructive/10 px-2.5 py-1.5 text-destructive">
                            {att.errorReason}
                          </div>
                        ) : null}
                        <div>
                          <div className="mb-1 text-[11px] text-muted-foreground">请求头快照（敏感头已脱敏）</div>
                          <pre className="max-h-24 overflow-auto rounded border border-border bg-muted/20 p-2 font-mono text-[11px]">
                            {att.requestHeadersJson || '{}'}
                          </pre>
                        </div>
                        {att.responseBodySnippet ? (
                          <div>
                            <div className="mb-1 text-[11px] text-muted-foreground">响应体片段（最多 4KB）</div>
                            <pre className="max-h-28 overflow-auto rounded border border-border bg-muted/20 p-2 font-mono text-[11px]">
                              {att.responseBodySnippet}
                            </pre>
                          </div>
                        ) : null}
                      </CardContent>
                    </Card>
                  );
                })
              )}
            </div>
          </div>
        ) : null}
      </DetailDrawer>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="删除出站 Webhook 端点"
        description={`确定要删除端点「${deleteTarget?.endpointName ?? ''}」吗？`}
        alertTitle="高风险操作审计"
        alertMessage="删除后该端点将停止接收所有领域事件推送，操作将记入高危审计日志。"
        destructive
        confirmLabel="确认删除"
        loading={deleteEndpointMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) {
            deleteEndpointMutation.mutate(deleteTarget.endpointId);
          }
        }}
      />
    </div>
  );
}
