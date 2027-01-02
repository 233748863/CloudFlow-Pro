import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconEdit,
  IconEye,
  IconPlus,
  IconRefresh,
  IconSend,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { Card } from '@/components/ui/card';
import { toast } from '@/components/ui/toast';
import { useRouteTab } from '@/hooks/useRouteTab';
import {
  deleteMessageChannels,
  deleteMessageTemplates,
  getMessageChannelPage,
  getMessageRecordWorkspace,
  getMessageTemplatePage,
  previewMessageTemplate,
  resendMessageRecords,
  saveMessageChannel,
  saveMessageTemplate,
  testMessageChannel,
  type SysMessageChannelVO,
  type SysMessageRecordVO,
  type SysMessageTemplateVO,
} from '@/services/system/message';
import { getErrorMessage } from '@/utils/errorMessage';
import { splitRichTextParagraphs } from '@/utils/htmlText';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

const MESSAGE_CHANNEL_LABELS: Record<string, string> = {
  INTERNAL: '站内信',
  INBOX: '站内信',
  EMAIL: '邮件',
  SMS: '短信',
  WECOM: '企业微信',
  DINGTALK: '钉钉',
  FEISHU: '飞书',
  WEBHOOK: 'Webhook',
};

interface ChannelFormState {
  channelId?: number;
  channelType: string;
  channelCode: string;
  channelName: string;
  provider: string;
  signature: string;
  apiKey: string;
  apiSecret: string;
  endpoint: string;
  callbackUrl: string;
  smtpHost: string;
  smtpPort: string;
  smtpUsername: string;
  smtpPwd: string;
  fromAddress: string;
  fromName: string;
  priority: string;
  status: string;
  remark: string;
}

const DEFAULT_CHANNEL_FORM: ChannelFormState = {
  channelType: 'SMS',
  channelCode: '',
  channelName: '',
  provider: 'ALIYUN',
  signature: '',
  apiKey: '',
  apiSecret: '',
  endpoint: '',
  callbackUrl: '',
  smtpHost: '',
  smtpPort: '465',
  smtpUsername: '',
  smtpPwd: '',
  fromAddress: '',
  fromName: 'CloudFlowPro',
  priority: '10',
  status: 'ENABLED',
  remark: '',
};

interface TemplateFormState {
  templateId?: number;
  templateCode: string;
  templateName: string;
  bizModule: string;
  channelType: string;
  messageCategory: string;
  titleTemplate: string;
  contentTemplate: string;
  linkUrlTemplate: string;
  paramsDeclare: string;
  status: string;
  remark: string;
}

const DEFAULT_TEMPLATE_FORM: TemplateFormState = {
  templateCode: '',
  templateName: '',
  bizModule: 'SYSTEM',
  channelType: 'INTERNAL',
  messageCategory: 'SYSTEM',
  titleTemplate: '',
  contentTemplate: '',
  linkUrlTemplate: '',
  paramsDeclare: '',
  status: 'ENABLED',
  remark: '',
};

export default function MessageAdminPage({ defaultTab = 'channels' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['channels', 'templates', 'records']);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');

  const [channelDialogOpen, setChannelDialogOpen] = React.useState(false);
  const [isChannelEdit, setIsChannelEdit] = React.useState(false);
  const [channelForm, setChannelForm] = React.useState<ChannelFormState>(DEFAULT_CHANNEL_FORM);

  const [templateDialogOpen, setTemplateDialogOpen] = React.useState(false);
  const [isTemplateEdit, setIsTemplateEdit] = React.useState(false);
  const [templateForm, setTemplateForm] = React.useState<TemplateFormState>(DEFAULT_TEMPLATE_FORM);

  const [previewTarget, setPreviewTarget] = React.useState<SysMessageTemplateVO | null>(null);
  const [previewParamsJson, setPreviewParamsJson] = React.useState('{"userName":"张三","bizNo":"CF-2026-001"}');
  const [previewResult, setPreviewResult] = React.useState<{ title?: string; content?: string } | null>(null);

  const channelsQuery = useQuery({
    queryKey: ['msg-admin', 'channels', pageNum, pageSize],
    queryFn: () => getMessageChannelPage({ pageNum, pageSize }),
    enabled: activeTab === 'channels',
  });

  const templatesQuery = useQuery({
    queryKey: ['msg-admin', 'templates', pageNum, pageSize, keyword],
    queryFn: () => getMessageTemplatePage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: activeTab === 'templates',
  });

  const recordsQuery = useQuery({
    queryKey: ['msg-admin', 'records', pageNum, pageSize, keyword],
    queryFn: () => getMessageRecordWorkspace({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: activeTab === 'records',
  });

  const saveChannelMutation = useMutation({
    mutationFn: () => {
      if (!channelForm.channelCode.trim() || !channelForm.channelName.trim()) {
        throw new Error('请填写渠道编码和名称');
      }
      const isEmail = channelForm.channelType === 'EMAIL';
      return saveMessageChannel(
        {
          channelId: isChannelEdit ? channelForm.channelId : undefined,
          channelType: channelForm.channelType,
          channelCode: channelForm.channelCode.trim(),
          channelName: channelForm.channelName.trim(),
          provider: channelForm.provider.trim() || undefined,
          signature: !isEmail ? (channelForm.signature.trim() || undefined) : undefined,
          apiKey: !isEmail ? (channelForm.apiKey.trim() || undefined) : undefined,
          apiSecret: !isEmail ? (channelForm.apiSecret.trim() || undefined) : undefined,
          endpoint: !isEmail ? (channelForm.endpoint.trim() || undefined) : undefined,
          callbackUrl: !isEmail ? (channelForm.callbackUrl.trim() || undefined) : undefined,
          smtpHost: isEmail ? (channelForm.smtpHost.trim() || undefined) : undefined,
          smtpPort: isEmail && channelForm.smtpPort ? Number(channelForm.smtpPort) : undefined,
          smtpUsername: isEmail ? (channelForm.smtpUsername.trim() || undefined) : undefined,
          smtpPwd: isEmail ? (channelForm.smtpPwd.trim() || undefined) : undefined,
          fromAddress: isEmail ? (channelForm.fromAddress.trim() || undefined) : undefined,
          fromName: isEmail ? (channelForm.fromName.trim() || undefined) : undefined,
          priority: channelForm.priority ? Number(channelForm.priority) : 10,
          status: channelForm.status === '0' ? 'ENABLED' : channelForm.status === '1' ? 'DISABLED' : channelForm.status,
          remark: channelForm.remark.trim() || undefined,
        },
        isChannelEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isChannelEdit ? '消息渠道已更新' : '消息渠道已创建');
      setChannelDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'channels'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存渠道失败')),
  });

  const testChannelMutation = useMutation({
    mutationFn: (channelId: number) => testMessageChannel(channelId),
    onSuccess: (res) => {
      if (res.success === false) {
        toast.error(res.message || '渠道连通测试未通过');
      } else {
        toast.success(res.message || '渠道连通测试通过');
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '渠道测试失败')),
  });

  const [deleteTarget, setDeleteTarget] = React.useState<
    | { kind: 'channel'; channel: SysMessageChannelVO }
    | { kind: 'template'; template: SysMessageTemplateVO }
    | null
  >(null);

  const deleteChannelMutation = useMutation({
    mutationFn: (channelId: number) => deleteMessageChannels([channelId]),
    onSuccess: async () => {
      toast.success('消息渠道已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'channels'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const saveTemplateMutation = useMutation({
    mutationFn: () => {
      if (!templateForm.templateCode.trim() || !templateForm.templateName.trim() || !templateForm.contentTemplate.trim()) {
        throw new Error('请填写模板编码、名称和正文模板');
      }
      return saveMessageTemplate(
        {
          templateId: isTemplateEdit ? templateForm.templateId : undefined,
          templateCode: templateForm.templateCode.trim(),
          templateName: templateForm.templateName.trim(),
          bizModule: templateForm.bizModule.trim() || 'SYSTEM',
          channelType: templateForm.channelType,
          messageCategory: templateForm.messageCategory,
          titleTemplate: templateForm.titleTemplate.trim(),
          contentTemplate: templateForm.contentTemplate,
          linkUrlTemplate: templateForm.linkUrlTemplate.trim() || undefined,
          paramsDeclare: templateForm.paramsDeclare.trim() || undefined,
          status: templateForm.status,
          remark: templateForm.remark.trim() || undefined,
        },
        isTemplateEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isTemplateEdit ? '消息模板已更新' : '消息模板已创建');
      setTemplateDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存消息模板失败')),
  });

  const previewTemplateMutation = useMutation({
    mutationFn: () => {
      if (!previewTarget) throw new Error('未选择模板');
      let parsed: Record<string, unknown> = {};
      if (previewParamsJson.trim()) {
        parsed = JSON.parse(previewParamsJson) as Record<string, unknown>;
      }
      return previewMessageTemplate({
        templateCode: previewTarget.templateCode,
        channelType: previewTarget.channelType,
        params: parsed,
      });
    },
    onSuccess: (res) => {
      setPreviewResult({
        title: res.renderedTitle ?? res.title ?? '',
        content: res.renderedContent ?? res.content ?? '',
      });
    },
    onError: (err) => toast.error(getErrorMessage(err, '预览渲染失败（请检查参数 JSON 格式）')),
  });

  const deleteTemplateMutation = useMutation({
    mutationFn: (id: number) => deleteMessageTemplates([id]),
    onSuccess: async () => {
      toast.success('消息模板已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const resendMutation = useMutation({
    mutationFn: (recordId: number) => resendMessageRecords([recordId]),
    onSuccess: async (res) => {
      toast.success(`重发完成：成功 ${res.successCount}/${res.total}`);
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'records'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '重发失败')),
  });

  const openCreateChannel = () => {
    setIsChannelEdit(false);
    setChannelForm(DEFAULT_CHANNEL_FORM);
    setChannelDialogOpen(true);
  };

  const openEditChannel = (row: SysMessageChannelVO) => {
    setIsChannelEdit(true);
    setChannelForm({
      channelId: row.channelId,
      channelType: row.channelType === 'INBOX' ? 'INTERNAL' : row.channelType,
      channelCode: row.channelCode,
      channelName: row.channelName,
      provider: row.provider || '',
      signature: row.signature || '',
      apiKey: row.apiKey || '',
      apiSecret: '',
      endpoint: row.endpoint || '',
      callbackUrl: row.callbackUrl || '',
      smtpHost: row.smtpHost || '',
      smtpPort: row.smtpPort != null ? String(row.smtpPort) : '465',
      smtpUsername: row.smtpUsername || '',
      smtpPwd: '',
      fromAddress: row.fromAddress || '',
      fromName: row.fromName || '',
      priority: row.priority != null ? String(row.priority) : '10',
      status: row.status === '0' ? 'ENABLED' : row.status === '1' ? 'DISABLED' : (row.status || 'ENABLED'),
      remark: row.remark || '',
    });
    setChannelDialogOpen(true);
  };

  const openCreateTemplate = () => {
    setIsTemplateEdit(false);
    setTemplateForm(DEFAULT_TEMPLATE_FORM);
    setTemplateDialogOpen(true);
  };

  const openEditTemplate = (row: SysMessageTemplateVO) => {
    setIsTemplateEdit(true);
    setTemplateForm({
      templateId: row.templateId,
      templateCode: row.templateCode,
      templateName: row.templateName,
      bizModule: row.bizModule || 'SYSTEM',
      channelType: row.channelType === 'INBOX' ? 'INTERNAL' : row.channelType,
      messageCategory: row.messageCategory || 'SYSTEM',
      titleTemplate: row.titleTemplate || '',
      contentTemplate: row.contentTemplate || '',
      linkUrlTemplate: row.linkUrlTemplate || '',
      paramsDeclare: row.paramsDeclare || '',
      status: row.status === '0' ? 'ENABLED' : row.status === '1' ? 'DISABLED' : (row.status || 'ENABLED'),
      remark: row.remark || '',
    });
    setTemplateDialogOpen(true);
  };

  const isEnabledStatus = (status?: string) => status === 'ENABLED' || status === '0';

  const channelColumns: DataTableColumn<SysMessageChannelVO>[] = [
    { key: 'channelCode', title: '渠道编码', render: (row) => <span className="font-mono text-xs">{row.channelCode}</span> },
    { key: 'channelName', title: '渠道名称', render: (row) => <span className="font-medium">{row.channelName}</span> },
    { key: 'channelType', title: '类型', width: 100, render: (row) => <Badge tone="info">{labelOf(row.channelType, MESSAGE_CHANNEL_LABELS)}</Badge> },
    { key: 'provider', title: '服务商', width: 110, render: (row) => <span className="text-muted-foreground">{row.provider || '-'}</span> },
    {
      key: 'implementedFlag',
      title: '对接状态',
      width: 90,
      render: (row) => (
        <Badge tone={row.implementedFlag === 1 ? 'success' : 'neutral'}>
          {row.implementedFlag === 1 ? '已对接' : '未实现'}
        </Badge>
      ),
    },
    { key: 'status', title: '状态', width: 85, render: (row) => <Badge tone={isEnabledStatus(row.status) ? 'success' : 'neutral'}>{isEnabledStatus(row.status) ? '启用' : '停用'}</Badge> },
    {
      key: 'actions',
      title: '操作',
      width: 165,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => testChannelMutation.mutate(row.channelId)}>测试</Button>
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEditChannel(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget({ kind: 'channel', channel: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const templateColumns: DataTableColumn<SysMessageTemplateVO>[] = [
    { key: 'templateCode', title: '模板编码', render: (row) => <span className="font-mono text-xs">{row.templateCode}</span> },
    { key: 'templateName', title: '模板名称', render: (row) => <span className="font-medium">{row.templateName}</span> },
    { key: 'channelType', title: '渠道', width: 100, render: (row) => <Badge tone="info">{labelOf(row.channelType, MESSAGE_CHANNEL_LABELS)}</Badge> },
    { key: 'titleTemplate', title: '标题模板', render: (row) => <span className="truncate text-xs text-muted-foreground">{row.titleTemplate}</span> },
    { key: 'status', title: '状态', width: 80, render: (row) => <Badge tone={isEnabledStatus(row.status) ? 'success' : 'neutral'}>{isEnabledStatus(row.status) ? '启用' : '停用'}</Badge> },
    {
      key: 'actions',
      title: '操作',
      width: 165,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button
            size="xs"
            variant="outline"
            onClick={() => {
              setPreviewTarget(row);
              setPreviewResult(null);
            }}
          >
            <IconEye className="size-3.5" />
            预览
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEditTemplate(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget({ kind: 'template', template: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const recordColumns: DataTableColumn<SysMessageRecordVO>[] = [
    { key: 'title', title: '标题', render: (row) => <span className="font-medium">{row.title}</span> },
    { key: 'channelType', title: '渠道', width: 90, render: (row) => <Badge tone="info">{labelOf(row.channelType, MESSAGE_CHANNEL_LABELS)}</Badge> },
    { key: 'receiver', title: '接收人', width: 130, render: (row) => <span>{row.receiverName || row.receiverAddrMask || '-'}</span> },
    {
      key: 'sendStatus',
      title: '发送状态',
      width: 95,
      render: (row) => (
        <Badge tone={row.sendStatus === 'SUCCESS' ? 'success' : row.sendStatus === 'FAILED' ? 'danger' : 'warning'}>
          {labelOf(row.sendStatus, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'sendTime', title: '发送时间', width: 160, render: (row) => <span className="text-muted-foreground">{row.sendTime || row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 90,
      align: 'right',
      render: (row) => (
        row.sendStatus === 'FAILED' ? (
          <Button size="xs" variant="outline" onClick={() => resendMutation.mutate(row.recordId)}>
            <IconSend className="size-3.5" />
            重发
          </Button>
        ) : null
      ),
    },
  ];

  const stats = recordsQuery.data?.statistics;

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="消息平台管理"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['msg-admin'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            {activeTab === 'channels' ? (
              <Button size="sm" onClick={openCreateChannel}>
                <IconPlus className="size-3.5" />
                新建渠道
              </Button>
            ) : activeTab === 'templates' ? (
              <Button size="sm" onClick={openCreateTemplate}>
                <IconPlus className="size-3.5" />
                新建模板
              </Button>
            ) : null}
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="channels">消息渠道</TabsTrigger>
            <TabsTrigger value="templates">消息模板</TabsTrigger>
            <TabsTrigger value="records">发送记录</TabsTrigger>
          </TabsList>

          <TabsContent value="channels" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={channelColumns}
              data={channelsQuery.data?.items ?? []}
              rowKey={(row) => row.channelId}
              loading={channelsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={channelsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="templates" className="flex min-h-0 flex-1 flex-col gap-2.5">
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索模板名称或编码…"
              className="w-64"
            />
            <DataTablePro
              className="min-h-0 flex-1"
              columns={templateColumns}
              data={templatesQuery.data?.items ?? []}
              rowKey={(row) => row.templateId}
              loading={templatesQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={templatesQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="records" className="flex min-h-0 flex-1 flex-col gap-2.5">
            {stats ? (
              <div className="grid grid-cols-4 gap-3">
                <Card className="p-3"><div className="text-xs text-muted-foreground">总发送</div><div className="mt-1 text-lg font-semibold tabular-nums">{stats.totalCount}</div></Card>
                <Card className="p-3"><div className="text-xs text-muted-foreground">成功</div><div className="mt-1 text-lg font-semibold tabular-nums text-emerald-600">{stats.successCount}</div></Card>
                <Card className="p-3"><div className="text-xs text-muted-foreground">失败</div><div className="mt-1 text-lg font-semibold tabular-nums text-destructive">{stats.failedCount}</div></Card>
                <Card className="p-3"><div className="text-xs text-muted-foreground">跳过/待发</div><div className="mt-1 text-lg font-semibold tabular-nums">{stats.skippedCount + stats.pendingCount}</div></Card>
              </div>
            ) : null}
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索标题或接收人…"
              className="w-64"
            />
            <DataTablePro
              className="min-h-0 flex-1"
              columns={recordColumns}
              data={recordsQuery.data?.page.items ?? []}
              rowKey={(row) => row.recordId}
              loading={recordsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={recordsQuery.data?.page.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>

      <Dialog open={channelDialogOpen} onOpenChange={setChannelDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader><DialogTitle>{isChannelEdit ? '编辑消息渠道' : '新建消息渠道'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">渠道类型 *</label>
              <Select
                value={channelForm.channelType}
                onValueChange={(v) => {
                  const nextType = String(v ?? 'SMS');
                  setChannelForm((p) => ({
                    ...p,
                    channelType: nextType,
                    provider: nextType === 'SMS' ? (p.provider || 'ALIYUN') : nextType === 'EMAIL' ? 'SMTP' : nextType,
                  }));
                }}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="INTERNAL">站内信 (INTERNAL)</SelectItem>
                  <SelectItem value="EMAIL">邮件 (EMAIL)</SelectItem>
                  <SelectItem value="SMS">短信 (SMS)</SelectItem>
                  <SelectItem value="WECOM">企业微信 (WECOM)</SelectItem>
                  <SelectItem value="DINGTALK">钉钉 (DINGTALK)</SelectItem>
                  <SelectItem value="FEISHU">飞书 (FEISHU)</SelectItem>
                  <SelectItem value="WEBHOOK">Webhook</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">渠道编码 *</label>
              <Input value={channelForm.channelCode} disabled={isChannelEdit} onChange={(e) => setChannelForm((p) => ({ ...p, channelCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">渠道名称 *</label>
              <Input value={channelForm.channelName} onChange={(e) => setChannelForm((p) => ({ ...p, channelName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">
                {channelForm.channelType === 'SMS' ? '短信服务商（ALIYUN/TENCENT/WEBHOOK）' : '服务商'}
              </label>
              <Input
                value={channelForm.provider}
                placeholder={channelForm.channelType === 'SMS' ? 'ALIYUN / TENCENT / WEBHOOK' : ''}
                onChange={(e) => setChannelForm((p) => ({ ...p, provider: e.target.value }))}
              />
            </div>
            {channelForm.channelType === 'EMAIL' ? (
              <>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">SMTP 主机</label>
                  <Input value={channelForm.smtpHost} onChange={(e) => setChannelForm((p) => ({ ...p, smtpHost: e.target.value }))} />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">SMTP 端口</label>
                  <Input type="number" value={channelForm.smtpPort} onChange={(e) => setChannelForm((p) => ({ ...p, smtpPort: e.target.value }))} />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">发件邮箱 / 账号</label>
                  <Input value={channelForm.fromAddress} onChange={(e) => setChannelForm((p) => ({ ...p, fromAddress: e.target.value, smtpUsername: e.target.value }))} />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">SMTP 授权码（留空不改）</label>
                  <Input type="password" value={channelForm.smtpPwd} onChange={(e) => setChannelForm((p) => ({ ...p, smtpPwd: e.target.value }))} />
                </div>
              </>
            ) : (
              <>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">
                    {channelForm.channelType === 'SMS' ? '短信签名 *' : '渠道签名（可选）'}
                  </label>
                  <Input
                    value={channelForm.signature}
                    placeholder={channelForm.channelType === 'SMS' ? '如：云流办公' : ''}
                    onChange={(e) => setChannelForm((p) => ({ ...p, signature: e.target.value }))}
                  />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">网关地址 Endpoint（阿里云/腾讯云可留空）</label>
                  <Input
                    value={channelForm.endpoint}
                    placeholder="https://dysmsapi.aliyuncs.com/"
                    onChange={(e) => setChannelForm((p) => ({ ...p, endpoint: e.target.value }))}
                  />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">API Key / AccessKeyId</label>
                  <Input value={channelForm.apiKey} onChange={(e) => setChannelForm((p) => ({ ...p, apiKey: e.target.value }))} />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">API Secret（编辑留空不改）</label>
                  <Input type="password" value={channelForm.apiSecret} onChange={(e) => setChannelForm((p) => ({ ...p, apiSecret: e.target.value }))} />
                </div>
                {channelForm.channelType === 'SMS' ? (
                  <div className="col-span-2 space-y-1">
                    <label className="font-medium text-muted-foreground">扩展参数 / 腾讯云 SmsSdkAppId（可选）</label>
                    <Input value={channelForm.callbackUrl} onChange={(e) => setChannelForm((p) => ({ ...p, callbackUrl: e.target.value }))} />
                  </div>
                ) : null}
              </>
            )}
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">优先级</label>
              <Input type="number" value={channelForm.priority} onChange={(e) => setChannelForm((p) => ({ ...p, priority: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">状态</label>
              <Select value={channelForm.status} onValueChange={(v) => setChannelForm((p) => ({ ...p, status: String(v ?? 'ENABLED') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ENABLED">启用</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">备注</label>
              <Input value={channelForm.remark} onChange={(e) => setChannelForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setChannelDialogOpen(false)}>取消</Button>
            <Button disabled={saveChannelMutation.isPending} onClick={() => saveChannelMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={templateDialogOpen} onOpenChange={setTemplateDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader><DialogTitle>{isTemplateEdit ? '编辑消息模板' : '新建消息模板'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板编码 *</label>
              <Input value={templateForm.templateCode} disabled={isTemplateEdit} onChange={(e) => setTemplateForm((p) => ({ ...p, templateCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板名称 *</label>
              <Input value={templateForm.templateName} onChange={(e) => setTemplateForm((p) => ({ ...p, templateName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">渠道类型</label>
              <Select value={templateForm.channelType} onValueChange={(v) => setTemplateForm((p) => ({ ...p, channelType: String(v ?? 'INTERNAL') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="INTERNAL">站内信</SelectItem>
                  <SelectItem value="EMAIL">邮件</SelectItem>
                  <SelectItem value="SMS">短信</SelectItem>
                  <SelectItem value="WECOM">企业微信</SelectItem>
                  <SelectItem value="DINGTALK">钉钉</SelectItem>
                  <SelectItem value="FEISHU">飞书</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">业务模块</label>
              <Input value={templateForm.bizModule} onChange={(e) => setTemplateForm((p) => ({ ...p, bizModule: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">标题模板</label>
              <Input value={templateForm.titleTemplate} onChange={(e) => setTemplateForm((p) => ({ ...p, titleTemplate: e.target.value }))} placeholder="例如：您有新的审批单 ${bizNo}" />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">正文模板 *</label>
              <Textarea rows={4} value={templateForm.contentTemplate} onChange={(e) => setTemplateForm((p) => ({ ...p, contentTemplate: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">跳转链接模板</label>
              <Input value={templateForm.linkUrlTemplate} onChange={(e) => setTemplateForm((p) => ({ ...p, linkUrlTemplate: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">状态</label>
              <Select value={templateForm.status} onValueChange={(v) => setTemplateForm((p) => ({ ...p, status: String(v ?? 'ENABLED') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ENABLED">启用</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTemplateDialogOpen(false)}>取消</Button>
            <Button disabled={saveTemplateMutation.isPending} onClick={() => saveTemplateMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(previewTarget)} onOpenChange={(open) => { if (!open) setPreviewTarget(null); }}>
        <DialogContent className="max-w-lg">
          <DialogHeader><DialogTitle>模板渲染预览：{previewTarget?.templateName}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">测试变量 JSON</label>
              <Textarea rows={4} className="font-mono text-xs" value={previewParamsJson} onChange={(e) => setPreviewParamsJson(e.target.value)} />
            </div>
            <Button size="xs" disabled={previewTemplateMutation.isPending} onClick={() => previewTemplateMutation.mutate()}>
              执行渲染预览
            </Button>
            {previewResult ? (
              <div className="space-y-2 rounded border border-border bg-muted/25 p-3">
                <div><span className="text-muted-foreground">渲染标题：</span><span className="font-medium">{previewResult.title || '-'}</span></div>
                <div className="space-y-1">
                  <span className="text-muted-foreground">渲染正文：</span>
                  {(() => {
                    const paragraphs = splitRichTextParagraphs(previewResult.content);
                    if (paragraphs.length === 0) return <span>-</span>;
                    return (
                      <div className="mt-1 space-y-1 text-foreground">
                        {paragraphs.map((line, index) => (
                          <p key={index} className="break-words">{line}</p>
                        ))}
                      </div>
                    );
                  })()}
                </div>
              </div>
            ) : null}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setPreviewTarget(null)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title={deleteTarget?.kind === 'channel' ? '删除消息发送渠道' : '删除消息模板'}
        description={
          deleteTarget?.kind === 'channel'
            ? `确定删除消息渠道「${deleteTarget.channel.channelName}」吗？删除后关联通道将停止投递。`
            : `确定删除消息模板「${deleteTarget?.template.templateName ?? ''}（${deleteTarget?.template.templateCode ?? ''}）」吗？`
        }
        destructive
        confirmLabel="确认删除"
        loading={deleteChannelMutation.isPending || deleteTemplateMutation.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          if (deleteTarget.kind === 'channel') deleteChannelMutation.mutate(deleteTarget.channel.channelId);
          else deleteTemplateMutation.mutate(deleteTarget.template.templateId);
        }}
      />
    </div>
  );
}
